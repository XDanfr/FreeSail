package app.freesail.tv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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
fun <T> Loaded(loader: Loader<T>, skeleton: @Composable () -> Unit, content: @Composable (T) -> Unit) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { loader.refreshIfStale() }
    when (val s = loader.state) {
        LoadState.Loading -> skeleton()
        is LoadState.Failed -> LoadFailed(s.message, loader::retry)
        is LoadState.Loaded -> content(s.value)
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
