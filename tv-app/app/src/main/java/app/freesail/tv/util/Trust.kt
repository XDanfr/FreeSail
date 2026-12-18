package app.freesail.tv.util

import androidx.annotation.StringRes
import app.freesail.tv.R
import app.freesail.tv.data.SourceInfo
import app.freesail.tv.install.InstallState
import java.net.URI

// The app page's trust check (roadmap PR 8, docs/designs/3-app-page.html):
// the malware scan, the signer, where the file comes from, and what the app
// can access. Pure functions returning string resources, so they can be
// tested without Android; the card turns them into text with t().

enum class Tone { Good, Neutral, Warn, Bad }

/** One line of the card: a string resource, its arguments, and how it is coloured. */
data class TrustLine(@StringRes val text: Int, val args: List<String> = emptyList(), val tone: Tone = Tone.Neutral)

/** The latest version's malware scan (versions.scan_status). */
fun scanLine(status: String): TrustLine = when (status) {
    "clean" -> TrustLine(R.string.trust_scan_clean, tone = Tone.Good)
    "pending" -> TrustLine(R.string.trust_scan_pending)
    // A few scanners objected and a person approved it anyway.
    "unknown" -> TrustLine(R.string.trust_scan_reviewed, tone = Tone.Warn)
    "flagged" -> TrustLine(R.string.trust_scan_flagged, tone = Tone.Bad)
    else -> TrustLine(R.string.trust_scan_none)
}

/**
 * The signer. Before an install, the file's signer is checked against the
 * listing's (shown shortened); once installed, whether this TV's copy has
 * the same one, which is what lets FreeSail update it.
 */
fun signerLine(state: InstallState, listingCert: String): TrustLine = when (state) {
    InstallState.UpToDate, InstallState.UpdateAvailable -> TrustLine(R.string.trust_signer_matches, tone = Tone.Good)
    InstallState.SignedDifferently -> TrustLine(R.string.trust_signer_differs, tone = Tone.Warn)
    InstallState.NotInstalled -> TrustLine(R.string.trust_signer_checked, listOf(shortCert(listingCert)))
}

/**
 * Where the file comes from: a tracked source when FreeSail follows one
 * (domain and kind only), otherwise how it was posted and the link's domain.
 */
fun sourceLine(source: SourceInfo?, sourceType: String, apkUrl: String?): TrustLine = when {
    source?.kind == "github_release" -> TrustLine(R.string.trust_source_github_tracked)
    source?.kind == "fdroid" -> TrustLine(R.string.trust_source_fdroid_tracked)
    source?.kind == "url_rolling" && source.domain.isNotBlank() -> TrustLine(R.string.trust_source_rolling, listOf(source.domain))
    sourceType == "upload" -> TrustLine(R.string.trust_source_uploaded)
    sourceType == "github" -> TrustLine(R.string.trust_source_github)
    else -> linkDomain(apkUrl)?.let { TrustLine(R.string.trust_source_link, listOf(it)) } ?: TrustLine(R.string.trust_source_unknown)
}

/** "files.tivimate.com" from a link; "www." dropped. Null when there's no host. */
fun linkDomain(url: String?): String? =
    url?.let { runCatching { URI(it).host }.getOrNull() }?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotBlank() }

/** Sensitive access, as short names for "Can access: …". Everything else is left out of the card. */
private val SENSITIVE: Map<String, Int> = mapOf(
    "RECORD_AUDIO" to R.string.perm_microphone,
    "CAMERA" to R.string.perm_camera,
    "ACCESS_FINE_LOCATION" to R.string.perm_precise_location,
    "ACCESS_COARSE_LOCATION" to R.string.perm_approximate_location,
    "READ_CONTACTS" to R.string.perm_contacts,
    "READ_EXTERNAL_STORAGE" to R.string.perm_shared_files,
    "WRITE_EXTERNAL_STORAGE" to R.string.perm_shared_files,
    "READ_MEDIA_IMAGES" to R.string.perm_photos,
    "READ_MEDIA_VIDEO" to R.string.perm_videos,
    "READ_MEDIA_AUDIO" to R.string.perm_music,
    "READ_MEDIA_VISUAL_USER_SELECTED" to R.string.perm_photos,
    "REQUEST_INSTALL_PACKAGES" to R.string.perm_install_apps,
    "QUERY_ALL_PACKAGES" to R.string.perm_all_apps,
    "SYSTEM_ALERT_WINDOW" to R.string.perm_draw_over,
    "BLUETOOTH_CONNECT" to R.string.perm_bluetooth,
)

/** Whether the app uses the internet, and its sensitive access (each named once, in the order above). */
data class PermissionFacts(val internet: Boolean, @StringRes val sensitive: List<Int>)

fun permissionFacts(raw: List<String>): PermissionFacts {
    val short = raw.map { it.substringAfterLast('.') }.toSet()
    return PermissionFacts(
        internet = "INTERNET" in short,
        sensitive = SENSITIVE.filterKeys { it in short }.values.distinct(),
    )
}

/**
 * "a, b and c"; when two or more would be past [max], "a, b and 2 more" (so the
 * count is never 1, and "more" is always plural). The joining words come from the
 * language's strings ([and]: "%1$s and %2$s", [more]: "%1$s and %2$d more").
 */
fun joinNames(names: List<String>, and: (String, String) -> String, more: (String, Int) -> String, max: Int = 3): String = when {
    names.isEmpty() -> ""
    names.size == 1 -> names[0]
    names.size > max + 1 -> more(names.take(max).joinToString(", "), names.size - max)
    else -> and(names.dropLast(1).joinToString(", "), names.last())
}
