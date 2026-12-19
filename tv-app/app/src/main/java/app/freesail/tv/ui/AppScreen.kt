package app.freesail.tv.ui

import app.freesail.tv.R
import app.freesail.tv.util.t
import app.freesail.tv.util.Lang
import android.app.Application
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Text
import app.freesail.tv.BuildConfig
import app.freesail.tv.Services
import app.freesail.tv.data.AppDetail
import app.freesail.tv.data.MyReport
import app.freesail.tv.data.Report
import app.freesail.tv.data.SourceInfo
import app.freesail.tv.data.Version
import app.freesail.tv.install.InstallState
import app.freesail.tv.install.Progress
import app.freesail.tv.install.Installed
import app.freesail.tv.install.UnknownSources
import app.freesail.tv.install.installState
import app.freesail.tv.install.listingCert
import app.freesail.tv.util.Loader
import app.freesail.tv.util.Tone
import app.freesail.tv.util.TrustLine
import app.freesail.tv.util.ageLabel
import app.freesail.tv.util.ageOf
import app.freesail.tv.util.joinNames
import app.freesail.tv.util.permissionFacts
import app.freesail.tv.util.scanLine
import app.freesail.tv.util.signerLine
import app.freesail.tv.util.sourceLine
import app.freesail.tv.util.androidVersionName
import app.freesail.tv.util.formatCount
import app.freesail.tv.util.formatSize
import app.freesail.tv.util.galleryImages
import app.freesail.tv.util.resolveStorageUrl
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import app.freesail.tv.ui.components.FsButton
import app.freesail.tv.ui.components.FsLink
import app.freesail.tv.ui.components.FsSurface
import app.freesail.tv.ui.components.SurfaceColors
import app.freesail.tv.ui.theme.FsRadius
import app.freesail.tv.ui.components.ButtonKind
import app.freesail.tv.ui.theme.FsShapes

/** The app is gone (removed, hidden, or never existed): not worth a Try again. */
private class AppUnavailable : Exception()

class AppVm(app: Application) : AndroidViewModel(app) {
    private var appId: String? = null
    /** The page's data (roadmap PR 10): skeleton, error with Try again, refresh on resume. */
    val page = Loader(
        viewModelScope, { if (it is AppUnavailable) t(R.string.app_unavailable) else OFFLINE },
        cached = { appId?.let { Services.catalog.cachedApp(it) }?.also { refreshInstalled(it) } },
    ) {
        val id = appId!!
        val d = Services.catalog.app(id) ?: throw AppUnavailable()
        refreshInstalled(d)
        Services.installs.restoreFailure(d.packageName)
        // The rest fills in after the page shows (each has its own fallback).
        viewModelScope.launch {
            reports = runCatching { Services.catalog.recentReports(id) }.getOrDefault(reports)
            // Servers without app_source yet: the card falls back to the link's domain.
            source = runCatching { Services.catalog.appSource(id) }.getOrNull()
            liked = Services.account.isLiked(id) ?: liked
            mine = d.latest?.let { v -> runCatching { Services.account.myReport(v.id) }.getOrNull() }
        }
        d
    }
    val detail: AppDetail? get() = page.value
    var reports by mutableStateOf<List<Report>>(emptyList()); private set
    /** The tracked source (kind and domain), when FreeSail follows one. */
    var source by mutableStateOf<SourceInfo?>(null); private set
    var liked by mutableStateOf(false); private set
    var state by mutableStateOf<InstallState>(InstallState.NotInstalled); private set
    /** The download and install run in [Services.installs], so they carry on after Back; this page just shows them. */
    val progress: Progress get() = detail?.let { Services.installs.progress(it.packageName) } ?: Progress.Idle
    var reported by mutableStateOf<String?>(null); private set
    /** This TV's own working/broken report on the latest version, if any. */
    var mine by mutableStateOf<MyReport?>(null); private set
    /** "Install" pressed on Home/Leaderboard: start once, as soon as the page has loaded. */
    var autoInstallHandled = false

    fun load(id: String) {
        if (appId == id) return
        appId = id
        page.load()
    }

    fun refreshInstalled(d: AppDetail? = detail) {
        val v = d?.latest ?: return
        state = installState(Services.installed.info(d.packageName), v.versionCode, d.certSha256)
    }

    fun install() {
        val d = detail ?: return
        val v = d.latest ?: return
        Services.installs.install(
            d.id, v.id, v.apkUrl, v.fileSha256, v.fileSize,
            d.packageName, v.versionCode, listingCert(d.certSha256, v.certSha256),
        )
    }

