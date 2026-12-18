package app.freesail.tv.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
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
import androidx.compose.material3.MaterialTheme as M3MaterialTheme
import androidx.compose.material3.darkColorScheme as m3DarkColorScheme
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Shapes
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import app.freesail.tv.R

/*
 * The designs in docs/designs use a 1280x720 reference canvas mapped onto
 * a 960x540 dp TV Compose canvas, so 1 design px = 0.75 dp.
 */
private const val DESIGN_SCALE = 0.75f
val Int.px: Dp get() = (this * DESIGN_SCALE).dp
val Int.fs: TextUnit get() = (this * DESIGN_SCALE).sp

/**
 * Material 3 Expressive dark tonal surface & semantic color tokens for FreeSail TV.
 *
 * Hierarchy relies on opaque tonal surface containers rather than resting grey outlines.
 * [Working] and [Broken] remain strictly reserved for app working/broken status (SPEC §7).
 */
object FsColors {
    val Background = Color(0xFF0B0D11)
    val SurfaceContainerLowest = Color(0xFF07090C)
    val SurfaceContainerLow = Color(0xFF11161F)
    val SurfaceContainer = Color(0xFF161C27)
    val SurfaceContainerHigh = Color(0xFF1E2634)
    val SurfaceContainerHighest = Color(0xFF273142)

    val Accent = Color(0xFF3D9BFF)
    val OnAccent = Color(0xFF04172E)
    val PrimaryContainer = Color(0xFF0F3561)
    val OnPrimaryContainer = Color(0xFFC7E2FF)
    val FocusRingOnAccent = Color.White

    val Secondary = Color(0xFF9EC5FE)
    val OnSecondary = Color(0xFF092442)
    val SecondaryContainer = Color(0xFF1E2B3D)
    val OnSecondaryContainer = Color(0xFFD7E6FA)

    val Tertiary = Color(0xFF7DD3FC)
    val OnTertiary = Color(0xFF062433)
    val TertiaryContainer = Color(0xFF12364A)
    val OnTertiaryContainer = Color(0xFFC9EEFF)

    // Report status only (SPEC §7)
    val Working = Color(0xFF2BD67B)
    val WorkingContainer = Color(0xFF103322)
    val Broken = Color(0xFFF2555A)
    val BrokenContainer = Color(0xFF3C1619)

    // System feedback (non-report warnings & destructive actions)
    val Warning = Color(0xFFF5A623)
    val Destructive = Color(0xFFF28B82)
    val DestructiveContainer = Color(0xFF3E1A1D)
    val OnDestructiveContainer = Color(0xFFFFDAD6)

    // Text hierarchy
    val Text = Color(0xFFE8EAED)
    val TextNav = Color(0xFFC4CAD4)
    val TextDim = Color(0xFF9AA3AE)
    val TextFaint = Color(0xFF7C8592)
    val RankDim = Color(0xFF5A616C)

    // Outlines & overlays
    val Outline = Color(0xFF475366)
    val OutlineVariant = Color(0xFF232B38)
    val Track = SurfaceContainerHighest
    val Chip = Color(0xEB161C27)
    val Scrim = Color(0xCC000000)
    val SkeletonBase = SurfaceContainerLow
    val SkeletonHighlight = SurfaceContainerHigh
}

@Immutable
data class FsShapeTokens(
    val pill: CornerBasedShape = RoundedCornerShape(50),
    val button: CornerBasedShape = RoundedCornerShape(50),
    val small: CornerBasedShape = RoundedCornerShape(12.px),
    val media: CornerBasedShape = RoundedCornerShape(16.px),
    val badge: CornerBasedShape = RoundedCornerShape(16.px),
    val tile: CornerBasedShape = RoundedCornerShape(20.px),
    val card: CornerBasedShape = RoundedCornerShape(24.px),
    val hero: CornerBasedShape = RoundedCornerShape(28.px),
    val dialog: CornerBasedShape = RoundedCornerShape(32.px),
)

object FsShapes {
    val Pill: CornerBasedShape = RoundedCornerShape(50)
    val Button: CornerBasedShape = RoundedCornerShape(50)
    val Small: CornerBasedShape = RoundedCornerShape(12.px)
    val Media: CornerBasedShape = RoundedCornerShape(16.px)
    val Badge: CornerBasedShape = RoundedCornerShape(16.px)
    val Tile: CornerBasedShape = RoundedCornerShape(20.px)
    val Card: CornerBasedShape = RoundedCornerShape(24.px)
    val Hero: CornerBasedShape = RoundedCornerShape(28.px)
    val Dialog: CornerBasedShape = RoundedCornerShape(32.px)
}

@Immutable
data class FsSpacingTokens(
    val xxs: Dp = 4.px,
    val xs: Dp = 8.px,
    val sm: Dp = 12.px,
    val md: Dp = 16.px,
    val lg: Dp = 24.px,
    val xl: Dp = 32.px,
    val xxl: Dp = 48.px,
    val screenHorizontal: Dp = 56.px,
    val screenTop: Dp = 32.px,
    val topBarGap: Dp = 24.px,
    val focusSafePadding: Dp = 8.px,
)

