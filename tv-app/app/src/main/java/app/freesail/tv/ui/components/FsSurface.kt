package app.freesail.tv.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import app.freesail.tv.ui.FocusBorder
import app.freesail.tv.ui.Hairline
import app.freesail.tv.ui.px
import app.freesail.tv.ui.theme.FsFocus
import app.freesail.tv.ui.theme.FsInteraction
import app.freesail.tv.ui.theme.FsRadius
import app.freesail.tv.ui.theme.FsRoles
import app.freesail.tv.ui.theme.fsFocusable
import app.freesail.tv.ui.theme.fsPressable
import app.freesail.tv.ui.theme.rememberFsInteraction

/** Fill and edge colours, idle and focused. */
@Immutable
data class SurfaceColors(
    val container: Color,
    val focusedContainer: Color,
    val border: Color,
    val focusedBorder: Color = FsRoles.focus,
)

/**
 * The focusable building block of the new components. It draws its own fill,
 * edge and glow, so focus changes animate in the draw phase only:
 * - focus: grows to [focusedScale], the fill and a 2 dp edge fade to their
 *   focused colours, a soft glow appears (drawn rings, no blur), and the corners
 *   grow by FsRadius.FOCUS_GROWTH unless [pill] or [growCorners] is false
 * - press (OK held): squashes slightly
 * - in an FsFocusGroup: dims while a sibling has focus
 *
 * [radius] is the corner in design px; [pill] rounds the ends fully instead.
 * [edgeOnTop] draws the edge over the content, for content that fills the surface (pictures).
 */
@Composable
fun FsSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: SurfaceColors,
    radius: Int = FsRadius.CARD,
    pill: Boolean = false,
    growCorners: Boolean = !pill,
    enabled: Boolean = true,
    focusedScale: Float = FsFocus.SCALE,
    glow: Boolean = true,
    edgeOnTop: Boolean = false,
    interaction: FsInteraction = rememberFsInteraction(),
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val corner = radius.px
    val growth = FsRadius.FOCUS_GROWTH.px
    val thin = Hairline
    val thick = FocusBorder
    val glowWidth = GLOW_PX.px
    Box(
        modifier
            .fsPressable(interaction, enabled, onClick)
            .fsFocusable(interaction, focusedScale)
            .drawWithContent {
                val r = if (pill) size.height / 2 else corner.toPx() + (if (growCorners) growth.toPx() else 0f) * interaction.corner.value
                drawFill(interaction, colors, r, if (glow) glowWidth else null)
                if (!edgeOnTop) drawEdge(interaction, colors, r, thin, thick)
                drawContent()
                if (edgeOnTop) drawEdge(interaction, colors, r, thin, thick)
            },
        contentAlignment = contentAlignment,
        content = content,
    )
}

/** How far the focus glow reaches outside the edge, in design px. */
const val GLOW_PX = 10
private const val GLOW_RINGS = 5
private const val GLOW_ALPHA = 0.16f

private fun DrawScope.drawFill(s: FsInteraction, c: SurfaceColors, r: Float, glow: Dp?) {
    val edge = s.edge.value
    // Glow: a few faint rings outside the edge, fading outwards. Cheap on any GPU.
    if (glow != null && edge > 0f) {
        val step = glow.toPx() / GLOW_RINGS
        for (i in 1..GLOW_RINGS) {
            val out = step * i
            drawRoundRect(
                c.focusedBorder.copy(alpha = GLOW_ALPHA * edge * (1f - (i - 1f) / GLOW_RINGS)),
                topLeft = Offset(-out + step / 2, -out + step / 2),
                size = Size(size.width + 2 * out - step, size.height + 2 * out - step),
                cornerRadius = CornerRadius(r + out),
                style = Stroke(step),
            )
        }
    }
    drawRoundRect(lerp(c.container, c.focusedContainer, edge), cornerRadius = CornerRadius(r))
}

/** The edge sits inside the bounds, as Modifier.border draws it. */
private fun DrawScope.drawEdge(s: FsInteraction, c: SurfaceColors, r: Float, thin: Dp, thick: Dp) {
    val edge = s.edge.value
    val w = thin.toPx() + (thick.toPx() - thin.toPx()) * edge
    val color = lerp(c.border, c.focusedBorder, edge)
    if (color.alpha > 0f) drawRoundRect(
        color, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius((r - w / 2).coerceAtLeast(0f)), style = Stroke(w),
    )
}