    /** Stops a download in progress; the page then reports "Download cancelled." */
    fun cancelDownload() {
        detail?.let { Services.installs.cancel(it.packageName) }
    }

    /** This page has shown the install failure. */
    fun failureShown() {
        detail?.let { Services.installs.acknowledgeFailure(it.packageName) }
    }

    fun toggleLike() {
        val d = detail ?: return
        viewModelScope.launch {
            runCatching { Services.account.setLiked(d.id, !liked) }.onSuccess {
                liked = !liked
                val change = if (liked) 1 else -1
                page.update { it.copy(likeCount = it.likeCount + change) }
            }.onFailure(::likeFailed)
        }
    }

    fun report(working: Boolean) {
        val d = detail ?: return
        val v = d.latest ?: return
        viewModelScope.launch {
            runCatching { Services.account.report(d.id, v.id, working) }
                .onSuccess { mine = it; reported = null; refreshReports() }
                .onFailure { reported = t(R.string.save_failed) }
        }
    }

    fun noteSaved(note: String?) {
        mine = mine?.copy(note = note)
        refreshReports()
    }

    private fun refreshReports() {
        val d = detail ?: return
        viewModelScope.launch { reports = runCatching { Services.catalog.recentReports(d.id) }.getOrDefault(reports) }
    }
}

/** App page, docs/designs/3-app-page.html. */
@Composable
fun AppScreen(appId: String, autoInstall: Boolean, onBack: () -> Unit, needsSetup: () -> Unit) {
    val vm: AppVm = viewModel(key = "app-$appId")
    LaunchedEffect(appId) { vm.load(appId) }
    // Back from Android's installer dialog or Settings: re-check what's installed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshInstalled() }
    // The installed-app index was rebuilt (an app was installed, updated or removed).
    LaunchedEffect(Services.installed.index) { vm.refreshInstalled() }
    LaunchedEffect(vm.progress) { if (vm.progress is Progress.Failed) vm.failureShown() }

    Loaded(vm.page, { AppSkeleton() }) { d -> AppPage(vm, d, autoInstall, onBack, needsSetup) }
}

@Composable
private fun AppPage(vm: AppVm, d: AppDetail, autoInstall: Boolean, onBack: () -> Unit, needsSetup: () -> Unit) {
    val context = LocalContext.current
    val startInstall = { if (!UnknownSources.allowed(context)) needsSetup() else vm.install() }

    LaunchedEffect(d.id) {
        if (autoInstall && !vm.autoInstallHandled) {
            vm.autoInstallHandled = true
            if (vm.state == InstallState.NotInstalled || vm.state == InstallState.UpdateAvailable) startInstall()
        }
    }
    val primaryFocus = remember { FocusRequester() }
    // The page opens on its main button. After that InstallButtons keeps focus in place, and only if it was there.
    LaunchedEffect(d.id) { runCatching { primaryFocus.requestFocus() } }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(22.px)) {
        Hero(vm, d, primaryFocus, onBack, startInstall)
        Row(Modifier.fillMaxWidth().weight(1f).padding(bottom = 32.px), horizontalArrangement = Arrangement.spacedBy(18.px)) {
            Card { Screenshots(d) }
            Card { Working(vm, d) }
            Card { Trust(vm, d) }
        }
    }
}

