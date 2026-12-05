package com.speakpractice.core.tts

import kotlinx.coroutines.flow.StateFlow

/** Speaks a line and suspends until it has finished. Every voice engine implements this. */
interface VoicePlayer {
    /** Playback level 0..1 so the orb can move with the voice. */
    val level: StateFlow<Float>

    /**
     * @param audioId id of a pre-recorded file for this exact line, if one may exist.
     * @param rate 1.0 is normal speed; lower is slower.
     */
    suspend fun speak(text: String, audioId: String? = null, rate: Float = 1f)

    fun stop()

    fun release() {}
}
