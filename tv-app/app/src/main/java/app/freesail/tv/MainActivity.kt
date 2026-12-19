package app.freesail.tv

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import app.freesail.tv.data.FreeSailApi
import app.freesail.tv.install.ApkInstaller
import app.freesail.tv.install.InstallCoordinator
import app.freesail.tv.install.PendingInstalls
import app.freesail.tv.install.installFailureText
import app.freesail.tv.install.pendingInstallsStore
import app.freesail.tv.ui.AppScreen
import app.freesail.tv.ui.BrowseScreen
import app.freesail.tv.ui.EnterCodeScreen
import app.freesail.tv.ui.FreeSailTheme
import app.freesail.tv.ui.FsColors
import app.freesail.tv.ui.HomeScreen
import app.freesail.tv.ui.LeaderboardScreen
import app.freesail.tv.ui.MyAppsScreen
import app.freesail.tv.ui.TopBar
import app.freesail.tv.ui.px
import app.freesail.tv.ui.RouteStack
import app.freesail.tv.ui.RouteViewModelOwner
import app.freesail.tv.ui.SetupGuideScreen
import app.freesail.tv.ui.Tab
import app.freesail.tv.util.BackAction
import app.freesail.tv.util.backAction

/** Simple service locator: one API client for the whole app. */
object Services {
    /** The network client. Screens read through the repositories below (plan §3.7). */
    lateinit var api: FreeSailApi
    /** The catalog, through a memory cache. */
    lateinit var catalog: app.freesail.tv.data.repo.CatalogRepository
    /** This TV's account: likes and its own reports. */
    lateinit var account: app.freesail.tv.data.repo.AccountRepository
    /** What's installed, as one index rebuilt when apps change. */
    lateinit var installed: app.freesail.tv.install.InstalledApps
    lateinit var updates: app.freesail.tv.update.SelfUpdater
    /** App installs and their results, for the whole process. */
    lateinit var installs: InstallCoordinator
    private lateinit var app: Application

    fun init(app: Application) { this.app = app }

    /** A short message at the bottom of the screen (e.g. a refused like). */
    fun notify(text: String) = android.widget.Toast.makeText(app, text, android.widget.Toast.LENGTH_LONG).show()
}

class FreeSailApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // First, before any screen is built: sizes come from the real screen (ui/Theme.kt, Sizing).
        app.freesail.tv.ui.Sizing.update(resources.configuration)
        app.freesail.tv.util.Lang.init(this)
        Services.init(this)
        Services.api = FreeSailApi(this)
        Services.catalog = app.freesail.tv.data.repo.CatalogRepository(Services.api)
        Services.account = app.freesail.tv.data.repo.AccountRepository(Services.api, Services.catalog)
        Services.installed = app.freesail.tv.install.InstalledApps(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            readAll = { app.freesail.tv.install.Installed.all(this) },
            readOne = { pkg -> app.freesail.tv.install.Installed.info(this, pkg) },
        ).also { it.refresh() }
        app.freesail.tv.install.PackageChanges.watch(this) { Services.installed.refresh() }
        val pending = PendingInstalls(pendingInstallsStore(this))
        // One owner of the APK download folder. Nothing is downloading yet, so leftovers go.
        val apkFiles = app.freesail.tv.install.ApkFiles(java.io.File(cacheDir, "apks")).also { it.sweepAll() }
        Services.updates = app.freesail.tv.update.SelfUpdater(this, Services.api.http, pending, apkFiles)
        Services.installs = InstallCoordinator(
            pending = pending,
            recorder = { appId, versionId -> Services.api.recordInstall(appId, versionId) },
            sessionExists = { id -> packageManager.packageInstaller.getSessionInfo(id) != null },
            failureText = ::installFailureText,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            newInstaller = { ApkInstaller(this, Services.api.http, pending, apkFiles) },
            reportChanged = { versionId -> Services.api.reportSourceChanged(versionId) },
        )
        Services.installs.onSelfFailure = Services.updates::installFailed
        // Runs before any receiver or activity in this process: safe to drop sends a dead process left behind.
        Services.installs.onProcessStart()
    }
}