object FsSpacing {
    val Xxs: Dp = 4.px
    val Xs: Dp = 8.px
    val Sm: Dp = 12.px
    val Md: Dp = 16.px
    val Lg: Dp = 24.px
    val Xl: Dp = 32.px
    val Xxl: Dp = 48.px
    val ScreenHorizontal: Dp = 56.px
    val ScreenTop: Dp = 32.px
    val TopBarGap: Dp = 24.px
    val FocusSafePadding: Dp = 8.px
}

@Immutable
class FsMotionTokens {
    val emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val emphasizedAccelerate: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    fun <T> focusSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 450f,
    )

    fun <T> spatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 360f,
    )

    fun <T> effects(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 500f,
    )

    fun <T> fastEffects(): FiniteAnimationSpec<T> = tween(
        durationMillis = 160,
        easing = emphasized,
    )

    fun <T> screenEnter(): FiniteAnimationSpec<T> = tween(
        durationMillis = 180,
        easing = emphasized,
    )

    fun <T> screenExit(): FiniteAnimationSpec<T> = tween(
        durationMillis = 130,
        easing = emphasizedAccelerate,
    )

    fun pillSpring(): FiniteAnimationSpec<Dp> = spring(
        dampingRatio = 0.82f,
        stiffness = 460f,
    )

    fun focusGlowEnter(): FiniteAnimationSpec<Float> = tween(
        durationMillis = 180,
        easing = emphasized,
    )

    fun focusGlowExit(): FiniteAnimationSpec<Float> = tween(
        durationMillis = 260,
        easing = emphasized,
    )
}

object FsMotion {
    private val tokens = FsMotionTokens()
    val Emphasized: Easing get() = tokens.emphasized
    val EmphasizedAccelerate: Easing get() = tokens.emphasizedAccelerate
    fun <T> focusSpatial(): FiniteAnimationSpec<T> = tokens.focusSpatial()
    fun <T> spatial(): FiniteAnimationSpec<T> = tokens.spatial()
    fun <T> effects(): FiniteAnimationSpec<T> = tokens.effects()
    fun <T> fastEffects(): FiniteAnimationSpec<T> = tokens.fastEffects()
    fun <T> screenEnter(): FiniteAnimationSpec<T> = tokens.screenEnter()
    fun <T> screenExit(): FiniteAnimationSpec<T> = tokens.screenExit()
    fun pillSpring(): FiniteAnimationSpec<Dp> = tokens.pillSpring()
    fun focusGlowEnter(): FiniteAnimationSpec<Float> = tokens.focusGlowEnter()
    fun focusGlowExit(): FiniteAnimationSpec<Float> = tokens.focusGlowExit()
    fun carouselEnter(): EnterTransition =
        fadeIn(tween(420, easing = Emphasized)) + scaleIn(animationSpec = tween(480, easing = Emphasized), initialScale = 1.03f)
    fun carouselExit(): ExitTransition =
        fadeOut(tween(240, easing = EmphasizedAccelerate))
}

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val SpaceGrotesk = FontFamily(listOf(500, 600, 700).map { variable(R.font.space_grotesk, it) })
val Inter = FontFamily(listOf(400, 500, 600, 700).map { variable(R.font.inter, it) })

fun grotesk(sizePx: Int, weight: Int = 700, color: Color = FsColors.Text, tracking: Float = 0f, lineHeight: Float? = null) =
    TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight(weight),
        fontSize = sizePx.fs,
        color = color,
        letterSpacing = tracking.em,
        lineHeight = lineHeight?.let { (sizePx * it * DESIGN_SCALE).sp } ?: TextUnit.Unspecified,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

fun inter(sizePx: Int, weight: Int = 400, color: Color = FsColors.Text, lineHeight: Float? = null) =
    TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight(weight),
        fontSize = sizePx.fs,
        color = color,
        lineHeight = lineHeight?.let { (sizePx * it * DESIGN_SCALE).sp } ?: TextUnit.Unspecified,
    )

object FsType {
    val Display = grotesk(52, tracking = -0.02f, lineHeight = 1.05f)
    val Title = grotesk(34, tracking = -0.02f)
    val SectionTitle = grotesk(24, 700)
    val Heading = inter(19, 600)
    val CardTitle = inter(16, 600)
    val Body = inter(16, color = FsColors.TextDim, lineHeight = 1.5f)
    val Label = inter(15, 600)
    val Button = inter(15, 600)
    val Small = inter(13, color = FsColors.TextFaint)
    val Eyebrow = inter(13, 600, FsColors.Accent).copy(letterSpacing = 0.08.em)
    val Code = grotesk(34, 700, tracking = 0.18f)
}

