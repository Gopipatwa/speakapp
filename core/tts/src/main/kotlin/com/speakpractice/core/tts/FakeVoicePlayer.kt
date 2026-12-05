package com.speakpractice.core.tts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Records what would have been spoken. For tests; makes no sound. */
class FakeVoicePlayer : VoicePlayer {
    val spoken = mutableListOf<String>()
    override val level: StateFlow<Float> = MutableStateFlow(0f)

    override suspend fun speak(text: String, audioId: String?, rate: Float) {
        spoken += text
    }

    override fun stop() = Unit
}
