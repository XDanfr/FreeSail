package app.freesail.tv.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import androidx.tv.material3.Text
import app.freesail.tv.BuildConfig
import app.freesail.tv.R
import app.freesail.tv.Services
import app.freesail.tv.data.AppDetail
import app.freesail.tv.data.MyReport
import app.freesail.tv.data.Report
import app.freesail.tv.install.ApkInstaller
import app.freesail.tv.install.HashMismatchException
import app.freesail.tv.install.InstallEvents
import app.freesail.tv.install.InstallResult
import app.freesail.tv.install.InstallState
import app.freesail.tv.install.Installed
import app.freesail.tv.install.PackageChanges
import app.freesail.tv.install.UnknownSources
import app.freesail.tv.install.UserException
import app.freesail.tv.install.installState
import app.freesail.tv.util.Lang
import app.freesail.tv.util.ageLabel
import app.freesail.tv.util.androidVersionName
import app.freesail.tv.util.formatCount
import app.freesail.tv.util.formatSize
import app.freesail.tv.util.galleryImages
import app.freesail.tv.util.resolveStorageUrl
import app.freesail.tv.util.t
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

/** Where the install button is in its journey. */
sealed interface Progress {
    data object Idle : Progress
    data class Downloading(val fraction: Float) : Progress
    data object Installing : Progress
    data class Failed(val message: String) : Progress
}

class AppVm(app: Application) : AndroidViewModel(app) {
    var detail by mutableStateOf<AppDetail?>(null); private set
    var reports by mutableStateOf<List<Report>>(emptyList()); private set
    var liked by mutableStateOf(false); private set
    var state by mutableStateOf<InstallState>(InstallState.NotInstalled); private set
    var progress by mutableStateOf<Progress>(Progress.Idle); private set
    var error by mutableStateOf<String?>(null); private set
    var reported by mutableStateOf<String?>(null); private set
    var mine by mutableStateOf<MyReport?>(null); private set
    var autoInstallHandled = false
    private val installer = ApkInstaller(app, Services.api.http)

    init {
        viewModelScope.launch {
            InstallEvents.results.collect { r ->
                progress = when (r) {
                    InstallResult.Success -> {
                        detail?.let { d -> d.latest?.let { Services.api.recordInstall(d.id, it.id) } }
                        Progress.Idle
                    }
                    is InstallResult.Failure -> Progress.Failed(r.message)
                }
                refreshInstalled()
            }
        }
    }

    fun load(id: String) {
        if (detail?.id == id) return
        viewModelScope.launch {
            runCatching { Services.api.app(id) }
                .onSuccess { d ->
                    if (d == null) { error = t(R.string.app_unavailable); return@onSuccess }
                    refreshInstalled(d)
                    detail = d
                    reports = runCatching { Services.api.recentReports(id) }.getOrDefault(emptyList())
                    liked = runCatching { Services.api.isLiked(id) }.getOrDefault(false)
                    mine = d.latest?.let { v -> runCatching { Services.api.myReport(v.id) }.getOrNull() }
                }
                .onFailure { error = OFFLINE }
        }
    }

    fun refreshInstalled(d: AppDetail? = detail) {
        val v = d?.latest ?: return
        state = installState(Installed.info(getApplication(), d.packageName), v.versionCode, d.certSha256)
    }

    fun install() {
        val d = detail ?: return
        val v = d.latest ?: return
        if (progress is Progress.Downloading || progress is Progress.Installing) return
        viewModelScope.launch {
            try {
                progress = Progress.Downloading(0f)
                val file = installer.download(v.apkUrl, v.fileSha256, v.fileSize) { progress = Progress.Downloading(it) }
                progress = Progress.Installing
                installer.install(file, d.packageName)
            } catch (e: HashMismatchException) {
                progress = Progress.Failed(e.message!!)
            } catch (e: Exception) {
                progress = Progress.Failed((e as? UserException)?.message ?: t(R.string.download_failed))
            }
        }
    }

    fun toggleLike() {
        val d = detail ?: return
        viewModelScope.launch {
            runCatching { Services.api.setLiked(d.id, !liked) }.onSuccess {
                liked = !liked
                detail = d.copy(likeCount = d.likeCount + if (liked) 1 else -1)
            }
        }
    }

