package app.freesail.tv

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.freesail.tv.ui.FsColors
import app.freesail.tv.ui.FsType
import app.freesail.tv.ui.Sizing
import app.freesail.tv.ui.components.ButtonKind
import app.freesail.tv.ui.components.buttonStyle
import app.freesail.tv.ui.theme.FsMotion
import app.freesail.tv.ui.theme.FsRadius
import app.freesail.tv.ui.theme.FsRoles
import app.freesail.tv.ui.theme.FsSpace
import app.freesail.tv.ui.theme.FsTypeScale
import app.freesail.tv.ui.theme.PressAction
import app.freesail.tv.ui.theme.PressTracker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Design tokens, motion and press handling (roadmap PR 14). */
class DesignTokensTest {
    @After fun reset() = Sizing.update(960, 540)

    // ------------------------------------------------------------ tokens

    @Test fun scalesAreThePlansValues() {
        assertEquals(listOf(4, 8, 12, 16, 20, 24, 32, 48), FsSpace.scalePx)
        assertEquals(listOf(12, 16, 22, 28), FsRadius.scalePx)
        // A focused card grows from the card corner to the large one.
        assertEquals(FsRadius.LARGE, FsRadius.CARD + FsRadius.FOCUS_GROWTH)
    }

    @Test fun spacingFollowsTheSizingScale() {
        Sizing.update(960, 540)
        assertEquals(12.dp, FsSpace.md)
        Sizing.update(1280, 720)
        assertEquals(16.dp, FsSpace.md)
        assertEquals(48.dp, FsSpace.xxxl)
    }

    @Test fun rolesUseTodaysColours() {
        assertEquals(FsColors.Accent, FsRoles.primary)
        assertEquals(FsColors.Background, FsRoles.surface)
        assertEquals(FsColors.TextDim, FsRoles.onSurfaceVariant)
        assertEquals(FsColors.GlassBorder, FsRoles.outline)
        assertEquals(listOf(FsColors.Glass, FsColors.Control, FsColors.GlassFocused),
            listOf(FsRoles.surfaceContainerLow, FsRoles.surfaceContainer, FsRoles.surfaceContainerHigh))
        // Green and red only for working / broken (SPEC §7).
        assertEquals(FsColors.Working, FsRoles.working)
        assertEquals(FsColors.Broken, FsRoles.broken)
    }

    @Test fun darkSurfaceRampSeparatesCleanlyForTenFootViewing() {
        val ramp = listOf(
            FsColors.Background,
            FsColors.SurfaceContainerLow,
            FsColors.SurfaceContainer,
            FsColors.SurfaceContainerHigh,
            FsColors.SurfaceContainerHighest,
        )
        for (i in 0 until ramp.lastIndex) {
            val dL = cieLStar(ramp[i + 1]) - cieLStar(ramp[i])
            val ratio = contrastRatio(ramp[i], ramp[i + 1])
            assertTrue("Expected CIE dL* >= 5.0 at step $i, got $dL", dL >= 5.0)
            assertTrue("Expected contrast >= 1.11 at step $i, got $ratio", ratio >= 1.11)
        }
        // Translucent Chip matches SurfaceContainer's RGB.
        assertEquals(FsColors.SurfaceContainer.copy(alpha = FsColors.Chip.alpha), FsColors.Chip)
    }

    @Test fun foregroundTokensMeetWcagAAOnContainers() {
        val containers = listOf(
            FsColors.Background,
            FsColors.SurfaceContainerLow,
            FsColors.SurfaceContainer,
            FsColors.SurfaceContainerHigh,
        )
        val normalTextTokens = listOf(
            "Text" to FsColors.Text,
            "TextNav" to FsColors.TextNav,
            "TextDim" to FsColors.TextDim,
            "TextFaint" to FsColors.TextFaint,
            "Accent" to FsColors.Accent,
            "Working" to FsColors.Working,
        )
        for ((name, fg) in normalTextTokens) {
            for (bg in containers) {
                val ratio = contrastRatio(fg, bg)
                assertTrue("Expected $name contrast >= 4.5 on $bg, got $ratio", ratio >= 4.5)
            }
        }
        // Broken is used on Background, SurfaceContainerLow, SurfaceContainer, and BrokenContainer.
        for (bg in listOf(FsColors.Background, FsColors.SurfaceContainerLow, FsColors.SurfaceContainer, FsColors.BrokenContainer)) {
            val ratio = contrastRatio(FsColors.Broken, bg)
            assertTrue("Expected Broken contrast >= 4.5 on $bg, got $ratio", ratio >= 4.5)
        }
    }

    private fun linearChannel(c: Float): Double =
        if (c <= 0.04045f) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearChannel(color.red) +
            0.7152 * linearChannel(color.green) +
            0.0722 * linearChannel(color.blue)

