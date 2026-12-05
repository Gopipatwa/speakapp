package com.speakpractice.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speakpractice.core.model.AppSettings
import com.speakpractice.core.model.LiveVoiceEngine
import com.speakpractice.core.model.SttEngine
import com.speakpractice.core.model.VoiceGender
import com.speakpractice.core.tts.VoicePlayerFactory
import com.speakpractice.data.settings.SettingsRepository
import com.speakpractice.feature.settings.reminders.ReminderWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: SettingsRepository,
    private val voices: VoicePlayerFactory,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setVoice(g: VoiceGender) = viewModelScope.launch {
        repo.setVoice(g)
        voices.sample(g).speak("Hello! I will be your practice partner.", rate = settings.value.speechRate)
    }

    fun setRate(r: Float) = viewModelScope.launch { repo.setSpeechRate(r) }

    fun setStt(e: SttEngine) = viewModelScope.launch { repo.setSttEngine(e) }

    fun setLiveVoice(e: LiveVoiceEngine) = viewModelScope.launch { repo.setLiveVoiceEngine(e) }

    fun setHindi(on: Boolean) = viewModelScope.launch { repo.setHindiHints(on) }

    fun setToken(t: String) = viewModelScope.launch { repo.setHuggingFaceToken(t) }

    fun setReminders(on: Boolean) = viewModelScope.launch {
        repo.setReminders(on)
        if (on) ReminderWorker.schedule(context) else ReminderWorker.cancel(context)
    }
}
