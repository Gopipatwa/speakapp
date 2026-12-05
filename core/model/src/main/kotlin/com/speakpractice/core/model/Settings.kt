package com.speakpractice.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class VoiceGender {
    @SerialName("female")
    FEMALE,

    @SerialName("male")
    MALE,
}

enum class SttEngine { SYSTEM, MOONSHINE, WHISPER }

enum class LiveVoiceEngine { SYSTEM, PIPER }

/** All user preferences, stored by data:settings. */
data class AppSettings(
    val onboardingDone: Boolean = false,
    val voiceGender: VoiceGender = VoiceGender.FEMALE,
    val speechRate: Float = 1.0f,
    val chatModelId: String? = null,
    val sttEngine: SttEngine = SttEngine.MOONSHINE,
    val liveVoiceEngine: LiveVoiceEngine = LiveVoiceEngine.SYSTEM,
    val hindiHints: Boolean = false,
    val remindersEnabled: Boolean = false,
    val huggingFaceToken: String = "",
    val streakDays: Int = 0,
    val lastPracticeEpochDay: Long = -1,
)
