package app.freesail.tv

import app.freesail.tv.ui.FocusKeeper
import app.freesail.tv.util.BackAction
import app.freesail.tv.util.backAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Focus on buttons that get replaced, and what Back does. */
class FocusAndBackTest {
    private val keeper = FocusKeeper()

    @Test fun focusComesBackWhenTheFocusedButtonIsReplaced() {
        keeper.onFocusChanged(true)
        keeper.onChanging()
        keeper.onFocusChanged(false) // the old button is gone
        assertTrue(keeper.takeRestore())
        assertFalse(keeper.takeRestore()) // once
    }

    @Test fun focusElsewhereIsLeftAlone() {
        keeper.onChanging()
        assertFalse(keeper.takeRestore())
        keeper.onFocusChanged(true)
        keeper.onFocusChanged(false) // the person moved away, then the download finished
        keeper.onChanging()
        assertFalse(keeper.takeRestore())
    }

    @Test fun aButtonThatStaysKeepsItsFocus() {
        keeper.onFocusChanged(true) // Uninstall, while Open becomes Update
        keeper.onChanging()
        assertFalse(keeper.takeRestore())
        keeper.onFocusChanged(false) // moving away later isn't undone
        assertFalse(keeper.takeRestore())
    }

    @Test fun twoChangesInARow() {
        keeper.onFocusChanged(true)
        keeper.onChanging()
        keeper.onFocusChanged(false)
        keeper.onChanging() // before focus was put back
        assertTrue(keeper.takeRestore())
    }

    @Test fun backClosesAnOpenPageFirst() {
        for (bar in listOf(true, false)) for (home in listOf(true, false)) {
            assertEquals(BackAction.ClosePage, backAction(pageOpen = true, topBarFocused = bar, onHome = home))
        }
    }

    @Test fun backGoesToTheTabThenHomeThenOut() {
        assertEquals(BackAction.FocusTab, backAction(pageOpen = false, topBarFocused = false, onHome = false))
        assertEquals(BackAction.GoHome, backAction(pageOpen = false, topBarFocused = true, onHome = false))
        assertEquals(BackAction.FocusTab, backAction(pageOpen = false, topBarFocused = false, onHome = true))
        assertEquals(BackAction.LeaveApp, backAction(pageOpen = false, topBarFocused = true, onHome = true))
    }
}
