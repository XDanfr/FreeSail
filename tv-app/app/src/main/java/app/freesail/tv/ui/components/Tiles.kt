package app.freesail.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Text
import app.freesail.tv.data.AppSummary
import app.freesail.tv.ui.AppIcon
import app.freesail.tv.ui.SplitBar
import app.freesail.tv.ui.inter
import app.freesail.tv.ui.px
import app.freesail.tv.ui.returnFocusTarget
import app.freesail.tv.ui.theme.FsRoles
import app.freesail.tv.ui.theme.fsReveal
import app.freesail.tv.ui.workingColor
import app.freesail.tv.util.formatCount

/** Corner of tiles and list rows, from the designs (between Medium and Card). */
const val TILE_RADIUS = 20
/** Tiles per row in a grid. */
const val GRID_COLUMNS = 6

/** An app in a row or grid: icon, name, likes, and whether it works. */
@Composable
fun AppTile(name: String, icon: String?, likes: Int, pct: Double?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FsCard(onClick, modifier, radius = TILE_RADIUS) {
        Column(Modifier.padding(14.px), verticalArrangement = Arrangement.spacedBy(8.px)) {
            AppIcon(icon, name, 48.px, radius = 14.px)
            Text(name, style = inter(15, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatCount(likes), style = inter(13, 600, FsRoles.primary))
                Text(pct?.let { "${it.toInt()}%" } ?: "–", style = inter(13, 400, pct?.let(::workingColor) ?: FsRoles.onSurfaceFaint))
            }
            SplitBar(pct, 4, single = true)
        }
    }
}

/** Apps in rows of [GRID_COLUMNS] (Browse, Search). [onEnd] is called near the end of what's loaded, for the next page. */
@Composable
fun AppGrid(apps: List<AppSummary>, grid: LazyGridState, onOpenApp: (String) -> Unit, onEnd: () -> Unit) {
    LaunchedEffect(grid, apps.size) {
        snapshotFlow { grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last -> if (last >= apps.size - GRID_COLUMNS) onEnd() }
    }
    LazyVerticalGrid(
        GridCells.Fixed(GRID_COLUMNS), state = grid, contentPadding = PaddingValues(vertical = 16.px),
        horizontalArrangement = Arrangement.spacedBy(27.px), verticalArrangement = Arrangement.spacedBy(27.px),
    ) {
        itemsIndexed(apps, key = { _, a -> a.id }) { i, a ->
            AppTile(a.name, a.iconUrl, a.likeCount, a.workingPct, Modifier.fsReveal(i).returnFocusTarget(a.id)) { onOpenApp(a.id) }
        }
    }
}

/**
 * A full-width list row (Charts, My apps). It doesn't grow on focus: at this width
 * 5% would push it past the screen's margins.
 */
@Composable
fun FsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    radius: Int = TILE_RADIUS,
    colors: SurfaceColors = CardColors,
    glow: Boolean = true,
    padding: PaddingValues,
    gap: Dp,
    content: @Composable RowScope.() -> Unit,
) = FsSurface(onClick, modifier.fillMaxWidth(), colors, radius = radius, focusedScale = 1f, glow = glow) {
    Row(Modifier.fillMaxWidth().padding(padding), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap), content = content)
}
