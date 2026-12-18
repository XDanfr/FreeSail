package app.freesail.tv.install

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What's installed on this TV (plan §3.7, assessment C3): one pass over the
 * installed packages into a map, off the main thread, rebuilt whenever an app is
 * installed, updated or removed (PackageChanges) and when FreeSail comes back to
 * the front. Screens read [index] (Compose state) instead of asking Android about
 * each catalog app on every redraw.
 *
 * Until the first pass finishes, [info] asks Android about the one package, as
 * screens did before, so nothing shows "Install" for an app that's there.
 *
 * Installing itself doesn't use this: the installer checks the package directly.
 */
class InstalledApps(
    private val scope: CoroutineScope,
    private val readAll: () -> Map<String, InstalledInfo>,
    private val readOne: (String) -> InstalledInfo?,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Package name → installed version and signer; null until the first pass. */
    var index by mutableStateOf<Map<String, InstalledInfo>?>(null)
        private set

    private var running = false
    private var again = false

    /** Reads the list again. A request while a pass runs makes one more pass after it. */
    fun refresh() {
        synchronized(this) {
            if (running) { again = true; return }
            running = true
        }
        scope.launch {
            do {
                synchronized(this@InstalledApps) { again = false }
                val all = runCatching { withContext(io) { readAll() } }.getOrNull()
                if (all != null) index = all
                // Decide whether to go round again under the same lock refresh() uses,
                // so a request arriving now is never lost.
            } while (synchronized(this@InstalledApps) { if (again) true else { running = false; false } })
        }
    }

    /** The installed version and signer of [packageName], or null if it isn't installed. */
    fun info(packageName: String): InstalledInfo? {
        if (packageName.isEmpty()) return null
        val map = index ?: return readOne(packageName)
        return map[packageName]
    }
}
