package com.speakpractice.core.audio.vad

/** Turns a stream of frames into finished speech segments. */
interface VoiceActivityDetector {
    /** Feeds one frame; returns a finished segment when the speaker has stopped. */
    fun accept(frame: FloatArray): VadResult

    /** True while speech is currently being heard. */
    val isSpeaking: Boolean

    fun reset()

    fun release() {}
}

sealed interface VadResult {
    data object Silence : VadResult

    data object Speech : VadResult

    /** The user finished speaking; [samples] holds the whole utterance. */
    class SegmentDone(val samples: FloatArray) : VadResult
}
