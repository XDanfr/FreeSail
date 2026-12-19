package app.freesail.tv.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import app.freesail.tv.ui.px

/** How far an item rises while it appears, in design px. */
const val REVEAL_RISE_PX = 12

/** When the last item has fully appeared. */
const val REVEAL_END_MS = FsMotion.STAGGER_CAP * FsMotion.STAGGER_MS + FsMotion.MEDIUM_MS

/** How far the [index]th item has appeared (0..1), [elapsedMs] after the content arrived. */
fun FsMotion.revealFraction(elapsedMs: Float, index: Int): Float =
    if (reduced) 1f
    else FsMotion.Emphasized.transform(((elapsedMs - staggerMillis(index)) / FsMotion.MEDIUM_MS).coerceIn(0f, 1f))

/** Milliseconds since the content replaced its skeleton; null outside [FsReveal]. */
private val LocalRevealClock = staticCompositionLocalOf<Animatable<Float, AnimationVector1D>?> { null }

/**
 * Staggered appearance (plan §6.4 item 6): when [loading] ends, the items marked
 * [fsReveal] inside fade in and rise a little, one after the other.
 *
 * Only then: content shown at once from memory, the return from an app page, and
 * items scrolled into view later just appear. One clock drives the whole list
 * and is read while drawing, so nothing recomposes.
 */
@Composable
fun FsReveal(loading: Boolean, content: @Composable () -> Unit) {
    val clock = remember { Animatable(REVEAL_END_MS.toFloat()) }
    LaunchedEffect(loading) {
        if (loading) clock.snapTo(0f)
        else if (clock.value < REVEAL_END_MS) {
            clock.animateTo(REVEAL_END_MS.toFloat(), tween((REVEAL_END_MS - clock.value).toInt(), easing = LinearEasing))
        }
    }
    CompositionLocalProvider(LocalRevealClock provides clock, content = content)
}

/** The [index]th item of a list inside [FsReveal]. */
@Composable
fun Modifier.fsReveal(index: Int): Modifier {
    val clock = LocalRevealClock.current ?: return this
    val motion = LocalFsMotion.current
    val rise = REVEAL_RISE_PX.px
    return graphicsLayer {
        val shown = motion.revealFraction(clock.value, index)
        alpha = shown
        translationY = (1f - shown) * rise.toPx()
        // No offscreen buffer while fading: cheaper, and the focus glow outside the edge isn't cut off.
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}
