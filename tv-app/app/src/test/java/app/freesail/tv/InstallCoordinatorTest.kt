package app.freesail.tv

import app.freesail.tv.data.ApiException
import app.freesail.tv.data.sendResultFor
import app.freesail.tv.install.InstallCoordinator
import app.freesail.tv.install.PendingInstalls
import app.freesail.tv.install.PendingInstalls.Kind
import app.freesail.tv.install.PendingInstalls.Record
import app.freesail.tv.install.PendingInstalls.SendResult
import app.freesail.tv.install.Progress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Collections
import javax.net.ssl.SSLHandshakeException

class InstallCoordinatorTest {
    private val store = MemoryStore()
    private val pending = PendingInstalls(store)
    private val sent: MutableList<String> = Collections.synchronizedList(mutableListOf())
    /** The recorder's answer, given the app id being recorded. */
    private var answer: suspend (String) -> SendResult = { SendResult.SENT }
    private val selfFailures = mutableListOf<String>()
    private val sessions = mutableSetOf<Int>()

    private fun coordinator(p: PendingInstalls = pending) = InstallCoordinator(
        pending = p,
        recorder = { appId, versionId -> sent += "$appId/$versionId"; answer(appId) },
        sessionExists = { it in sessions },
        failureText = { status, message -> "failed $status${message?.let { ": $it" }.orEmpty()}" },
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> }),
        newInstaller = { error("no downloads in these tests") },
    ).also { it.onSelfFailure = { text -> selfFailures += text } }

    private val c = coordinator()

    private fun startApp(session: Int, pkg: String) {
        pending.add(Record(session, Kind.APP, pkg, appId = "app-$pkg", versionId = "v1", startedAt = 0))
    }

    @Test fun tenAppPagesAndOneInstallMakeOneRecord() = runBlocking {
        val visited = (1..10).map { "com.visited.$it" } // pages opened before; none has an install session
        startApp(7, "com.installed")
        c.onResult(7, success = true, status = 0, packageName = "com.installed", message = null)!!.join()
        assertEquals(listOf("app-com.installed/v1"), sent.toList())
        visited.forEach { assertEquals(Progress.Idle, c.progress(it)) }
        assertTrue(pending.all().isEmpty())
    }

    @Test fun aRepeatedSuccessIsRecordedOnce() = runBlocking {
        startApp(7, "com.installed")
        c.onResult(7, true, 0, "com.installed", null)?.join()
        assertNull(c.onResult(7, true, 0, "com.installed", null))
        assertEquals(1, sent.size)
    }

    @Test fun aFailureReachesOnlyItsOwnApp() {
        startApp(1, "com.a"); startApp(2, "com.b")
        assertNull(c.onResult(1, success = false, status = 3, packageName = "com.a", message = "nope"))
        assertEquals(Progress.Failed("failed 3: nope"), c.progress("com.a"))
        assertEquals(Progress.Idle, c.progress("com.b"))
        assertTrue(selfFailures.isEmpty())
        assertTrue(sent.isEmpty())
    }

    @Test fun selfUpdateResultsNeverReachAppPages() = runBlocking {
        pending.add(Record(5, Kind.SELF, "app.freesail.tv", startedAt = 0))
        c.onResult(5, success = false, status = 3, packageName = "app.freesail.tv", message = null)
        assertEquals(listOf("failed 3"), selfFailures)
        assertEquals(Progress.Idle, c.progress("app.freesail.tv"))
        pending.add(Record(6, Kind.SELF, "app.freesail.tv", startedAt = 0))
        assertNull(c.onResult(6, success = true, status = 0, packageName = "app.freesail.tv", message = null))
        c.sendDue().join()
        assertTrue(sent.isEmpty()) // a self-update is never an install record
    }

    @Test fun unknownSessionsAreIgnored() {
        assertNull(c.onResult(99, true, 0, "com.x", null))
        assertNull(c.onResult(98, false, 3, "com.y", null))
        assertEquals(Progress.Idle, c.progress("com.y"))
        assertTrue(sent.isEmpty() && selfFailures.isEmpty())
    }

    @Test fun certainNonSendsAreRetriedOnTheNextForeground() = runBlocking {
        answer = { SendResult.RETRY }
        startApp(1, "com.a")
        c.onResult(1, true, 0, "com.a", null)!!.join()
        assertEquals(PendingInstalls.State.DUE, pending.all().single().state)
        answer = { SendResult.SENT }
        c.onForeground().join()
        assertEquals(2, sent.size)
        assertTrue(pending.all().isEmpty())
    }

    @Test fun unclearOutcomesAreDroppedNotResent() = runBlocking {
        answer = { throw IllegalStateException("crashed mid-request") }
        startApp(1, "com.a")
        c.onResult(1, true, 0, "com.a", null)!!.join()
        c.onForeground().join()
        assertEquals(1, sent.size)
        assertTrue(pending.all().isEmpty())
    }

    @Test fun simultaneousTriggersSendOnce() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        answer = { gate.await(); SendResult.SENT }
        startApp(1, "com.a")
        val jobs = listOfNotNull(
            c.onResult(1, true, 0, "com.a", null),
            c.onForeground(), c.sendDue(), c.onForeground(), c.sendDue(),
        )
        gate.complete(Unit)
        jobs.joinAll()
        assertEquals(1, sent.size)
        assertTrue(pending.all().isEmpty())
    }

    @Test fun successAfterProcessDeathIsRecordedOnce() = runBlocking {
        startApp(1, "com.a") // saved before commit, then the process died
        val restarted = coordinator(PendingInstalls(store))
        restarted.onProcessStart().join()
        restarted.onResult(1, true, 0, "com.a", null)!!.join()
        assertEquals(1, sent.size)
    }

    @Test fun aSendInterruptedByProcessDeathIsNeverResent() = runBlocking {
        startApp(1, "com.a")
        pending.onSuccess(1, "com.a")
        pending.claimDue() // the request was in flight when the process died
        val restarted = coordinator(PendingInstalls(store))
        restarted.onProcessStart().join()
        restarted.onForeground().join()
        assertTrue(sent.isEmpty())
        assertTrue(pending.all().isEmpty())
    }

    @Test fun aFailureAfterProcessDeathIsShownOnceOnItsPage() {
        startApp(1, "com.a")
        coordinator(PendingInstalls(store)).onResult(1, false, 3, "com.a", null) // delivered while no page was open
        val later = coordinator(PendingInstalls(store)) // the process died again before anyone looked
        later.restoreFailure("com.b")
        assertEquals(Progress.Idle, later.progress("com.b"))
        later.restoreFailure("com.a")
        assertEquals(Progress.Failed("failed 3"), later.progress("com.a"))
        later.acknowledgeFailure("com.a")
        val after = coordinator(PendingInstalls(store))
        after.restoreFailure("com.a")
        assertEquals(Progress.Idle, after.progress("com.a"))
    }

    /** Waits (briefly) until [n] requests have started. */
    private suspend fun started(n: Int) = withTimeout(5_000) { while (sent.size < n) delay(5) }

    /**
     * The race from review I-2: a sender (here the start-up one) is already busy when a
     * result arrives. The receiver must get THAT job back, and it must not end before
     * this result's record has been sent.
     */
    @Test fun aResultDuringABusySendJoinsTheSharedSender() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        answer = { if (it == "app-com.old") gate.await(); SendResult.SENT }
        startApp(9, "com.old"); pending.onSuccess(9, "com.old") // left DUE by an earlier run
        val startup = c.onProcessStart()
        started(1) // the start-up sender is now mid-request
        startApp(1, "com.a")
        val receiverJob = c.onResult(1, true, 0, "com.a", null)!!
        assertSame(startup, receiverJob)
        assertFalse(receiverJob.isCompleted)
        gate.complete(Unit)
        receiverJob.join()
        assertEquals(listOf("app-com.old/v1", "app-com.a/v1"), sent.toList())
        assertTrue(pending.all().isEmpty())
    }

    @Test fun aFinishedSenderDoesNotSwallowALaterResult() = runBlocking {
        startApp(1, "com.a")
        val first = c.onResult(1, true, 0, "com.a", null)!!
        first.join()
        startApp(2, "com.b")
        val second = c.onResult(2, true, 0, "com.b", null)!!
        assertNotSame(first, second)
        second.join()
        assertEquals(2, sent.size)
        assertTrue(pending.all().isEmpty())
    }

    /** A pass sends its records side by side, so one slow request can't hold the others past the receiver's wait. */
    @Test fun aPassSendsItsRecordsSideBySide() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        answer = { gate.await(); SendResult.SENT }
        for (s in 1..3) { startApp(s, "com.p$s"); pending.onSuccess(s, "com.p$s") }
        val job = c.sendDue()
        started(3) // all three requests are in flight at once
        gate.complete(Unit)
        job.join()
        assertEquals(3, sent.size)
        assertTrue(pending.all().isEmpty())
    }

    @Test fun aClaimThatCannotBeSavedSendsNothingUntilItCan() = runBlocking {
        startApp(1, "com.a"); pending.onSuccess(1, "com.a")
        store.failWrites = true
        c.sendDue().join()
        assertTrue(sent.isEmpty()) // never sent while storage still says DUE
        store.failWrites = false
        coordinator(PendingInstalls(store)).onProcessStart().join() // after a restart
        assertEquals(1, sent.size)
        assertTrue(pending.all().isEmpty())
    }

    @Test fun aSenderThatCrashesStillLetsLaterSendsRun() = runBlocking {
        var broken = true
        val flaky = object : PendingInstalls.Store {
            override fun read(): String? = if (broken) throw IllegalStateException("storage broke") else store.read()
            override fun write(value: String) = store.write(value)
        }
        startApp(1, "com.a"); pending.onSuccess(1, "com.a")
        val cc = coordinator(PendingInstalls(flaky))
        val crashed = cc.sendDue()
        crashed.join()
        assertTrue(crashed.isCancelled) // the job failed...
        broken = false
        val next = cc.sendDue() // ...but it unregistered itself, so a new sender runs
        assertNotSame(crashed, next)
        next.join()
        assertEquals(1, sent.size)
    }

    @Test fun theReceiverWaitIsBoundedAndCoversTwoPasses() = runBlocking {
        assertFalse(c.awaitSend(Job(), timeoutMs = 50)) // a send that never ends doesn't hold the receiver forever
        assertTrue(c.awaitSend(Job().also { it.complete() }, timeoutMs = 50))
        // The pass already running plus the pass with this result, and well under the
        // 60 s Android allows a background broadcast.
        assertTrue(InstallCoordinator.RECEIVER_WAIT_MS > 2 * InstallCoordinator.RECORD_TIMEOUT_MS)
        assertTrue(InstallCoordinator.RECEIVER_WAIT_MS < 60_000)
    }

    @Test fun onlyCertainNonSendsAreRetried() {
        assertEquals(SendResult.RETRY, sendResultFor(ConnectException()))
        assertEquals(SendResult.RETRY, sendResultFor(UnknownHostException()))
        assertEquals(SendResult.RETRY, sendResultFor(SSLHandshakeException("handshake")))
        assertEquals(SendResult.DROP, sendResultFor(SocketTimeoutException()))
        assertEquals(SendResult.DROP, sendResultFor(IOException("unexpected end of stream")))
        assertEquals(SendResult.DROP, sendResultFor(ApiException("Server error 500")))
        assertEquals(SendResult.DROP, sendResultFor(ApiException("Server error 403")))
    }
}
