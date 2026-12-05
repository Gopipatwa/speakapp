package com.speakpractice.feature.scripted

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data class ScriptedRoute(val scenarioId: String)

fun NavGraphBuilder.scriptedScreen(onFinished: () -> Unit, onBack: () -> Unit) {
    composable<ScriptedRoute> {
        ScriptedScreen(onFinished = onFinished, onBack = onBack)
    }
}
