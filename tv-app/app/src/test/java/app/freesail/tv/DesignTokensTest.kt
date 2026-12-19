package app.freesail.tv

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.freesail.tv.ui.FsColors
import app.freesail.tv.ui.FsType
import app.freesail.tv.ui.FsTypography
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

    @Test fun theOldTypeNamesAreTheTypeScale() {
        assertEquals(FsType.Display, FsTypeScale.Display)
        assertEquals(FsType.Headline, FsTypeScale.Headline)
        assertEquals(FsType.Title, FsTypeScale.Title)
        assertEquals(FsType.SectionTitle, FsTypeScale.TitleSmall)
        assertEquals(FsType.Heading, FsTypeScale.Heading)
        assertEquals(FsType.Body, FsTypeScale.Body)
        assertEquals(FsType.Label, FsTypeScale.Label)
        assertEquals(FsType.Small, FsTypeScale.LabelSmall)
        assertEquals(FsType.Eyebrow, FsTypeScale.Eyebrow)
        assertTrue(FsTypeScale.Display.fontSize.value > FsTypeScale.Headline.fontSize.value)
        assertTrue(FsTypeScale.Headline.fontSize.value > FsTypeScale.Title.fontSize.value)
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
