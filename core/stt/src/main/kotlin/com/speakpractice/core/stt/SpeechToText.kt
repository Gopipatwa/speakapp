package com.speakpractice.core.stt

import kotlinx.coroutines.flow.Flow

/** Listens for one utterance and reports what was said. Every engine implements this. */
interface SpeechToText {
    val name: String

    /**
     * Opens the microphone, waits for the user to speak and stop, then emits [SttEvent.Final]
     * (or [SttEvent.NoSpeech] after [timeoutMs] of silence) and completes.
     */
    fun listenOnce(timeoutMs: Long = 8_000): Flow<SttEvent>

    fun release() {}
}

sealed interface SttEvent {
    /** Microphone level, 0..1, for the orb. */
    data class Level(val value: Float) : SttEvent

    data object SpeechStarted : SttEvent

    /** Words so far, for live captions (engines that support it). */
    data class Partial(val text: String) : SttEvent

    data class Final(val text: String, val durationMs: Long) : SttEvent

    data object NoSpeech : SttEvent

    data class Error(val message: String) : SttEvent
}
