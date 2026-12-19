package app.freesail.tv.ui

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner

/**
 * The back stack of screens beyond the top-level tabs, and the view models
 * that belong to them. Kept in an activity-scoped view model, so the stack
 * and its view models survive a configuration change together and are
 * released together when the activity finishes.
 *
 * App pages get their own [ViewModelStore], cleared the moment the page
 * leaves the stack (Back, a tab, Post or Settings), so a visited page no
 * longer keeps its view model and coroutines for the life of the activity.
 * Other screens keep the activity's view models, as before.
 *
 * Every change to the stack goes through [push], [pop] and [clear].
 */
class RouteStack<R : Any>(private val ownsStore: (R) -> Boolean) : ViewModel() {
    class Entry<R>(val key: Long, val route: R)

    private var nextKey = 0L
    private val stores = HashMap<Long, ViewModelStore>()
    val entries = mutableStateListOf<Entry<R>>()

    val top: Entry<R>? get() = entries.lastOrNull()
    val isEmpty: Boolean get() = entries.isEmpty()

    fun push(route: R) {
        val entry = Entry(nextKey++, route)
        if (ownsStore(route)) stores[entry.key] = ViewModelStore()
        entries.add(entry)
    }

    fun pop() {
        if (entries.isEmpty()) return
        release(entries.removeAt(entries.lastIndex))
    }

    fun clear() {
        while (entries.isNotEmpty()) pop()
    }

    /** The store for [entry]'s own view models, or null if it uses the activity's. */
    fun storeOf(entry: Entry<R>): ViewModelStore? = stores[entry.key]

    /** How many per-page stores are alive (for tests). */
    internal val liveStores: Int get() = stores.size

    private fun release(entry: Entry<R>) {
        stores.remove(entry.key)?.clear()
    }

    override fun onCleared() {
        entries.clear()
        stores.values.forEach { it.clear() }
        stores.clear()
    }
}

/** Lets `viewModel()` inside an app page use that page's own store (with the factory AndroidViewModels need). */
class RouteViewModelOwner(
    override val viewModelStore: ViewModelStore,
    private val application: Application,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = ViewModelProvider.AndroidViewModelFactory.getInstance(application)
    override val defaultViewModelCreationExtras: CreationExtras
        get() = MutableCreationExtras().apply { set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, application) }
}

/**
 * Gives a page its own view models. The owner stays the same while the page fades out,
 * though Back has already taken the page off the stack and cleared its store by then.
 */
@Composable
internal fun <R : Any> RouteOwner(nav: RouteStack<R>, entry: RouteStack.Entry<R>, application: Application, content: @Composable () -> Unit) {
    val owner = remember(entry.key) { nav.storeOf(entry)?.let { RouteViewModelOwner(it, application) } }
    if (owner == null) content() else CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}

/**
 * A page's view model, looked up once. Plain `viewModel()` asks again on every recomposition,
 * so a page that is fading out would get a new one: it would load again and take the focus.
 */
@Composable
internal inline fun <reified T : ViewModel> pageViewModel(key: String): T {
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    return remember(owner, key) { ViewModelProvider(owner)[key, T::class.java] }
}
