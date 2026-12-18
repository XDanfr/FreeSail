package app.freesail.tv

import app.freesail.tv.install.ApkIdentity
import app.freesail.tv.install.Signers
import app.freesail.tv.update.UpdateInfo
import app.freesail.tv.update.UpdateRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {
    private val prefix = "https://github.com/gitzero-io/FreeSail/releases/download/"
    private val hash = "a".repeat(64)
    private fun info(code: Long = 4, url: String = "${prefix}v0.4.0/FreeSail.apk", sha: String = hash, name: String = "0.4.0") =
        UpdateInfo(code, name, url, sha, 8_000_000, "Faster installs")

    @Test fun checksAtMostOnceADay() {
        val day = UpdateRules.CHECK_INTERVAL_MS
        assertTrue("never checked", UpdateRules.shouldCheck(0, 1_000))
        assertFalse(UpdateRules.shouldCheck(10_000, 10_000 + day - 1))
        assertTrue(UpdateRules.shouldCheck(10_000, 10_000 + day))
        assertTrue("clock moved back", UpdateRules.shouldCheck(10_000, 5_000))
    }

    @Test fun offersOnlyNewerVersions() {
        assertNotNull(UpdateRules.available(3, info(code = 4), prefix))
        assertNull("same version", UpdateRules.available(4, info(code = 4), prefix))
        assertNull("older version", UpdateRules.available(5, info(code = 4), prefix))
        assertNull("nothing fetched", UpdateRules.available(3, null, prefix))
    }

    @Test fun rejectsApksFromElsewhere() {
        assertNull(UpdateRules.available(3, info(url = "https://evil.example/FreeSail.apk"), prefix))
        assertNull(UpdateRules.available(3, info(url = "http://github.com/gitzero-io/FreeSail/releases/download/v1/FreeSail.apk"), prefix))
        assertNull("another repo", UpdateRules.available(3, info(url = "https://github.com/gitzero-io/FreeSailX/releases/download/v1/a.apk"), prefix))
        assertNull("path tricks", UpdateRules.available(3, info(url = "${prefix}../../other/x.apk"), prefix))
    }

    @Test fun rejectsBadHashesAndText() {
        assertNull("short hash", UpdateRules.available(3, info(sha = "abc"), prefix))
        assertNull("uppercase/non-hex", UpdateRules.available(3, info(sha = "Z".repeat(64)), prefix))
        assertNull("blank name", UpdateRules.available(3, info(name = " "), prefix))
        assertNull("huge notes", UpdateRules.available(3, info().copy(notes = "x".repeat(301)), prefix))
        assertNull("silly size", UpdateRules.available(3, info().copy(size = 0), prefix))
    }

    @Test fun laterQuietsOnlyThatVersion() {
        assertTrue(UpdateRules.highlight(info(code = 4), dismissedCode = 0))
        assertFalse(UpdateRules.highlight(info(code = 4), dismissedCode = 4))
        assertTrue("a newer one shows again", UpdateRules.highlight(info(code = 5), dismissedCode = 4))
        assertFalse(UpdateRules.highlight(null, 0))
    }

    @Test fun downloadedFileMustBeFreeSailSameKeySameVersion() {
        val u = info(code = 4)
        val own = "b".repeat(64)
        val me = "app.freesail.tv"
        fun f(p: String = me, code: Long = 4, c: String? = own) = ApkIdentity(p, code, c?.let { Signers.One(it) } ?: Signers.Unreadable)
        assertNull(UpdateRules.verifyFile(u, me, own, f(), 30))
        assertNull("signer unreadable on Android 6: hash-only fallback, every other check applies",
            UpdateRules.verifyFile(u, me, own, f(c = null), 23))
        assertEquals("signer unreadable on Android 7+: fails closed", R.string.inst_unverifiable,
            UpdateRules.verifyFile(u, me, own, f(c = null), 24))
        assertEquals("several signers: fails everywhere", R.string.upd_wrong_key,
            UpdateRules.verifyFile(u, me, own, ApkIdentity(me, 4, Signers.Several), 23))
        assertEquals("own signer unknown: nothing to compare", R.string.inst_unverifiable,
            UpdateRules.verifyFile(u, me, null, f(), 30))
        assertEquals(R.string.upd_not_freesail, UpdateRules.verifyFile(u, me, own, f(p = "com.other"), 30))
        assertEquals(R.string.upd_wrong_version, UpdateRules.verifyFile(u, me, own, f(code = 3), 30))
        assertEquals(R.string.upd_wrong_key, UpdateRules.verifyFile(u, me, own, f(c = "c".repeat(64)), 23))
        assertEquals("not an APK at all", R.string.upd_not_freesail, UpdateRules.verifyFile(u, me, own, null, 30))
    }
}
