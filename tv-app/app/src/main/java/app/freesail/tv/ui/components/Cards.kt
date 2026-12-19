package app.freesail.tv.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.freesail.tv.ui.theme.FsFocus
import app.freesail.tv.ui.theme.FsRadius
import app.freesail.tv.ui.theme.FsRoles

/** Card colours: glass that brightens on focus, with the accent edge. */
val CardColors get() = SurfaceColors(FsRoles.surfaceContainerLow, FsRoles.surfaceContainerHigh, FsRoles.outline)

/**
 * A focusable glass card: 22px corners growing to 28px on focus. Full-width
 * rows pass [focusedScale] = 1f.
 */
@Composable
fun FsCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    radius: Int = FsRadius.CARD,
    colors: SurfaceColors = CardColors,
    focusedScale: Float = FsFocus.SCALE,
    pill: Boolean = false,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) = FsSurface(onClick, modifier, colors, radius = radius, pill = pill, focusedScale = focusedScale, contentAlignment = contentAlignment, content = content)
