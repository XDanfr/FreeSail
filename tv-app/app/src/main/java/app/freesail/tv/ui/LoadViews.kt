package app.freesail.tv.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.freesail.tv.R
import app.freesail.tv.util.LoadState
import app.freesail.tv.util.Loader
import app.freesail.tv.util.t

// Loading, error and retry for every screen that loads data (roadmap PR 10).

/**
 * Shows [loader]'s state: [skeleton] while loading, the message with Try again
 * after a failure, otherwise [content]. Coming back to the screen (on resume)
 * refreshes data older than a minute, or retries after a failure.
 */
@Composable
fun <T> Loaded(
    loader: Loader<T>,
    skeleton: @Composable () -> Unit,
    failed: @Composable (String, () -> Unit) -> Unit = { message, retry -> LoadFailed(message, retry) },
    content: @Composable (T) -> Unit,
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { loader.refreshIfStale() }
    when (val s = loader.state) {
        LoadState.Loading -> skeleton()
        is LoadState.Failed -> failed(s.message, loader::retry)
        is LoadState.Loaded -> content(s.value)
    }
}

/** The error, and a Try again button that takes focus so OK on the remote retries at once. */
@Composable
fun LoadFailed(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    topBarNavigation: Boolean = false,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(message) { runCatching { focus.requestFocus() } }
    val parts = remember(message) { message.split(". ", limit = 2) }
    val buttonModifier = if (topBarNavigation) {
        Modifier.padding(top = FsSpacing.Xs).focusRequester(focus).topBarDownTarget(focus).upToTopBar()
    } else {
        Modifier.padding(top = FsSpacing.Xs).focusRequester(focus)
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .widthIn(max = 580.px)
                .tonalCard(FsShapes.Hero, FsColors.SurfaceContainer)
                .padding(40.px),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.px),
        ) {
            Box(
                Modifier.size(64.px).clip(CircleShape).background(FsColors.PrimaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = FsColors.OnPrimaryContainer,
                    modifier = Modifier.size(32.px),
                )
            }
            if (parts.size == 2) {
                Text(
                    parts[0],
                    style = grotesk(34, 700, tracking = -0.02f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
                Text(
                    parts[1],
                    style = FsType.Body,
                    color = FsColors.TextDim,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                )
            } else {
                Text(
                    message,
                    style = FsType.Heading,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                )
            }
            FsButton(
                text = t(R.string.try_again),
                onClick = onRetry,
                modifier = buttonModifier,
                kind = ButtonKind.Primary,
                icon = Icons.Rounded.Refresh,
            )
        }
    }
}

/** A placeholder block that pulses gently while its screen loads. */
@Composable
fun SkeletonBlock(modifier: Modifier, radius: Dp = 14.px) {
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        0.5f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse",
    )
    Box(modifier.alpha(pulse).clip(RoundedCornerShape(radius)).background(Color.White.copy(alpha = 0.06f)))
}

@Composable
private fun RowScope.TileSkeleton() = Column(
    Modifier.weight(1f).glass(RoundedCornerShape(20.px)).padding(14.px), verticalArrangement = Arrangement.spacedBy(10.px),
) {
    SkeletonBlock(Modifier.size(48.px), 14.px)
    SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(16.px), 6.px)
    SkeletonBlock(Modifier.fillMaxWidth().height(12.px), 6.px)
}

/** Rows of app tiles (Home's row, Browse, a category). */
@Composable
fun TileGridSkeleton(rows: Int = 2, columns: Int = 6) = Column(
    Modifier.fillMaxWidth().padding(vertical = 12.px), verticalArrangement = Arrangement.spacedBy(20.px),
) {
    repeat(rows) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.px)) { repeat(columns) { TileSkeleton() } } }
}

/** A list of rows (Charts, My apps). */
@Composable
fun ListSkeleton(rows: Int = 6, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(8.px)) {
    repeat(rows) {
        Row(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(20.px)).padding(horizontal = 20.px, vertical = 14.px),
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
    TileGridSkeleton(rows = 1)
}

/** App page: the hero card and the three cards below it. */
@Composable
fun AppSkeleton() = Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(22.px)) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 320.px).glass(RoundedCornerShape(28.px), FsColors.GlassHero, FsColors.HeroBorder)
            .padding(horizontal = 34.px, vertical = 28.px),
        verticalArrangement = Arrangement.spacedBy(12.px),
    ) { TextSkeleton() }
    Row(Modifier.fillMaxWidth().weight(1f).padding(bottom = 32.px), horizontalArrangement = Arrangement.spacedBy(18.px)) {
        repeat(3) {
            Column(Modifier.weight(1f).glass(RoundedCornerShape(22.px)).padding(20.px), verticalArrangement = Arrangement.spacedBy(12.px)) {
                SkeletonBlock(Modifier.width(140.px).height(16.px), 6.px)
                SkeletonBlock(Modifier.fillMaxWidth().height(14.px), 6.px)
                SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(14.px), 6.px)
            }
        }
    }
}
