package app.freesail.tv.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import app.freesail.tv.R

/*
 * Sizes are written in design px: the designs in docs/designs are drawn on a
 * 1280x720 canvas, so `20.px` matches the HTML's inline styles. Sizing.scale
 * turns design px into dp for the TV's real screen (docs/decisions/0007-sizing.md).
 *
 * Never keep a size in a top-level or object `val`: it would be worked out once,
 * with whatever scale was current. Use `get()` (see CardShape, FsType).
 */
object Sizing {
    const val DESIGN_WIDTH = 1280f
    const val DESIGN_HEIGHT = 720f
    /** The scale on most TVs (960x540 dp), and until the real screen is known. */
    const val STANDARD = 0.75f
    const val MIN = 0.6f
    const val MAX = 1.6f

    /** dp per design px. Set at startup and when the activity is created. */
    @Volatile
    var scale: Float = STANDARD
        private set

    /**
     * Fits the 1280x720 design to the screen: 0.75 on a 960x540 dp TV (as
     * before), 1.0 on 1280x720 dp, 1.5 on 1920x1080 dp. An unknown size keeps 0.75.
     */
    fun scaleFor(widthDp: Int, heightDp: Int): Float =
        if (widthDp <= 0 || heightDp <= 0) STANDARD
        else minOf(widthDp / DESIGN_WIDTH, heightDp / DESIGN_HEIGHT).coerceIn(MIN, MAX)

    fun update(widthDp: Int, heightDp: Int) { scale = scaleFor(widthDp, heightDp) }
    fun update(config: Configuration) = update(config.screenWidthDp, config.screenHeightDp)
}

val Int.px: Dp get() = (this * Sizing.scale).dp
/** Text size in design px. In sp, so the TV's font size setting still applies on top. */
val Int.fs: TextUnit get() = (this * Sizing.scale).sp

/** Border widths: 1 dp and 2 dp on a 960x540 dp TV, as before, scaled like the rest. */
val Hairline: Dp get() = (Sizing.scale / Sizing.STANDARD).dp
val FocusBorder: Dp get() = (2 * Sizing.scale / Sizing.STANDARD).dp

/** Colors from docs/designs. Green/red are ONLY for working/broken (SPEC §7). */
object FsColors {
    val Background = Color(0xFF0B0D11)
    val Accent = Color(0xFF3D9BFF)
    val OnAccent = Color(0xFF04172E)
    val Working = Color(0xFF2BD67B)
    val Broken = Color(0xFFF2555A)
    // The trust check, which isn't a report: no green or red.
    val TrustClean = Color(0xFF8FD3FF)
    val TrustWarn = Color(0xFFF5C04A)
    val TrustFlagged = Color(0xFFFF9447)

    val Text = Color(0xFFE8EAED)
    val TextDim = Color(0xFF9AA3AE)     // body copy
    val TextNav = Color(0xFFB4BAC3)     // idle nav, secondary text
    val TextFaint = Color(0xFF7C8592)   // captions, metadata
    val RankDim = Color(0xFF5A616C)

    val Row = Color.White.copy(alpha = 0.03f)
    val Glass = Color.White.copy(alpha = 0.04f)
    val GlassHero = Color.White.copy(alpha = 0.05f)
    val Control = Color.White.copy(alpha = 0.06f)
    val GlassFocused = Color.White.copy(alpha = 0.07f)
    val GlassBorder = Color.White.copy(alpha = 0.08f)
    val HeroBorder = Color.White.copy(alpha = 0.09f)
    val ControlBorder = Color.White.copy(alpha = 0.12f)
    val Chip = Color(0xEB161A21)        // rgba(22,26,33,0.92)
}

// Variable fonts: the weight axis is set per weight (Android 8+; older TVs
// use the font's default weight).
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val SpaceGrotesk = FontFamily(listOf(500, 600, 700).map { variable(R.font.space_grotesk, it) })
val Inter = FontFamily(listOf(400, 500, 600, 700).map { variable(R.font.inter, it) })

fun grotesk(sizePx: Int, weight: Int = 700, color: Color = FsColors.Text, tracking: Float = 0f, lineHeight: Float? = null) =
    TextStyle(
        fontFamily = SpaceGrotesk, fontWeight = FontWeight(weight), fontSize = sizePx.fs, color = color, letterSpacing = tracking.em,
        lineHeight = lineHeight?.let { (sizePx * it * Sizing.scale).sp } ?: TextUnit.Unspecified,
        // Trim the font's built-in top/bottom padding so line-height matches the HTML.
        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
    )

fun inter(sizePx: Int, weight: Int = 400, color: Color = FsColors.Text, lineHeight: Float? = null) =
    TextStyle(
        fontFamily = Inter, fontWeight = FontWeight(weight), fontSize = sizePx.fs, color = color,
        lineHeight = lineHeight?.let { (sizePx * it * Sizing.scale).sp } ?: TextUnit.Unspecified,
    )

/**
 * Shared styles for screens without their own design file (Browse, Enter code, My apps, setup).
 * The same styles as the type scale in theme/Tokens.kt; new code uses FsTypeScale.
 */
object FsType {
    val Title get() = app.freesail.tv.ui.theme.FsTypeScale.Title
    val Heading get() = app.freesail.tv.ui.theme.FsTypeScale.Heading
    val Body get() = app.freesail.tv.ui.theme.FsTypeScale.Body
    val Label get() = app.freesail.tv.ui.theme.FsTypeScale.Label
    val Small get() = app.freesail.tv.ui.theme.FsTypeScale.LabelSmall
    /** Uppercase accent line above big titles ("#1 THIS WEEK · MEDIA"). */
    val Eyebrow get() = app.freesail.tv.ui.theme.FsTypeScale.Eyebrow
}

@Composable
fun FreeSailTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        // The colour roles from theme/Tokens.kt, for tv-material3's own components.
        colorScheme = darkColorScheme(
            primary = app.freesail.tv.ui.theme.FsRoles.primary,
            onPrimary = app.freesail.tv.ui.theme.FsRoles.onPrimary,
            background = app.freesail.tv.ui.theme.FsRoles.surface,
            surface = app.freesail.tv.ui.theme.FsRoles.surface,
            onSurface = app.freesail.tv.ui.theme.FsRoles.onSurface,
            onSurfaceVariant = app.freesail.tv.ui.theme.FsRoles.onSurfaceVariant,
            border = app.freesail.tv.ui.theme.FsRoles.outline,
        ),
    ) {
        // Motion tokens, switched to reduced motion when the TV's animations are off.
        androidx.compose.runtime.CompositionLocalProvider(
            app.freesail.tv.ui.theme.LocalFsMotion provides app.freesail.tv.ui.theme.rememberFsMotion(),
            content = content,
        )
    }
}
