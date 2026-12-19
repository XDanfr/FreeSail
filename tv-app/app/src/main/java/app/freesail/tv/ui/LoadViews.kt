package app.freesail.tv.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.freesail.tv.R
import app.freesail.tv.util.LoadState
import app.freesail.tv.util.Loader
import app.freesail.tv.util.t

// Loading, error and retry for every screen that loads data (roadmap PR 10).

/**
 * Shows [loader]'s state: [skeleton] while loading, a recovery surface with Try again
 * after a failure, optional empty-state recovery when [isEmpty] holds, otherwise [content].
 * Coming back to the screen (on resume) refreshes data older than a minute, or retries after a failure.
 */
@Composable
fun <T> Loaded(
    loader: Loader<T>,
    skeleton: @Composable () -> Unit,
    isEmpty: (T) -> Boolean = { false },
    emptyRecovery: ((T) -> RecoveryConfig)? = null,
    errorShortcuts: List<RecoveryAction> = emptyList(),
    errorChips: List<RecoveryAction> = emptyList(),
    errorAlternativesTitle: String? = null,
    upToTopBar: Boolean = true,
    onRetry: () -> Unit = loader::retry,
    content: @Composable (T) -> Unit,
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { loader.refreshIfStale() }
    when (val s = loader.state) {
        LoadState.Loading -> skeleton()
        is LoadState.Failed -> LoadFailed(
            message = s.message,
            onRetry = onRetry,
            shortcuts = errorShortcuts,
            chips = errorChips,
            alternativesTitle = errorAlternativesTitle,
            upToTopBar = upToTopBar,
        )
        is LoadState.Loaded -> {
            if (emptyRecovery != null && isEmpty(s.value)) {
                FsRecoverySurface(emptyRecovery(s.value))
            } else {
                content(s.value)
            }
        }
    }
}

/** The error recovery surface with a Try again button and optional fallback shortcuts. */
@Composable
fun LoadFailed(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    shortcuts: List<RecoveryAction> = emptyList(),
    chips: List<RecoveryAction> = emptyList(),
    alternativesTitle: String? = null,
    autoFocusPrimary: Boolean = true,
    registerTopBarDownTarget: Boolean = autoFocusPrimary,
    upToTopBar: Boolean = true,
) {
    FsRecoverySurface(
        config = RecoveryConfig(
            icon = Icons.Rounded.WifiOff,
            title = t(R.string.recovery_offline_title),
            body = message,
            primaryAction = RecoveryAction(
                label = t(R.string.try_again),
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
            ),
            alternativesTitle = alternativesTitle ?: t(R.string.recovery_try_instead),
            chips = chips,
            shortcuts = shortcuts,
            isError = true,
            autoFocusPrimary = autoFocusPrimary,
            registerTopBarDownTarget = registerTopBarDownTarget,
            upToTopBar = upToTopBar,
        ),
        modifier = modifier,
    )
}
