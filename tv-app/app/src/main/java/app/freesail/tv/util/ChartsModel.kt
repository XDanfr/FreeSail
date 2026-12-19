package app.freesail.tv.util

import app.freesail.tv.data.AppSummary
import app.freesail.tv.data.LeaderRow
import app.freesail.tv.data.Period

/** A loaded chart: its rows and the period they're for (another may already be chosen while it loads). */
data class Chart(val period: Period, val rows: List<LeaderRow>)

/**
 * What the Charts panel's main button can offer. A chart row has no package name
 * or version, so until the app list has loaded we don't know whether the app is
 * on this TV, and "Install" would be a guess.
 */
sealed interface ChartAction {
    /** The app list is loading. */
    data object Checking : ChartAction
    /** It failed to load: try again. */
    data object Retry : ChartAction
    /** The list has no installable version of this app: its page has the answer. */
    data object Details : ChartAction
    /** Known: Install, Update or Open, whichever fits. */
    data class Known(val app: AppSummary, val versionCode: Long) : ChartAction
}

fun chartAction(appId: String, apps: LoadState<Map<String, AppSummary>>): ChartAction = when (apps) {
    LoadState.Loading -> ChartAction.Checking
    is LoadState.Failed -> ChartAction.Retry
    is LoadState.Loaded -> {
        val app = apps.value[appId]
        val version = app?.latest?.versionCode
        if (app == null || version == null || app.packageName.isEmpty()) ChartAction.Details else ChartAction.Known(app, version)
    }
}
