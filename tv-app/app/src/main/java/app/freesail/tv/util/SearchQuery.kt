package app.freesail.tv.util

/** What the person typed, tidied before it's sent (roadmap 0.10 item 16). */
object SearchQuery {
    /** The server cuts queries here too. */
    const val MAX = 100

    /** Spaces trimmed and runs of spaces made one, at most [MAX] characters. */
    fun normalize(text: String): String = text.trim().replace(Regex("\\s+"), " ").take(MAX).trimEnd()

    /** Queries that differ only in case share results (the server ignores case). */
    fun key(normalized: String): String = normalized.lowercase()

    /** Popular searches shown while the field is empty (a fixed list to start, plan §3.8). */
    val POPULAR = listOf("Kodi", "YouTube", "VPN", "Jellyfin", "Browser", "Emulator")
}
