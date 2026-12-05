package com.speakpractice.core.audio.vad

import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import com.speakpractice.core.audio.MicrophoneSource

/** Silero VAD through sherpa-onnx, loaded from a downloaded silero_vad.onnx file. */
class SileroVad(modelPath: String) : VoiceActivityDetector {
    private val vad = Vad(
        assetManager = null,
        config = VadModelConfig(
            sileroVadModelConfig = SileroVadModelConfig(
                model = modelPath,
                threshold = 0.5f,
                minSilenceDuration = 0.6f,
                minSpeechDuration = 0.25f,
                windowSize = MicrophoneSource.FRAME_SIZE,
                maxSpeechDuration = 20f,
            ),
            sampleRate = MicrophoneSource.SAMPLE_RATE,
            numThreads = 1,
        ),
    )

    override val isSpeaking: Boolean get() = vad.isSpeechDetected()

    override fun accept(frame: FloatArray): VadResult {
        vad.acceptWaveform(frame)
        if (!vad.empty()) {
            val segment = vad.front()
            vad.pop()
            return VadResult.SegmentDone(segment.samples)
        }
        return if (vad.isSpeechDetected()) VadResult.Speech else VadResult.Silence
    }

    override fun reset() = vad.reset()

    override fun release() = vad.release()
}
