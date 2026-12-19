package app.freesail.tv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.em
import app.freesail.tv.ui.FsColors
import app.freesail.tv.ui.grotesk
import app.freesail.tv.ui.inter
import app.freesail.tv.ui.px

/*
 * Design tokens (Phase 1 plan §6.6, roadmap PR 14). Sizes are design px on the
 * 1280x720 canvas and go through Sizing (ui/Theme.kt), so they're getters:
 * a size kept in a `val` would keep the scale of the moment its class loaded.
 * New UI takes its values from here; screens move over in roadmap PRs 18-20.
 */

/** Spacing scale: 4, 8, 12, 16, 20, 24, 32, 48 design px. */
object FsSpace {
    val xxs get() = 4.px
    val xs get() = 8.px
    val sm get() = 12.px
    val md get() = 16.px
    val lg get() = 20.px
    val xl get() = 24.px
    val xxl get() = 32.px
    val xxxl get() = 48.px

    /** The scale in design px, smallest first. */
    val scalePx = listOf(4, 8, 12, 16, 20, 24, 32, 48)
}

/** Corner radius scale: 12, 16, 22, 28 design px and full (see FsShapes). */
object FsRadius {
    const val SMALL = 12
    const val MEDIUM = 16
    const val CARD = 22
    const val LARGE = 28
    /** The designs' button corner. Off the scale on purpose: buttons keep their look. */
    const val BUTTON = 14
    /** A focused card or button grows its corners by this much (22 -> 28 for cards). */
    const val FOCUS_GROWTH = 6

    val scalePx = listOf(SMALL, MEDIUM, CARD, LARGE)
}

/**
 * Colour roles, named as in Material 3, with today's values (FsColors is the
 * palette). Green and red mean only "works" and "broken" (SPEC §7).
 */
object FsRoles {
    val primary: Color = FsColors.Accent
    val onPrimary: Color = FsColors.OnAccent
    val surface: Color = FsColors.Background
    val onSurface: Color = FsColors.Text
    /** Body copy. */
    val onSurfaceVariant: Color = FsColors.TextDim
    /** Idle navigation and secondary text. */
    val onSurfaceMuted: Color = FsColors.TextNav
    /** Captions, metadata, disabled text. */
    val onSurfaceFaint: Color = FsColors.TextFaint
    /** Glass levels: cards, controls, focused. */
    val surfaceContainerLow: Color = FsColors.Glass
    val surfaceContainer: Color = FsColors.Control
    val surfaceContainerHigh: Color = FsColors.GlassFocused
    /** Card edges. */
    val outline: Color = FsColors.GlassBorder
    /** Control edges (buttons, pills): a little stronger than [outline]. */
    val outlineControl: Color = FsColors.ControlBorder
    /** The focus edge; on a [primary] fill it's white, since blue on blue can't be seen. */
    val focus: Color = FsColors.Accent
    val focusOnPrimary: Color = Color.White
    val working: Color = FsColors.Working
    val broken: Color = FsColors.Broken
    /** The trust check's scan and signer: their own colours, always with an icon or words. */
    val trustClean: Color = FsColors.TrustClean
    val trustWarn: Color = FsColors.TrustWarn
    val trustFlagged: Color = FsColors.TrustFlagged
}

/**
 * Type scale. Space Grotesk for display sizes, Inter for the rest. The sizes
 * are the ones screens already use (Settings and Post titles are Display,
 * dialog and category titles Headline, page titles Title).
 */
object FsTypeScale {
    val Display get() = grotesk(52, 700, tracking = -0.02f)
    val Headline get() = grotesk(40, 700, tracking = -0.02f)
    val Title get() = grotesk(34, tracking = -0.02f)
    val TitleSmall get() = grotesk(26, 700, tracking = -0.01f)
    val Heading get() = inter(19, 600)
    val Body get() = inter(16, color = FsColors.TextDim, lineHeight = 1.5f)
    val Label get() = inter(15, 600)
    val LabelSmall get() = inter(13, color = FsColors.TextFaint)
    /** Uppercase accent line above big titles ("#1 THIS WEEK · MEDIA"). */
    val Eyebrow get() = inter(13, 600, FsColors.Accent).copy(letterSpacing = 0.08.em)
}
