package app.freesail.tv.install

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/**
 * Owns the APK download folder (app-private cache). Every download gets its own
 * file, so app installs and FreeSail's self-update never touch each other's
 * bytes. No Android classes, so it's covered by plain unit tests.
 *
 * A download is written to `<kind>-<package>-<uuid>.part` while it's hashed and
 * becomes `.apk` only once the hash matches, so an unverified file is never
 * handed on. Files of downloads still in progress or awaiting install are
 * "active" and never swept. One instance per process: [FreeSailApplication].
 */
class ApkFiles(private val dir: File, private val now: () -> Long = System::currentTimeMillis) {
    private val active = HashSet<String>() // guarded by this

    /**
     * Writes [input] to a new download file of its own while hashing it. Returns
     * the ready `.apk` if the bytes match [expectedSha256], else null (the file
     * is deleted). On a read or write error the file is deleted and it throws.
     */
    fun save(kind: String, packageName: String, input: InputStream, expectedSha256: String, onBytes: (Long) -> Unit = {}): File? {
        val part = create(kind, packageName)
        var ready: File? = null
        try {
            val actual = part.outputStream().use { out -> copyWithSha256(input, out, onBytes) }
            if (!hashMatches(actual, expectedSha256)) return null
            val apk = File(dir, part.name.removeSuffix(PART) + APK)
            synchronized(this) { active += apk.name }
            if (!part.renameTo(apk)) {
                synchronized(this) { active -= apk.name }
                throw IOException("Couldn't finish the download file")
            }
            ready = apk
            return apk
        } finally {
            release(part) // the .part name is never needed again (renamed, failed or mismatched)
        }
    }

    /** A download file is done with (installed, rejected or cancelled): forget and delete it. */
    fun release(file: File) {
        synchronized(this) { active -= file.name }
        file.delete()
    }

    /** At process start nothing can be downloading: delete every leftover (including the old shared download.apk). */
    fun sweepAll() = sweep(olderThanMs = null)

    /** Deletes leftovers older than [maxAgeMs] that no download in this process owns. */
    fun sweepStale(maxAgeMs: Long = STALE_MS) = sweep(olderThanMs = maxAgeMs)

    private fun sweep(olderThanMs: Long?) {
        val cutoff = olderThanMs?.let { now() - it }
        synchronized(this) {
            dir.listFiles()?.forEach { f ->
                if (f.name !in active && (cutoff == null || f.lastModified() < cutoff)) f.delete()
            }
        }
    }

    private fun create(kind: String, packageName: String): File {
        dir.mkdirs()
        sweepStale()
        val prefix = "${safe(kind)}-${safe(packageName)}-"
        while (true) {
            val f = File(dir, prefix + UUID.randomUUID() + PART)
            synchronized(this) {
                if (f.createNewFile()) { active += f.name; return f }
            }
        }
    }

    /** Package names are letters, digits, dots and underscores; anything else can't reach the file name. */
    private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9._]"), "_").take(100).ifEmpty { "_" }

    /** For tests: the names this process still owns. */
    internal fun activeNames(): Set<String> = synchronized(this) { active.toSet() }

    companion object {
        const val PART = ".part"
        const val APK = ".apk"
        const val STALE_MS = 24L * 60 * 60 * 1000
    }
}