@Composable
private fun Hero(vm: AppVm, d: AppDetail, focus: FocusRequester, onBack: () -> Unit, onInstall: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 320.px).glass(FsShapes.Large, FsColors.GlassHero, FsColors.HeroBorder)
            .padding(horizontal = 34.px, vertical = 28.px),
    ) {
        // Big tilted icon bleeding off the top-right corner (clipped by the card). Like the
        // design's position: absolute, it doesn't size the card: matchParentSize leaves the
        // height to the text, so the cards below keep their room (the trust check needs it).
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier.align(Alignment.TopEnd).wrapContentSize(Alignment.TopEnd, unbounded = true)
                    .offset(x = (34 + 50).px, y = (-28 - 60).px).rotate(-10f),
            ) { AppIcon(d.iconUrl, d.name, 400.px, radius = 100.px) }
        }
        Column(Modifier.widthIn(max = 860.px), verticalArrangement = Arrangement.spacedBy(12.px)) {
            FsLink(t(R.string.back_link), onBack, padH = 8, padV = 2)
            val eyebrow = listOfNotNull(d.modifiedOf?.let { t(R.string.modified_version, it.name) }) + d.tags.take(2)
            if (eyebrow.isNotEmpty()) Text(eyebrow.joinToString(" · ").uppercase(Lang.locale), style = FsType.Eyebrow, maxLines = 1)
            // Long names step down in size so they fit on one line (the hero card is only as tall as it needs to be).
            val titlePx = when { d.name.length > 30 -> 40; d.name.length > 20 -> 48; else -> 60 }
            Text(d.name, style = grotesk(titlePx, tracking = -0.02f, lineHeight = 1f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 680.px))
            Text(
                listOf(d.description.trim().ifBlank { t(R.string.no_description) }, d.developerName.takeIf { it.isNotBlank() }?.let { t(R.string.by_developer, it) })
                    .filterNotNull().joinToString(" "),
                style = inter(16, color = FsColors.TextDim, lineHeight = 1.5f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 680.px),
            )
            Row(Modifier.padding(top = 8.px), horizontalArrangement = Arrangement.spacedBy(12.px), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.keepFocus(vm.state to vm.progress::class, focus),
                    horizontalArrangement = Arrangement.spacedBy(12.px), verticalAlignment = Alignment.CenterVertically,
                ) { InstallButtons(vm, d, focus, onInstall) }
                FsButton("${t(if (vm.liked) R.string.liked else R.string.like)} · ${formatCount(d.likeCount)}", vm::toggleLike)
                // Share needs a code (every live app has one).
                var sharing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                d.shortCode?.let { code ->
                    FsButton(t(R.string.share), { sharing = true }, kind = ButtonKind.Ghost)
                    if (sharing) ShareDialog(code, d.name, onClose = { sharing = false })
                }
                if (vm.state == InstallState.NotInstalled) Box(Modifier.padding(start = 8.px)) { CodeText(d.shortCode) }
            }
            // Under the buttons (the hero grows to fit), clear of the big icon: some messages,
            // like a changed file's, take two or three lines.
            (vm.progress as? Progress.Failed)?.let {
                Text(it.message, style = inter(14, 600, FsColors.Accent, lineHeight = 1.4f), maxLines = 3, modifier = Modifier.widthIn(max = 680.px))
            }
            if (vm.state == InstallState.SignedDifferently) {
                Text(t(R.string.other_source), style = inter(13, color = FsColors.TextFaint))
            }
        }
    }
}

@Composable
private fun InstallButtons(vm: AppVm, d: AppDetail, focus: FocusRequester, onInstall: () -> Unit) {
    val context = LocalContext.current
    val v = d.latest
    val main = Modifier.focusRequester(focus)
    val size = v?.fileSize?.let { " · ${formatSize(it)}" }.orEmpty()
    val open: @Composable (Modifier) -> Unit = { m ->
        Installed.launchIntent(context, d.packageName)?.let { intent ->
            FsButton(t(R.string.open), { context.startActivity(intent) }, m, kind = ButtonKind.Primary)
        }
    }
    when {
        v == null -> FsButton(t(R.string.not_available), {}, main, enabled = false)
        (v.minSdk ?: 0) > Build.VERSION.SDK_INT -> FsButton(t(R.string.needs_android, androidVersionName(v.minSdk!!)), {}, main, enabled = false)
        else -> when (val p = vm.progress) {
            // One button for both steps, so the waves can ease flat as the download completes.
            is Progress.Downloading, Progress.Installing -> DownloadProgressButton(
                text = when {
                    p == Progress.Installing -> t(R.string.verified_installing)
                    (p as Progress.Downloading).fraction == null -> t(R.string.downloading_unknown)
                    else -> t(R.string.downloading, (p.fraction!! * 100).toInt())
                },
                fraction = if (p is Progress.Downloading) p.fraction else 1f,
                modifier = main,
                isActive = p is Progress.Downloading,
                onCancel = if (p is Progress.Downloading) vm::cancelDownload else null,
            )
            else -> when (vm.state) {
                InstallState.NotInstalled -> FsButton(t(R.string.install) + size, onInstall, main, kind = ButtonKind.Primary, padH = 32)
                InstallState.UpdateAvailable -> { FsButton(t(R.string.update) + size, onInstall, main, kind = ButtonKind.Primary, padH = 32); open(Modifier) }
                InstallState.UpToDate, InstallState.SignedDifferently -> open(main)
            }
        }
    }
    if (vm.progress !is Progress.Downloading && vm.progress !is Progress.Installing) UninstallButton(d.packageName, vm.state)
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f).fillMaxHeight().glass(FsShapes.Card).padding(20.px),
        verticalArrangement = Arrangement.spacedBy(12.px), content = content,
    )
}

