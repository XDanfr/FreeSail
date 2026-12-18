package app.freesail.tv

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import app.freesail.tv.data.FreeSailApi
import app.freesail.tv.install.PackageChanges
import app.freesail.tv.ui.AppScreen
import app.freesail.tv.ui.AppsScreen
import app.freesail.tv.ui.EnterCodeScreen
import app.freesail.tv.ui.FreeSailTheme
import app.freesail.tv.ui.FsColors
import app.freesail.tv.ui.FsMotion
import app.freesail.tv.ui.FsSpacing
import app.freesail.tv.ui.HomeScreen
import app.freesail.tv.ui.LaunchOverlay
import app.freesail.tv.ui.LeaderboardScreen
import app.freesail.tv.ui.LocalDownTargets
import app.freesail.tv.ui.LocalReturnFocus
import app.freesail.tv.ui.LocalScreenKey
import app.freesail.tv.ui.LocalTopBarFocus
import app.freesail.tv.ui.MyAppsScreen
import app.freesail.tv.ui.PostScreen
import app.freesail.tv.ui.SettingsScreen
import app.freesail.tv.ui.SetupGuideScreen
import app.freesail.tv.ui.Tab
import app.freesail.tv.ui.TopBar
import app.freesail.tv.ui.Welcome
import app.freesail.tv.ui.WelcomeScreen
import app.freesail.tv.ui.px
import app.freesail.tv.update.SelfUpdater
import app.freesail.tv.util.Lang
import kotlinx.coroutines.launch

/** Simple service locator: one API client for the whole app. */
object Services {
    lateinit var api: FreeSailApi
    lateinit var updates: SelfUpdater
}

class FreeSailApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Lang.init(this)
        PackageChanges.watch(this)
        Services.api = FreeSailApi(this)
        Services.updates = SelfUpdater(this, Services.api.http)
    }
}

/** Screens beyond the top-level tabs, pushed on a small back stack. */
sealed interface Route {
    data class App(val id: String, val install: Boolean = false) : Route
    data object Code : Route
    data object Setup : Route
    data object Post : Route
    data object Settings : Route
}

