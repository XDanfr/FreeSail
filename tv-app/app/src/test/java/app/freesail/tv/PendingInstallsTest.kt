package app.freesail.tv

import app.freesail.tv.install.PendingInstalls
import app.freesail.tv.install.PendingInstalls.Kind
import app.freesail.tv.install.PendingInstalls.Record
import app.freesail.tv.install.PendingInstalls.SendResult
import app.freesail.tv.install.PendingInstalls.State
import app.freesail.tv.install.PendingInstalls.SuccessOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-memory stand-in for SharedPreferences: survives "process death" (a new PendingInstalls on the same store). */
class MemoryStore : PendingInstalls.Store {
    var value: String? = null
    var failWrites = false
    override fun read(): String? = value
    override fun write(value: String): Boolean {
        if (failWrites) return false
        this.value = value
        return true
    }
}

class PendingInstallsTest {
    private val store = MemoryStore()
    private var now = 1_000_000L
    private fun open() = PendingInstalls(store) { now }
    private val p = open()

    private fun app(session: Int, pkg: String = "com.example.$session") =
        Record(session, Kind.APP, pkg, appId = "app-$session", versionId = "ver-$session", startedAt = 0)

    private fun state(session: Int, pending: PendingInstalls = p) = pending.all().firstOrNull { it.sessionId == session }?.state

    @Test fun successMovesPendingToDueOnlyOnce() {
        assertTrue(p.add(app(1)))
        assertEquals(State.PENDING, state(1))
        assertEquals(SuccessOutcome.RECORD_DUE, p.onSuccess(1, "com.example.1").first)
        assertEquals(SuccessOutcome.IGNORED, p.onSuccess(1, "com.example.1").first) // delivered twice
        assertEquals(State.DUE, state(1))
    }

    @Test fun unknownSessionIsUnknown() {
        assertEquals(SuccessOutcome.UNKNOWN, p.onSuccess(42, "x").first)
        assertNull(p.onFailure(42, 3, null))
    }

    @Test fun selfUpdateSuccessIsForgottenAndNeverRecorded() {
        p.add(Record(9, Kind.SELF, "app.freesail.tv", startedAt = 0))
        assertEquals(SuccessOutcome.SELF_DONE, p.onSuccess(9, "app.freesail.tv").first)
        assertTrue(p.all().isEmpty())
        assertTrue(p.claimDue().isEmpty())
    }

    @Test fun differentPackageIsNeverRecorded() {
        p.add(app(1))
        assertEquals(SuccessOutcome.IGNORED, p.onSuccess(1, "com.other").first)
        assertTrue(p.all().isEmpty())
    }

    @Test fun failureIsStoredOnceAndBlocksALateSuccess() {
        p.add(app(1))
        val failed = p.onFailure(1, 3, "user cancelled")!!
        assertEquals(State.FAILED_UNSEEN, failed.state)
        assertEquals(3, failed.failureStatus)
        assertNull(p.onFailure(1, 3, "again")) // delivered twice
        assertEquals(SuccessOutcome.IGNORED, p.onSuccess(1, "com.example.1").first)
        assertEquals(State.FAILED_UNSEEN, state(1))
    }

    @Test fun onlyOneCallerClaimsADueRecord() {
        p.add(app(1)); p.onSuccess(1, null)
        assertEquals(1, p.claimDue().size)
        assertTrue(p.claimDue().isEmpty())
        assertEquals(State.SENDING, state(1))
    }

    @Test fun sentAndDroppedAreDeleted() {
        p.add(app(1)); p.onSuccess(1, null)
        p.add(app(2)); p.onSuccess(2, null)
        p.claimDue()
        p.finishSend(1, SendResult.SENT)
        p.finishSend(2, SendResult.DROP)
        assertTrue(p.all().isEmpty())
    }

    @Test fun retryGoesBackToDueUntilFiveAttempts() {
        p.add(app(1)); p.onSuccess(1, null)
        repeat(PendingInstalls.MAX_ATTEMPTS - 1) {
            assertEquals(1, p.claimDue().size)
            p.finishSend(1, SendResult.RETRY)
            assertEquals(State.DUE, state(1))
        }
        assertEquals(PendingInstalls.MAX_ATTEMPTS, p.claimDue().single().attempts)
        p.finishSend(1, SendResult.RETRY)
        assertTrue(p.all().isEmpty())
    }

    @Test fun retryStopsAfterADay() {
        p.add(app(1)); p.onSuccess(1, null)
        p.claimDue()
        now += PendingInstalls.MAX_AGE_MS
        p.finishSend(1, SendResult.RETRY)
        assertTrue(p.all().isEmpty())
    }

