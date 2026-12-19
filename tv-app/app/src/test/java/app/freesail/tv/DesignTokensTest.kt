package app.freesail.tv

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.freesail.tv.ui.FsColors
import app.freesail.tv.ui.FsMotionTokens
import app.freesail.tv.ui.FsShapeTokens
import app.freesail.tv.ui.FsShapes
import app.freesail.tv.ui.FsSpacing
import app.freesail.tv.ui.FsSpacingTokens
import app.freesail.tv.ui.FsType
import app.freesail.tv.ui.Sizing
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Consolidated Material 3 Expressive design tokens and reduced-motion behavior. */
class DesignTokensTest {
    @After fun reset() = Sizing.update(960, 540)

    // ------------------------------------------------------------ spacing

    @Test fun spacingFollowsSizingScale() {
        Sizing.update(960, 540) // scale = 0.75
        assertEquals(3.dp, FsSpacing.Xxs)
        assertEquals(6.dp, FsSpacing.Xs)
        assertEquals(9.dp, FsSpacing.Sm)
        assertEquals(12.dp, FsSpacing.Md)
        assertEquals(18.dp, FsSpacing.Lg)
        assertEquals(24.dp, FsSpacing.Xl)
        assertEquals(36.dp, FsSpacing.Xxl)

        Sizing.update(1280, 720) // scale = 1.0
        val tokens = FsSpacingTokens()
        assertEquals(4.dp, FsSpacing.Xxs)
        assertEquals(16.dp, FsSpacing.Md)
        assertEquals(48.dp, FsSpacing.Xxl)
        assertEquals(56.dp, FsSpacing.ScreenHorizontal)
        assertEquals(FsSpacing.Md, tokens.md)
        assertEquals(FsSpacing.FocusSafePadding, tokens.focusSafePadding)
    }

    // ------------------------------------------------------------ shapes

    @Test fun shapesUsePillButtonsAndScaledCorners() {
        Sizing.update(1280, 720) // scale = 1.0
        val tokens = FsShapeTokens()
        assertEquals(RoundedCornerShape(50), FsShapes.Pill)
        assertEquals(RoundedCornerShape(50), FsShapes.Button)
        assertEquals(CornerSize(12.dp), FsShapes.Small.topStart)
        assertEquals(CornerSize(16.dp), FsShapes.Media.topStart)
        assertEquals(CornerSize(20.dp), FsShapes.Tile.topStart)
        assertEquals(CornerSize(24.dp), FsShapes.Card.topStart)
        assertEquals(CornerSize(28.dp), FsShapes.Hero.topStart)
        assertEquals(CornerSize(32.dp), FsShapes.Dialog.topStart)
        assertEquals(FsShapes.Card, tokens.card)
        assertEquals(FsShapes.Button, tokens.button)

        Sizing.update(960, 540) // scale = 0.75
        assertEquals(CornerSize(18.dp), FsShapes.Card.topStart)
    }

    // ------------------------------------------------------------ colors

    @Test fun tonalSurfacesAndSemanticColorsAreDistinct() {
        val surfaces = listOf(
            FsColors.SurfaceContainerLowest,
            FsColors.Background,
            FsColors.SurfaceContainerLow,
            FsColors.SurfaceContainer,
            FsColors.SurfaceContainerHigh,
            FsColors.SurfaceContainerHighest,
        )
        assertEquals(surfaces.size, surfaces.toSet().size)

        // Working / Broken are strictly reserved for report status (SPEC §7), distinct from Accent/Warning/Destructive.
        assertNotEquals(FsColors.Working, FsColors.Broken)
        assertNotEquals(FsColors.Working, FsColors.Accent)
        assertNotEquals(FsColors.Broken, FsColors.Destructive)
        assertNotEquals(FsColors.Broken, FsColors.Warning)
        assertNotEquals(FsColors.Accent, FsColors.OnAccent)
    }

    // ------------------------------------------------------------ typography

