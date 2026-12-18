package app.freesail.tv.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch

/** Focus and press values (plan §6.4 item 1). */
object FsFocus {
    const val SCALE = 1.05f
    const val PRESSED_SCALE = 0.96f
    /** Unfocused items in a focus group while one of them has focus. */
    const val DIM_ALPHA = 0.85f
}

/** What a select-key event means for a pressable item. */
enum class PressAction { Press, Hold, Click, Ignore }

/**
 * Select-button handling for one item. TV remotes send key-down and key-up for
 * OK, so a click is a key-up after this item's own key-down. A key-up whose
 * key-down went elsewhere (say, the press that opened this screen) does nothing.
 */
class PressTracker {
    var pressed: Boolean = false
        private set

    fun onKey(down: Boolean, repeat: Boolean): PressAction = when {
        down && !pressed && !repeat -> { pressed = true; PressAction.Press }
        down -> PressAction.Hold
        pressed -> { pressed = false; PressAction.Click }
        else -> PressAction.Ignore
    }

    /** Focus moved away mid-press: no click. */
    fun cancel() { pressed = false }

    companion object {
        fun isSelect(key: Key) = key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter
    }
}

/**
 * Items that dim slightly while a sibling has focus (a row of tabs, chips or
 * cards). Wrap the row in [FsFocusGroup].
 */
@Stable
class FocusGroupState {
    var focusedCount by mutableIntStateOf(0)
        internal set
    val anyFocused: Boolean get() = focusedCount > 0
}

val LocalFocusGroup = staticCompositionLocalOf<FocusGroupState?> { null }

@Composable
fun FsFocusGroup(content: @Composable () -> Unit) {
    val group = remember { FocusGroupState() }
    CompositionLocalProvider(LocalFocusGroup provides group, content = content)
}

/**
 * Focus and press state for one item, with its animations. Values are read in
 * draw and graphicsLayer lambdas, so animating doesn't recompose anything.
 */
@Stable
class FsInteraction internal constructor(internal val group: FocusGroupState?) {
    var focused by mutableStateOf(false)
        internal set
    var pressed by mutableStateOf(false)
        internal set
    internal val tracker = PressTracker()

    /** 0..1, spatialFast: the focus scale (may overshoot). */
    val lift = Animatable(0f)
    /** 0..1, effectsFast: focus colour, edge and glow (never overshoots). */
    val edge = Animatable(0f)
    /** 0..1, spatialDefault: the corner growth. */
    val corner = Animatable(0f)
    /** 0..1, spatialFast: the press squash. */
    val press = Animatable(0f)
    /** Alpha, effectsFast: dimmed while a sibling in the group has focus. */
    val dim = Animatable(1f)

    internal fun onFocus(now: Boolean) {
        if (now == focused) return
        focused = now
        group?.let { it.focusedCount = (it.focusedCount + if (now) 1 else -1).coerceAtLeast(0) }
        if (!now) { tracker.cancel(); pressed = false }
    }
}

@Composable
fun rememberFsInteraction(): FsInteraction {
    val motion = LocalFsMotion.current
    val group = LocalFocusGroup.current
    val state = remember(group) { FsInteraction(group) }
    LaunchedEffect(state.focused, motion) {
        val target = if (state.focused) 1f else 0f
        launch { state.lift.animateTo(target, motion.spatialFast()) }
        launch { state.edge.animateTo(target, motion.effectsFast()) }
        launch { state.corner.animateTo(target, motion.spatialDefault()) }
    }
    LaunchedEffect(state.pressed, motion) { state.press.animateTo(if (state.pressed) 1f else 0f, motion.spatialFast()) }
    val dimmed = group != null && group.anyFocused && !state.focused
    LaunchedEffect(dimmed, motion) { state.dim.animateTo(if (dimmed) FsFocus.DIM_ALPHA else 1f, motion.effectsFast()) }
    return state
}

/**
 * Makes an item focusable with the FreeSail focus behaviour: it grows to
 * [focusedScale] (1.0 for full-width rows), squashes while pressed, and dims
 * while a sibling in its [FsFocusGroup] has focus. Draw the focus colour, edge
 * and corner from [FsInteraction.edge] and [FsInteraction.corner] (FsSurface does).
 */
fun Modifier.fsFocusable(state: FsInteraction, focusedScale: Float = FsFocus.SCALE): Modifier = this
    .graphicsLayer {
        val lift = 1f + (focusedScale - 1f) * state.lift.value
        val squash = 1f + (FsFocus.PRESSED_SCALE - 1f) * state.press.value
        scaleX = lift * squash
        scaleY = lift * squash
        alpha = state.dim.value
    }
    .onFocusChanged { state.onFocus(it.isFocused) }
    .focusable()

/**
 * OK / Enter on the remote: squash on key-down, [onClick] on key-up (see
 * [PressTracker]). Listens to key events, not touch. Screen readers get a button
 * with a click action.
 *
 * Put it before [fsFocusable] in the chain: key events only reach handlers
 * that sit outside the focus target.
 */
fun Modifier.fsPressable(state: FsInteraction, enabled: Boolean = true, onClick: () -> Unit): Modifier = this
    .semantics {
        role = Role.Button
        onClick { if (enabled) onClick(); enabled }
        if (!enabled) disabled()
    }
    .onPreviewKeyEvent { e ->
        if (!PressTracker.isSelect(e.key)) return@onPreviewKeyEvent false
        val down = when (e.type) { KeyEventType.KeyDown -> true; KeyEventType.KeyUp -> false; else -> return@onPreviewKeyEvent false }
        when (state.tracker.onKey(down, repeat = down && e.nativeKeyEvent.repeatCount > 0)) {
            PressAction.Press -> { state.pressed = true; true }
            PressAction.Hold -> true
            PressAction.Click -> { state.pressed = false; if (enabled) onClick(); true }
            PressAction.Ignore -> false
        }
    }