    @Test fun finishSendOnlyActsOnSending() {
        p.add(app(1)); p.onSuccess(1, null)
        p.finishSend(1, SendResult.SENT) // not claimed: nothing happens
        assertEquals(State.DUE, state(1))
    }

    /** Review I-1: if SENDING can't be saved, nothing is handed out to send; storage still says DUE. */
    @Test fun aClaimThatCannotBeSavedReturnsNothing() {
        p.add(app(1)); p.onSuccess(1, null)
        store.failWrites = true
        assertTrue(p.claimDue().isEmpty())
        assertEquals(State.DUE, state(1))
    }

    /** ...and after the process is recreated, it is sent exactly once (the failed claim didn't count as an attempt). */
    @Test fun aRecordWhoseClaimFailedIsSentOnceAfterARestart() {
        p.add(app(1)); p.onSuccess(1, null)
        store.failWrites = true
        var sends = p.claimDue().size
        store.failWrites = false
        val restarted = open()
        restarted.sweep(processStart = true) { true }
        val claimed = restarted.claimDue()
        assertEquals(1, claimed.single().attempts)
        sends += claimed.size
        restarted.finishSend(1, SendResult.SENT)
        assertTrue(restarted.claimDue().isEmpty())
        assertEquals(1, sends)
        assertTrue(restarted.all().isEmpty())
    }

    /** Process death at every step: a fresh PendingInstalls on the same storage never sends a record twice. */
    @Test fun crashAtEveryStepNeverSendsTwice() {
        for (crashAfter in 0..4) {
            store.value = null
            var sends = 0
            var cur = open()
            fun restart() { cur = open(); cur.sweep(processStart = true) { true } }
            fun sendAll(finish: Boolean) {
                for (r in cur.claimDue()) { sends++; if (finish) cur.finishSend(r.sessionId, SendResult.SENT) }
            }
            cur.add(app(1)); if (crashAfter == 0) restart()
            cur.onSuccess(1, null); if (crashAfter == 1) restart()
            cur.onSuccess(1, null) // the broadcast again
            if (crashAfter == 2) restart()
            sendAll(finish = crashAfter != 3) // 3: died with the request in flight
            if (crashAfter == 3) restart()
            sendAll(finish = true)
            if (crashAfter == 4) restart()
            sendAll(finish = true)
            assertTrue("crash after step $crashAfter: $sends sends", sends <= 1)
            if (crashAfter != 3) assertEquals("crash after step $crashAfter", 1, sends)
            assertTrue(cur.all().isEmpty())
        }
    }

    @Test fun processStartDropsSendingButLaterSweepsDoNot() {
        p.add(app(1)); p.onSuccess(1, null); p.claimDue()
        p.sweep(processStart = false) { true }
        assertEquals(State.SENDING, state(1))
        open().sweep(processStart = true) { true }
        assertNull(state(1))
    }

    @Test fun sweepExpiresStaleRecords() {
        p.add(app(1))                                   // pending, session gone
        p.add(app(2))                                   // pending, session still open
        p.add(app(3)); p.onSuccess(3, null)             // due
        p.add(app(4)); p.onFailure(4, 3, null)          // unseen failure
        now += PendingInstalls.PENDING_GRACE_MS + 1
        p.add(app(5))                                   // pending, session gone, but young
        p.sweep(processStart = false) { it != 1 && it != 5 }
        assertEquals(listOf(2, 3, 4, 5), p.all().map { it.sessionId }.sorted())
        now += PendingInstalls.MAX_AGE_MS
        p.sweep(processStart = false) { it == 2 }
        assertEquals(listOf(2), p.all().map { it.sessionId })
    }

    @Test fun unreadableStorageReadsAsEmpty() {
        store.value = "{not json"
        assertTrue(p.all().isEmpty())
        assertTrue(p.add(app(1)))
        assertEquals(1, p.all().size)
    }

    @Test fun addReportsAFailedSave() {
        store.failWrites = true
        assertFalse(p.add(app(1)))
    }

    @Test fun unseenFailuresByKindAndPackage() {
        p.add(app(1, "com.a")); p.onFailure(1, 3, null)
        p.add(Record(2, Kind.SELF, "app.freesail.tv", startedAt = 0)); p.onFailure(2, 1, "boom")
        assertEquals(1, p.unseenFailure(Kind.APP, "com.a")?.sessionId)
        assertNull(p.unseenFailure(Kind.APP, "com.b"))
        assertEquals(2, p.unseenFailure(Kind.SELF, null)?.sessionId)
        p.acknowledge(Kind.APP, "com.a")
        assertNull(p.unseenFailure(Kind.APP, "com.a"))
        assertEquals(2, p.unseenFailure(Kind.SELF, null)?.sessionId)
    }
}
