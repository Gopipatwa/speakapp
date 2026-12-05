package com.speakpractice.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.speakpractice.app.R
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.feature.feedback.FeedbackRoute
import com.speakpractice.feature.feedback.feedbackScreen
import com.speakpractice.feature.home.HomeRoute
import com.speakpractice.feature.home.ScenarioBrowserRoute
import com.speakpractice.feature.home.homeScreens
import com.speakpractice.feature.live.LiveRoute
import com.speakpractice.feature.live.TalkSetupRoute
import com.speakpractice.feature.live.liveScreen
import com.speakpractice.feature.live.talkSetupScreen
import com.speakpractice.feature.models.ModelsRoute
import com.speakpractice.feature.models.modelsScreen
import com.speakpractice.feature.onboarding.OnboardingRoute
import com.speakpractice.feature.onboarding.onboardingScreen
import com.speakpractice.feature.scripted.ScriptedRoute
import com.speakpractice.feature.scripted.scriptedScreen
import com.speakpractice.feature.settings.SettingsRoute
import com.speakpractice.feature.settings.settingsScreen
import com.speakpractice.feature.stats.StatsRoute
import com.speakpractice.feature.stats.history.ConversationRoute
import com.speakpractice.feature.stats.history.HistoryRoute
import com.speakpractice.feature.stats.history.historyScreens
import com.speakpractice.feature.stats.statsScreen
import kotlin.reflect.KClass

private enum class TopLevel(val route: Any, val routeClass: KClass<*>, @DrawableRes val icon: Int, @StringRes val label: Int) {
    HOME(HomeRoute, HomeRoute::class, DesignR.drawable.ic_home, R.string.nav_home),
    STATS(StatsRoute, StatsRoute::class, DesignR.drawable.ic_stats, R.string.nav_stats),
    MODELS(ModelsRoute, ModelsRoute::class, DesignR.drawable.ic_models, R.string.nav_models),
    SETTINGS(SettingsRoute, SettingsRoute::class, DesignR.drawable.ic_settings, R.string.nav_settings),
}

/**
 * Wiring only: bottom navigation on phones, a navigation rail on foldables and tablets
 * (chosen by window size), hidden during onboarding and practice.
 */
@Composable
fun AppNavHost(startWithOnboarding: Boolean) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val current = TopLevel.entries.firstOrNull { t -> destination?.hasRoute(t.routeClass) == true }

    fun goTopLevel(t: TopLevel) = nav.navigate(t.route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevel.entries.forEach { t ->
                item(
                    selected = t == current,
                    onClick = { goTopLevel(t) },
                    icon = { Icon(painterResource(t.icon), contentDescription = null) },
                    label = { Text(stringResource(t.label)) },
                )
            }
        },
        layoutType = if (current == null) {
            NavigationSuiteType.None
        } else {
            NavigationSuiteScaffoldDefaults.navigationSuiteType(androidx.compose.material3.adaptive.currentWindowAdaptiveInfo())
        },
    ) {
        BluetoothHeadsetPrompt()
        NavHost(navController = nav, startDestination = if (startWithOnboarding) OnboardingRoute else HomeRoute) {
            onboardingScreen(onDone = {
                nav.navigate(HomeRoute) { popUpTo(OnboardingRoute) { inclusive = true } }
            })
            homeScreens(
                onBrowse = { nav.navigate(ScenarioBrowserRoute) },
                onJustTalk = { nav.navigate(TalkSetupRoute) },
                onStartScenario = { id -> nav.navigate(ScriptedRoute(id)) },
                onBack = { nav.popBackStack() },
                onOpenConversation = { ms -> nav.navigate(ConversationRoute(ms)) },
                onOpenHistory = { nav.navigate(HistoryRoute) },
            )
            talkSetupScreen(
                onCall = { id, topic -> nav.navigate(LiveRoute(id, topic)) },
                onBack = { nav.popBackStack() },
            )
            historyScreens(onOpen = { ms -> nav.navigate(ConversationRoute(ms)) }, onBack = { nav.popBackStack() })
            scriptedScreen(
                onFinished = { nav.navigate(FeedbackRoute) { popUpTo<ScriptedRoute> { inclusive = true } } },
                onBack = { nav.popBackStack() },
            )
            liveScreen(
                onEnded = { nav.navigate(FeedbackRoute) { popUpTo<TalkSetupRoute> { inclusive = true } } },
                onOpenModels = { goTopLevel(TopLevel.MODELS) },
                onBack = { nav.popBackStack() },
            )
            feedbackScreen(onDone = { nav.popBackStack(HomeRoute, inclusive = false) })
            statsScreen(
                onStartPractice = { goTopLevel(TopLevel.HOME) },
                onOpenModels = { goTopLevel(TopLevel.MODELS) },
                onOpenHistory = { nav.navigate(HistoryRoute) },
            )
            modelsScreen(onOpenSettings = { goTopLevel(TopLevel.SETTINGS) })
            settingsScreen()
        }
    }
}
