package app.freesail.tv.ui

import app.freesail.tv.R
import app.freesail.tv.util.t
import android.app.Application
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Text
import app.freesail.tv.Services
import app.freesail.tv.data.AppSummary
import app.freesail.tv.install.InstallState
import app.freesail.tv.install.UnknownSources
import app.freesail.tv.install.installState
import app.freesail.tv.util.CodeEntry
import app.freesail.tv.util.Loader
import kotlinx.coroutines.launch
import app.freesail.tv.ui.components.FsButton
import app.freesail.tv.ui.components.ButtonKind
import app.freesail.tv.ui.components.CardColors
import app.freesail.tv.ui.components.FsRow
import app.freesail.tv.ui.components.FsSurface
import app.freesail.tv.ui.components.buttonStyle
import app.freesail.tv.ui.theme.FsRadius
import app.freesail.tv.ui.theme.FsRoles
import app.freesail.tv.ui.theme.fsReveal

// =============================================================== My apps

class CatalogVm(app: Application) : AndroidViewModel(app) {
    /** Every app this TV can see (roadmap PR 10: skeleton, Try again, refresh on resume). */
    val apps = Loader(viewModelScope, { OFFLINE }, cached = { Services.catalog.cachedApps() }) { Services.catalog.allApps() }.also { it.load() }

    /** From the installed-app index (no call to Android per app); re-read when it changes. */
    fun stateOf(a: AppSummary): InstallState? = Services.installed.info(a.packageName)?.let {
        // Same rule as the App page: update only for a higher version AND the same signer.
        installState(it, a.latest?.versionCode ?: it.versionCode, a.certSha256)
    }
}

@Composable
fun MyAppsScreen(onOpenApp: (String) -> Unit, onPopular: () -> Unit = {}, onEnterCode: () -> Unit = {}) {
    val vm: CatalogVm = viewModel(key = "myapps")
    Loaded(vm.apps, { ListSkeleton(rows = 5, modifier = Modifier.padding(vertical = 16.px)) }) { apps -> MyApps(vm, apps, onOpenApp, onPopular, onEnterCode) }
}

@Composable
private fun MyApps(vm: CatalogVm, apps: List<AppSummary>, onOpenApp: (String) -> Unit, onPopular: () -> Unit, onEnterCode: () -> Unit) {
    val installed = apps.mapNotNull { a -> vm.stateOf(a)?.let { a to it } }
    if (installed.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(top = 80.px), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.px)) {
            Text(t(R.string.nothing_here), style = grotesk(40, 700, tracking = -0.02f))
            Text(t(R.string.nothing_here_text),
                style = inter(17, 400, FsColors.TextDim))
            Row(horizontalArrangement = Arrangement.spacedBy(12.px), modifier = Modifier.padding(top = 8.px)) {
                FsButton(t(R.string.see_popular), onPopular, kind = ButtonKind.Primary)
                FsButton(t(R.string.enter_a_code), onEnterCode)
            }
        }
        return
    }
    LazyColumn(contentPadding = PaddingValues(vertical = 16.px), verticalArrangement = Arrangement.spacedBy(16.px)) {
        itemsIndexed(installed, key = { _, it -> it.first.id }) { i, (a, state) ->
            FsRow({ onOpenApp(a.id) }, Modifier.fsReveal(i).returnFocusTarget(a.id), radius = FsRadius.CARD, padding = PaddingValues(27.px), gap = 27.px) {
                AppIcon(a.iconUrl, a.name, 69.px)
                Text(a.name, style = FsType.Label, modifier = Modifier.weight(1f))
                Text(
                    when (state) {
                        InstallState.SignedDifferently -> t(R.string.installed_other)
                        InstallState.UpdateAvailable -> t(R.string.update_available)
                        else -> t(R.string.installed)
                    },
                    style = if (state == InstallState.UpdateAvailable) FsType.Label.copy(color = FsColors.Accent) else FsType.Small,
                )
            }
        }
    }
}

// =============================================================== Enter code

private const val GO = "go"

