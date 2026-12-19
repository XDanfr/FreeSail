package app.freesail.tv

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.freesail.tv.ui.FsColors
import app.freesail.tv.ui.HERO_AMBIENT_EXPANDED_BLEND
import app.freesail.tv.ui.HERO_LEFT_SCRIM_ALPHA
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * WCAG 2.1 AA contrast verification for FreeSail TV's default color tokens,
 * opaque status pills, localized hero scrims, pagination dots, and focus rings.
 */
class ContrastAuditTest {

    companion object {
        private const val AA_NORMAL_TEXT = 4.5
        private const val AA_LARGE_TEXT_OR_UI = 3.0
    }

    private fun linearize(channel: Float): Double {
        val c = channel.toDouble().coerceIn(0.0, 1.0)
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)

    /** Porter-Duff source-over compositing of [foreground] onto an opaque [background]. */
    private fun compositeOver(foreground: Color, background: Color): Color {
        val a = foreground.alpha.coerceIn(0f, 1f)
        val inv = 1f - a
        return Color(
            red = foreground.red * a + background.red * inv,
            green = foreground.green * a + background.green * inv,
            blue = foreground.blue * a + background.blue * inv,
            alpha = 1f,
        )
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val fg = if (foreground.alpha < 1f) compositeOver(foreground, background) else foreground
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun assertContrastAtLeast(label: String, fg: Color, bg: Color, minRatio: Double) {
        val ratio = contrastRatio(fg, bg)
        assertTrue(
            "$label contrast was ${"%.2f".format(ratio)}:1, expected >= ${"%.1f".format(minRatio)}:1",
            ratio >= minRatio,
        )
    }

    @Test
    fun surfaceAndTextLuminanceHierarchyIsPreserved() {
        val surfaces = listOf(
            FsColors.SurfaceContainerLowest,
            FsColors.Background,
            FsColors.SurfaceContainerLow,
            FsColors.SurfaceContainer,
            FsColors.SurfaceContainerHigh,
            FsColors.SurfaceContainerHighest,
        )
        for (i in 0 until surfaces.lastIndex) {
            assertTrue(
                "Expected surface[$i] darker than surface[${i + 1}]",
                relativeLuminance(surfaces[i]) < relativeLuminance(surfaces[i + 1]),
            )
        }

        val textTokens = listOf(
            FsColors.Text,
            FsColors.TextNav,
            FsColors.TextDim,
            FsColors.TextFaint,
            FsColors.RankDim,
        )
        for (i in 0 until textTokens.lastIndex) {
            assertTrue(
                "Expected text[$i] brighter than text[${i + 1}]",
                relativeLuminance(textTokens[i]) > relativeLuminance(textTokens[i + 1]),
            )
        }
    }

    @Test
    fun textTokensMeetNormalTextContrastAcrossHostSurfaces() {
        val hostSurfaces = listOf(
            "Background" to FsColors.Background,
            "SurfaceContainerLow" to FsColors.SurfaceContainerLow,
            "SurfaceContainer" to FsColors.SurfaceContainer,
            "SurfaceContainerHigh" to FsColors.SurfaceContainerHigh,
        )
        val textTokens = listOf(
            "Text" to FsColors.Text,
            "TextNav" to FsColors.TextNav,
            "TextDim" to FsColors.TextDim,
            "TextFaint" to FsColors.TextFaint,
        )
        for ((fgName, fg) in textTokens) {
            for ((bgName, bg) in hostSurfaces) {
                assertContrastAtLeast("$fgName on $bgName", fg, bg, AA_NORMAL_TEXT)
            }
        }
        // Focused SearchField placeholder uses TextFaint on GlassFocused (SurfaceContainerHigh).
        assertContrastAtLeast(
            "TextFaint on GlassFocused",
            FsColors.TextFaint,
            FsColors.GlassFocused,
            AA_NORMAL_TEXT,
        )
    }

    @Test
    fun rankDimMeetsLargeTextContrastOnSurfaceContainerLow() {
        assertContrastAtLeast(
            "RankDim on SurfaceContainerLow",
            FsColors.RankDim,
            FsColors.SurfaceContainerLow,
            AA_LARGE_TEXT_OR_UI,
        )
    }

    @Test
    fun outlinesMeetUiContrastAcrossHostSurfaces() {
        val hostSurfaces = listOf(
            "Background" to FsColors.Background,
            "SurfaceContainer" to FsColors.SurfaceContainer,
            "SurfaceContainerHighest" to FsColors.SurfaceContainerHighest,
        )
        for ((bgName, bg) in hostSurfaces) {
            assertContrastAtLeast("Outline on $bgName", FsColors.Outline, bg, AA_LARGE_TEXT_OR_UI)
            assertContrastAtLeast("OutlineVariant on $bgName", FsColors.OutlineVariant, bg, AA_LARGE_TEXT_OR_UI)
        }
        assertTrue(
            "Expected Outline brighter than OutlineVariant",
            relativeLuminance(FsColors.Outline) > relativeLuminance(FsColors.OutlineVariant),
        )
    }

    @Test
    fun bannerCardStatusPillsStayLegibleOverPureWhiteCoverArt() {
        val workingPillBg = compositeOver(FsColors.WorkingContainer, Color.White)
        val brokenPillBg = compositeOver(FsColors.BrokenContainer, Color.White)

        assertContrastAtLeast(
            "Working on opaque WorkingContainer over #FFFFFF",
            FsColors.Working,
            workingPillBg,
            AA_NORMAL_TEXT,
        )
        assertContrastAtLeast(
            "Broken on opaque BrokenContainer over #FFFFFF",
            FsColors.Broken,
            brokenPillBg,
            AA_NORMAL_TEXT,
        )
    }

    @Test
    fun heroLeftScrimProtectsMetadataUnderWorstCaseExpandedAmbientGlows() {
        val worstCaseAmbientTints = listOf(
            "PureWhite" to Color.White,
            "Red" to Color(0xFFE5484D),
            "Blue" to Color(0xFF3B82F6),
            "Purple" to Color(0xFF8B5CF6),
            "Amber" to Color(0xFFF59E0B),
            "Teal" to Color(0xFF14B8A6),
            "Slate" to Color(0xFF64748B),
            "Sky" to Color(0xFF0EA5E9),
        )
        val leftScrim = FsColors.Background.copy(alpha = HERO_LEFT_SCRIM_ALPHA)
        val heroForegrounds = listOf(
            "Accent" to FsColors.Accent,
            "Working" to FsColors.Working,
            "Broken" to FsColors.Broken,
            "Text" to FsColors.Text,
            "TextNav" to FsColors.TextNav,
        )

        for ((tintName, tint) in worstCaseAmbientTints) {
            val expandedGlow = lerp(FsColors.Background, tint, HERO_AMBIENT_EXPANDED_BLEND)
            val protectedBg = compositeOver(leftScrim, expandedGlow)
            for ((fgName, fg) in heroForegrounds) {
                assertContrastAtLeast(
                    "Hero $fgName under $tintName expanded glow",
                    fg,
                    protectedBg,
                    AA_NORMAL_TEXT,
                )
            }
        }
    }

    @Test
    fun screenshotViewerPaginationDotsMeetUiContrast() {
        assertContrastAtLeast(
            "Inactive pagination dot (TextFaint) on SurfaceContainerHigh",
            FsColors.TextFaint,
            FsColors.SurfaceContainerHigh,
            AA_LARGE_TEXT_OR_UI,
        )
        assertContrastAtLeast(
            "Active pagination dot (Accent) on SurfaceContainerHigh",
            FsColors.Accent,
            FsColors.SurfaceContainerHigh,
            AA_LARGE_TEXT_OR_UI,
        )
    }

    @Test
    fun focusedPrimaryAndSemanticControlsMeetContrastThresholds() {
        assertContrastAtLeast(
            "FocusRingOnAccent vs AccentFocused",
            FsColors.FocusRingOnAccent,
            FsColors.AccentFocused,
            AA_LARGE_TEXT_OR_UI,
        )
        assertContrastAtLeast(
            "FocusRingOnAccent vs DestructiveFocused",
            FsColors.FocusRingOnAccent,
            FsColors.DestructiveFocused,
            AA_LARGE_TEXT_OR_UI,
        )
        assertContrastAtLeast(
            "FocusRingOnAccent vs Background",
            FsColors.FocusRingOnAccent,
            FsColors.Background,
            AA_LARGE_TEXT_OR_UI,
        )
        assertContrastAtLeast("OnAccent on Accent", FsColors.OnAccent, FsColors.Accent, AA_NORMAL_TEXT)
        assertContrastAtLeast("OnAccent on AccentFocused", FsColors.OnAccent, FsColors.AccentFocused, AA_NORMAL_TEXT)
        assertContrastAtLeast("Background on DestructiveFocused", FsColors.Background, FsColors.DestructiveFocused, AA_NORMAL_TEXT)
        assertContrastAtLeast("OnPrimaryContainer on PrimaryContainer", FsColors.OnPrimaryContainer, FsColors.PrimaryContainer, AA_NORMAL_TEXT)
        assertContrastAtLeast("OnSecondaryContainer on SecondaryContainer", FsColors.OnSecondaryContainer, FsColors.SecondaryContainer, AA_NORMAL_TEXT)
        assertContrastAtLeast("OnTertiaryContainer on TertiaryContainer", FsColors.OnTertiaryContainer, FsColors.TertiaryContainer, AA_NORMAL_TEXT)
        assertContrastAtLeast("OnDestructiveContainer on DestructiveContainer", FsColors.OnDestructiveContainer, FsColors.DestructiveContainer, AA_NORMAL_TEXT)
        assertContrastAtLeast("Working on Background", FsColors.Working, FsColors.Background, AA_NORMAL_TEXT)
        assertContrastAtLeast("Broken on Background", FsColors.Broken, FsColors.Background, AA_NORMAL_TEXT)
    }
}
