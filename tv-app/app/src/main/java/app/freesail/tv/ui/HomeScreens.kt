package app.freesail.tv.ui

import app.freesail.tv.R
import app.freesail.tv.util.t
import app.freesail.tv.util.Lang
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import app.freesail.tv.ui.components.AppTile
import app.freesail.tv.ui.components.ChipRow
import app.freesail.tv.ui.components.FsChip
import app.freesail.tv.ui.components.FsLink
import app.freesail.tv.ui.components.FsRow
import app.freesail.tv.ui.components.GRID_COLUMNS
import app.freesail.tv.ui.components.SurfaceColors
import app.freesail.tv.ui.theme.FsFocusGroup
import app.freesail.tv.ui.theme.FsRoles
import app.freesail.tv.ui.theme.fsReveal
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.freesail.tv.util.Chart
import app.freesail.tv.util.ChartAction
import app.freesail.tv.util.chartAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Text
import app.freesail.tv.Services
import app.freesail.tv.data.LeaderRow
import app.freesail.tv.data.Period
import app.freesail.tv.util.formatCount
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import app.freesail.tv.BuildConfig
import app.freesail.tv.util.resolveStorageUrl
import app.freesail.tv.util.LoadState
import app.freesail.tv.util.Loader
import coil3.compose.AsyncImage
import app.freesail.tv.ui.components.FsButton
import app.freesail.tv.ui.components.ButtonKind
import app.freesail.tv.data.repo.HomeFeed
import app.freesail.tv.ui.theme.FsShapes

internal val OFFLINE: String get() = t(R.string.offline)

/** Like/unlike with an optimistic count; shared by Home and Leaderboard. A refused like says "slow down". */
private suspend fun toggleLike(id: String, liked: Boolean): Boolean =
    runCatching { Services.account.setLiked(id, !liked) }.onFailure(::likeFailed).isSuccess

/** Says "slow down" when the server refused a like (roadmap PR 11); other failures stay quiet, as before. */
internal fun likeFailed(e: Throwable) {
    if (e is app.freesail.tv.data.LikeLimitedException) Services.notify(t(R.string.like_slow_down))
}

// =============================================================== Home (docs/designs/1-home.html)

class HomeVm : ViewModel() {
    var liked by mutableStateOf(false); private set

    /** The "Most liked" row and its top app (CatalogRepository.homeFeed), shown from the cache when there is one. */
    val data = Loader(viewModelScope, { OFFLINE }, cached = { Services.catalog.cachedHomeFeed() }) {
        val feed = Services.catalog.homeFeed()
        feed.hero?.let { h -> Services.account.isLiked(h.id)?.let { liked = it } }
        feed
    }.also { it.load() }

    fun toggleLike() {
        val h = data.value?.hero ?: return
        viewModelScope.launch {
            if (toggleLike(h.id, liked)) {
                liked = !liked
                val change = if (liked) 1 else -1
                data.update { it.copy(hero = it.hero?.copy(likeCount = it.hero.likeCount + change)) }
            }
        }
    }
}

@Composable
fun HomeScreen(onOpenApp: (String) -> Unit, onInstall: (String) -> Unit, onSeeAll: () -> Unit) {
    val vm: HomeVm = viewModel()
    Loaded(vm.data, { HomeSkeleton() }) { d -> HomeContent(vm, d, onOpenApp, onInstall, onSeeAll) }
}

