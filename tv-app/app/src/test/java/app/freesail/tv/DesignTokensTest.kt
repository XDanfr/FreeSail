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
import app.freesail.tv.ui.trustColor
import app.freesail.tv.util.Tone
import androidx.compose.ui.graphics.luminance
import app.freesail.tv.ui.components.buttonStyle
import app.freesail.tv.ui.theme.FsMotion
import app.freesail.tv.ui.theme.REVEAL_END_MS
import app.freesail.tv.ui.theme.revealFraction
import app.freesail.tv.ui.components.SHIMMER_BAND
import app.freesail.tv.ui.components.shimmerStart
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

    /** The trust check isn't a report: not the reports' colours, nor any green or red (SPEC §7). */
    @Test fun theTrustCheckHasItsOwnColours() {
        val colours = Tone.entries.map(::trustColor)
        assertEquals(Tone.entries.size, colours.toSet().size)
        for (c in colours) {
            assertNotEquals(FsColors.Working, c)
            assertNotEquals(FsColors.Broken, c)
            assertTrue("green", c.green <= maxOf(c.red, c.blue))
            assertTrue("red", c.green > 0.5f)
            val contrast = (c.luminance() + 0.05f) / (FsColors.Background.luminance() + 0.05f)
            assertTrue("contrast $contrast", contrast >= 4.5f)
        }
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

    // ------------------------------------------------------------ Reveal and shimmer (item 18)

    @Test fun itemsAppearOneAfterTheOther() {
        val m = FsMotion.Standard
        assertEquals(0f, m.revealFraction(0f, 0), 0f)
        assertEquals(0f, m.revealFraction(FsMotion.STAGGER_MS.toFloat(), 1), 0f) // its turn has just come
        assertTrue(m.revealFraction(100f, 0) > m.revealFraction(100f, 1))
        assertEquals(1f, m.revealFraction(FsMotion.MEDIUM_MS.toFloat(), 0), 0.001f)
    }

    @Test fun everythingHasAppearedWhenTheClockStops() {
        for (i in listOf(0, 1, FsMotion.STAGGER_CAP, 500)) {
            assertEquals(1f, FsMotion.Standard.revealFraction(REVEAL_END_MS.toFloat(), i), 0.001f)
        }
    }

    @Test fun reducedMotionShowsItemsAtOnce() = assertEquals(1f, FsMotion.Reduced.revealFraction(0f, 8), 0f)

    @Test fun theWaveCrossesTheWholeScreenThenRests() {
        assertTrue(shimmerStart(0f) + SHIMMER_BAND <= 0.001f) // not in view yet
        assertEquals(1f, shimmerStart(0.75f), 0.001f) // gone on the right
        assertEquals(1f, shimmerStart(1f), 0.001f)
    }

    /**
     * Every focusable thing is an FsSurface or built on it, so focus and presses feel the
     * same everywhere. The exceptions are full-screen players and the search field.
     */
    @Test fun screensUseTheSharedFocusBehaviour() {
        val own = setOf("Interaction.kt", "IntroVideo.kt", "ScreenshotViewer.kt", "SearchScreen.kt")
        val custom = Regex("""\.focusable\(|\.clickable\b|tv\.material3\.(Surface|Button|Card|ClickableSurfaceDefaults)\b""")
        val found = java.io.File("src/main/java/app/freesail/tv").walk()
            .filter { it.extension == "kt" && it.name !in own && custom.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList<String>(), found)
    }
}
