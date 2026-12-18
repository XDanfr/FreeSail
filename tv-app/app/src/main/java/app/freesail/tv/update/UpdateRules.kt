package app.freesail.tv.update

import app.freesail.tv.R
import app.freesail.tv.install.ApkCheck
import app.freesail.tv.install.ApkIdentity
import app.freesail.tv.install.verifyApk
import kotlinx.serialization.Serializable

/**
 * What version.json on the website says (written by scripts/make_version_json.py
 * from the signed APK, so the hash can't be mistyped).
 */
@Serializable
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val url: String,
    val sha256: String,
    val size: Long? = null,
    val notes: String = "",
)

/** Pure decisions about self-updates, kept apart from Android so they can be unit tested. */
object UpdateRules {
    const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000

    private val HEX64 = Regex("^[0-9a-f]{64}$")

    /** Automatic checks run at most once a day (and again if the clock jumped backwards). */
    fun shouldCheck(lastCheckMs: Long, nowMs: Long): Boolean =
        lastCheckMs <= 0 || nowMs < lastCheckMs || nowMs - lastCheckMs >= CHECK_INTERVAL_MS

    /**
     * A version file is only trusted if the APK comes from our own release
     * downloads ([allowedPrefix]), the hash is a full SHA-256, and the text is sane.
     * Anything else is ignored, as if there were no update.
     */
    fun isValid(u: UpdateInfo, allowedPrefix: String): Boolean =
        u.versionCode > 0 &&
            u.url.startsWith(allowedPrefix) && !u.url.contains("..") &&
            HEX64.matches(u.sha256) &&
            u.versionName.isNotBlank() && u.versionName.length <= 20 &&
            u.notes.length <= 300 &&
            (u.size == null || u.size in 1..200L * 1024 * 1024)

    /** The update to offer, or null: only a valid, strictly newer version. */
    fun available(installedCode: Long, u: UpdateInfo?, allowedPrefix: String): UpdateInfo? =
        u?.takeIf { it.versionCode > installedCode && isValid(it, allowedPrefix) }

    /** "Later" quiets the top-bar badge for that version only; a newer one shows again. */
    fun highlight(available: UpdateInfo?, dismissedCode: Long): Boolean =
        available != null && available.versionCode > dismissedCode

    /**
     * After download, the file must be FreeSail itself, the advertised version,
     * and signed by the same key as the running app: the same rule as every app
     * install ([verifyApk]), including an unreadable signer failing on Android 9+.
     * Returns the message to show, or null if it may be installed.
     */
    fun verifyFile(expected: UpdateInfo, ownPackage: String, ownCert: String?, file: ApkIdentity?, sdkInt: Int): Int? =
        checkMessage(verifyApk(ownPackage, expected.versionCode, ownCert, file, sdkInt))

    /** Words for a self-update the checks stopped, or null when it passed. */
    fun checkMessage(check: ApkCheck): Int? = when (check) {
        ApkCheck.OK -> null
        ApkCheck.WRONG_PACKAGE -> R.string.upd_not_freesail
        ApkCheck.WRONG_VERSION -> R.string.upd_wrong_version
        ApkCheck.WRONG_KEY -> R.string.upd_wrong_key
        ApkCheck.UNVERIFIABLE -> R.string.inst_unverifiable
    }
}
