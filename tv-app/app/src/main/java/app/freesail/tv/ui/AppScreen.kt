package app.freesail.tv.ui

import app.freesail.tv.util.t
import app.freesail.tv.util.Lang
import android.app.Application
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.tv.material3.Border
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.FilterChipDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.freesail.tv.BuildConfig
import app.freesail.tv.R
import app.freesail.tv.Services
import app.freesail.tv.data.AppDetail
import app.freesail.tv.data.MyReport
import app.freesail.tv.data.Report
import app.freesail.tv.data.SourceInfo
import app.freesail.tv.data.Version
import app.freesail.tv.install.InstallState
import app.freesail.tv.install.Progress
import app.freesail.tv.install.Installed
import app.freesail.tv.install.PackageChanges
import app.freesail.tv.install.UnknownSources
import app.freesail.tv.install.UserException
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
import app.freesail.tv.util.t
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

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
    var mine by mutableStateOf<MyReport?>(null); private set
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

/** App page, M3 Expressive tonal layout. */
@Composable
fun AppScreen(appId: String, autoInstall: Boolean, onBack: () -> Unit, needsSetup: () -> Unit) {
    val vm: AppVm = viewModel(key = "app-$appId")
    LaunchedEffect(appId) { vm.load(appId) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshInstalled() }
    // The installed-app index was rebuilt (an app was installed, updated or removed).
    LaunchedEffect(Services.installed.index) { vm.refreshInstalled() }
    LaunchedEffect(vm.progress) { if (vm.progress is Progress.Failed) vm.failureShown() }

    Loaded(vm.page, { AppScreenLoadingSkeleton(onBack) }) { d -> AppPage(vm, d, autoInstall, onBack, needsSetup) }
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
    LaunchedEffect(d.id, vm.state, vm.progress::class) { runCatching { primaryFocus.requestFocus() } }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(20.px)) {
        Hero(vm, d, primaryFocus, onBack, startInstall)
        Row(Modifier.fillMaxWidth().weight(1f).padding(bottom = FsSpacing.Lg), horizontalArrangement = Arrangement.spacedBy(18.px)) {
            Card { Screenshots(d) }
            Card { Working(vm, d) }
            Card { Trust(vm, d) }
        }
    }
}

@Composable
private fun AppScreenLoadingSkeleton(onBack: () -> Unit) {
    val loadingFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { loadingFocus.requestFocus() } }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(20.px)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(324.px)
                .tonalCard(FsShapes.Hero, FsColors.SurfaceContainer)
                .padding(horizontal = 32.px, vertical = 20.px),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(FsSpacing.Md)) {
                TonalSurface(
                    onClick = onBack,
                    modifier = Modifier.focusRequester(loadingFocus),
                    shape = FsShapes.Pill,
                    container = FsColors.SurfaceContainerHigh,
                    focusedContainer = FsColors.SurfaceContainerHighest,
                    focusedScale = 1.03f,
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.px, vertical = 7.px),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.px),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = FsColors.TextNav, modifier = Modifier.size(16.px))
                        Text(t(R.string.back_link), color = FsColors.TextNav, style = MaterialTheme.typography.labelSmall)
                    }
                }
                FsSkeletonBox(Modifier.size(160.px, 16.px), FsShapes.Pill)
                FsSkeletonBox(Modifier.size(380.px, 52.px), FsShapes.Media)
                FsSkeletonBox(Modifier.size(460.px, 36.px), FsShapes.Media)
                FsContainedLoadingIndicator(size = 52.px)
                Row(horizontalArrangement = Arrangement.spacedBy(FsSpacing.Sm)) {
                    FsSkeletonBox(Modifier.size(150.px, 44.px), FsShapes.Button)
                    FsSkeletonBox(Modifier.size(110.px, 44.px), FsShapes.Button)
                    FsSkeletonBox(Modifier.size(110.px, 44.px), FsShapes.Button)
                }
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f).padding(bottom = FsSpacing.Lg), horizontalArrangement = Arrangement.spacedBy(18.px)) {
            FsSkeletonBox(Modifier.weight(1f).fillMaxHeight(), FsShapes.Card)
            FsSkeletonBox(Modifier.weight(1f).fillMaxHeight(), FsShapes.Card)
        }
    }
}

