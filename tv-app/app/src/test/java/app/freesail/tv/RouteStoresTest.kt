package app.freesail.tv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import app.freesail.tv.ui.RouteStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stands in for an app page's view model. */
class PageVm : ViewModel() {
    var cleared = false; private set
    override fun onCleared() { cleared = true }
}

class RouteStoresTest {
    // The activity's store, holding the stack the way MainActivity does.
    private val activity = ViewModelStore()
    @Suppress("UNCHECKED_CAST")
    private val nav: RouteStack<String> = ViewModelProvider(activity, object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T = RouteStack<String> { it.startsWith("app") } as T
    })[RouteStack::class.java] as RouteStack<String>

    /** Opens [route] and creates its page view model, as AppScreen's viewModel() call would. */
    private fun open(route: String): PageVm {
        nav.push(route)
        val store = nav.storeOf(nav.top!!) ?: error("$route has no store of its own")
        return ViewModelProvider(store, ViewModelProvider.NewInstanceFactory())[PageVm::class.java]
    }

    @Test fun backClearsOnlyThePageThatClosed() {
        val a = open("app:a")
        val b = open("app:b")
        nav.pop()
        assertTrue(b.cleared)
        assertFalse(a.cleared)
        assertEquals(1, nav.liveStores)
    }

    @Test fun choosingATabClearsEveryPage() {
        val a = open("app:a")
        nav.push("setup")
        val b = open("app:b")
        nav.clear()
        assertTrue(a.cleared && b.cleared)
        assertTrue(nav.isEmpty)
        assertEquals(0, nav.liveStores)
    }

    @Test fun postAndSettingsClearThePagesBelow() {
        val a = open("app:a")
        nav.clear(); nav.push("post")
        assertTrue(a.cleared)
        assertNull(nav.storeOf(nav.top!!)) // Post keeps the activity's view models, as before
        assertEquals(0, nav.liveStores)
    }

    @Test fun setupOverAPageKeepsThatPage() {
        val a = open("app:a")
        val store = nav.storeOf(nav.top!!)
        nav.push("setup")
        nav.pop() // Setup done
        assertFalse(a.cleared)
        assertSame(store, nav.storeOf(nav.top!!))
    }

    @Test fun theSameAppOpenedTwiceGetsTwoStores() {
        val first = open("app:a")
        val second = open("app:a")
        assertNotSame(first, second)
        nav.pop()
        assertTrue(second.cleared)
        assertFalse(first.cleared)
    }

    @Test fun finishingTheActivityClearsEverything() {
        val a = open("app:a")
        val b = open("app:b")
        activity.clear()
        assertTrue(a.cleared && b.cleared)
        assertEquals(0, nav.liveStores)
    }

    @Test fun popOnAnEmptyStackIsSafe() {
        nav.pop()
        nav.clear()
        assertTrue(nav.isEmpty)
    }
}
