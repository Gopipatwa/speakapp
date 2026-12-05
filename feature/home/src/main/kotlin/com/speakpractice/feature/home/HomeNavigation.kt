package com.speakpractice.feature.home

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object ScenarioBrowserRoute

fun NavGraphBuilder.homeScreens(
    onBrowse: () -> Unit,
    onJustTalk: () -> Unit,
    onStartScenario: (String) -> Unit,
    onBack: () -> Unit,
    onOpenConversation: (Long) -> Unit = {},
    onOpenHistory: () -> Unit = {},
) {
    composable<HomeRoute> { HomeScreen(onBrowse, onJustTalk, onStartScenario, onOpenConversation, onOpenHistory) }
    composable<ScenarioBrowserRoute> { ScenarioBrowserScreen(onStartScenario, onBack) }
}
