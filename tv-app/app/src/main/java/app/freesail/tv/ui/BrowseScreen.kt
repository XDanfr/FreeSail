package app.freesail.tv.ui

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Text
import app.freesail.tv.R
import app.freesail.tv.Services
import app.freesail.tv.ui.components.AppGrid
import app.freesail.tv.ui.components.ChipRow
import app.freesail.tv.ui.components.FsChip
import app.freesail.tv.ui.theme.FsReveal
import app.freesail.tv.util.BrowseModel
import app.freesail.tv.util.BrowseSort
import app.freesail.tv.util.BrowseState
import app.freesail.tv.util.Category
import app.freesail.tv.util.t

// =============================================================== Browse (roadmap 0.10 item 17)

/** Kept for the whole activity like the other tabs: the chips and the place in the list survive a visit to an app page. */
class BrowseVm(app: Application) : AndroidViewModel(app) {
    val model = BrowseModel(
        viewModelScope, { OFFLINE },
        cached = { category, sort -> Services.catalog.cachedBrowse(category, sort) },
    ) { category, sort, cursor -> Services.catalog.browse(category, sort, cursor) }.also { it.load() }

    /** Where the grid is scrolled to. A new choice starts at the top. */
    var grid by mutableStateOf(LazyGridState())
        private set

    fun select(category: Category? = model.category, sort: BrowseSort = model.sort) {
        if (model.select(category, sort)) grid = LazyGridState()
    }
}

/**
 * Browse (plan §3.11): a row of category chips, a row of sort chips, and the apps,
 * loaded a page at a time.
 * - Down from the top bar lands on the chosen category.
 * - Back from a category goes to All first, then leaves as on the other tabs.
 *
 * [start] is a category picked on Search; [onStarted] tells the caller it's shown.
 */
@Composable
fun BrowseScreen(onOpenApp: (String) -> Unit, start: Category? = null, onStarted: () -> Unit = {}) {
    val vm: BrowseVm = viewModel()
    val m = vm.model
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { m.refreshIfStale() }

    // Puts focus on the chosen category's chip when what had focus goes away.
    val chosenChip = LocalDownTarget.current
    var focusChosen by remember { mutableIntStateOf(0) }
    LaunchedEffect(focusChosen) { if (focusChosen > 0) runCatching { chosenChip.value?.requestFocus() } }

    LaunchedEffect(start) {
        if (start == null) return@LaunchedEffect
        vm.select(category = start)
        focusChosen++
        onStarted()
    }
    BackHandler(enabled = m.category != null) { vm.select(category = null); focusChosen++ }

    Column(verticalArrangement = Arrangement.spacedBy(12.px)) {
        ChipRow {
            CategoryChip(t(R.string.browse_all), m.category == null) { vm.select(category = null) }
            Category.entries.forEach { c -> CategoryChip(t(c.label), m.category == c) { vm.select(category = c) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.px)) {
            Text(t(R.string.browse_sort), style = inter(13, 600, FsColors.TextDim))
            ChipRow { BrowseSort.entries.forEach { s -> FsChip(t(s.label), m.sort == s, { vm.select(sort = s) }) } }
        }
        FsReveal(loading = m.state is BrowseState.Loading) {
            when (val s = m.state) {
                BrowseState.Loading -> TileGridSkeleton(rows = 3)
                is BrowseState.Failed -> LoadFailed(s.message, onRetry = { m.load(); focusChosen++ })
                is BrowseState.Loaded ->
                    if (s.apps.isEmpty()) Message(t(R.string.browse_empty)) else AppGrid(s.apps, vm.grid, onOpenApp, onEnd = m::loadMore)
            }
        }
    }
}

@Composable
private fun CategoryChip(text: String, selected: Boolean, onClick: () -> Unit) =
    FsChip(text, selected, onClick, if (selected) Modifier.topBarDownTarget() else Modifier)