@Composable
private fun CardTitle(text: String) = Text(text, style = inter(16, 600))

/**
 * Every screenshot (the cover first) in a row the remote moves through; the row
 * scrolls by itself as focus moves. OK opens the full-screen viewer.
 */
@Composable
private fun ColumnScope.Screenshots(d: AppDetail) {
    val shots = remember(d.id) { galleryImages(d.coverUrl, d.previewUrls) }
    var focused by remember { mutableIntStateOf(0) }
    var viewing by rememberSaveable { mutableStateOf<Int?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        CardTitle(t(R.string.screenshots))
        if (shots.size > 1) Text(t(R.string.n_of_m, focused + 1, shots.size), style = inter(13, color = FsColors.TextFaint))
    }
    if (shots.isEmpty()) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(FsShapes.Button).background(Color(0xFF12151B)), contentAlignment = Alignment.Center) {
            Text(t(R.string.no_screenshots), style = inter(13, color = FsColors.TextFaint))
        }
        return
    }
    // Vertical padding leaves room for the focused picture to grow without being clipped.
    // Pictures take the card's height (16:9 from there), so they fit however wide the card is.
    LazyRow(
        Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.px),
        contentPadding = PaddingValues(vertical = 6.px, horizontal = 4.px),
    ) {
        itemsIndexed(shots) { i, url ->
            FsSurface(
                { viewing = i },
                Modifier.fillParentMaxHeight().aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                    .onFocusChanged { if (it.isFocused) focused = i },
                colors = SurfaceColors(Color(0xFF12151B), Color(0xFF12151B), FsColors.GlassBorder),
                // The picture fills the tile: its corners stay put and the edge goes on top of it.
                radius = FsRadius.BUTTON, growCorners = false, focusedScale = 1.03f, edgeOnTop = true,
            ) {
                AsyncImage(resolveStorageUrl(url, BuildConfig.SUPABASE_URL), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(FsShapes.Button))
            }
        }
    }
    viewing?.let { ScreenshotViewer(shots, it, onClose = { viewing = null }) }
}

@Composable
private fun ColumnScope.Working(vm: AppVm, d: AppDetail) {
    val pct = d.workingPct
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        CardTitle(t(R.string.is_it_working))
        if (pct != null) Text(t(R.string.pct_working, pct.toInt()), style = inter(14, 700, workingColor(pct)))
        else Text(t(R.string.not_enough_reports), style = inter(13, color = FsColors.TextFaint))
    }
    SplitBar(pct, 6)
    val canReport = vm.state == InstallState.UpToDate || vm.state == InstallState.UpdateAvailable
    var noting by rememberSaveable { mutableStateOf(false) }
    val shown = vm.reports.take(if (canReport) 2 else 3)
    if (shown.isEmpty()) Text(t(R.string.no_reports), style = inter(14, color = FsColors.TextFaint))
    Column(verticalArrangement = Arrangement.spacedBy(10.px)) {
        shown.forEach { r ->
            val ok = r.kind == "working"
            Row(horizontalArrangement = Arrangement.spacedBy(10.px), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.px).clip(CircleShape).background(if (ok) FsColors.Working else FsColors.Broken))
                Text(
                    t(if (ok) R.string.works_on else R.string.broken_on, r.deviceModel ?: t(R.string.a_tv)), style = inter(14),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text(ageLabel(r.createdAt), style = inter(13, color = FsColors.TextFaint))
            }
            r.note?.let {
                Text(
                    "\u201C$it\u201D", style = inter(13, 400, FsColors.TextDim, lineHeight = 1.4f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 18.px),
                )
            }
        }
    }
    Spacer(Modifier.weight(1f))
    if (canReport) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.px), verticalAlignment = Alignment.CenterVertically) {
            val mine = vm.mine
            FsButton((if (mine?.kind == "working") "✓ " else "") + t(R.string.it_works), { vm.report(true) }, sizePx = 13, padH = 14)
            FsButton((if (mine?.kind == "broken") "✓ " else "") + t(R.string.its_broken), { vm.report(false) }, sizePx = 13, padH = 14)
            if (mine != null) FsButton(if (mine.note == null) t(R.string.add_note) else t(R.string.edit_note), { noting = true }, sizePx = 13, padH = 14)
            vm.reported?.let { Text(it, style = inter(12, color = FsColors.TextFaint)) }
        }
        val mine = vm.mine
        val v = d.latest
        if (noting && mine != null && v != null) {
            NoteDialog(d.name, v.id, mine.id, mine.note, onSaved = vm::noteSaved, onClose = { noting = false })
        }
    } else Text(t(R.string.install_to_report), style = inter(13, color = FsColors.TextFaint))
}

