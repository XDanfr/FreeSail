package app.freesail.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import app.freesail.tv.data.AppDetail
import app.freesail.tv.data.Version
import app.freesail.tv.install.InstallState
import app.freesail.tv.install.Progress
import app.freesail.tv.ui.DownloadButtonColors
import app.freesail.tv.ui.FreeSailTheme
import app.freesail.tv.ui.FsButton
import app.freesail.tv.ui.InstallButtons
import app.freesail.tv.util.t
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The app page's install button: one wave button from Install to Open, with the remote's focus on it throughout. */
@OptIn(ExperimentalTestApi::class)
class DownloadButtonTest {
    @get:Rule val rule = createComposeRule()
    private var state by mutableStateOf<InstallState>(InstallState.NotInstalled)
    private var progress by mutableStateOf<Progress>(Progress.Idle)
    private var cancels = 0
    private var where = ""
    private val main = FocusRequester()
    private val below = FocusRequester()

    // FreeSail itself stands in for the app, so there is something to open once installed.
    private val app = AppDetail(id = "a", name = "A", packageName = "app.freesail.tv", certSha256 = "cc", latest = Version(id = "v", versionCode = 1, apkUrl = "https://example.com/a.apk", fileSha256 = "ff", certSha256 = "cc"))

    @Before fun show() = rule.setContent {
        FreeSailTheme {
            Column {
                Box(Modifier.onFocusChanged { if (it.hasFocus) where = "tab" }) { FsButton("Tab", {}) }
                Box(Modifier.onFocusChanged { if (it.hasFocus) where = "install" }) {
                    InstallButtons(state, progress, app, main, onInstall = {}, onCancel = { cancels++ })
                }
                Box(Modifier.onFocusChanged { if (it.hasFocus) where = "below" }) { FsButton("Below", {}, Modifier.focusRequester(below)) }
            }
        }
    }

    private fun focus(target: FocusRequester) { rule.runOnIdle { target.requestFocus() }; settle() }
    private fun settle() { rule.mainClock.advanceTimeBy(100); rule.runOnIdle {} }
    private fun change(block: () -> Unit) { rule.runOnIdle(block); settle() }
    private fun ok() { rule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }; settle() }
    private fun downloading(fraction: Float?) = change { progress = Progress.Downloading(fraction) }
    private fun bar() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true)
        .fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]

    /** The waves never stop while a download runs, so the test moves the clock itself. */
    private fun start() { rule.mainClock.autoAdvance = false; focus(main) }

    @Test fun focusStaysOnTheButtonFromInstallToOpen() {
        start()
        downloading(null); assertEquals("install", where)
        downloading(0.4f); assertEquals("install", where)
        change { progress = Progress.Installing }; assertEquals("install", where)
        change { progress = Progress.Idle; state = InstallState.UpToDate }
        assertEquals("install", where)
        rule.onNodeWithText(t(R.string.open)).assertExists()
    }

    @Test fun focusReturnsToInstallAfterAFailure() {
        start()
        downloading(0.4f)
        change { progress = Progress.Failed("changed file") }
        assertEquals("install", where)
        rule.onNodeWithText(t(R.string.install), substring = true).assertExists()
    }

    @Test fun focusElsewhereIsLeftAlone() {
        start()
        downloading(0.1f)
        focus(below)
        change { progress = Progress.Installing }
        change { progress = Progress.Idle; state = InstallState.UpToDate }
        assertEquals("below", where)
    }

    @Test fun cancellingTakesTwoPresses() {
        start()
        downloading(0.4f)
        ok()
        assertEquals(0, cancels)
        rule.onNodeWithText(t(R.string.press_again_cancel)).assertExists()
        ok()
        assertEquals(1, cancels)
    }

    @Test fun onePressIsForgottenAfterAFewSeconds() {
        start()
        downloading(0.4f)
        ok()
        rule.mainClock.advanceTimeBy(3_500); settle()
        rule.onNodeWithText(t(R.string.downloading, 40)).assertExists()
        ok()
        assertEquals(0, cancels)
    }

    @Test fun installingCantBeCancelled() {
        start()
        downloading(1f)
        change { progress = Progress.Installing }
        ok(); ok()
        assertEquals(0, cancels)
        rule.onNodeWithText(t(R.string.verified_installing)).assertExists()
    }

    @Test fun theBarShowsTheRealProgress() {
        start()
        downloading(0.4f)
        assertEquals(0.4f, bar().current, 0.001f)
        downloading(null)
        rule.mainClock.advanceTimeBy(700); settle()
        assertEquals(ProgressBarRangeInfo.Indeterminate, bar())
        change { progress = Progress.Installing }
        assertEquals(1f, bar().current, 0.001f)
    }

    /** The redesign's solid card colours would hide the see-through button the waves were drawn for. */
    @Test fun theButtonKeepsItsOwnColours() {
        assertEquals(Color.White.copy(alpha = 0.06f), DownloadButtonColors.container)
        assertEquals(Color.White.copy(alpha = 0.07f), DownloadButtonColors.focusedContainer)
        assertEquals(Color.White.copy(alpha = 0.12f), DownloadButtonColors.border)
    }
}
