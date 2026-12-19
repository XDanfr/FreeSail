package app.freesail.tv

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.freesail.tv.ui.FsColors
import app.freesail.tv.ui.FsExtendedTypography
import app.freesail.tv.ui.FsTypography
import app.freesail.tv.ui.Inter
import app.freesail.tv.ui.Sizing
import app.freesail.tv.ui.SpaceGrotesk
import app.freesail.tv.ui.components.ButtonKind
import app.freesail.tv.ui.components.buttonStyle
import app.freesail.tv.ui.theme.FsMotion
import app.freesail.tv.ui.theme.FsRadius
import app.freesail.tv.ui.theme.FsRoles
import app.freesail.tv.ui.theme.FsSpace
import app.freesail.tv.ui.theme.PressAction
import app.freesail.tv.ui.theme.PressTracker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    @Test fun fsTypographyDefinesAll15Material3Slots() {
        Sizing.update(1280, 720)
        val t = FsTypography
        val displayAndHeadline = listOf(
            t.displayLarge, t.displayMedium, t.displaySmall,
            t.headlineLarge, t.headlineMedium, t.headlineSmall,
        )
        val titleBodyLabel = listOf(
            t.titleLarge, t.titleMedium, t.titleSmall,
            t.bodyLarge, t.bodyMedium, t.bodySmall,
            t.labelLarge, t.labelMedium, t.labelSmall,
        )
        assertEquals(15, displayAndHeadline.size + titleBodyLabel.size)
        displayAndHeadline.forEach { assertEquals(SpaceGrotesk, it.fontFamily) }
        titleBodyLabel.forEach { assertEquals(Inter, it.fontFamily) }

        // Monotonic hierarchy within each Material 3 role family.
        assertTrue(t.displayLarge.fontSize.value > t.displayMedium.fontSize.value)
        assertTrue(t.displayMedium.fontSize.value > t.displaySmall.fontSize.value)
        assertTrue(t.displaySmall.fontSize.value > t.headlineLarge.fontSize.value)
        assertTrue(t.headlineLarge.fontSize.value > t.headlineMedium.fontSize.value)
        assertTrue(t.headlineMedium.fontSize.value > t.headlineSmall.fontSize.value)
        assertTrue(t.titleLarge.fontSize.value > t.titleMedium.fontSize.value)
        assertTrue(t.titleMedium.fontSize.value > t.titleSmall.fontSize.value)
        assertTrue(t.bodyLarge.fontSize.value > t.bodyMedium.fontSize.value)
        assertTrue(t.bodyMedium.fontSize.value > t.bodySmall.fontSize.value)
        assertTrue(t.labelLarge.fontSize.value > t.labelMedium.fontSize.value)
        assertTrue(t.labelMedium.fontSize.value > t.labelSmall.fontSize.value)
    }

    @Test fun extendedTypographyCoversSpecializedTvRoles() {
        Sizing.update(1280, 720)
        val ext = FsExtendedTypography()
        assertEquals(Inter, ext.eyebrow.fontFamily)
        assertEquals(FsColors.Accent, ext.eyebrow.color)
        assertEquals(0.08.em, ext.eyebrow.letterSpacing)

        assertEquals(SpaceGrotesk, ext.pairingCode.fontFamily)
        assertEquals(0.18.em, ext.pairingCode.letterSpacing)

        assertEquals(SpaceGrotesk, ext.leaderboardStat.fontFamily)
        assertEquals(76f, ext.leaderboardStat.fontSize.value, 0.001f)
        assertTrue(ext.leaderboardStat.fontSize.value > FsTypography.displayLarge.fontSize.value)

        val tab = ext.tabular(FsTypography.labelMedium)
        assertEquals("tnum", tab.fontFeatureSettings)
        assertEquals(FsTypography.labelMedium.fontSize, tab.fontSize)
    }

    @Test fun typographyFollowsDynamicSizingScale() {
        val ext = FsExtendedTypography()
        Sizing.update(960, 540)
        assertEquals(64f * 0.75f, FsTypography.displayLarge.fontSize.value, 0.001f)
        assertEquals(16f * 0.75f, FsTypography.bodyLarge.fontSize.value, 0.001f)
        assertEquals(76f * 0.75f, ext.leaderboardStat.fontSize.value, 0.001f)
        assertEquals(34f * 0.75f, ext.pairingCode.fontSize.value, 0.001f)

        Sizing.update(1280, 720)
        assertEquals(64f, FsTypography.displayLarge.fontSize.value, 0.001f)
        assertEquals(16f, FsTypography.bodyLarge.fontSize.value, 0.001f)
        assertEquals(76f, ext.leaderboardStat.fontSize.value, 0.001f)
        assertEquals(34f, ext.pairingCode.fontSize.value, 0.001f)
    }

    /** Guard: all UI files outside Theme.kt must use MaterialTheme.typography or FsTheme.typography. */
    @Test fun noInlineFontHelpersOutsideTheme() {
        val uiDir = File("src/main/java/app/freesail/tv/ui")
        assertTrue("run from the app module", uiDir.isDirectory)
        val forbiddenLine = Regex("""\b(inter|grotesk)\(|\bFsType\b|\bFsTypeScale\b""")
        val forbiddenTextStyle = Regex("""TextStyle\s*\([^)]*fontFamily\s*=""", setOf(RegexOption.DOT_MATCHES_ALL))
        val violations = uiDir.walk()
            .filter { it.extension == "kt" && it.name != "Theme.kt" }
            .flatMap { f ->
                val rel = f.relativeTo(uiDir).path
                val lines = f.readLines()
                val lineHits = lines.withIndex()
                    .filter { (_, line) ->
                        val trimmed = line.trim()
                        !trimmed.startsWith("//") && !trimmed.startsWith("*") && forbiddenLine.containsMatchIn(line)
                    }
                    .map { (i, line) -> "$rel:${i + 1}: forbidden inline typography helper: ${line.trim()}" }
                val text = f.readText()
                val textStyleHits = forbiddenTextStyle.findAll(text).map { m ->
                    val lineNum = text.substring(0, m.range.first).count { it == '\n' } + 1
                    "$rel:$lineNum: forbidden TextStyle(fontFamily = ...)"
                }.toList()
                lineHits + textStyleHits
            }
            .toList()
        assertEquals("", violations.joinToString("\n"))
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