/** Screens beyond the top-level tabs, pushed on a small back stack. */
sealed interface Route {
    data class App(val id: String, val install: Boolean = false) : Route
    data object Setup : Route
    data object Post : Route
    data object Settings : Route
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A new screen size or density recreates the activity, so this keeps the scale current.
        app.freesail.tv.ui.Sizing.update(resources.configuration)
        app.freesail.tv.util.Lang.refresh() // the TV's language may have changed
        // Once a day at most (and only if turned on in Settings): is there a newer FreeSail?
        lifecycleScope.launch { Services.updates.checkIfDue() }
        setContent {
            FreeSailTheme {
                var introDone by remember { mutableStateOf(app.freesail.tv.ui.Intro.played) }
                androidx.compose.animation.Crossfade(introDone, label = "intro") { done ->
                    if (done) MainContent()
                    else app.freesail.tv.ui.IntroVideo(onDone = { app.freesail.tv.ui.Intro.played = true; introDone = true })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Services.installs.onForeground() // retry install records that certainly weren't sent
        Services.installed.refresh() // an app may have been added or removed while we were away
        lifecycleScope.launch { Services.api.markActive() } // the daily active count, once a day (roadmap PR 12)
    }

    @androidx.compose.runtime.Composable
    private fun MainContent() {
        var welcomed by remember { mutableStateOf(app.freesail.tv.ui.Welcome.seen(this)) }
        if (!welcomed) { app.freesail.tv.ui.WelcomeScreen(onDone = { welcomed = true }); return }
        var tab by rememberSaveable { mutableStateOf(Tab.Home) }
        // A category picked on Search, for Browse to open on.
        var category by remember { mutableStateOf<app.freesail.tv.util.Category?>(null) }
        // App pages get their own view models, released when they leave the stack (RouteStack).
        val nav: RouteStack<Route> = viewModel { RouteStack { it is Route.App } }
        val returnFocus = remember { mutableStateOf<String?>(null) }
        val open: (String) -> Unit = { returnFocus.value = it; nav.push(Route.App(it)) }
        val install: (String) -> Unit = { returnFocus.value = it; nav.push(Route.App(it, install = true)) }
        val back: () -> Unit = { nav.pop() }
        // Back: page -> content -> its tab -> Home -> out of the app (util/BackRules.kt).
        // Registered before the screens, so a screen with its own use for Back (Search) comes first.
        val tabFocus = remember { FocusRequester() }
        var barFocused by remember { mutableStateOf(false) }
        var focusTab by remember { mutableIntStateOf(0) }
        LaunchedEffect(focusTab) { if (focusTab > 0) runCatching { tabFocus.requestFocus() } } // once the new tab is the selected one
        val onBack = backAction(pageOpen = !nav.isEmpty, topBarFocused = barFocused, onHome = tab == Tab.Home)
        BackHandler(enabled = onBack != BackAction.LeaveApp) {
            when (onBack) {
                BackAction.ClosePage -> nav.pop()
                BackAction.FocusTab -> focusTab++
                BackAction.GoHome -> { tab = Tab.Home; category = null; returnFocus.value = null; focusTab++ }
                BackAction.LeaveApp -> {}
            }
        }

        // Frame from docs/designs: 36px top, 56px sides, 26px between bar and page.
        Column(
            Modifier.fillMaxSize().background(FsColors.Background).padding(start = 56.px, end = 56.px, top = 36.px),
            verticalArrangement = Arrangement.spacedBy(26.px),
        ) {
            TopBar(
                current = if (nav.isEmpty) tab else null,
                onSelect = { tab = it; category = null; nav.clear(); returnFocus.value = null },
                onPost = { if (nav.top?.route != Route.Post) { nav.clear(); nav.push(Route.Post) } },
                postSelected = nav.top?.route == Route.Post,
                onSettings = { if (nav.top?.route != Route.Settings) { nav.clear(); nav.push(Route.Settings) } },
                settingsSelected = nav.top?.route == Route.Settings,
                updateReady = Services.updates.highlight,
                tabFocus = tabFocus,
                modifier = Modifier.onFocusChanged { barFocused = it.hasFocus },
            )
            Box(Modifier.weight(1f)) { androidx.compose.runtime.CompositionLocalProvider(app.freesail.tv.ui.LocalReturnFocus provides returnFocus) {
                val entry = nav.top
                if (entry != null) key(entry.key) {
                    when (val top = entry.route) {
                        is Route.App -> {
                            val owner = remember { RouteViewModelOwner(nav.storeOf(entry)!!, application) }
                            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                                AppScreen(top.id, top.install, onBack = back, needsSetup = { nav.push(Route.Setup) })
                            }
                        }
                        Route.Setup -> SetupGuideScreen(onDone = { nav.pop() })
                        Route.Post -> app.freesail.tv.ui.PostScreen()
                        Route.Settings -> app.freesail.tv.ui.SettingsScreen()
                    }
                } else {
                    when (tab) {
                        Tab.Search -> app.freesail.tv.ui.SearchScreen(open, onCategory = { tab = Tab.Browse; category = it })
                        Tab.Home -> HomeScreen(open, install, onSeeAll = { tab = Tab.Leaderboard })
                        Tab.Leaderboard -> LeaderboardScreen(open, install)
                        Tab.Browse -> BrowseScreen(open, category, onStarted = { category = null })
                        Tab.Code -> EnterCodeScreen(open)
                        Tab.MyApps -> MyAppsScreen(open, onPopular = { tab = Tab.Leaderboard }, onEnterCode = { tab = Tab.Code })
                    }
                }
            } }
        }
    }
}
