package app.freesail.tv.install

import androidx.compose.runtime.mutableStateMapOf
import app.freesail.tv.R
import app.freesail.tv.install.PendingInstalls.Kind
import app.freesail.tv.install.PendingInstalls.SendResult
import app.freesail.tv.install.PendingInstalls.SuccessOutcome
import app.freesail.tv.util.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** Where an app's install button is in its journey. */
sealed interface Progress {
    data object Idle : Progress
    /** [fraction] is null while the size is unknown. */
    data class Downloading(val fraction: Float?) : Progress
    data object Installing : Progress
    data class Failed(val message: String) : Progress
}

/**
 * The one owner of app installs for the whole process.
 *
 * App pages come and go (their view models are cleared on Back); the download
 * and install keep running here, and a page reads [progress] for its package.
 * Android's results arrive by install session ([onResult]) and go only to the
 * install they belong to: app installs to that package's progress (and one
 * install record), self-updates only to [onSelfFailure].
 *
 * Install records are sent AT MOST ONCE, with retries only when the request
 * certainly wasn't sent; see [PendingInstalls].
 */
class InstallCoordinator(
    private val pending: PendingInstalls,
    private val recorder: suspend (appId: String, versionId: String) -> SendResult,
    private val sessionExists: (Int) -> Boolean,
    private val failureText: (status: Int, message: String?) -> String,
    private val scope: CoroutineScope,
    private val newInstaller: () -> ApkInstaller,
) {
    private val states = mutableStateMapOf<String, Progress>()
    private val running = ConcurrentHashMap<String, ApkInstaller>()

    /** Where a self-update failure goes (FreeSail's own updater, shown in Settings). */
    var onSelfFailure: (String) -> Unit = {}

    /** The install state of [packageName]; Compose state, so pages update by themselves. */
    fun progress(packageName: String): Progress = states[packageName] ?: Progress.Idle

    private fun busy(packageName: String) = states[packageName].let { it is Progress.Downloading || it is Progress.Installing }

    /** Downloads, verifies and hands an app to Android. Does nothing if that app is already on its way. */
    fun install(appId: String, versionId: String, url: String, sha256: String, size: Long?, packageName: String) {
        if (busy(packageName)) return
        val installer = newInstaller()
        running[packageName] = installer
        states[packageName] = Progress.Downloading(0f)
        scope.launch {
            try {
                val file = installer.download(url, sha256, size) { states[packageName] = Progress.Downloading(it) }
                states[packageName] = Progress.Installing
                installer.install(file, packageName, Kind.APP, appId, versionId)
            } catch (e: HashMismatchException) {
                states[packageName] = Progress.Failed(e.message!!)
            } catch (e: Exception) {
                states[packageName] = Progress.Failed((e as? UserException)?.message ?: t(R.string.download_failed))
            } finally {
                running.remove(packageName)
            }
        }
    }

    /** Stops a download in progress; [install] then reports "Download cancelled." */
    fun cancel(packageName: String) {
        if (states[packageName] is Progress.Downloading) running[packageName]?.cancelDownload()
    }

    /**
     * Android's final answer for [sessionId]. Safe to receive twice. Returns
     * the send job when an install record became due, so the receiver can
     * keep the process alive briefly while it's sent.
     */
    fun onResult(sessionId: Int, success: Boolean, status: Int, packageName: String?, message: String?): Job? {
        if (success) {
            val (outcome, record) = pending.onSuccess(sessionId, packageName)
            if (record?.kind == Kind.APP && states[record.packageName] == Progress.Installing) states.remove(record.packageName)
            return if (outcome == SuccessOutcome.RECORD_DUE) sendDue() else null
        }
        val record = pending.onFailure(sessionId, status, message) ?: return null // unknown or already handled
        val text = failureText(status, message)
        when (record.kind) {
            Kind.APP -> states[record.packageName] = Progress.Failed(text)
            Kind.SELF -> onSelfFailure(text)
        }
        return null
    }

    /** Sends every due install record in the background. */
    fun sendDue(): Job = scope.launch { sendDueNow() }

    /** Sends the records this call claims (DUE -> SENDING). Every claimed record leaves SENDING, whatever happens. */
    suspend fun sendDueNow() {
        for (r in pending.claimDue()) {
            var result = SendResult.DROP // cancelled or crashed mid-request: unclear, so never resent
            try {
                val appId = r.appId
                val versionId = r.versionId
                if (appId != null && versionId != null) result = recorder(appId, versionId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                result = SendResult.DROP
            } finally {
                pending.finishSend(r.sessionId, result)
            }
        }
    }

    /** Once per process, before anything else runs: drop leftovers, then retry what's due. */
    fun onProcessStart(): Job {
        pending.sweep(processStart = true, sessionExists = sessionExists)
        return sendDue()
    }

    /** FreeSail came to the foreground: expire stale records and retry what's due. */
    fun onForeground(): Job {
        pending.sweep(processStart = false, sessionExists = sessionExists)
        return sendDue()
    }

    /** An app page opened: show a failure that arrived while no page was there (e.g. after the process was killed). */
    fun restoreFailure(packageName: String) {
        if (busy(packageName)) return
        pending.unseenFailure(Kind.APP, packageName)?.let {
            states[packageName] = Progress.Failed(failureText(it.failureStatus ?: 1, it.failureMessage))
        }
    }

    /** A page has shown [packageName]'s failure: don't show it again after a restart. */
    fun acknowledgeFailure(packageName: String) = pending.acknowledge(Kind.APP, packageName)
}
