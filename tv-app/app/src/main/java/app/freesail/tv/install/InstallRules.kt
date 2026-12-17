package app.freesail.tv.install

import app.freesail.tv.R
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/**
 * Pure logic that protects users during installs. No Android classes, so
 * it's covered by plain unit tests (app/src/test).
 */

/** SHA-256 of a stream, reporting progress as bytes are read. */
fun sha256Hex(input: InputStream, onBytes: (Long) -> Unit = {}): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buf = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val n = input.read(buf)
        if (n < 0) break
        digest.update(buf, 0, n)
        total += n
        onBytes(total)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/** Copies [input] to [output] and returns the SHA-256 of exactly the bytes copied. */
fun copyWithSha256(input: InputStream, output: OutputStream, onBytes: (Long) -> Unit = {}): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buf = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val n = input.read(buf)
        if (n < 0) break
        output.write(buf, 0, n)
        digest.update(buf, 0, n)
        total += n
        onBytes(total)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/**
 * Copies a verified file into Android's install session, hashing the bytes as
 * they go. False if they no longer match [expectedSha256] (the file changed on
 * disk after it was checked): the caller must then abandon the session.
 */
fun copyVerifying(input: InputStream, output: OutputStream, expectedSha256: String): Boolean =
    hashMatches(copyWithSha256(input, output), expectedSha256)

/** The downloaded file must be exactly the file the listing describes. */
fun hashMatches(actualHex: String, expectedHex: String): Boolean =
    expectedHex.length == 64 && actualHex.equals(expectedHex, ignoreCase = true)

data class InstalledInfo(val versionCode: Long, val certSha256: String?)

sealed interface InstallState {
    data object NotInstalled : InstallState
    data object UpToDate : InstallState
    data object UpdateAvailable : InstallState
    /** Installed copy is signed by someone else: Android would refuse the update anyway. */
    data object SignedDifferently : InstallState
}

/**
 * "Update available" only when the listing has a higher version code AND the
 * same signing certificate as what's installed (SPEC §4.7). A different
 * signer means a different publisher; offering it would fail at best and
 * mislead at worst.
 */
fun installState(installed: InstalledInfo?, listingVersionCode: Long, listingCert: String): InstallState = when {
    installed == null -> InstallState.NotInstalled
    installed.certSha256 == null || !installed.certSha256.equals(listingCert, ignoreCase = true) -> InstallState.SignedDifferently
    listingVersionCode > installed.versionCode -> InstallState.UpdateAvailable
    else -> InstallState.UpToDate
}

/** What a downloaded APK says it is (read by Android from the file itself). Null cert: unreadable. */
data class ApkIdentity(val packageName: String, val versionCode: Long, val certSha256: String?)

/** The result of [verifyApk]. */
enum class ApkCheck { OK, WRONG_PACKAGE, WRONG_VERSION, WRONG_KEY, UNVERIFIABLE }

private val HEX64 = Regex("^[0-9a-fA-F]{64}$")

/** Android 9 (API 28) is the first that reads v2/v3 signatures from an APK that isn't installed. */
const val ARCHIVE_SIGNERS_READABLE_SDK = 28

/**
 * Before anything is handed to Android's installer, the downloaded APK must be
 * the package, version and signer the listing promised. Runs after the hash check.
 *
 * - [file] null: Android couldn't read it as an APK at all -> [ApkCheck.WRONG_PACKAGE].
 * - [expectedCert] missing or malformed: nothing to compare against -> [ApkCheck.UNVERIFIABLE].
 * - File's signer unreadable (null): on Android 9+ that never happens for a
 *   single-signer APK, so it fails closed; on Android 6-8 only v1 signatures can be
 *   read, so it is allowed there (the hash already ties the file to the one the
 *   catalog inspected, and every other check still applies).
 */
fun verifyApk(expectedPackage: String, expectedVersionCode: Long, expectedCert: String?, file: ApkIdentity?, sdkInt: Int): ApkCheck = when {
    file == null || file.packageName != expectedPackage -> ApkCheck.WRONG_PACKAGE
    file.versionCode != expectedVersionCode -> ApkCheck.WRONG_VERSION
    expectedCert == null || !HEX64.matches(expectedCert) -> ApkCheck.UNVERIFIABLE
    file.certSha256 == null -> if (sdkInt >= ARCHIVE_SIGNERS_READABLE_SDK) ApkCheck.UNVERIFIABLE else ApkCheck.OK
    !file.certSha256.equals(expectedCert, ignoreCase = true) -> ApkCheck.WRONG_KEY
    else -> ApkCheck.OK
}

/**
 * The signer an app install must have: the app's and its version's certificate,
 * which must agree. Null if they don't (a catalog inconsistency): the install then
 * fails as unverifiable instead of trusting either one.
 */
fun listingCert(appCert: String, versionCert: String): String? =
    versionCert.takeIf { it.equals(appCert, ignoreCase = true) && HEX64.matches(it) }

/** Words for an app install the checks stopped, or null when it passed. */
fun appCheckMessage(check: ApkCheck): Int? = when (check) {
    ApkCheck.OK -> null
    ApkCheck.WRONG_PACKAGE -> R.string.inst_wrong_package
    ApkCheck.WRONG_VERSION -> R.string.inst_wrong_version
    ApkCheck.WRONG_KEY -> R.string.inst_wrong_key
    ApkCheck.UNVERIFIABLE -> R.string.inst_unverifiable
}