@Composable
private fun HomeContent(vm: HomeVm, d: HomeFeed, onOpenApp: (String) -> Unit, onInstall: (String) -> Unit, onSeeAll: () -> Unit) {
    val hero = d.hero ?: run { Message(noneYet(Period.All)); return }
    val heroRow = d.rows.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(26.px)) {
        Row(Modifier.fillMaxWidth().fsReveal(0).heightIn(min = 280.px), horizontalArrangement = Arrangement.spacedBy(48.px), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.px)) {
                Text(t(if (d.weekly) R.string.home_hot else R.string.home_top).uppercase(Lang.locale), style = FsType.Eyebrow)
                // Long names step down in size so they fit on one line next to the cover.
                val titlePx = when { hero.name.length > 30 -> 46; hero.name.length > 18 -> 56; else -> 68 }
                Text(hero.name, style = grotesk(titlePx, tracking = -0.02f, lineHeight = 1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(hero.description, style = inter(17, color = FsColors.TextDim, lineHeight = 1.5f), maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 520.px))
                Row(horizontalArrangement = Arrangement.spacedBy(22.px), verticalAlignment = Alignment.CenterVertically) {
                    Likes(hero.likeCount); WorkingDot(hero.workingPct); CodeText(hero.shortCode)
                }
                Row(Modifier.padding(top = 6.px), horizontalArrangement = Arrangement.spacedBy(12.px)) {
                    val state = rememberInstallState(hero.packageName, hero.latest?.versionCode ?: 0, hero.certSha256)
                    MainActionButton(hero.packageName, state, { onInstall(hero.id) }, Modifier.topBarDownTarget())
                    UninstallButton(hero.packageName, state)
                    FsButton(if (vm.liked) t(R.string.liked) else t(R.string.like), vm::toggleLike)
                    FsButton(t(R.string.details), { onOpenApp(hero.id) }, kind = ButtonKind.Ghost)
                }
            }
            val cover = resolveStorageUrl(hero.coverUrl, BuildConfig.SUPABASE_URL)
            // With a cover: the cover (16:9, the hero's height) with the icon over its corner.
            // Without one: the big icon on its own, as before.
            Box(Modifier.size(if (cover != null) 440.px else 340.px, 280.px)) {
                if (cover != null) {
                    AsyncImage(cover, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.align(Alignment.TopEnd).size(400.px, 225.px)
                            .glass(FsShapes.Card, Color(0xFF12151B), Color(0xFF23262E)).clip(FsShapes.Card))
                    AppIcon(hero.iconUrl, hero.name, 96.px, Modifier.align(Alignment.BottomStart).offset(x = 4.px, y = (-6).px), radius = 24.px)
                } else {
                    AppIcon(hero.iconUrl, hero.name, 250.px, Modifier.align(Alignment.TopEnd).offset(x = (-40).px, y = 10.px), radius = 60.px)
                }
                if (d.weekly && heroRow != null && heroRow.periodLikes > 0) {
                    Column(
                        Modifier.align(if (cover != null) Alignment.BottomEnd else Alignment.BottomStart).offset(y = (-18).px)
                            .glass(FsShapes.Medium, FsColors.Chip, Color.White.copy(alpha = 0.1f))
                            .padding(horizontal = 16.px, vertical = 12.px),
                        verticalArrangement = Arrangement.spacedBy(2.px),
                    ) {
                        Text("+${formatCount(heroRow.periodLikes.toInt())}", style = inter(22, 700, FsColors.Accent))
                        Text(t(R.string.likes_this_week), style = inter(12, color = FsColors.TextDim))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().fsReveal(1), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(t(if (d.weekly) R.string.most_liked_week else R.string.most_liked), style = inter(19, 600))
            FsLink(t(R.string.see_all), onSeeAll)
        }
        FsFocusGroup {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.px)) {
                d.rows.take(GRID_COLUMNS).forEachIndexed { i, r ->
                    AppTile(r.name, r.iconUrl, if (d.weekly) r.periodLikes.toInt() else r.likeCount, r.workingPct,
                        Modifier.weight(1f).fsReveal(i + 2).returnFocusTarget(r.appId)) { onOpenApp(r.appId) }
                }
                repeat(GRID_COLUMNS - d.rows.size.coerceAtMost(GRID_COLUMNS)) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// =============================================================== Leaderboard (docs/designs/2-leaderboard.html)

class LeaderboardVm : ViewModel() {
    /** The chosen period. The rows on screen may still be the last one's: see [Chart.period]. */
    var period by mutableStateOf(Period.Week); private set
    var focused by mutableStateOf<LeaderRow?>(null); private set
    var liked by mutableStateOf(false); private set
    /** A new period shows its first app, unless a row was chosen while it loaded. */
    private var startAtTop = false

    /** Package and version of each app, to show Install, Update or Open (see [chartAction]). */
    val apps = Loader(viewModelScope, { OFFLINE }, cached = { Services.catalog.cachedApps()?.associateBy { it.id } }) {
        Services.catalog.allApps().associateBy { it.id }
    }
    /** The chart for [period]; a refresh keeps the focused app's panel if it's still listed. */
    val chart = Loader(viewModelScope, { OFFLINE }, cached = { period.let { p -> Services.catalog.cachedLeaderboard(p)?.let { show(p, it) } } }) {
        val p = period
        val rows = Services.catalog.leaderboard(p)
        if (apps.state is LoadState.Failed) apps.retry() // the network is back
        show(p, rows)
    }

    private fun show(p: Period, rows: List<LeaderRow>): Chart {
        val keep = if (startAtTop) null else rows.firstOrNull { it.appId == focused?.appId }
        startAtTop = false
        if (keep != null) focused = keep else { focused = null; focusApp(rows.firstOrNull()) }
        return Chart(p, rows)
    }

    init {
        chart.load()
        apps.load()
    }

    /** The rows stay while the new period loads, so nothing flashes and focus keeps its place. */
    fun select(p: Period) {
        if (p == period && chart.state !is LoadState.Failed) return
        period = p
        startAtTop = true
        chart.reload(keepContent = true)
    }

    /** A row took focus on the remote. */
    fun focus(row: LeaderRow) {
        startAtTop = false
        focusApp(row)
    }

    private fun focusApp(row: LeaderRow?) {
        if (row == null || row.appId == focused?.appId) return
        focused = row
        liked = false
        viewModelScope.launch { liked = Services.account.isLiked(row.appId) ?: false }
    }

    fun toggleLike() {
        val f = focused ?: return
        viewModelScope.launch {
            if (toggleLike(f.appId, liked)) {
                liked = !liked
                val d = if (liked) 1 else -1
                val updated = f.copy(likeCount = f.likeCount + d, periodLikes = f.periodLikes + d)
                focused = updated
                chart.update { c -> c.copy(rows = c.rows.map { if (it.appId == f.appId) updated else it }) }
            }
        }
    }
}

private fun periodLabel(p: Period) = t(when (p) { Period.Week -> R.string.period_week; Period.Month -> R.string.period_month; Period.All -> R.string.period_all; Period.Rising -> R.string.period_rising })
private fun periodPhrase(p: Period) = t(when (p) { Period.Week -> R.string.phrase_week; Period.Month -> R.string.phrase_month; Period.All -> R.string.phrase_all; Period.Rising -> R.string.phrase_rising })
private fun noneYet(p: Period) = t(when (p) { Period.Week -> R.string.none_week; Period.Month -> R.string.none_month; Period.All -> R.string.none_all; Period.Rising -> R.string.none_rising })

@Composable
fun LeaderboardScreen(onOpenApp: (String) -> Unit, onInstall: (String) -> Unit) {
    val vm: LeaderboardVm = viewModel()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.apps.refreshIfStale() }
    val chosenChip = remember { FocusRequester() }
    Column(verticalArrangement = Arrangement.spacedBy(24.px)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.px), verticalAlignment = Alignment.Bottom) {
                Text(t(R.string.leaderboard), style = grotesk(34, tracking = -0.02f))
                Text(t(R.string.ranked_by_likes), style = inter(14, color = FsColors.TextFaint), modifier = Modifier.padding(bottom = 4.px))
            }
            ChipRow {
                Period.entries.forEach { p ->
                    val chosen = p == vm.period
                    // Down from the top bar lands here; by position alone it would go to Settings.
                    FsChip(periodLabel(p), chosen, { vm.select(p) }, if (chosen) Modifier.topBarDownTarget().focusRequester(chosenChip) else Modifier)
                }
            }
        }
        // When what had focus below goes away (a row that isn't in the new chart, Try again), it moves to the chosen period.
        Box(Modifier.keepFocus(vm.chart.state::class to vm.chart.value?.period, chosenChip)) {
            Loaded(vm.chart, { ListSkeleton(rows = 7, modifier = Modifier.fillMaxWidth()) }) { chart ->
                if (chart.rows.isEmpty()) { Message(noneYet(chart.period)); return@Loaded }
                val list = rememberLazyListState()
                var listFocused by remember { mutableStateOf(false) }
                // Another period's rows arrived: back to the top, unless focus is on a row that's still there.
                var shown by remember { mutableStateOf(chart.period) }
                LaunchedEffect(chart.period) {
                    if (chart.period == shown) return@LaunchedEffect
                    shown = chart.period
                    if (listFocused) withFrameNanos {} // a row that went away has lost focus by then
                    if (!listFocused) list.scrollToItem(0)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.px)) {
                    LazyColumn(
                        // Dimmed while these are still the last period's rows.
                        Modifier.weight(1f).alpha(if (chart.period == vm.period) 1f else 0.5f).onFocusChanged { listFocused = it.hasFocus },
                        state = list, verticalArrangement = Arrangement.spacedBy(8.px), contentPadding = PaddingValues(bottom = 24.px),
                    ) {
                        itemsIndexed(chart.rows, key = { _, r -> r.appId }) { i, row -> LeaderRowItem(row, chart.period, { vm.focus(row) }, Modifier.fsReveal(i)) { onOpenApp(row.appId) } }
                    }
                    vm.focused?.let { f ->
                        LeaderPanel(
                            f, chartAction(f.appId, vm.apps.state), chart.period, vm.liked,
                            onInstall = { onInstall(f.appId) }, onDetails = { onOpenApp(f.appId) }, onRetry = vm.apps::retry, onLike = vm::toggleLike,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderRowItem(row: LeaderRow, period: Period, onFocus: () -> Unit, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    FsRow(
        onClick, modifier.returnFocusTarget(row.appId).onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() },
        colors = SurfaceColors(FsColors.Row, FsRoles.surfaceContainerHigh, Color.Transparent),
        // The rows sit closer together than the glow is wide.
        glow = false, padding = PaddingValues(horizontal = 20.px, vertical = 12.px), gap = 20.px,
    ) {
        Text("%02d".format(row.rank), style = grotesk(40, lineHeight = 1f, color = if (focused) FsColors.Text else FsColors.RankDim), modifier = Modifier.width(56.px))
        AppIcon(row.iconUrl, row.name, 46.px, radius = 14.px)
        Column(Modifier.weight(1f)) {
            Text(row.name, style = inter(17, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.developerName, style = inter(13, color = FsColors.TextFaint), maxLines = 1)
        }
        WorkingChip(row.workingPct)
        Text(
            formatCount(if (period == Period.All) row.likeCount else row.periodLikes.toInt()),
            style = grotesk(22, color = if (focused) FsColors.Accent else FsColors.Text),
            textAlign = TextAlign.End, modifier = Modifier.width(76.px),
        )
    }
}

@Composable
private fun LeaderPanel(
    f: LeaderRow, action: ChartAction, period: Period, liked: Boolean,
    onInstall: () -> Unit, onDetails: () -> Unit, onRetry: () -> Unit, onLike: () -> Unit,
) {
    Column(
        Modifier.width(380.px).fillMaxHeight().padding(bottom = 24.px).glass(FsShapes.Large).padding(26.px),
        verticalArrangement = Arrangement.spacedBy(16.px),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.px), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(f.iconUrl, f.name, 56.px, radius = 16.px)
            Column {
                Text(f.name, style = inter(19, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t(R.string.rank_phrase, f.rank, periodPhrase(period)), style = inter(13, color = FsColors.TextFaint))
            }
        }
        Column {
            Text(formatCount(f.likeCount), style = grotesk(80, tracking = -0.03f, lineHeight = 0.95f))
            Row(Modifier.padding(top = 6.px)) {
                Text(t(R.string.likes_word), style = inter(14, color = FsColors.TextDim))
                if (period == Period.Week || period == Period.Month) {
                    Text(" · ", style = inter(14, color = FsColors.TextDim))
                    Text("+${formatCount(f.periodLikes.toInt())} ${periodPhrase(period)}", style = inter(14, 600, FsColors.Accent))
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.px)) {
            val pct = f.workingPct
            if (pct == null) Text(t(R.string.not_enough_reports_yet), style = inter(14, color = FsColors.TextFaint))
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(t(R.string.pct_working_label, pct.toInt()), style = inter(14, 600, FsColors.Working))
                Text(t(R.string.pct_broken_label, 100 - pct.toInt()), style = inter(14, 600, FsColors.Broken))
            }
            SplitBar(pct, 8)
        }
        Box(Modifier.fillMaxWidth().height(1.px).background(FsColors.GlassBorder))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(t(R.string.short_code), style = inter(14, color = FsColors.TextDim))
            Text(f.shortCode ?: "—", style = grotesk(26, tracking = 0.08f))
        }
        Spacer(Modifier.weight(1f))
        var sharing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        val app = (action as? ChartAction.Known)?.app
        val state = rememberInstallState(app?.packageName.orEmpty(), (action as? ChartAction.Known)?.versionCode ?: 0, app?.certSha256.orEmpty())
        val main = remember { FocusRequester() }
        Row(Modifier.keepFocus(action::class to state, main), horizontalArrangement = Arrangement.spacedBy(10.px)) {
            val button = Modifier.weight(1f).focusRequester(main)
            when (action) {
                is ChartAction.Known -> {
                    MainActionButton(action.app.packageName, state, onInstall, button, sizePx = 15, padH = 0)
                    UninstallButton(action.app.packageName, state, Modifier.weight(1f), sizePx = 15, padH = 0)
                }
                ChartAction.Checking -> FsButton(t(R.string.upd_checking), {}, button, enabled = false, sizePx = 15, padH = 0)
                ChartAction.Retry -> FsButton(t(R.string.try_again), onRetry, button, sizePx = 15, padH = 0)
                ChartAction.Details -> FsButton(t(R.string.details), onDetails, button, kind = ButtonKind.Primary, sizePx = 15, padH = 0)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.px)) {
            FsButton(if (liked) t(R.string.liked) else t(R.string.like), onLike, Modifier.weight(1f), sizePx = 15, padH = 0)
            f.shortCode?.let { FsButton(t(R.string.share), { sharing = true }, Modifier.weight(1f), kind = ButtonKind.Ghost, sizePx = 15, padH = 0) }
        }
        f.shortCode?.let { code -> if (sharing) ShareDialog(code, f.name, onClose = { sharing = false }) }
    }
}
