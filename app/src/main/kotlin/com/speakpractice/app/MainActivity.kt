package com.speakpractice.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.speakpractice.app.navigation.AppNavHost
import com.speakpractice.core.design.theme.SpeakTheme
import com.speakpractice.data.settings.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.map

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            // null while loading so the first screen is right the first time (no flash of onboarding).
            val onboardingDone by settings.settings.map<_, Boolean?> { it.onboardingDone }
                .collectAsStateWithLifecycle(initialValue = null)
            SpeakTheme {
                onboardingDone?.let { AppNavHost(startWithOnboarding = !it) }
            }
        }
    }
}
