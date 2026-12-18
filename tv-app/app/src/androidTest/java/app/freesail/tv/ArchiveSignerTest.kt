package app.freesail.tv

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.freesail.tv.install.ApkCheck
import app.freesail.tv.install.ApkIdentity
import app.freesail.tv.install.Installed
import app.freesail.tv.install.Signers
import app.freesail.tv.install.verifyApk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Reads real, signed APK files with the device's own package manager: the part
 * of install verification that plain unit tests can't reach. Fixtures (in
 * androidTest/assets/apk-fixtures, package app.freesail.fixture, versionCode 7)
 * were signed with throwaway keys A and B:
 * - single.apk: key A, v1 + v2 + v3
 * - v2only.apk: key A, v2 only (minSdk 24)
 * - multi.apk: keys A and B together, v1 + v2
 * - rotated.apk: key A rotated to B (B applies from Android 13)
 * - major.apk: key A, versionCodeMajor 1
 */
@RunWith(AndroidJUnit4::class)
class ArchiveSignerTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val fixtures = InstrumentationRegistry.getInstrumentation().context.assets
    private val pkg = "app.freesail.fixture"
    private val certA = "c5b8b14e0e56e13fe9c7d7f1ec3da9464301ee0864b90f52e6e453308521edbd"
    private val certB = "412579a18aed2b03d8423d39aa4088c38ab0fcdd8eec0ae572bc9ef5f29cddfc"
    private val sdk = Build.VERSION.SDK_INT

    private fun fixture(name: String): File =
        File(app.cacheDir, "fixture-$name").also { f -> fixtures.open("apk-fixtures/$name").use { i -> f.outputStream().use { i.copyTo(it) } } }

    private fun read(name: String): ApkIdentity = Installed.archiveInfo(app, fixture(name))!!

    /** C1: on Android 9-10 the signer used to come back null for every APK. */
    @Test fun singleSignerIsRead() {
        val id = read("single.apk")
        assertEquals(pkg, id.packageName)
        assertEquals(7L, id.versionCode)
        assertEquals(Signers.One(certA), id.signers)
        assertEquals(ApkCheck.OK, verifyApk(pkg, 7, certA, id, sdk))
        assertEquals(ApkCheck.WRONG_KEY, verifyApk(pkg, 7, certB, id, sdk))
    }

    @Test fun v2OnlySignerIsRead() {
        val id = read("v2only.apk")
        assertEquals(Signers.One(certA), id.signers)
        assertEquals(ApkCheck.OK, verifyApk(pkg, 7, certA, id, sdk))
    }

    /** I1: two signers are reported as such, never as "unreadable", and are refused. */
    @Test fun multipleSignersAreRefused() {
        val id = read("multi.apk")
        assertEquals(Signers.Several, id.signers)
        assertEquals(ApkCheck.WRONG_KEY, verifyApk(pkg, 7, certA, id, sdk))
    }

    /** A rotated key reads as one signer: the one this Android version applies. */
    @Test fun rotatedKeyReadsAsTheCurrentSigner() {
        val id = read("rotated.apk")
        assertEquals(Signers.One(if (sdk >= 33) certB else certA), id.signers)
    }

    /** M2: versionCodeMajor is in Android's number (9+) but not in the catalog's. */
    @Test fun versionCodeMajorStillMatchesTheCatalog() {
        val id = read("major.apk")
        assertEquals(if (sdk >= 28) (1L shl 32) or 7L else 7L, id.versionCode)
        assertEquals(ApkCheck.OK, verifyApk(pkg, 7, certA, id, sdk))
    }

    /** Self-update path: FreeSail's own APK file matches FreeSail's installed signer and version. */
    @Test fun ownApkMatchesTheInstalledApp() {
        val copy = File(app.cacheDir, "own.apk").also { File(app.applicationInfo.sourceDir).copyTo(it, overwrite = true) }
        val id = Installed.archiveInfo(app, copy)!!
        val own = Installed.info(app, app.packageName)!!
        assertTrue("installed signer readable", own.certSha256 != null)
        assertEquals(Signers.One(own.certSha256!!), id.signers)
        assertEquals(ApkCheck.OK, verifyApk(app.packageName, BuildConfig.VERSION_CODE.toLong(), own.certSha256, id, sdk))
    }

    @Test fun notAnApkIsNull() {
        val junk = File(app.cacheDir, "junk.apk").apply { writeText("not an apk") }
        assertEquals(null, Installed.archiveInfo(app, junk))
    }
}
