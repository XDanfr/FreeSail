package app.freesail.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * Remembers whether focus was on a group of buttons when they were replaced
 * (Install -> Downloading -> Open), so it can be put back there, and only then.
 */
class FocusKeeper {
    private var focused = false
    private var restore = false

    fun onFocusChanged(hasFocus: Boolean) { focused = hasFocus }

    /** The buttons are about to change. Asked again before [takeRestore], the first answer stands. */
    fun onChanging() { if (focused) restore = true }

    /** After the change: true, once, if the focused button went away. */
    fun takeRestore(): Boolean = (restore && !focused).also { restore = false }
}

/**
 * For the row around buttons that change with [state]: when the focused one is
 * replaced, focus moves to [target] (the new main button) instead of jumping to
 * the top bar. Focus anywhere else on the page is left alone.
 */
@Composable
fun Modifier.keepFocus(state: Any?, target: FocusRequester): Modifier {
    val keeper = remember { FocusKeeper() }
    // Runs while composing, before the old button is removed and focus with it.
    remember(state) { keeper.onChanging() }
    LaunchedEffect(state) {
        withFrameNanos {} // the new button is in place, and the old one's focus loss has been reported
        if (keeper.takeRestore()) runCatching { target.requestFocus() }
    }
    return onFocusChanged { keeper.onFocusChanged(it.hasFocus) }
}