    @Test fun typographyScaleIsOrdered() {
        Sizing.update(1280, 720)
        assertTrue(FsType.Display.fontSize.value > FsType.Title.fontSize.value)
        assertTrue(FsType.Title.fontSize.value > FsType.SectionTitle.fontSize.value)
        assertTrue(FsType.SectionTitle.fontSize.value > FsType.Heading.fontSize.value)
        assertTrue(FsType.Heading.fontSize.value > FsType.CardTitle.fontSize.value)
        assertTrue(FsType.CardTitle.fontSize.value >= FsType.Body.fontSize.value)
        assertTrue(FsType.Body.fontSize.value > FsType.Small.fontSize.value)
    }

    // ------------------------------------------------------------ motion & reduced motion

    @Test fun reducedMotionOnlyWhenAnimatorScaleIsZero() {
        assertSame(FsMotionTokens.Reduced, FsMotionTokens.forAnimatorScale(0f))
        assertTrue(FsMotionTokens.Reduced.reduced)
        assertSame(FsMotionTokens.Standard, FsMotionTokens.forAnimatorScale(0.5f))
        assertSame(FsMotionTokens.Standard, FsMotionTokens.forAnimatorScale(1f))
        assertSame(FsMotionTokens.Standard, FsMotionTokens.forAnimatorScale(10f))
        assertFalse(FsMotionTokens.Standard.reduced)
    }

    @Test fun standardMotionSpringAndTweenValues() {
        val m = FsMotionTokens.Standard
        fun spring(s: Any?) = s as SpringSpec<*>

        assertEquals(0.78f, spring(m.focusSpatial<Float>()).dampingRatio, 0f)
        assertEquals(450f, spring(m.focusSpatial<Float>()).stiffness, 0f)
        assertEquals(0.82f, spring(m.spatial<Float>()).dampingRatio, 0f)
        assertEquals(360f, spring(m.spatial<Float>()).stiffness, 0f)
        assertEquals(0.82f, spring(m.pillSpring()).dampingRatio, 0f)
        assertEquals(460f, spring(m.pillSpring()).stiffness, 0f)

        // Color and alpha effects never overshoot.
        assertEquals(Spring.DampingRatioNoBouncy, spring(m.effects<Float>()).dampingRatio, 0f)
        assertEquals(500f, spring(m.effects<Float>()).stiffness, 0f)

        assertEquals(160, (m.fastEffects<Float>() as TweenSpec<*>).durationMillis)
        assertEquals(180, (m.screenEnter<Float>() as TweenSpec<*>).durationMillis)
        assertEquals(130, (m.screenExit<Float>() as TweenSpec<*>).durationMillis)
        assertEquals(180, (m.focusGlowEnter() as TweenSpec<*>).durationMillis)
        assertEquals(260, (m.focusGlowExit() as TweenSpec<*>).durationMillis)
    }

    @Test fun reducedMotionSnapsSpatialAndUsesShortFadeForEffects() {
        val m = FsMotionTokens.Reduced
        assertTrue(m.focusSpatial<Float>() is SnapSpec<*>)
        assertTrue(m.spatial<Float>() is SnapSpec<*>)
        assertTrue(m.pillSpring() is SnapSpec<Dp>)
        assertTrue(m.screenEnter<Float>() is SnapSpec<*>)
        assertTrue(m.screenExit<Float>() is SnapSpec<*>)
        assertTrue(m.focusGlowEnter() is SnapSpec<*>)
        assertTrue(m.focusGlowExit() is SnapSpec<*>)

        assertEquals(FsMotionTokens.SHORT_MS, (m.effects<Float>() as TweenSpec<*>).durationMillis)
        assertEquals(FsMotionTokens.SHORT_MS, (m.fastEffects<Float>() as TweenSpec<*>).durationMillis)
    }

    @Test fun staggerCapsAtEightAndDisablesWhenReduced() {
        val m = FsMotionTokens.Standard
        assertEquals(listOf(0, 30, 60), (0..2).map(m::staggerMillis))
        assertEquals(240, m.staggerMillis(8))
        assertEquals(240, m.staggerMillis(50))
        assertEquals(0, FsMotionTokens.Reduced.staggerMillis(5))
    }
}