    fun report(working: Boolean) {
        val d = detail ?: return
        val v = d.latest ?: return
        viewModelScope.launch {
            runCatching { Services.api.report(d.id, v.id, working) }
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
        viewModelScope.launch { reports = runCatching { Services.api.recentReports(d.id) }.getOrDefault(reports) }
    }
}

/** App page, M3 Expressive tonal layout. */
@Composable
fun AppScreen(appId: String, autoInstall: Boolean, onBack: () -> Unit, needsSetup: () -> Unit) {
    val vm: AppVm = viewModel(key = "app-$appId")
    val context = LocalContext.current
    LaunchedEffect(appId) { vm.load(appId) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshInstalled() }
    LaunchedEffect(PackageChanges.count) { vm.refreshInstalled() }

    vm.error?.let { Message(it); return }
    val d = vm.detail
    if (d == null) {
        AppScreenLoadingSkeleton(onBack)
        return
    }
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
                        Text(t(R.string.back_link), style = inter(13, 600, FsColors.TextNav))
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
        Box(Modifier.align(Alignment.TopEnd).offset(x = (34 + 50).px, y = (-26 - 60).px).rotate(-10f)) {
            AppIcon(d.iconUrl, d.name, 400.px, radius = 100.px)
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
                    Text(t(R.string.back_link), style = inter(13, 600, FsColors.TextNav))
                }
            }
            val eyebrow = listOfNotNull(d.modifiedOf?.let { t(R.string.modified_version, it.name) }) + d.tags.take(2)
            if (eyebrow.isNotEmpty()) Text(eyebrow.joinToString(" · ").uppercase(Lang.locale), style = FsType.Eyebrow, maxLines = 1)
            val titlePx = when {
                d.name.length > 30 -> 36
                d.name.length > 20 -> 44
                else -> 52
            }
            Text(
                d.name,
                style = grotesk(titlePx, tracking = -0.02f, lineHeight = 1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 680.px),
            )
            Text(
                listOf(d.description.trim().ifBlank { t(R.string.no_description) }, d.developerName.takeIf { it.isNotBlank() }?.let { t(R.string.by_developer, it) })
                    .filterNotNull().joinToString(" "),
                style = FsType.Body,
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
                (vm.progress as? Progress.Failed)?.let {
                    Text(it.message, style = inter(14, 600, FsColors.Warning), maxLines = 2, modifier = Modifier.padding(start = FsSpacing.Xs))
                }
            }
            val prog = vm.progress
            if (prog is Progress.Downloading || prog is Progress.Installing) {
                FsWavyBar(
                    modifier = Modifier.width(360.px).padding(top = 4.px),
                    progress = (prog as? Progress.Downloading)?.fraction,
                )
            }
            if (vm.state == InstallState.SignedDifferently) {
                Text(t(R.string.other_source), style = FsType.Small)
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
            is Progress.Downloading -> FsButton(t(R.string.downloading, (p.fraction * 100).toInt()), {}, main, kind = ButtonKind.Primary, icon = Icons.Rounded.HourglassTop)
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
        Text(text, style = FsType.CardTitle)
    }
}

@Composable
private fun ColumnScope.Screenshots(d: AppDetail) {
    val shots = remember(d.id) { galleryImages(d.coverUrl, d.previewUrls) }
    var focused by remember { mutableIntStateOf(0) }
    var viewing by rememberSaveable { mutableStateOf<Int?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        CardTitle(t(R.string.screenshots), Icons.Rounded.PhotoLibrary)
        if (shots.size > 1) Text(t(R.string.n_of_m, focused + 1, shots.size), style = FsType.Small)
    }
    if (shots.isEmpty()) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(FsShapes.Media).background(FsColors.SurfaceContainerLowest), contentAlignment = Alignment.Center) {
            Text(t(R.string.no_screenshots), style = FsType.Small)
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
        if (pct != null) Text(t(R.string.pct_working, pct.toInt()), style = inter(14, 700, workingColor(pct)))
        else Text(t(R.string.not_enough_reports), style = FsType.Small)
    }
    SplitBar(pct, 6)
    val canReport = vm.state == InstallState.UpToDate || vm.state == InstallState.UpdateAvailable
    var noting by rememberSaveable { mutableStateOf(false) }
    val shown = vm.reports.take(if (canReport) 2 else 3)
    if (shown.isEmpty()) Text(t(R.string.no_reports), style = inter(14, color = FsColors.TextFaint))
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
                    style = inter(14),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(ageLabel(r.createdAt), style = FsType.Small)
            }
            r.note?.let {
                Text(
                    "\u201C$it\u201D",
                    style = inter(13, 400, FsColors.TextDim, lineHeight = 1.4f),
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
                    sizePx = 13,
                    padH = 14,
                )
            }
            vm.reported?.let { Text(it, style = inter(13, color = FsColors.Warning)) }
        }
        val mine = vm.mine
        val v = d.latest
        if (noting && mine != null && v != null) {
            NoteDialog(d.name, v.id, mine.id, mine.note, onSaved = vm::noteSaved, onClose = { noting = false })
        }
    } else Text(t(R.string.install_to_report), style = FsType.Small)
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
            focusedBorder = Border(BorderStroke(2.dp, FsColors.Accent), shape = FsShapes.Pill),
            focusedSelectedBorder = Border(BorderStroke(2.dp, FsColors.FocusRingOnAccent), shape = FsShapes.Pill),
        ),
        scale = FilterChipDefaults.scale(focusedScale = 1.04f),
    ) {
        Text(text, style = inter(13, if (selected) 700 else 600, Color.Unspecified))
    }
}
