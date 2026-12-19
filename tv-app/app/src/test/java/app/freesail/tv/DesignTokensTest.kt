package app.freesail.tv

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import app.freesail.tv.ui.tileColors
import app.freesail.tv.ui.toneColor
import app.freesail.tv.ui.toneIcon
import app.freesail.tv.util.Tone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
        // Trust roles mirror FsColors and stay isolated from report green/red.
        assertEquals(FsColors.TrustClean, FsRoles.trustClean)
        assertEquals(FsColors.TrustWarn, FsRoles.trustWarn)
        assertEquals(FsColors.TrustFlagged, FsRoles.trustFlagged)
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

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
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
