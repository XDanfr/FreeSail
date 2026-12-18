package app.freesail.tv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.tv.material3.Text
import app.freesail.tv.R
import app.freesail.tv.util.LoadState
import app.freesail.tv.util.Loader
import app.freesail.tv.util.t
import app.freesail.tv.ui.components.FsButton
import app.freesail.tv.ui.components.GRID_COLUMNS
import app.freesail.tv.ui.components.Shimmer
import app.freesail.tv.ui.components.SkeletonBlock
import app.freesail.tv.ui.components.TILE_RADIUS
import app.freesail.tv.ui.theme.FsReveal
import app.freesail.tv.ui.components.ButtonKind
import app.freesail.tv.ui.theme.FsShapes

// Loading, error and retry for every screen that loads data (roadmap PR 10).

/**
 * Shows [loader]'s state: [skeleton] while loading, the message with Try again
 * after a failure, otherwise [content]. Coming back to the screen (on resume)
 * refreshes data older than a minute, or retries after a failure. Items marked
 * fsReveal appear one after the other when they replace the skeleton.
 */
@Composable
fun <T> Loaded(loader: Loader<T>, skeleton: @Composable () -> Unit, content: @Composable (T) -> Unit) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { loader.refreshIfStale() }
    FsReveal(loading = loader.state is LoadState.Loading) {
        when (val s = loader.state) {
            LoadState.Loading -> Shimmer(skeleton)
            is LoadState.Failed -> LoadFailed(s.message, loader::retry)
            is LoadState.Loaded -> content(s.value)
        }
    }
}

/** The error, and a Try again button that takes focus so OK on the remote retries at once. */
@Composable
fun LoadFailed(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(message) { runCatching { focus.requestFocus() } }
    Column(
        modifier.fillMaxWidth().padding(top = 96.px),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.px),
    ) {
        Text(message, style = FsType.Body, textAlign = TextAlign.Center, maxLines = 3)
        FsButton(t(R.string.try_again), onRetry, Modifier.focusRequester(focus), kind = ButtonKind.Primary)
    }
}

@Composable
private fun RowScope.TileSkeleton() = Column(
    Modifier.weight(1f).glass(RoundedCornerShape(TILE_RADIUS.px)).padding(14.px), verticalArrangement = Arrangement.spacedBy(10.px),
) {
    SkeletonBlock(Modifier.size(48.px), 14.px)
    SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(16.px), 6.px)
    SkeletonBlock(Modifier.fillMaxWidth().height(12.px), 6.px)
}

/** Rows of app tiles, spaced like the content they stand in for: an AppGrid, or Home's row. */
@Composable
fun TileGridSkeleton(rows: Int = 2, gap: Dp = 27.px, padV: Dp = 16.px) = Shimmer {
    Column(Modifier.fillMaxWidth().padding(vertical = padV), verticalArrangement = Arrangement.spacedBy(gap)) {
        repeat(rows) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) { repeat(GRID_COLUMNS) { TileSkeleton() } } }
    }
}

/** A list of rows (Charts, My apps). */
@Composable
fun ListSkeleton(rows: Int = 6, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(8.px)) {
    repeat(rows) {
        Row(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(TILE_RADIUS.px)).padding(horizontal = 20.px, vertical = 14.px),
            horizontalArrangement = Arrangement.spacedBy(20.px), verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBlock(Modifier.size(46.px), 14.px)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.px)) {
                SkeletonBlock(Modifier.fillMaxWidth(0.4f).height(16.px), 6.px)
                SkeletonBlock(Modifier.fillMaxWidth(0.25f).height(12.px), 6.px)
            }
        }
    }
}

@Composable
private fun ColumnScope.TextSkeleton() {
    SkeletonBlock(Modifier.width(180.px).height(14.px), 6.px)
    SkeletonBlock(Modifier.width(420.px).height(56.px), 12.px)
    SkeletonBlock(Modifier.fillMaxWidth(0.8f).height(16.px), 6.px)
    SkeletonBlock(Modifier.fillMaxWidth(0.6f).height(16.px), 6.px)
    Row(horizontalArrangement = Arrangement.spacedBy(12.px), modifier = Modifier.padding(top = 8.px)) {
        SkeletonBlock(Modifier.size(180.px, 52.px), 26.px)
        SkeletonBlock(Modifier.size(120.px, 52.px), 26.px)
    }
}

/** Home: the top app, then the "Most liked" row. */
@Composable
fun HomeSkeleton() = Column(verticalArrangement = Arrangement.spacedBy(26.px)) {
    Row(Modifier.fillMaxWidth().heightIn(min = 280.px), horizontalArrangement = Arrangement.spacedBy(48.px), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.px)) { TextSkeleton() }
        SkeletonBlock(Modifier.size(400.px, 225.px), 22.px)
    }
    SkeletonBlock(Modifier.width(160.px).height(20.px), 6.px)
    TileGridSkeleton(rows = 1, gap = 16.px, padV = 0.px)
}

/** App page: the hero card and the three cards below it. */
@Composable
fun AppSkeleton() = Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(22.px)) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 320.px).glass(FsShapes.Large, FsColors.GlassHero, FsColors.HeroBorder)
            .padding(horizontal = 34.px, vertical = 28.px),
        verticalArrangement = Arrangement.spacedBy(12.px),
    ) { TextSkeleton() }
    Row(Modifier.fillMaxWidth().weight(1f).padding(bottom = 32.px), horizontalArrangement = Arrangement.spacedBy(18.px)) {
        repeat(3) {
            Column(Modifier.weight(1f).glass(FsShapes.Card).padding(20.px), verticalArrangement = Arrangement.spacedBy(12.px)) {
                SkeletonBlock(Modifier.width(140.px).height(16.px), 6.px)
                SkeletonBlock(Modifier.fillMaxWidth().height(14.px), 6.px)
                SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(14.px), 6.px)
            }
        }
    }
}
