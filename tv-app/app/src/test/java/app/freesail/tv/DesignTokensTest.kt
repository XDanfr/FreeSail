package app.freesail.tv

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.freesail.tv.ui.FsColors
import app.freesail.tv.ui.FsMotion as UiFsMotion
import app.freesail.tv.ui.FsMotionTokens
import app.freesail.tv.ui.FsShapeTokens
import app.freesail.tv.ui.FsShapes
import app.freesail.tv.ui.FsSpacing
import app.freesail.tv.ui.FsSpacingTokens
import app.freesail.tv.ui.FsType
import app.freesail.tv.ui.FsTypography
import app.freesail.tv.ui.Sizing
import app.freesail.tv.ui.Tab
import app.freesail.tv.ui.m3ColorScheme
import app.freesail.tv.ui.m3Shapes
import app.freesail.tv.ui.m3Typography
import app.freesail.tv.ui.px
import app.freesail.tv.ui.tileColors
import app.freesail.tv.ui.toneColor
import app.freesail.tv.ui.toneIcon
import app.freesail.tv.ui.tvColorScheme
import app.freesail.tv.ui.tvShapes
import app.freesail.tv.ui.tvTypography
import app.freesail.tv.util.Tone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
        assertEquals(64.dp, FsSpacing.ScreenHorizontal)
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

    @Test fun focusSafePaddingIsWideEnoughForGlowAndScales() {
        val tokens = FsSpacingTokens()
        Sizing.update(960, 540)
        assertEquals(15.dp, FsSpacing.FocusSafePadding)
        assertEquals(FsSpacing.FocusSafePadding, tokens.focusSafePadding)
        Sizing.update(1280, 720)
        assertEquals(20.dp, FsSpacing.FocusSafePadding)
        assertEquals(FsSpacing.FocusSafePadding, tokens.focusSafePadding)
        Sizing.update(1920, 1080)
        assertEquals(30.dp, FsSpacing.FocusSafePadding)
        assertEquals(FsSpacing.FocusSafePadding, tokens.focusSafePadding)
    }

    @Test fun trustTokensAreIsolatedFromReportColoursAndMeetContrast() {
        val trustTokens = listOf(FsColors.TrustClean, FsColors.TrustWarn, FsColors.TrustFlagged)
        assertEquals(3, trustTokens.toSet().size)
        for (token in trustTokens) {
            assertNotEquals(FsColors.Working, token)
            assertNotEquals(FsColors.Broken, token)
            assertNotEquals(FsColors.Accent, token)
            assertTrue("Contrast against SurfaceContainer must be >= 4.5:1", contrastRatio(token, FsColors.SurfaceContainer) >= 4.5)
        }

        assertEquals(FsColors.TrustClean, toneColor(Tone.Good))
        assertEquals(FsColors.TrustWarn, toneColor(Tone.Warn))
        assertEquals(FsColors.TrustFlagged, toneColor(Tone.Bad))
        assertEquals(FsColors.TextDim, toneColor(Tone.Neutral))
        for (tone in Tone.entries) {
            assertNotEquals(FsColors.Working, toneColor(tone))
            assertNotEquals(FsColors.Broken, toneColor(tone))
            assertNotEquals(FsColors.Accent, toneColor(tone))
        }

        assertEquals(Icons.Rounded.VerifiedUser, toneIcon(Tone.Good))
        assertEquals(Icons.Rounded.WarningAmber, toneIcon(Tone.Warn))
        assertEquals(Icons.Rounded.GppBad, toneIcon(Tone.Bad))
        assertNull(toneIcon(Tone.Neutral))
    }

    @Test fun tilePaletteExcludesReportColoursAndRedGreenHues() {
        assertTrue(FsColors.TilePalette.isNotEmpty())
        for ((bg, fg) in FsColors.TilePalette) {
            assertNotEquals(FsColors.Working, bg)
            assertNotEquals(FsColors.Broken, bg)
            assertNotEquals(FsColors.Working, fg)
            assertNotEquals(FsColors.Broken, fg)
            val hue = hueDegrees(bg)
            assertFalse("Tile swatch should not use red hue ($hue°)", hue <= 30f || hue >= 330f)
            assertFalse("Tile swatch should not use green/teal hue ($hue°)", hue in 80f..175f)
        }
        for (name in listOf("FreeSail", "Kodi", "SmartTube", "VLC", "Jellyfin", "Stremio")) {
            assertTrue(tileColors(name) in FsColors.TilePalette)
        }
    }

    private fun hueDegrees(c: Color): Float {
        val max = maxOf(c.red, c.green, c.blue)
        val min = minOf(c.red, c.green, c.blue)
        val delta = max - min
        if (delta == 0f) return 0f
        val h = when (max) {
            c.red -> ((c.green - c.blue) / delta) % 6f
            c.green -> ((c.blue - c.red) / delta) + 2f
            else -> ((c.red - c.green) / delta) + 4f
        } * 60f
        return if (h < 0f) h + 360f else h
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

    @Test fun allTypeTokensMeet12spFloorAtStandardScale() {
        Sizing.update(960, 540) // Sizing.STANDARD = 0.75f
        val minSp = FsType.MIN_SIZE_PX * Sizing.STANDARD // 12.0sp

        val fsTypeTokens = listOf(
            "DisplayLarge" to FsType.DisplayLarge,
            "Display" to FsType.Display,
            "Headline" to FsType.Headline,
            "Title" to FsType.Title,
            "Subhead" to FsType.Subhead,
            "SectionTitle" to FsType.SectionTitle,
            "Heading" to FsType.Heading,
            "CardTitle" to FsType.CardTitle,
            "Body" to FsType.Body,
            "Label" to FsType.Label,
            "Button" to FsType.Button,
            "Small" to FsType.Small,
            "Eyebrow" to FsType.Eyebrow,
            "Code" to FsType.Code,
        )
        fsTypeTokens.forEach { (name, style) ->
            assertTrue("FsType.$name (${style.fontSize.value}sp) is below ${minSp}sp floor", style.fontSize.value >= minSp)
        }

        val typo = FsTypography
        val typographySlots = listOf(
            "displayLarge" to typo.displayLarge,
            "displayMedium" to typo.displayMedium,
            "displaySmall" to typo.displaySmall,
            "headlineLarge" to typo.headlineLarge,
            "headlineMedium" to typo.headlineMedium,
            "headlineSmall" to typo.headlineSmall,
            "titleLarge" to typo.titleLarge,
            "titleMedium" to typo.titleMedium,
            "titleSmall" to typo.titleSmall,
            "bodyLarge" to typo.bodyLarge,
            "bodyMedium" to typo.bodyMedium,
            "bodySmall" to typo.bodySmall,
            "labelLarge" to typo.labelLarge,
            "labelMedium" to typo.labelMedium,
            "labelSmall" to typo.labelSmall,
        )
        typographySlots.forEach { (name, style) ->
            assertTrue("FsTypography.$name (${style.fontSize.value}sp) is below ${minSp}sp floor", style.fontSize.value >= minSp)
        }

        // Verify FsTypography stays backed by FsType without diverging sizes.
        assertEquals(FsType.DisplayLarge.fontSize, typo.displayLarge.fontSize)
        assertEquals(FsType.Display.fontSize, typo.displayMedium.fontSize)
        assertEquals(FsType.Headline.fontSize, typo.displaySmall.fontSize)
        assertEquals(FsType.Title.fontSize, typo.headlineLarge.fontSize)
        assertEquals(FsType.Subhead.fontSize, typo.headlineMedium.fontSize)
        assertEquals(FsType.SectionTitle.fontSize, typo.headlineSmall.fontSize)
        assertEquals(FsType.Heading.fontSize, typo.titleLarge.fontSize)
        assertEquals(FsType.CardTitle.fontSize, typo.titleMedium.fontSize)
        assertEquals(FsType.Label.fontSize, typo.titleSmall.fontSize)
        assertEquals(FsType.Body.fontSize, typo.bodyLarge.fontSize)
        assertEquals(FsType.Body.fontSize, typo.bodyMedium.fontSize)
        assertEquals(FsType.Small.fontSize, typo.bodySmall.fontSize)
        assertEquals(FsType.Label.fontSize, typo.labelLarge.fontSize)
        assertEquals(FsType.Button.fontSize, typo.labelMedium.fontSize)
        assertEquals(FsType.Small.fontSize, typo.labelSmall.fontSize)

        // Verify clean step hierarchy above the 12sp floor.
        assertEquals(minSp, FsType.Small.fontSize.value, 0.001f)
        assertEquals(minSp, FsType.Eyebrow.fontSize.value, 0.001f)
        assertEquals(minSp, FsType.Button.fontSize.value, 0.001f)
        assertTrue(FsType.CardTitle.fontSize.value > FsType.Body.fontSize.value)
        assertTrue(FsType.CardTitle.fontSize.value > FsType.Label.fontSize.value)
        assertTrue(FsType.Body.fontSize.value > FsType.Small.fontSize.value)
        assertTrue(FsType.Label.fontSize.value > FsType.Small.fontSize.value)
        assertTrue(FsType.Heading.fontSize.value > FsType.CardTitle.fontSize.value)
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
        assertEquals(0.82f, spring(m.screenEnter<Int>()).dampingRatio, 0f)
        assertEquals(460f, spring(m.screenEnter<Int>()).stiffness, 0f)
        assertEquals(0.82f, spring(m.screenExit<Int>()).dampingRatio, 0f)
        assertEquals(460f, spring(m.screenExit<Int>()).stiffness, 0f)

        // Color and alpha effects never overshoot.
        assertEquals(Spring.DampingRatioNoBouncy, spring(m.effects<Float>()).dampingRatio, 0f)
        assertEquals(500f, spring(m.effects<Float>()).stiffness, 0f)

        assertEquals(160, (m.fastEffects<Float>() as TweenSpec<*>).durationMillis)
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
        assertEquals(240, m.staggerMillis(50)) // capped at 8 items
        assertEquals(0, FsMotionTokens.Reduced.staggerMillis(5))
    }

    @Test fun screenSlideMotionUsesSpringsAlignedWithPillSpring() {
        val pill = UiFsMotion.pillSpring() as SpringSpec<*>
        val enter = UiFsMotion.screenEnter<Int>() as SpringSpec<*>
        val exit = UiFsMotion.screenExit<Int>() as SpringSpec<*>
        val effects = UiFsMotion.effects<Float>() as SpringSpec<*>

        assertEquals(0.82f, pill.dampingRatio, 0f)
        assertEquals(pill.dampingRatio, enter.dampingRatio, 0f)
        assertEquals(pill.stiffness, enter.stiffness, 0f)
        assertEquals(pill.dampingRatio, exit.dampingRatio, 0f)
        assertEquals(pill.stiffness, exit.stiffness, 0f)
        assertEquals(Spring.DampingRatioNoBouncy, effects.dampingRatio, 0f)
    }

    // ------------------------------------------------------------ screen insets

    @Test fun screenInsetsAreZeroForImmersiveHomeAndPaddedOtherwise() {
        Sizing.update(1280, 720)

        val home = screenInsets(route = null, activeTab = Tab.Home)
        assertEquals(0.px, home.top)
        assertEquals(0.px, home.side)

        val expectedTop = FsSpacing.ScreenTop + 60.px + FsSpacing.TopBarGap
        val expectedSide = FsSpacing.ScreenHorizontal
        assertEquals(120.dp, expectedTop)
        assertEquals(64.dp, expectedSide)

        for (tab in listOf(Tab.Apps, Tab.Charts, Tab.MyApps)) {
            val insets = screenInsets(route = null, activeTab = tab)
            assertEquals(expectedTop, insets.top)
            assertEquals(expectedSide, insets.side)
        }

        val routes = listOf(
            Route.App("sample-app"),
            Route.Search,
            Route.Code,
            Route.Setup,
            Route.Post,
            Route.Settings,
        )
        for (route in routes) {
            val insets = screenInsets(route = route, activeTab = Tab.Home)
            assertEquals(expectedTop, insets.top)
            assertEquals(expectedSide, insets.side)
        }
    }

    // ------------------------------------------------------------ M3 / TV theme parity

    @Test fun m3AndTvColorSchemesMatchAcrossSharedRoles() {
        val m3 = m3ColorScheme()
        val tv = tvColorScheme()

        assertEquals(FsColors.SecondaryContainer, m3.secondaryContainer)
        assertEquals(FsColors.OnSecondaryContainer, m3.onSecondaryContainer)
        assertEquals(FsColors.Text, m3.inverseSurface)
        assertEquals(FsColors.Background, m3.inverseOnSurface)

        assertEquals(tv.primary, m3.primary)
        assertEquals(tv.onPrimary, m3.onPrimary)
        assertEquals(tv.primaryContainer, m3.primaryContainer)
        assertEquals(tv.onPrimaryContainer, m3.onPrimaryContainer)
        assertEquals(tv.secondary, m3.secondary)
        assertEquals(tv.onSecondary, m3.onSecondary)
        assertEquals(tv.secondaryContainer, m3.secondaryContainer)
        assertEquals(tv.onSecondaryContainer, m3.onSecondaryContainer)
        assertEquals(tv.tertiary, m3.tertiary)
        assertEquals(tv.onTertiary, m3.onTertiary)
        assertEquals(tv.tertiaryContainer, m3.tertiaryContainer)
        assertEquals(tv.onTertiaryContainer, m3.onTertiaryContainer)
        assertEquals(tv.background, m3.background)
        assertEquals(tv.onBackground, m3.onBackground)
        assertEquals(tv.surface, m3.surface)
        assertEquals(tv.onSurface, m3.onSurface)
        assertEquals(tv.surfaceVariant, m3.surfaceVariant)
        assertEquals(tv.onSurfaceVariant, m3.onSurfaceVariant)
        assertEquals(tv.inverseSurface, m3.inverseSurface)
        assertEquals(tv.inverseOnSurface, m3.inverseOnSurface)
        assertEquals(tv.error, m3.error)
        assertEquals(tv.onError, m3.onError)
        assertEquals(tv.errorContainer, m3.errorContainer)
        assertEquals(tv.onErrorContainer, m3.onErrorContainer)
        assertEquals(tv.border, m3.outline)
        assertEquals(tv.borderVariant, m3.outlineVariant)
        assertEquals(tv.scrim, m3.scrim)
    }

    @Test fun m3AndTvShapesMatchAcrossScreenScales() {
        fun assertShapesMatch() {
            val m3 = m3Shapes()
            val tv = tvShapes()
            assertEquals(tv.extraSmall, m3.extraSmall)
            assertEquals(tv.small, m3.small)
            assertEquals(tv.medium, m3.medium)
            assertEquals(tv.large, m3.large)
            assertEquals(tv.extraLarge, m3.extraLarge)
        }

        Sizing.update(960, 540)
        assertShapesMatch()
        val shapes960 = m3Shapes()

        Sizing.update(1280, 720)
        assertShapesMatch()
        val shapes1280 = m3Shapes()

        assertNotEquals(shapes960.large, shapes1280.large)
    }

    @Test fun m3AndTvTypographyMatchAcrossScreenScales() {
        fun assertTypographyMatch() {
            val m3 = m3Typography()
            val tv = tvTypography()
            assertEquals(tv.displayLarge, m3.displayLarge)
            assertEquals(tv.displayMedium, m3.displayMedium)
            assertEquals(tv.displaySmall, m3.displaySmall)
            assertEquals(tv.headlineLarge, m3.headlineLarge)
            assertEquals(tv.headlineMedium, m3.headlineMedium)
            assertEquals(tv.headlineSmall, m3.headlineSmall)
            assertEquals(tv.titleLarge, m3.titleLarge)
            assertEquals(tv.titleMedium, m3.titleMedium)
            assertEquals(tv.titleSmall, m3.titleSmall)
            assertEquals(tv.bodyLarge, m3.bodyLarge)
            assertEquals(tv.bodyMedium, m3.bodyMedium)
            assertEquals(tv.bodySmall, m3.bodySmall)
            assertEquals(tv.labelLarge, m3.labelLarge)
            assertEquals(tv.labelMedium, m3.labelMedium)
            assertEquals(tv.labelSmall, m3.labelSmall)
        }

        Sizing.update(960, 540)
        assertTypographyMatch()
        assertEquals(48.sp, m3Typography().displayLarge.fontSize)

        Sizing.update(1280, 720)
        assertTypographyMatch()
        assertEquals(64.sp, m3Typography().displayLarge.fontSize)
    }
}
