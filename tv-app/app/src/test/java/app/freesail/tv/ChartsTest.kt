package app.freesail.tv

import app.freesail.tv.data.AppSummary
import app.freesail.tv.data.LatestCode
import app.freesail.tv.util.ChartAction
import app.freesail.tv.util.LoadState
import app.freesail.tv.util.chartAction
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the Charts panel offers: never Install before we know the app. */
class ChartsTest {
    private val app = AppSummary(id = "a", name = "A", packageName = "app.a", certSha256 = "cc", latest = LatestCode(7))
    private fun loaded(vararg apps: AppSummary) = LoadState.Loaded(apps.associateBy { it.id })

    @Test fun nothingToInstallUntilTheAppsAreKnown() {
        assertEquals(ChartAction.Checking, chartAction("a", LoadState.Loading))
        assertEquals(ChartAction.Retry, chartAction("a", LoadState.Failed("offline")))
    }

    @Test fun aKnownAppOffersItsButton() = assertEquals(ChartAction.Known(app, 7), chartAction("a", loaded(app)))

    @Test fun anAppWeCantPlaceOpensItsPage() {
        assertEquals(ChartAction.Details, chartAction("b", loaded(app)))
        assertEquals(ChartAction.Details, chartAction("a", loaded(app.copy(latest = null))))
        assertEquals(ChartAction.Details, chartAction("a", loaded(app.copy(packageName = ""))))
    }
}