@Composable
private fun Hero(vm: AppVm, d: AppDetail, focus: FocusRequester, onBack: () -> Unit, onInstall: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(324.px)
            .tonalCard(FsShapes.Hero, FsColors.SurfaceContainer)
            .padding(horizontal = 32.px, vertical = 20.px),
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
        Column(Modifier.widthIn(max = 860.px), verticalArrangement = Arrangement.spacedBy(FsSpacing.Sm)) {
            TonalSurface(
                onClick = onBack,
                shape = FsShapes.Pill,
                container = FsColors.SurfaceContainerHigh,
                focusedContainer = FsColors.SurfaceContainerHighest,
                focusedScale = 1.03f,
            ) {
                Row(
                    Modifier.padding(horizontal = 14.px, vertical = 7.px),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.px),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = FsColors.TextNav, modifier = Modifier.size(16.px))
                    Text(t(R.string.back_link), color = FsColors.TextNav, style = MaterialTheme.typography.labelSmall)
                }
            }
            val eyebrow = listOfNotNull(d.modifiedOf?.let { t(R.string.modified_version, it.name) }) + d.tags.take(2)
            if (eyebrow.isNotEmpty()) Text(eyebrow.joinToString(" · ").uppercase(Lang.locale), style = FsTheme.typography.eyebrow, maxLines = 1)
            val titleStyle = when {
                d.name.length > 30 -> MaterialTheme.typography.headlineLarge
                d.name.length > 20 -> MaterialTheme.typography.displaySmall
                else -> MaterialTheme.typography.displayMedium
            }
            Text(
                d.name,
                style = titleStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 680.px),
            )
            Text(
                listOf(d.description.trim().ifBlank { t(R.string.no_description) }, d.developerName.takeIf { it.isNotBlank() }?.let { t(R.string.by_developer, it) })
                    .filterNotNull().joinToString(" "),
                color = FsColors.TextDim,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 680.px),
            )
            Row(
                Modifier.padding(top = FsSpacing.Xs),
                horizontalArrangement = Arrangement.spacedBy(FsSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InstallButtons(vm, d, focus, onInstall)
                FsButton(
                    text = "${t(if (vm.liked) R.string.liked else R.string.like)} · ${formatCount(d.likeCount)}",
                    onClick = vm::toggleLike,
                    selected = vm.liked,
                    icon = if (vm.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                )
                var sharing by rememberSaveable { mutableStateOf(false) }
                d.shortCode?.let { code ->
                    FsButton(t(R.string.share), { sharing = true }, kind = ButtonKind.Ghost, icon = Icons.Rounded.Share)
                    if (sharing) ShareDialog(code, d.name, onClose = { sharing = false })
                }
                if (vm.state == InstallState.NotInstalled) Box(Modifier.padding(start = FsSpacing.Xs)) { CodeText(d.shortCode) }
            }
            // Under the buttons (the hero grows to fit), clear of the big icon: some messages,
            // like a changed file's, take two or three lines.
            (vm.progress as? Progress.Failed)?.let {
                Text(it.message, color = FsColors.Warning, style = MaterialTheme.typography.labelMedium, maxLines = 3, modifier = Modifier.widthIn(max = 680.px))
            }
            val prog = vm.progress
            if (prog is Progress.Downloading || prog is Progress.Installing) {
                FsWavyBar(
                    modifier = Modifier.width(360.px).padding(top = 4.px),
                    progress = (prog as? Progress.Downloading)?.fraction,
                )
            }
            if (vm.state == InstallState.SignedDifferently) {
                Text(t(R.string.other_source), style = MaterialTheme.typography.bodySmall)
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
            FsButton(t(R.string.open), { context.startActivity(intent) }, m, kind = ButtonKind.Primary, icon = Icons.AutoMirrored.Rounded.OpenInNew)
        }
    }
    when {
        v == null -> FsButton(t(R.string.not_available), {}, main, enabled = false, icon = Icons.Rounded.Block)
        (v.minSdk ?: 0) > Build.VERSION.SDK_INT -> FsButton(t(R.string.needs_android, androidVersionName(v.minSdk!!)), {}, main, enabled = false, icon = Icons.Rounded.Block)
        else -> when (val p = vm.progress) {
            is Progress.Downloading -> {
                val frac = p.fraction
                FsButton(
                    text = if (frac == null) t(R.string.downloading_unknown) else t(R.string.downloading, (frac * 100).toInt()),
                    onClick = {},
                    modifier = main,
                    kind = ButtonKind.Primary,
                    icon = Icons.Rounded.HourglassTop,
                )
                FsButton(t(R.string.cancel), vm::cancelDownload, kind = ButtonKind.Ghost, icon = Icons.Rounded.Close)
            }
            Progress.Installing -> FsButton(t(R.string.verified_installing), {}, main, kind = ButtonKind.Primary, icon = Icons.Rounded.Verified)
            else -> when (vm.state) {
                InstallState.NotInstalled -> FsButton(t(R.string.install) + size, onInstall, main, kind = ButtonKind.Primary, icon = Icons.Rounded.Download, padH = 26)
                InstallState.UpdateAvailable -> { FsButton(t(R.string.update) + size, onInstall, main, kind = ButtonKind.Primary, icon = Icons.Rounded.SystemUpdate, padH = 26); open(Modifier) }
                InstallState.UpToDate, InstallState.SignedDifferently -> open(main)
            }
        }
    }
    if (vm.progress !is Progress.Downloading && vm.progress !is Progress.Installing) UninstallButton(d.packageName, vm.state)
}

