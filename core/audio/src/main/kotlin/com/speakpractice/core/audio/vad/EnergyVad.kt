package com.speakpractice.core.audio.vad

import com.speakpractice.core.audio.AudioLevel

/**
 * Simple energy-threshold VAD. Used when the Silero model is not downloaded,
 * and in tests. Ends a segment after [silenceFrames] quiet frames.
 */
class EnergyVad(
    private val threshold: Float = 0.015f,
    private val silenceFrames: Int = 22,
    private val minSpeechFrames: Int = 6,
) : VoiceActivityDetector {
    private val buffer = ArrayList<FloatArray>()
    private var speechFrames = 0
    private var quietFrames = 0

    override var isSpeaking: Boolean = false
        private set

    override fun accept(frame: FloatArray): VadResult {
        val loud = AudioLevel.rms(frame) > threshold
        if (loud) {
            speechFrames++
            quietFrames = 0
            if (speechFrames >= minSpeechFrames) isSpeaking = true
        } else if (speechFrames > 0) {
            quietFrames++
        }
        if (speechFrames > 0) buffer.add(frame)
        if (speechFrames > 0 && quietFrames >= silenceFrames) {
            val done = isSpeaking
            val samples = flatten()
            reset()
            return if (done) VadResult.SegmentDone(samples) else VadResult.Silence
        }
        return if (isSpeaking) VadResult.Speech else VadResult.Silence
    }

    override fun reset() {
        buffer.clear()
        speechFrames = 0
        quietFrames = 0
        isSpeaking = false
    }

    private fun flatten(): FloatArray {
        val out = FloatArray(buffer.sumOf { it.size })
        var i = 0
        for (f in buffer) {
            f.copyInto(out, i)
            i += f.size
        }
        return out
    }
}
