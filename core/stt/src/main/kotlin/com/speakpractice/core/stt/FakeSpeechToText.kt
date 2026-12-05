package com.speakpractice.core.stt

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Returns scripted answers in order. For tests and previews; needs no microphone. */
class FakeSpeechToText(private val answers: ArrayDeque<String>) : SpeechToText {
    override val name = "Fake"

    override fun listenOnce(timeoutMs: Long): Flow<SttEvent> = flow {
        emit(SttEvent.SpeechStarted)
        val next = answers.removeFirstOrNull()
        emit(if (next == null) SttEvent.NoSpeech else SttEvent.Final(next, next.length * 60L))
    }
}
