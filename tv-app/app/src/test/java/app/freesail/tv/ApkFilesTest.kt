package app.freesail.tv

import app.freesail.tv.install.ApkFiles
import app.freesail.tv.install.copyVerifying
import app.freesail.tv.install.sha256Hex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class ApkFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    private val dir by lazy { File(tmp.root, "apks") }
    private var clock = 10L * ApkFiles.STALE_MS
    private val files by lazy { ApkFiles(dir) { clock } }

    private fun bytes(seed: Int, size: Int = 200_000) = Random(seed).nextBytes(size)
    private fun sha(b: ByteArray) = sha256Hex(b.inputStream())

    /** Hands out [data] in small pieces, calling [between] before each one (to interleave downloads). */
    private class SlowStream(private val data: ByteArray, private val between: () -> Unit = {}) : InputStream() {
        private var pos = 0
        override fun read(): Int = if (pos < data.size) data[pos++].toInt() and 0xff else -1
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (pos >= data.size) return -1
            between()
            val n = minOf(len, 4096, data.size - pos)
            System.arraycopy(data, pos, b, off, n)
            pos += n
            return n
        }
    }

    @Test fun eachDownloadGetsItsOwnReadyFile() {
        val a = bytes(1); val b = bytes(2)
        val fa = files.save("app", "com.a", a.inputStream(), sha(a))!!
        val fb = files.save("app", "com.a", b.inputStream(), sha(b))!!
        assertTrue(fa != fb)
        assertTrue(fa.name.startsWith("app-com.a-") && fa.name.endsWith(".apk"))
        assertTrue(fa.readBytes().contentEquals(a))
        assertTrue(fb.readBytes().contentEquals(b))
        assertEquals("no .part file is left behind", 0, dir.listFiles()!!.count { it.name.endsWith(ApkFiles.PART) })
    }

    @Test fun aMismatchedDownloadIsDeletedAndReturnsNull() {
        val a = bytes(1)
        assertNull(files.save("app", "com.a", a.inputStream(), "0".repeat(64)))
        assertEquals(0, dir.listFiles()!!.size)
        assertTrue(files.activeNames().isEmpty())
    }

    @Test fun aFailedReadDeletesOnlyItsOwnFile() {
        val keep = bytes(1)
        val kept = files.save("self", "app.freesail.tv", keep.inputStream(), sha(keep))!!
        val broken = object : InputStream() {
            var n = 0
            override fun read(): Int = if (n++ < 10) 1 else throw IOException("connection lost")
        }
        try { files.save("app", "com.b", broken, "0".repeat(64)); error("should throw") } catch (_: IOException) {}
        assertEquals(listOf(kept.name), dir.listFiles()!!.map { it.name })
        assertTrue(kept.readBytes().contentEquals(keep))
    }

    @Test fun aPartFileIsNeverReportedAsReady() {
        val a = bytes(1)
        var seenPart: File? = null
        val stream = SlowStream(a) { seenPart = seenPart ?: dir.listFiles()!!.single() }
        val ready = files.save("app", "com.a", stream, sha(a))!!
        assertTrue(seenPart!!.name.endsWith(ApkFiles.PART))
        assertFalse(seenPart!!.exists())
        assertTrue(ready.name.endsWith(ApkFiles.APK))
    }

    @Test fun releaseDeletesAndForgets() {
        val a = bytes(1)
        val f = files.save("app", "com.a", a.inputStream(), sha(a))!!
        assertTrue(f.name in files.activeNames())
        files.release(f)
        assertFalse(f.exists())
        assertTrue(files.activeNames().isEmpty())
    }

    @Test fun startupSweepRemovesEveryLeftover() {
        dir.mkdirs()
        File(dir, "download.apk").writeText("old shared file")
        File(dir, "app-com.x-123.part").writeText("half")
        files.sweepAll()
        assertEquals(0, dir.listFiles()!!.size)
    }

    @Test fun staleSweepKeepsActiveAndRecentFiles() {
        val a = bytes(1)
        val waiting = files.save("app", "com.a", a.inputStream(), sha(a))!!
        waiting.setLastModified(1) // ancient, but still waiting to install
        dir.mkdirs()
        val old = File(dir, "app-com.old-1.apk").apply { writeText("x"); setLastModified(1) }
        val recent = File(dir, "app-com.new-1.apk").apply { writeText("x"); setLastModified(clock - 1000) }
        files.sweepStale()
        assertTrue(waiting.exists())
        assertFalse(old.exists())
        assertTrue(recent.exists())
    }

    @Test fun oddPackageTextCannotLeaveTheFolder() {
        val a = bytes(1)
        val f = files.save("app", "../../evil/x", a.inputStream(), sha(a))!!
        assertEquals(dir.canonicalFile, f.canonicalFile.parentFile)
    }

    /**
     * The B5 bug: two installs (and a self-update) at once. Every download's
     * returned file must hold exactly its own bytes, while the others write,
     * finish, get released and sweep the same folder.
     */
    @Test fun concurrentDownloadsNeverShareOrLoseBytes() {
        val n = 8
        val pool = Executors.newFixedThreadPool(n)
        val start = CyclicBarrier(n)
        val failures = Collections.synchronizedList(mutableListOf<String>())
        val done = CountDownLatch(n)
        repeat(n) { i ->
            pool.execute {
                try {
                    val data = bytes(100 + i, 150_000 + i * 997)
                    val kind = if (i == 0) "self" else "app"
                    start.await()
                    val f = files.save(kind, "com.app$i", SlowStream(data) { Thread.yield() }, sha(data))
                    if (f == null) failures += "download $i: hash mismatch"
                    else {
                        if (!f.readBytes().contentEquals(data)) failures += "download $i: wrong bytes"
                        val out = ByteArrayOutputStream()
                        if (!f.inputStream().use { copyVerifying(it, out, sha(data)) }) failures += "download $i: install copy mismatch"
                        files.release(f)
                    }
                } catch (e: Throwable) {
                    failures += "download $i: $e"
                } finally {
                    done.countDown()
                }
            }
        }
        assertTrue(done.await(60, TimeUnit.SECONDS))
        pool.shutdown()
        assertEquals(emptyList<String>(), failures.toList())
        assertEquals(0, dir.listFiles()!!.size)
    }

    @Test fun cancellingOneDownloadLeavesTheOthersIntact() {
        val a = bytes(1)
        val other = files.save("app", "com.a", a.inputStream(), sha(a))!!
        val cancelled = object : InputStream() {
            override fun read(): Int = throw IOException("Canceled")
        }
        try { files.save("app", "com.b", cancelled, "0".repeat(64)) } catch (_: IOException) {}
        assertTrue(other.exists() && other.readBytes().contentEquals(a))
        assertNotNull(files.activeNames().singleOrNull { it == other.name })
    }

    @Test fun installCopyCatchesAFileChangedAfterVerification() {
        val a = bytes(1)
        val f = files.save("app", "com.a", a.inputStream(), sha(a))!!
        f.writeBytes(bytes(2)) // replaced on disk between the hash check and the install
        assertFalse(f.inputStream().use { copyVerifying(it, ByteArrayOutputStream(), sha(a)) })
        f.writeBytes(a)
        assertTrue(f.inputStream().use { copyVerifying(it, ByteArrayOutputStream(), sha(a)) })
    }
}