private val FsTypography = Typography(
    displayLarge = grotesk(64, 700, tracking = -0.02f, lineHeight = 1.02f),
    displayMedium = grotesk(52, 700, tracking = -0.02f, lineHeight = 1.05f),
    displaySmall = grotesk(40, 700, tracking = -0.02f, lineHeight = 1.08f),
    headlineLarge = grotesk(34, 700, tracking = -0.02f),
    headlineMedium = grotesk(28, 700, tracking = -0.01f),
    headlineSmall = grotesk(24, 700),
    titleLarge = inter(20, 600),
    titleMedium = inter(17, 600),
    titleSmall = inter(15, 600),
    bodyLarge = inter(16, 400, FsColors.Text, lineHeight = 1.5f),
    bodyMedium = inter(15, 400, FsColors.TextDim, lineHeight = 1.45f),
    bodySmall = inter(13, 400, FsColors.TextFaint, lineHeight = 1.4f),
    labelLarge = inter(15, 600),
    labelMedium = inter(14, 600),
    labelSmall = inter(13, 600),
)

val LocalFsShapes = staticCompositionLocalOf { FsShapeTokens() }
val LocalFsSpacing = staticCompositionLocalOf { FsSpacingTokens() }
val LocalFsMotion = staticCompositionLocalOf { FsMotionTokens() }

object FsTheme {
    val shapes: FsShapeTokens
        @Composable @ReadOnlyComposable get() = LocalFsShapes.current
    val spacing: FsSpacingTokens
        @Composable @ReadOnlyComposable get() = LocalFsSpacing.current
    val motion: FsMotionTokens
        @Composable @ReadOnlyComposable get() = LocalFsMotion.current
}

@Composable
fun FreeSailTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalFsShapes provides FsShapeTokens(),
        LocalFsSpacing provides FsSpacingTokens(),
        LocalFsMotion provides FsMotionTokens(),
    ) {
        val m3Colors = m3DarkColorScheme(
            primary = FsColors.Accent,
            onPrimary = FsColors.OnAccent,
            primaryContainer = FsColors.PrimaryContainer,
            onPrimaryContainer = FsColors.OnPrimaryContainer,
            secondary = FsColors.Secondary,
            onSecondary = FsColors.OnSecondary,
            secondaryContainer = FsColors.SurfaceContainerHigh,
            onSecondaryContainer = FsColors.Text,
            tertiary = FsColors.Tertiary,
            onTertiary = FsColors.OnTertiary,
            tertiaryContainer = FsColors.TertiaryContainer,
            onTertiaryContainer = FsColors.OnTertiaryContainer,
            background = FsColors.Background,
            onBackground = FsColors.Text,
            surface = FsColors.Background,
            onSurface = FsColors.Text,
            surfaceVariant = FsColors.SurfaceContainerHigh,
            onSurfaceVariant = FsColors.TextDim,
            surfaceContainerLowest = FsColors.SurfaceContainerLowest,
            surfaceContainerLow = FsColors.SurfaceContainerLow,
            surfaceContainer = FsColors.SurfaceContainer,
            surfaceContainerHigh = FsColors.SurfaceContainerHigh,
            surfaceContainerHighest = FsColors.SurfaceContainerHighest,
            outline = FsColors.Outline,
            outlineVariant = FsColors.OutlineVariant,
            error = FsColors.Destructive,
            onError = FsColors.Background,
            errorContainer = FsColors.DestructiveContainer,
            onErrorContainer = FsColors.OnDestructiveContainer,
            scrim = FsColors.Scrim,
        )
        M3MaterialTheme(colorScheme = m3Colors) {
            MaterialTheme(
            colorScheme = darkColorScheme(
                primary = FsColors.Accent,
                onPrimary = FsColors.OnAccent,
                primaryContainer = FsColors.PrimaryContainer,
                onPrimaryContainer = FsColors.OnPrimaryContainer,
                secondary = FsColors.Secondary,
                onSecondary = FsColors.OnSecondary,
                secondaryContainer = FsColors.SecondaryContainer,
                onSecondaryContainer = FsColors.OnSecondaryContainer,
                tertiary = FsColors.Tertiary,
                onTertiary = FsColors.OnTertiary,
                tertiaryContainer = FsColors.TertiaryContainer,
                onTertiaryContainer = FsColors.OnTertiaryContainer,
                background = FsColors.Background,
                onBackground = FsColors.Text,
                surface = FsColors.Background,
                onSurface = FsColors.Text,
                surfaceVariant = FsColors.SurfaceContainerHigh,
                onSurfaceVariant = FsColors.TextDim,
                inverseSurface = FsColors.Text,
                inverseOnSurface = FsColors.Background,
                error = FsColors.Destructive,
                onError = FsColors.Background,
                errorContainer = FsColors.DestructiveContainer,
                onErrorContainer = FsColors.OnDestructiveContainer,
                border = FsColors.Outline,
                borderVariant = FsColors.OutlineVariant,
                scrim = FsColors.Scrim,
            ),
            shapes = Shapes(
                extraSmall = FsShapes.Small,
                small = FsShapes.Media,
                medium = FsShapes.Tile,
                large = FsShapes.Card,
                extraLarge = FsShapes.Hero,
            ),
                typography = FsTypography,
                content = content,
            )
        }
    }
}
