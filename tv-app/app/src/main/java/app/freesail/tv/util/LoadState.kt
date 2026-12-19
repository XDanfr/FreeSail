package app.freesail.tv.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What a screen has to show (roadmap PR 10): a skeleton, the data, or an error with Try again. */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Loaded<T>(val value: T) : LoadState<T>
    data class Failed(val message: String) : LoadState<Nothing>
}

/**
 * Loads a screen's data with [fetch] and keeps it in [state] (Compose state).
 *
 * - [load] starts at once; while a load runs, another call does nothing.
 * - After a failure, [retry] shows the skeleton again and tries once more.
 * - [refresh] fetches again quietly: the data stays on screen, and if the
 *   refresh fails it stays as it was (a refresh never replaces data with an error).
 * - [refreshIfStale] is for coming back to the screen (on resume): a refresh
 *   when the data is older than [maxAgeMs], a retry after a failure.
 *
 * [describe] turns a failure into the message shown (usually "offline").
 *
 * [cached] is what a repository already holds, however old (roadmap PR 15). When
 * there is something, [load] shows it straight away instead of the skeleton and
 * fetches behind it (stale-while-revalidate); the fetch itself comes from
 * memory while that copy is still fresh.
 */
class Loader<T>(
    private val scope: CoroutineScope,
    private val describe: (Throwable) -> String,
    private val clock: () -> Long = System::currentTimeMillis,
    private val cached: () -> T? = { null },
    private val fetch: suspend () -> T,
) {
    var state by mutableStateOf<LoadState<T>>(LoadState.Loading); private set
    var isFetching by mutableStateOf(false); private set
    private var job: Job? = null
    private var fetchToken = 0
    private var loadedAt = 0L

    /** The data, once loaded. */
    val value: T? get() = (state as? LoadState.Loaded<T>)?.value

    /** Shows the skeleton (unless data or a cached copy can be shown) and fetches. */
    fun load() {
        if (job?.isActive == true) return
        if (state !is LoadState.Loaded) state = cached()?.let { LoadState.Loaded(it) } ?: LoadState.Loading
        val token = ++fetchToken
        isFetching = true
        job = scope.launch {
            try {
                val v = fetch()
                state = LoadState.Loaded(v)
                loadedAt = clock()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (state !is LoadState.Loaded) state = LoadState.Failed(describe(e))
            } finally {
                if (fetchToken == token) isFetching = false
            }
        }
    }

    /** Try again after a failure. */
    fun retry() = load()

    /** Fetches again, keeping what's shown until the new data arrives. */
    fun refresh() = load()

    /** Starts over, optionally keeping what's shown on screen until the new fetch lands. */
    fun reload(keepContent: Boolean = false) {
        job?.cancel()
        job = null
        if (!keepContent) {
            state = LoadState.Loading
        } else if (state is LoadState.Loaded) {
            cached()?.let { state = LoadState.Loaded(it) }
        }
        load()
    }

    /** Back on the screen: refresh data older than [maxAgeMs]; retry after a failure. */
    fun refreshIfStale(maxAgeMs: Long = STALE_AFTER_MS) {
        when (state) {
            is LoadState.Failed -> retry()
            is LoadState.Loaded -> if (clock() - loadedAt >= maxAgeMs) refresh()
            LoadState.Loading -> {}
        }
    }

    /** Changes the shown data in place (likes); nothing happens before it has loaded. */
    fun update(change: (T) -> T) {
        val s = state
        if (s is LoadState.Loaded) state = LoadState.Loaded(change(s.value))
    }

    companion object {
        /** Data older than this is fetched again when the screen comes back. */
        const val STALE_AFTER_MS = 60_000L
    }
}
