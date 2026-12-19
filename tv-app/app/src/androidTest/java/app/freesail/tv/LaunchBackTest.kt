package app.freesail.tv

import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.freesail.tv.ui.Welcome
import app.freesail.tv.util.t
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Keys while the launch logo shows, in the real app. They are injected into Android's input
 * pipeline like a remote's, so Back takes the system's own way to the activity (from Android 13
 * that isn't a key event in the view tree). The clock is stopped, so the logo stays until told.
 */
@OptIn(ExperimentalTestApi::class)
class LaunchBackTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private var downAt = 0L

    @Before fun start() {
        Welcome.markSeen(instrumentation.targetContext)
        MainActivity.hasPlayedLaunchReveal = false
        instrumentation.setInTouchMode(false) // as with a remote: something always has focus
        rule.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.mainClock.advanceTimeBy(200)
        rule.waitUntil(10_000) { var f = false; scenario.onActivity { f = it.hasWindowFocus() }; f }
        rule.onNodeWithText(t(R.string.tab_home)).requestFocus() // where a fresh start has it; a cached catalog can differ
        rule.mainClock.advanceTimeBy(50)
        rule.onNodeWithText(t(R.string.tab_home)).assertIsFocused()
        assertTrue("the logo shows", logo())
    }

    @After fun end() { scenario.close() }

    private fun logo() = rule.onAllNodesWithTag("launch-logo").fetchSemanticsNodes().isNotEmpty()
    private fun settle(ms: Long = 500) {
        instrumentation.waitForIdleSync()
        rule.mainClock.advanceTimeBy(ms)
        rule.runOnIdle { }
        instrumentation.waitForIdleSync()
    }
    private fun inject(action: Int, key: Int, repeat: Int = 0) {
        val now = SystemClock.uptimeMillis()
        if (action == KeyEvent.ACTION_DOWN && repeat == 0) downAt = now
        val event = KeyEvent(downAt, now, action, key, repeat, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_FROM_SYSTEM, InputDevice.SOURCE_KEYBOARD)
        assertTrue("key delivered", instrumentation.uiAutomation.injectInputEvent(event, true))
    }
    private fun press(key: Int) { inject(KeyEvent.ACTION_DOWN, key); inject(KeyEvent.ACTION_UP, key) }
    private fun assertRunning() {
        Thread.sleep(700) // long enough for Android to have closed it
        assertEquals(Lifecycle.State.RESUMED, scenario.state)
    }
    private fun assertLeft() = rule.waitUntil(5_000) { scenario.state != Lifecycle.State.RESUMED }

    @Test fun backSkipsTheLogoAndTheAppStays() {
        press(KeyEvent.KEYCODE_BACK)
        settle()
        assertEquals("the logo is gone", false, logo())
        assertRunning()
        rule.onNodeWithText(t(R.string.tab_home)).assertIsFocused() // where focus starts: Back moved nothing
    }

    @Test fun theNextBackIsAnOrdinaryOne() {
        press(KeyEvent.KEYCODE_BACK)
        settle()
        assertRunning()
        press(KeyEvent.KEYCODE_BACK) // on Home's tab: leaves the app
        assertLeft()
    }

    @Test fun backFromAPageStillGoesBackAfterTheLogo() {
        press(KeyEvent.KEYCODE_BACK)
        settle()
        rule.onNodeWithContentDescription(t(R.string.nav_settings)).requestFocus()
        settle()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        settle(1_500)
        rule.onNodeWithText(t(R.string.updates)).assertExists()
        press(KeyEvent.KEYCODE_BACK)
        settle(1_500)
        rule.onNodeWithText(t(R.string.updates)).assertDoesNotExist()
        assertRunning()
    }

    @Test fun holdingBackOnlySkipsTheLogo() {
        inject(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)
        for (n in 1..10) { inject(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, n); settle(50) }
        inject(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)
        settle()
        assertEquals(false, logo())
        assertRunning()
    }

    @Test fun lettingGoOfBackAfterTheLogoEndedDoesNotLeave() {
        inject(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)
        settle(6_000) // longer than the logo ever shows
        assertEquals(false, logo())
        inject(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)
        settle()
        assertRunning()
        press(KeyEvent.KEYCODE_BACK) // and Back isn't stuck
        assertLeft()
    }

    @Test fun backIsOrdinaryWhenTheLogoEndedByItself() {
        settle(6_000)
        assertEquals(false, logo())
        assertRunning()
        press(KeyEvent.KEYCODE_BACK)
        assertLeft()
    }

    @Test fun okDownAndRightStillOnlySkipTheLogo() {
        for (key in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)) {
            scenario.close()
            start()
            press(key)
            settle()
            assertEquals("${KeyEvent.keyCodeToString(key)}: the logo is gone", false, logo())
            rule.onNodeWithText(t(R.string.tab_home)).assertIsFocused()
            assertRunning()
        }
    }
}
