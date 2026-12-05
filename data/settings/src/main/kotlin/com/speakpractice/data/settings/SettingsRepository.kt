package com.speakpractice.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.speakpractice.core.model.AppSettings
import com.speakpractice.core.model.LiveVoiceEngine
import com.speakpractice.core.model.SttEngine
import com.speakpractice.core.model.VoiceGender
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** All preferences (selected model, voice, speed, engines, streak) stored with DataStore. */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val voice = stringPreferencesKey("voice")
        val speechRate = floatPreferencesKey("speech_rate")
        val chatModel = stringPreferencesKey("chat_model")
        val stt = stringPreferencesKey("stt_engine")
        val liveVoice = stringPreferencesKey("live_voice")
        val hindiHints = booleanPreferencesKey("hindi_hints")
        val reminders = booleanPreferencesKey("reminders")
        val hfToken = stringPreferencesKey("hf_token")
        val streak = intPreferencesKey("streak")
        val lastDay = longPreferencesKey("last_day")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        val defaults = AppSettings()
        AppSettings(
            onboardingDone = p[Keys.onboardingDone] ?: false,
            voiceGender = p[Keys.voice]?.let { enumOr(it, defaults.voiceGender) } ?: defaults.voiceGender,
            speechRate = p[Keys.speechRate] ?: defaults.speechRate,
            chatModelId = p[Keys.chatModel],
            sttEngine = p[Keys.stt]?.let { enumOr(it, defaults.sttEngine) } ?: defaults.sttEngine,
            liveVoiceEngine = p[Keys.liveVoice]?.let { enumOr(it, defaults.liveVoiceEngine) } ?: defaults.liveVoiceEngine,
            hindiHints = p[Keys.hindiHints] ?: false,
            remindersEnabled = p[Keys.reminders] ?: false,
            huggingFaceToken = p[Keys.hfToken].orEmpty(),
            streakDays = p[Keys.streak] ?: 0,
            lastPracticeEpochDay = p[Keys.lastDay] ?: -1,
        )
    }

    suspend fun setOnboardingDone(done: Boolean) = edit { it[Keys.onboardingDone] = done }

    suspend fun setVoice(gender: VoiceGender) = edit { it[Keys.voice] = gender.name }

    suspend fun setSpeechRate(rate: Float) = edit { it[Keys.speechRate] = rate.coerceIn(0.5f, 1.5f) }

    suspend fun setChatModel(id: String?) = edit { if (id == null) it.remove(Keys.chatModel) else it[Keys.chatModel] = id }

    suspend fun setSttEngine(engine: SttEngine) = edit { it[Keys.stt] = engine.name }

    suspend fun setLiveVoiceEngine(engine: LiveVoiceEngine) = edit { it[Keys.liveVoice] = engine.name }

    suspend fun setHindiHints(on: Boolean) = edit { it[Keys.hindiHints] = on }

    suspend fun setReminders(on: Boolean) = edit { it[Keys.reminders] = on }

    suspend fun setHuggingFaceToken(token: String) = edit { it[Keys.hfToken] = token.trim() }

    /** Records practice today and updates the daily streak. */
    suspend fun recordPractice(today: LocalDate = LocalDate.now()) = edit { p ->
        val day = today.toEpochDay()
        val last = p[Keys.lastDay] ?: -1
        val streak = p[Keys.streak] ?: 0
        p[Keys.streak] = StreakCalculator.next(streak, last, day)
        p[Keys.lastDay] = day
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
}
