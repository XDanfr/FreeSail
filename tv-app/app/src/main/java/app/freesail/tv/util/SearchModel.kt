package app.freesail.tv.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.freesail.tv.data.AppSummary
import app.freesail.tv.data.repo.SearchPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the Search screen shows. */
sealed interface SearchState {
    /** Nothing typed: popular searches and categories. */
    data object Suggestions : SearchState
    /** The first page is on its way and nothing is shown yet: the skeleton. */
    data object Loading : SearchState
    data class Results(val query: String, val apps: List<AppSummary>, val next: String?, val loadingMore: Boolean = false) : SearchState
    data class NoResults(val query: String) : SearchState
    data class Failed(val message: String) : SearchState
}

/**
 * Search as you type (plan §3.8): results follow [DEBOUNCE_MS] after the last
 * key, and only the newest query's answer is ever shown. While a new query
 * loads, the previous results stay on screen instead of flashing a skeleton.
 *
 * [wait] is the debounce delay; tests replace it. [describe] turns a failure
 * into the message shown (usually "offline"), like Loader.
 */
class SearchModel(
    private val scope: CoroutineScope,
    private val describe: (Throwable) -> String,
    private val wait: suspend (Long) -> Unit = { delay(it) },
    private val search: suspend (query: String, cursor: String?) -> SearchPage,
) {
    var query by mutableStateOf("")
        private set
    var state by mutableStateOf<SearchState>(SearchState.Suggestions)
        private set

    private var job: Job? = null
    private var more: Job? = null

    /** The field changed. Searches after a pause; an empty field shows the suggestions at once. */
    fun onQueryChange(text: String) {
        query = text.take(SearchQuery.MAX)
        start(debounce = true)
    }

    /** "Search" on the keyboard, a suggestion, a voice result, or Try again: no waiting. */
    fun submit(text: String = query) {
        query = text.take(SearchQuery.MAX)
        start(debounce = false)
    }

    fun retry() = submit()

    /** Back with something typed: clear it. Returns false when there was nothing to clear. */
    fun clear(): Boolean {
        if (query.isEmpty()) return false
        onQueryChange("")
        return true
    }

    /** Fetches the next page, if there is one and none is loading. */
    fun loadMore() {
        val s = state as? SearchState.Results ?: return
        val cursor = s.next ?: return
        if (s.loadingMore || more?.isActive == true) return
        state = s.copy(loadingMore = true)
        more = scope.launch {
            val page = try {
                search(s.query, cursor)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep what's shown; the next scroll to the end tries again.
                (state as? SearchState.Results)?.takeIf { it.query == s.query }?.let { state = it.copy(loadingMore = false) }
                return@launch
            }
            val now = state as? SearchState.Results ?: return@launch
            if (now.query != s.query) return@launch
            val seen = now.apps.mapTo(HashSet()) { it.id }
            state = now.copy(apps = now.apps + page.apps.filter { it.id !in seen }, next = page.next, loadingMore = false)
        }
    }

    private fun start(debounce: Boolean) {
        job?.cancel() // a newer query always wins over one still waiting or loading
        val q = SearchQuery.normalize(query)
        val current = state
        // Already showing this query's results (e.g. a trailing space): keep them, and any next page loading.
        if (current is SearchState.Results && SearchQuery.key(current.query) == SearchQuery.key(q)) return
        more?.cancel()
        if (q.isEmpty()) { state = SearchState.Suggestions; return }
        if (current !is SearchState.Results) state = SearchState.Loading
        job = scope.launch {
            if (debounce) wait(DEBOUNCE_MS)
            if (state !is SearchState.Results) state = SearchState.Loading
            state = try {
                val page = search(q, null)
                if (page.apps.isEmpty()) SearchState.NoResults(q) else SearchState.Results(q, page.apps, page.next)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SearchState.Failed(describe(e))
            }
        }
    }

    companion object {
        const val DEBOUNCE_MS = 300L
    }
}
