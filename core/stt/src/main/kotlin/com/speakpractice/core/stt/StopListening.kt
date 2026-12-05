package com.speakpractice.core.stt

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/** Thrown inside a listening flow to stop the microphone once a result is ready. */
internal object StopListening : RuntimeException() {
    private fun readResolve(): Any = StopListening
}

internal fun Flow<SttEvent>.catchStop(): Flow<SttEvent> = catch { e -> if (e !== StopListening) throw e }
