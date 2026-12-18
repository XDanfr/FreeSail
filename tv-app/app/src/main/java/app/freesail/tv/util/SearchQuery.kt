package app.freesail.tv.util

/** What the person typed, tidied before it's sent (roadmap 0.10 item 16). */
object SearchQuery {
    /** The server cuts queries here too. */
    const val MAX = 100

    /** Spaces trimmed and runs of spaces made one, at most [MAX] characters. */
    fun normalize(text: String): String = text.trim().replace(Regex("\\s+"), " ").take(MAX).trimEnd()

    /**
     * Queries the server treats alike share cached results: case and accents
     * don't matter there (search_fold), so they don't here either.
     */
    fun key(normalized: String): String =
        java.text.Normalizer.normalize(normalized.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(MARKS, "")
            .replace("ß", "ss").replace("æ", "ae").replace("œ", "oe")

    private val MARKS = Regex("[\\u0300-\\u036f]")

    /** Popular searches shown while the field is empty (a fixed list to start, plan §3.8). */
    val POPULAR = listOf("Kodi", "YouTube", "VPN", "Jellyfin", "Browser", "Emulator")
}