@Composable
fun EnterCodeScreen(onOpenApp: (String) -> Unit) {
    var entry by remember { mutableStateOf(CodeEntry()) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val first = remember { FocusRequester() }

    fun submit() {
        if (!entry.canSubmit || busy) return
        busy = true
        scope.launch {
            val hit = runCatching { Services.catalog.lookupCode(entry.digits) }
            busy = false
            hit.onSuccess { h ->
                when {
                    h == null -> message = t(R.string.code_not_found, entry.digits)
                    h.kind == "app" -> onOpenApp(h.id)
                    else -> message = t(R.string.code_stack)
                }
            }.onFailure { message = OFFLINE }
        }
    }

    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Column(
        Modifier.fillMaxSize().onPreviewKeyEvent { e ->
            // Number keys on the remote work too.
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            // nativeKeyCode is Android's KeyEvent code: KEYCODE_0..9 = 7..16, NUMPAD_0..9 = 144..153.
            val native = e.key.nativeKeyCode
            val digit = when (native) { in 7..16 -> native - 7; in 144..153 -> native - 144; else -> -1 }
            when {
                digit in 0..9 -> { entry = entry.press('0' + digit); message = null; true }
                e.key == Key.Backspace || e.key == Key.Delete -> { entry = entry.backspace(); true }
                else -> false
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(13.px),
    ) {
        Text(t(R.string.enter_code_title), style = FsType.Title)
        Row(horizontalArrangement = Arrangement.spacedBy(13.px)) {
            repeat(CodeEntry.MAX) { i ->
                Box(Modifier.size(53.px, 67.px).glass(RoundedCornerShape(19.px)), contentAlignment = Alignment.Center) {
                    Text(entry.digits.getOrNull(i)?.toString() ?: "", style = FsType.Title.copy(color = FsColors.Accent))
                }
            }
        }
        Text(message ?: t(R.string.code_length), style = FsType.Small)
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", GO)
        keys.chunked(3).forEachIndexed { r, rowKeys ->
            Row(horizontalArrangement = Arrangement.spacedBy(19.px)) {
                rowKeys.forEachIndexed { c, k ->
                    val primary = k == GO
                    // Go lights up as a primary button once the code is long enough.
                    val look = if (primary && entry.canSubmit) buttonStyle(ButtonKind.Primary) else null
                    FsSurface(
                        onClick = {
                            message = null
                            when (k) { "⌫" -> entry = entry.backspace(); GO -> submit(); else -> entry = entry.press(k[0]) }
                        },
                        modifier = Modifier.size(101.px, 61.px).then(if (r == 0 && c == 0) Modifier.focusRequester(first) else Modifier),
                        colors = look?.colors ?: CardColors, radius = 27, growCorners = false, contentAlignment = Alignment.Center,
                    ) {
                        Text(if (primary && busy) "…" else if (primary) t(R.string.go) else k, style = FsType.Title.copy(color = look?.text ?: FsRoles.onSurface))
                    }
                }
            }
        }
    }
}

// =============================================================== First-run guide

@Composable
fun SetupGuideScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(UnknownSources.allowed(context)) }
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) { allowed = UnknownSources.allowed(context) }
    }
    val start = remember { FocusRequester() }
    val cont = remember { FocusRequester() }
    LaunchedEffect(allowed) { if (allowed) runCatching { cont.requestFocus() } }
    LaunchedEffect(Unit) { runCatching { start.requestFocus() } }
    Column(Modifier.padding(85.px).glass().padding(53.px).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.px)) {
        Text(t(R.string.setup_title), style = FsType.Title)
        Text(t(R.string.setup_text), style = FsType.Body)
        listOf(
            t(R.string.setup_1),
            t(R.string.setup_2),
            t(R.string.setup_3),
        ).forEach { Text(it, style = FsType.Label) }
        Spacer(Modifier.height(11.px))
        Text(if (allowed) t(R.string.can_install) else t(R.string.not_allowed_yet), style = FsType.Label.copy(color = if (allowed) FsColors.Accent else FsColors.TextFaint))
        Row(horizontalArrangement = Arrangement.spacedBy(16.px)) {
            FsButton(t(R.string.open_settings), { UnknownSources.openSettings(context) }, Modifier.focusRequester(start), primary = !allowed)
            FsButton(if (allowed) t(R.string.continue_btn) else t(R.string.check_again), {
                allowed = UnknownSources.allowed(context)
                if (allowed) onDone()
            }, Modifier.focusRequester(cont), primary = allowed)
        }
    }
}
