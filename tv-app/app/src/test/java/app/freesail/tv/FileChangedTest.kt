package app.freesail.tv

import app.freesail.tv.install.InstallCoordinator
import app.freesail.tv.install.PendingInstalls
import app.freesail.tv.install.Progress
import app.freesail.tv.install.fileChangedMessage
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

/** A downloaded file that doesn't match its listing (roadmap PR 9). */
class FileChangedTest {
    private val asked = mutableListOf<String>()

    private fun coordinator(answer: suspend (String) -> String) = InstallCoordinator(
        pending = PendingInstalls(MemoryStore()),
        recorder = { _, _ -> PendingInstalls.SendResult.SENT },
        sessionExists = { false },
        failureText = { status, _ -> "failed $status" },
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> }),
        newInstaller = { error("no downloads in these tests") },
        reportChanged = { v -> asked += v; answer(v) },
        text = { id -> "string $id" },
    )

    private fun failed(id: Int) = Progress.Failed("string $id")

    @Test fun messages() {
        assertEquals(R.string.file_changed_rechecking, fileChangedMessage("queued"))
        assertEquals(R.string.file_changed_rechecking, fileChangedMessage("cooldown"))
        assertEquals(R.string.file_changed_untracked, fileChangedMessage("not_tracked"))
        assertEquals(R.string.hash_mismatch, fileChangedMessage(null))
        assertEquals(R.string.hash_mismatch, fileChangedMessage("something new"))
    }

    @Test fun aTrackedAppIsRecheckedAndSaysSo() = runBlocking {
        val c = coordinator { "queued" }
        c.fileChanged("com.example.tv", "version-1")
        assertEquals(listOf("version-1"), asked)
        assertEquals(failed(R.string.file_changed_rechecking), c.progress("com.example.tv"))
    }

    @Test fun anUntrackedAppNeedsANewListing() = runBlocking {
        val c = coordinator { "not_tracked" }
        c.fileChanged("com.example.tv", "version-1")
        assertEquals(failed(R.string.file_changed_untracked), c.progress("com.example.tv"))
    }

    @Test fun offlineOrRefusedFallsBackToThePlainMessage() = runBlocking {
        val c = coordinator { throw IOException("offline") }
        c.fileChanged("com.example.tv", "version-1")
        assertEquals(listOf("version-1"), asked)
        assertEquals(failed(R.string.hash_mismatch), c.progress("com.example.tv"))
    }

    @Test fun aSlowServerDoesNotHoldTheMessageForever() = runBlocking {
        val c = coordinator { awaitCancellation() }
        val start = System.currentTimeMillis()
        c.fileChanged("com.example.tv", "version-1")
        assertEquals(failed(R.string.hash_mismatch), c.progress("com.example.tv"))
        assertEquals(true, System.currentTimeMillis() - start < InstallCoordinator.REPORT_TIMEOUT_MS + 2_000)
    }
}
