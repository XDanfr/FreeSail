package app.freesail.tv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import app.freesail.tv.ui.theme.FsRoles
import app.freesail.tv.util.Tone

/** The trust check's own colours: never the green and red of people's working/broken reports (SPEC §7). */
fun trustColor(tone: Tone): Color = when (tone) {
    Tone.Good -> FsRoles.trustClean
    Tone.Warn -> FsRoles.trustWarn
    Tone.Bad -> FsRoles.trustFlagged
    Tone.Neutral -> FsRoles.onSurfaceVariant
}

/**
 * The scan result's icon, so it doesn't rest on colour alone: a shield with a tick
 * (clean), a "!" triangle (objections), a shield with a cross (flagged) or an empty
 * shield (not scanned yet). Drawn, like SearchIcon; the words beside it say the same.
 */
@Composable
fun TrustIcon(tone: Tone, size: Dp, modifier: Modifier = Modifier) = Canvas(modifier.size(size)) {
    val w = this.size.minDimension
    val color = trustColor(tone)
    val stroke = Stroke(w * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun at(x: Float, y: Float) = Offset(w * x, w * y)
    fun lines(p: List<Offset>) = Path().apply { moveTo(p[0].x, p[0].y); p.drop(1).forEach { lineTo(it.x, it.y) } }
    if (tone == Tone.Warn) {
        drawPath(lines(listOf(at(0.5f, 0.1f), at(0.94f, 0.88f), at(0.06f, 0.88f))).apply { close() }, color, style = stroke)
        drawLine(color, at(0.5f, 0.38f), at(0.5f, 0.58f), stroke.width, StrokeCap.Round)
        drawCircle(color, w * 0.06f, at(0.5f, 0.74f))
        return@Canvas
    }
    drawPath(Path().apply {
        moveTo(w * 0.5f, w * 0.06f)
        lineTo(w * 0.86f, w * 0.2f)
        lineTo(w * 0.86f, w * 0.48f)
        cubicTo(w * 0.86f, w * 0.7f, w * 0.7f, w * 0.87f, w * 0.5f, w * 0.94f)
        cubicTo(w * 0.3f, w * 0.87f, w * 0.14f, w * 0.7f, w * 0.14f, w * 0.48f)
        lineTo(w * 0.14f, w * 0.2f)
        close()
    }, color, style = stroke)
    when (tone) {
        Tone.Good -> drawPath(lines(listOf(at(0.34f, 0.51f), at(0.46f, 0.63f), at(0.67f, 0.39f))), color, style = stroke)
        Tone.Bad -> {
            drawLine(color, at(0.38f, 0.39f), at(0.62f, 0.63f), stroke.width, StrokeCap.Round)
            drawLine(color, at(0.62f, 0.39f), at(0.38f, 0.63f), stroke.width, StrokeCap.Round)
        }
        else -> {}
    }
}