@Composable
private fun RowScope.Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f).fillMaxHeight().tonalCard(FsShapes.Card, FsColors.SurfaceContainerLow).padding(20.px),
        verticalArrangement = Arrangement.spacedBy(FsSpacing.Sm),
        content = content,
    )
}

@Composable
private fun CardTitle(text: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.px)) {
        Icon(icon, contentDescription = null, tint = FsColors.Accent, modifier = Modifier.size(18.px))
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ColumnScope.Screenshots(d: AppDetail) {
    val shots = remember(d.id) { galleryImages(d.coverUrl, d.previewUrls) }
    var focused by remember { mutableIntStateOf(0) }
    var viewing by rememberSaveable { mutableStateOf<Int?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        CardTitle(t(R.string.screenshots), Icons.Rounded.PhotoLibrary)
        if (shots.size > 1) Text(t(R.string.n_of_m, focused + 1, shots.size), style = MaterialTheme.typography.bodySmall)
    }
    if (shots.isEmpty()) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(FsShapes.Media).background(FsColors.SurfaceContainerLowest), contentAlignment = Alignment.Center) {
            Text(t(R.string.no_screenshots), style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    LazyRow(
        Modifier.fillMaxWidth().weight(1f).focusRestorer(),
        horizontalArrangement = Arrangement.spacedBy(FsSpacing.Sm),
        contentPadding = PaddingValues(vertical = 4.px, horizontal = 6.px),
    ) {
        itemsIndexed(shots) { i, url ->
            TonalSurface(
                onClick = { viewing = i },
                modifier = Modifier
                    .fillParentMaxHeight()
                    .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                    .onFocusChanged { if (it.isFocused) focused = i },
                shape = FsShapes.Media,
                container = FsColors.SurfaceContainerLowest,
                focusedContainer = FsColors.SurfaceContainerLowest,
                focusedScale = 1.03f,
            ) {
                AsyncImage(
                    resolveStorageUrl(url, BuildConfig.SUPABASE_URL),
                    null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(FsShapes.Media),
                )
            }
        }
    }
    viewing?.let { ScreenshotViewer(shots, it, onClose = { viewing = null }) }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ColumnScope.Working(vm: AppVm, d: AppDetail) {
    val pct = d.workingPct
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        CardTitle(t(R.string.is_it_working), Icons.Rounded.Verified)
        if (pct != null) Text(
            t(R.string.pct_working, pct.toInt()),
            color = workingColor(pct),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        )
        else Text(t(R.string.not_enough_reports), style = MaterialTheme.typography.bodySmall)
    }
    SplitBar(pct, 6)
    val canReport = vm.state == InstallState.UpToDate || vm.state == InstallState.UpdateAvailable
    var noting by rememberSaveable { mutableStateOf(false) }
    val shown = vm.reports.take(if (canReport) 2 else 3)
    if (shown.isEmpty()) Text(
        t(R.string.no_reports),
        color = FsColors.TextFaint,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.px)) {
        shown.forEach { r ->
            val ok = r.kind == "working"
            Row(horizontalArrangement = Arrangement.spacedBy(8.px), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = if (ok) FsColors.Working else FsColors.Broken,
                    modifier = Modifier.size(16.px),
                )
                Text(
                    t(if (ok) R.string.works_on else R.string.broken_on, r.deviceModel ?: t(R.string.a_tv)),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(ageLabel(r.createdAt), style = MaterialTheme.typography.bodySmall)
            }
            r.note?.let {
                Text(
                    "\u201C$it\u201D",
                    color = FsColors.TextDim,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 24.px),
                )
            }
        }
    }
    Spacer(Modifier.weight(1f))
    if (canReport) {
        Row(horizontalArrangement = Arrangement.spacedBy(FsSpacing.Xs), verticalAlignment = Alignment.CenterVertically) {
            val mine = vm.mine
            ReportFilterChip(
                text = t(R.string.it_works),
                selected = mine?.kind == "working",
                accent = FsColors.Working,
                containerTint = FsColors.WorkingContainer,
                icon = Icons.Rounded.ThumbUp,
                onClick = { vm.report(true) },
            )
            ReportFilterChip(
                text = t(R.string.its_broken),
                selected = mine?.kind == "broken",
                accent = FsColors.Broken,
                containerTint = FsColors.BrokenContainer,
                icon = Icons.Rounded.ThumbDown,
                onClick = { vm.report(false) },
            )
            if (mine != null) {
                FsButton(
                    text = if (mine.note == null) t(R.string.add_note) else t(R.string.edit_note),
                    onClick = { noting = true },
                    icon = Icons.Rounded.EditNote,
                    textStyle = MaterialTheme.typography.labelSmall,
                    padH = 14,
                )
            }
            vm.reported?.let { Text(it, color = FsColors.Warning, style = MaterialTheme.typography.bodySmall) }
        }
        val mine = vm.mine
        val v = d.latest
        if (noting && mine != null && v != null) {
            NoteDialog(d.name, v.id, mine.id, mine.note, onSaved = vm::noteSaved, onClose = { noting = false })
        }
    } else Text(t(R.string.install_to_report), style = MaterialTheme.typography.bodySmall)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ReportFilterChip(
    text: String,
    selected: Boolean,
    accent: Color,
    containerTint: Color,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(15.px)) },
        shape = FilterChipDefaults.shape(FsShapes.Pill),
        colors = FilterChipDefaults.colors(
            containerColor = FsColors.SurfaceContainerHigh,
            contentColor = FsColors.TextNav,
            focusedContainerColor = FsColors.SurfaceContainerHighest,
            focusedContentColor = FsColors.Text,
            selectedContainerColor = containerTint,
            selectedContentColor = accent,
            focusedSelectedContainerColor = accent,
            focusedSelectedContentColor = FsColors.OnAccent,
        ),
        border = FilterChipDefaults.border(
            border = Border.None,
            selectedBorder = Border.None,
            focusedBorder = Border(BorderStroke(FocusBorder, FsColors.Accent), shape = FsShapes.Pill),
            focusedSelectedBorder = Border(BorderStroke(FocusBorder, FsColors.FocusRingOnAccent), shape = FsShapes.Pill),
        ),
        scale = FilterChipDefaults.scale(focusedScale = 1.04f),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = Color.Unspecified,
            ),
        )
    }
}