/**
 * Trust check (docs/designs/3-app-page.html, roadmap PR 8): the scan and the
 * signer, what the app can access, where the file comes from, and the version.
 */
@Composable
private fun ColumnScope.Trust(vm: AppVm, d: AppDetail) {
    CardTitle(t(R.string.trust_check))
    val v = d.latest
    if (v == null) {
        Text(t(R.string.trust_scan_none), style = inter(14, color = FsColors.TextFaint))
        return
    }
    val scan = scanLine(v.scanStatus)
    val signer = signerLine(vm.state, d.certSha256)
    // The middle lines fill the card and give way first, whole lines only (see FitColumn),
    // so the version line always shows at the bottom.
    FitColumn(Modifier.weight(1f), gap = 8.px) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.px)) {
        TrustIcon(scan.tone, 18.px, Modifier.padding(top = 1.px))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = trustColor(scan.tone), fontWeight = FontWeight.Bold)) { append(scan.str()) }
                withStyle(SpanStyle(color = if (signer.tone == Tone.Warn) trustColor(Tone.Warn) else FsColors.TextFaint)) { append(" · " + signer.str()) }
            },
            style = inter(14, lineHeight = 1.4f), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
    Text(permissionText(v.permissions), style = inter(13, color = FsColors.TextNav, lineHeight = 1.45f), maxLines = 3, overflow = TextOverflow.Ellipsis)
    Text(sourceLine(vm.source, d.sourceType, v.apkUrl).str(), style = inter(13, color = FsColors.TextDim, lineHeight = 1.4f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Text(versionFooter(v), style = inter(13, color = FsColors.TextFaint), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/**
 * A column that shows its children in order while they fit whole, and leaves the
 * rest out (no line cut in half when a long language or an error message above
 * leaves less room).
 */
@Composable
private fun FitColumn(modifier: Modifier, gap: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) =
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, c ->
        val gapPx = gap.roundToPx()
        val loose = c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
        val placed = mutableListOf<Pair<androidx.compose.ui.layout.Placeable, Int>>()
        var bottom = 0
        for (m in measurables) {
            val p = m.measure(loose)
            val top = if (placed.isEmpty()) 0 else bottom + gapPx
            if (top + p.height > c.maxHeight) break
            placed += p to top
            bottom = top + p.height
        }
        layout(c.maxWidth, if (c.hasBoundedHeight) c.maxHeight else bottom) { placed.forEach { (p, top) -> p.placeRelative(0, top) } }
    }

private fun TrustLine.str(): String = t(text, *args.toTypedArray())

/**
 * "Uses the internet. No access to your files, microphone, camera or location.", or, when the
 * app has sensitive access, just that: "Can access the microphone and your contacts." (three
 * names, or two and "and 2 more", so it fits the card in every language).
 */
private fun permissionText(raw: List<String>): String {
    val f = permissionFacts(raw)
    if (f.sensitive.isEmpty()) return (if (f.internet) t(R.string.perm_internet) + " " else "") + t(R.string.perm_no_sensitive)
    val names = joinNames(f.sensitive.map { t(it) }, { a, b -> t(R.string.list_and, a, b) }, { a, n -> t(R.string.list_more, a, n) }, max = 2)
    return t(R.string.perm_can_access, names)
}

/** "v29.4 · Android 5.0+ · updated 3d ago". */
private fun versionFooter(v: Version): String = listOfNotNull(
    v.versionName?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it.startsWith("v", ignoreCase = true)) it else "v$it" },
    v.minSdk?.let { t(R.string.trust_min_android, androidVersionName(it)) },
    v.createdAt?.let { iso ->
        ageOf(iso)?.let { a -> if (a.unit == R.string.age_now) t(R.string.trust_updated_now) else t(R.string.trust_updated, t(a.unit, a.n)) }
    },
).joinToString(" · ")