    private fun contrastRatio(a: Color, b: Color): Double {
        val l1 = relativeLuminance(a)
        val l2 = relativeLuminance(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private fun cieLStar(color: Color): Double {
        val y = relativeLuminance(color)
        val threshold = Math.pow(6.0 / 29.0, 3.0)
        return if (y > threshold) 116.0 * Math.cbrt(y) - 16.0 else Math.pow(29.0 / 3.0, 3.0) * y
    }

    @Test fun theOldTypeNamesAreTheTypeScale() {
        assertEquals(FsTypeScale.Title, FsType.Title)
        assertEquals(FsTypeScale.Body, FsType.Body)
        assertEquals(FsTypeScale.LabelSmall, FsType.Small)
        assertTrue(FsTypeScale.Display.fontSize.value > FsTypeScale.Headline.fontSize.value)
        assertTrue(FsTypeScale.Headline.fontSize.value > FsTypeScale.Title.fontSize.value)
    }

    // ------------------------------------------------------------ motion

    @Test fun reducedMotionOnlyWhenAnimationsAreOff() {
        assertSame(FsMotion.Reduced, FsMotion.forAnimatorScale(0f))
        assertSame(FsMotion.Standard, FsMotion.forAnimatorScale(0.5f))
        assertSame(FsMotion.Standard, FsMotion.forAnimatorScale(1f))
        assertSame(FsMotion.Standard, FsMotion.forAnimatorScale(10f))
    }

    @Test fun springValues() {
        val m = FsMotion.Standard
        fun spring(s: Any?) = s as SpringSpec<*>
        assertEquals(0.9f, spring(m.spatialFast<Float>()).dampingRatio, 0f)
        assertEquals(1400f, spring(m.spatialFast<Float>()).stiffness, 0f)
        assertEquals(700f, spring(m.spatialDefault<Float>()).stiffness, 0f)
        assertEquals(300f, spring(m.spatialSlow<Float>()).stiffness, 0f)
        assertEquals(0.6f, spring(m.spatialBouncy<Float>()).dampingRatio, 0f)
        // Colour and alpha never overshoot.
        assertEquals(1f, spring(m.effectsFast<Float>()).dampingRatio, 0f)
        assertEquals(1f, spring(m.effectsDefault<Float>()).dampingRatio, 0f)
        assertEquals(FsMotion.MEDIUM_MS, (m.medium<Float>() as TweenSpec<*>).durationMillis)
    }

    @Test fun reducedMotionSnapsMovesAndKeepsAShortFade() {
        val m = FsMotion.Reduced
        assertTrue(m.spatialFast<Float>() is SnapSpec<*>)
        assertTrue(m.spatialBouncy<Float>() is SnapSpec<*>)
        assertTrue(m.long<Float>() is SnapSpec<*>)
        assertEquals(FsMotion.SHORT_MS, (m.effectsFast<Float>() as TweenSpec<*>).durationMillis)
    }

    @Test fun stagger() {
        val m = FsMotion.Standard
        assertEquals(listOf(0, 30, 60), (0..2).map(m::staggerMillis))
        assertEquals(240, m.staggerMillis(8))
        assertEquals(240, m.staggerMillis(50)) // capped at 8 items
        assertEquals(0, FsMotion.Reduced.staggerMillis(5))
    }

    // ------------------------------------------------------------ press

    @Test fun aClickIsKeyUpAfterThisItemsKeyDown() {
        val p = PressTracker()
        assertEquals(PressAction.Press, p.onKey(down = true, repeat = false))
        assertEquals(PressAction.Hold, p.onKey(down = true, repeat = true)) // held: repeats
        assertEquals(PressAction.Click, p.onKey(down = false, repeat = false))
        assertEquals(false, p.pressed)
    }

    @Test fun aStrayKeyUpDoesNothing() {
        // The press that opened this screen ends here: not a click.
        val p = PressTracker()
        assertEquals(PressAction.Ignore, p.onKey(down = false, repeat = false))
        // A key held down before focus arrived only sends repeats: no press.
        assertEquals(PressAction.Hold, p.onKey(down = true, repeat = true))
        assertEquals(PressAction.Ignore, p.onKey(down = false, repeat = false))
    }

    @Test fun focusLeavingCancelsThePress() {
        val p = PressTracker()
        p.onKey(down = true, repeat = false)
        p.cancel()
        assertEquals(PressAction.Ignore, p.onKey(down = false, repeat = false))
    }

    // ------------------------------------------------------------ buttons

    @Test fun buttonStyles() {
        val primary = buttonStyle(ButtonKind.Primary)
        assertEquals(FsColors.Accent, primary.colors.container)
        assertEquals(Color.White, primary.colors.focusedBorder) // blue on blue can't be seen
        assertEquals(FsColors.OnAccent, primary.text)
        assertEquals(FsColors.Accent, buttonStyle(ButtonKind.Tonal).colors.focusedBorder)
        assertEquals(Color.Transparent, buttonStyle(ButtonKind.Ghost).colors.container)
        assertEquals(FsColors.TextFaint, buttonStyle(ButtonKind.Primary, enabled = false).text)
        assertNotEquals(FsColors.Accent, buttonStyle(ButtonKind.Primary, enabled = false).colors.container)
    }

    @Test fun aToggleLooksPrimaryWhenOn() {
        assertEquals(buttonStyle(ButtonKind.Primary), buttonStyle(ButtonKind.Toggle, selected = true))
        assertEquals(buttonStyle(ButtonKind.Tonal), buttonStyle(ButtonKind.Toggle, selected = false))
    }
}
