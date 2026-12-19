package app.freesail.tv

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.test.junit4.createComposeRule
import app.freesail.tv.ui.components.FsButton
import app.freesail.tv.ui.keepFocus
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The app page's button row: Install becomes Open while focus is on it, or somewhere else. */
class KeepFocusTest {
    @get:Rule val rule = createComposeRule()
    private var installed by mutableStateOf(false)
    private var focused = ""
    private val main = FocusRequester()
    private val like = FocusRequester()

    @Composable
    private fun Button(name: String, focus: FocusRequester) =
        FsButton(name, {}, Modifier.focusRequester(focus).onFocusChanged { if (it.isFocused) focused = name })

    @Before fun show() = rule.setContent {
        Row {
            Button("Tab", remember { FocusRequester() })
            Row(Modifier.keepFocus(installed, main)) { if (installed) Button("Open", main) else Button("Install", main) }
            Button("Like", like)
        }
    }

    private fun focus(target: FocusRequester, name: String) {
        rule.runOnIdle { target.requestFocus() }
        rule.runOnIdle { assertEquals(name, focused) }
        installed = true
        rule.waitForIdle()
    }

    @Test fun focusFollowsTheReplacedButton() {
        focus(main, "Install")
        assertEquals("Open", focused)
    }

    @Test fun focusElsewhereStays() {
        focus(like, "Like")
        assertEquals("Like", focused)
    }
}