/**
 * Trust check (docs/designs/3-app-page.html, roadmap PR 8): the scan and the
 * signer, what the app can access, where the file comes from, and the version.
 */
@Composable
private fun ColumnScope.Trust(vm: AppVm, d: AppDetail) {
    CardTitle(t(R.string.trust_check), Icons.Rounded.Verified)
    val v = d.latest
    if (v == null) {
        Text(t(R.string.trust_scan_none), color = FsColors.TextFaint, style = MaterialTheme.typography.bodyMedium)
        return
    }
    val scan = scanLine(v.scanStatus)
    val signer = signerLine(vm.state, d.certSha256)
    // The middle lines fill the card and give way first, whole lines only (see FitColumn),
    // so the version line always shows at the bottom.
    FitColumn(Modifier.weight(1f), gap = 8.px) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = toneColor(scan.tone), fontWeight = FontWeight.Bold)) { append(scan.str()) }
            withStyle(SpanStyle(color = if (signer.tone == Tone.Warn) FsColors.Accent else FsColors.TextFaint)) { append(" · " + signer.str()) }
        },
        style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
    Text(permissionText(v.permissions), color = FsColors.TextNav, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
    Text(sourceLine(vm.source, d.sourceType, v.apkUrl).str(), color = FsColors.TextDim, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Text(versionFooter(v), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

// Green only for a clean scan, as in the design; a few objections in the accent, flagged in red.
private fun toneColor(tone: Tone) = when (tone) {
    Tone.Good -> FsColors.Working
    Tone.Warn -> FsColors.Accent
    Tone.Bad -> FsColors.Broken
    Tone.Neutral -> FsColors.TextDim
}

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