class MainActivity : ComponentActivity() {
    companion object {
        private var hasPlayedLaunchReveal = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        Lang.refresh() // the TV's language may have changed
        // Once a day at most (and only if turned on in Settings): is there a newer FreeSail?
        lifecycleScope.launch { Services.updates.checkIfDue() }
        setContent {
            FreeSailTheme {
                var showLaunch by rememberSaveable { mutableStateOf(!hasPlayedLaunchReveal) }
                val dismissLaunch = {
                    hasPlayedLaunchReveal = true
                    showLaunch = false
                }

                var welcomed by remember { mutableStateOf(Welcome.seen(this)) }

                Box(
                    Modifier
                        .fillMaxSize()
                        .background(FsColors.Background)
                        .onPreviewKeyEvent { event ->
                            if (showLaunch && event.type == KeyEventType.KeyDown) {
                                dismissLaunch()
                            }
                            false
                        },
                ) {
                    if (!welcomed) {
                        WelcomeScreen(onDone = { welcomed = true })
                    } else {
                        var tab by rememberSaveable { mutableStateOf(Tab.Home) }
                        var category by rememberSaveable { mutableStateOf<String?>(null) }
                        val stack = remember { mutableStateListOf<Route>() }
                        val returnFocus = remember { mutableStateOf<String?>(null) }
                        val topBarFocus = remember { FocusRequester() }
                        var tabRowHasFocus by remember { mutableStateOf(false) }
                        var homeScrolled by remember { mutableStateOf(false) }
                        val open: (String) -> Unit = { returnFocus.value = it; stack.add(Route.App(it)) }
                        val install: (String) -> Unit = { returnFocus.value = it; stack.add(Route.App(it, install = true)) }
                        val back: () -> Unit = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
                        BackHandler(enabled = stack.isNotEmpty()) { stack.removeAt(stack.lastIndex) }
                        BackHandler(enabled = stack.isEmpty() && !tabRowHasFocus) {
                            runCatching { topBarFocus.requestFocus() }
                        }
                        BackHandler(enabled = stack.isEmpty() && tabRowHasFocus && tab != Tab.Home) {
                            tab = Tab.Home
                            category = null
                            homeScrolled = false
                        }

                        val isImmersiveHome = stack.isEmpty() && tab == Tab.Home
                        val screenKey = when (val top = stack.lastOrNull()) {
                            is Route.App -> "app-${top.id}"
                            Route.Code -> "code"
                            Route.Setup -> "setup"
                            Route.Post -> "post"
                            Route.Settings -> "settings"
                            null -> "tab-${tab.name}"
                        }

                        val renderContent: @Composable () -> Unit = {
                            AnimatedContent(
                                targetState = Triple(screenKey, stack.lastOrNull(), tab),
                                transitionSpec = {
                                    val initialTop = initialState.second
                                    val targetTop = targetState.second
                                    val initialTab = initialState.third
                                    val targetTab = targetState.third
                                    if (initialTop == null && targetTop == null && initialTab != targetTab) {
                                        val dir = if (targetTab.ordinal > initialTab.ordinal) 1 else -1
                                        (slideInHorizontally(FsMotion.screenEnter()) { dir * it / 5 } +
                                            fadeIn(FsMotion.screenEnter()))
                                            .togetherWith(
                                                slideOutHorizontally(FsMotion.screenExit()) { -dir * it / 5 } +
                                                    fadeOut(FsMotion.screenExit()),
                                            )
                                    } else {
                                        (fadeIn(tween(240, easing = FsMotion.Emphasized)) +
                                            scaleIn(animationSpec = tween(240, easing = FsMotion.Emphasized), initialScale = 0.985f))
                                            .togetherWith(fadeOut(tween(140, easing = FsMotion.EmphasizedAccelerate)))
                                    }
                                },
                                contentKey = { it.first },
                                label = "mainContent",
                            ) { (itemKey, top, _) ->
                                CompositionLocalProvider(LocalScreenKey provides itemKey) {
                                    when (top) {
                                        is Route.App -> AppScreen(top.id, top.install, onBack = back, needsSetup = { stack.add(Route.Setup) })
                                        Route.Code -> EnterCodeScreen(open)
                                        Route.Setup -> SetupGuideScreen(onDone = { stack.removeAt(stack.lastIndex) })
                                        Route.Post -> PostScreen()
                                        Route.Settings -> SettingsScreen()
                                        null -> when (tab) {
                                            Tab.Home -> HomeScreen(
                                                onOpenApp = open,
                                                onInstall = install,
                                                onSeeAll = { homeScrolled = false; tab = Tab.Charts },
                                                onChooseCategory = { category = it; homeScrolled = false; tab = Tab.Apps },
                                                onScrolledChanged = { homeScrolled = it },
                                            )
                                            Tab.Apps -> AppsScreen(open, category, onChoose = { category = it })
                                            Tab.Charts -> LeaderboardScreen(open, install)
                                            Tab.MyApps -> MyAppsScreen(
                                                onOpenApp = open,
                                                onPopular = { tab = Tab.Charts },
                                                onEnterCode = { stack.clear(); stack.add(Route.Code) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val downTargets = remember { mutableStateMapOf<String, FocusRequester>() }
                        CompositionLocalProvider(
                            LocalReturnFocus provides returnFocus,
                            LocalTopBarFocus provides topBarFocus,
                            LocalDownTargets provides downTargets,
                            LocalScreenKey provides screenKey,
                        ) {
                            Box(Modifier.fillMaxSize().background(FsColors.Background)) {
                                val topInset = if (isImmersiveHome) 0.dp else FsSpacing.ScreenTop + 60.px + FsSpacing.TopBarGap
                                val sideInset = if (isImmersiveHome) 0.dp else FsSpacing.ScreenHorizontal
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(start = sideInset, end = sideInset, top = topInset),
                                ) {
                                    renderContent()
                                }
                                val scrimAlpha by animateFloatAsState(
                                    targetValue = if (isImmersiveHome && homeScrolled) 1f else 0f,
                                    animationSpec = tween(180, easing = FsMotion.Emphasized),
                                    label = "topBarScrim",
                                )
                                if (scrimAlpha > 0.01f) {
                                    Box(
                                        Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .height(116.px)
                                            .alpha(scrimAlpha)
                                            .background(
                                                Brush.verticalGradient(
                                                    0.0f to FsColors.Background,
                                                    0.68f to FsColors.Background.copy(alpha = 0.88f),
                                                    1.0f to Color.Transparent,
                                                ),
                                            )
                                            .zIndex(1f),
                                    )
                                }
                                TopBar(
                                    current = if (stack.isEmpty()) tab else null,
                                    onSelect = { tab = it; category = null; homeScrolled = false; stack.clear(); returnFocus.value = null },
                                    onCode = { if (stack.lastOrNull() != Route.Code) { homeScrolled = false; stack.clear(); stack.add(Route.Code) } },
                                    codeSelected = stack.lastOrNull() == Route.Code,
                                    onPost = { if (stack.lastOrNull() != Route.Post) { homeScrolled = false; stack.clear(); stack.add(Route.Post) } },
                                    postSelected = stack.lastOrNull() == Route.Post,
                                    onSettings = { if (stack.lastOrNull() != Route.Settings) { homeScrolled = false; stack.clear(); stack.add(Route.Settings) } },
                                    settingsSelected = stack.lastOrNull() == Route.Settings,
                                    updateReady = Services.updates.highlight,
                                    overlay = isImmersiveHome && !homeScrolled,
                                    onTabRowFocusChanged = { tabRowHasFocus = it },
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(start = FsSpacing.ScreenHorizontal, end = FsSpacing.ScreenHorizontal, top = FsSpacing.ScreenTop)
                                        .zIndex(2f),
                                )
                            }
                        }
                    }

                    if (showLaunch) {
                        LaunchOverlay(onFinished = dismissLaunch)
                    }
                }
            }
        }
    }
}
