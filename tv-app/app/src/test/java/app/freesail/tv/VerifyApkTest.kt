package app.freesail.tv

import app.freesail.tv.install.ApkCheck
import app.freesail.tv.install.ApkIdentity
import app.freesail.tv.install.appCheckMessage
import app.freesail.tv.install.listingCert
import app.freesail.tv.install.verifyApk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VerifyApkTest {
    private val pkg = "com.example.tv"
    private val cert = "a".repeat(64)
    private val other = "b".repeat(64)
    private fun file(p: String = pkg, code: Long = 7, c: String? = cert) = ApkIdentity(p, code, c)
    private fun check(f: ApkIdentity?, expectedCert: String? = cert, sdk: Int = 30) = verifyApk(pkg, 7, expectedCert, f, sdk)

    @Test fun theListedAppPasses() = assertEquals(ApkCheck.OK, check(file()))

    @Test fun signerMatchIgnoresCase() =
        assertEquals(ApkCheck.OK, check(file(c = "A".repeat(64))))

    @Test fun wrongPackageFails() = assertEquals(ApkCheck.WRONG_PACKAGE, check(file(p = "com.other")))

    @Test fun unreadableFileFails() {
        assertEquals(ApkCheck.WRONG_PACKAGE, check(null, sdk = 30))
        assertEquals(ApkCheck.WRONG_PACKAGE, check(null, sdk = 23))
    }

    @Test fun wrongVersionFails() {
        assertEquals(ApkCheck.WRONG_VERSION, check(file(code = 6)))
        assertEquals(ApkCheck.WRONG_VERSION, check(file(code = 8)))
    }

    @Test fun wrongSignerFailsOnEveryAndroid() {
        assertEquals(ApkCheck.WRONG_KEY, check(file(c = other), sdk = 30))
        assertEquals(ApkCheck.WRONG_KEY, check(file(c = other), sdk = 23))
    }

    @Test fun unreadableSignerFailsClosedOnAndroid9AndUp() {
        assertEquals(ApkCheck.UNVERIFIABLE, check(file(c = null), sdk = 28))
        assertEquals(ApkCheck.UNVERIFIABLE, check(file(c = null), sdk = 34))
    }

    @Test fun unreadableSignerIsAllowedOnAndroid6To8WithEveryOtherCheck() {
        for (sdk in 23..27) assertEquals("sdk $sdk", ApkCheck.OK, check(file(c = null), sdk = sdk))
        assertEquals(ApkCheck.WRONG_PACKAGE, check(file(p = "com.other", c = null), sdk = 26))
        assertEquals(ApkCheck.WRONG_VERSION, check(file(code = 6, c = null), sdk = 26))
    }

    @Test fun missingOrMalformedListingSignerFails() {
        for (sdk in listOf(23, 30)) {
            assertEquals(ApkCheck.UNVERIFIABLE, check(file(), expectedCert = null, sdk = sdk))
            assertEquals(ApkCheck.UNVERIFIABLE, check(file(), expectedCert = "", sdk = sdk))
            assertEquals(ApkCheck.UNVERIFIABLE, check(file(c = "abc"), expectedCert = "abc", sdk = sdk))
            assertEquals(ApkCheck.UNVERIFIABLE, check(file(c = null), expectedCert = "", sdk = sdk))
        }
    }

    @Test fun listingCertNeedsAppAndVersionToAgree() {
        assertEquals(cert, listingCert(cert, cert))
        assertEquals("A".repeat(64), listingCert(cert, "A".repeat(64)))
        assertNull(listingCert(cert, other))
        assertNull(listingCert("", ""))
        assertNull(listingCert("xyz", "xyz"))
    }

    @Test fun everyFailureHasAMessage() {
        assertNull(appCheckMessage(ApkCheck.OK))
        assertEquals(R.string.inst_wrong_package, appCheckMessage(ApkCheck.WRONG_PACKAGE))
        assertEquals(R.string.inst_wrong_version, appCheckMessage(ApkCheck.WRONG_VERSION))
        assertEquals(R.string.inst_wrong_key, appCheckMessage(ApkCheck.WRONG_KEY))
        assertEquals(R.string.inst_unverifiable, appCheckMessage(ApkCheck.UNVERIFIABLE))
    }
}
