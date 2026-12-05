package com.speakpractice.core.stt

import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.speakpractice.core.audio.AudioLevel
import com.speakpractice.core.audio.MicrophoneSource
import com.speakpractice.core.audio.vad.VadResult
import com.speakpractice.core.audio.vad.VoiceActivityDetector
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** Offline Moonshine or Whisper recognition via sherpa-onnx, with VAD to detect the end of speech. */
class SherpaSpeechToText private constructor(
    override val name: String,
    private val recognizer: OfflineRecognizer,
    private val mic: MicrophoneSource,
    private val vad: VoiceActivityDetector,
) : SpeechToText {

    override fun listenOnce(timeoutMs: Long): Flow<SttEvent> = flow {
        vad.reset()
        val started = System.currentTimeMillis()
        var speaking = false
        mic.frames().collect { frame ->
            emit(SttEvent.Level(AudioLevel.normalized(frame)))
            when (val r = vad.accept(frame)) {
                VadResult.Speech -> if (!speaking) {
                    speaking = true
                    emit(SttEvent.SpeechStarted)
                }

                is VadResult.SegmentDone -> {
                    val text = decode(r.samples)
                    val ms = r.samples.size * 1000L / MicrophoneSource.SAMPLE_RATE
                    emit(if (text.isBlank()) SttEvent.NoSpeech else SttEvent.Final(text, ms))
                    throw StopListening
                }

                VadResult.Silence -> Unit
            }
            if (!speaking && System.currentTimeMillis() - started > timeoutMs) {
                emit(SttEvent.NoSpeech)
                throw StopListening
            }
        }
    }.catchStop().flowOn(Dispatchers.Default)

    private fun decode(samples: FloatArray): String {
        val stream = recognizer.createStream()
        return try {
            stream.acceptWaveform(samples, MicrophoneSource.SAMPLE_RATE)
            recognizer.decode(stream)
            recognizer.getResult(stream).text.trim()
        } finally {
            stream.release()
        }
    }

    override fun release() {
        recognizer.release()
        vad.release()
    }

    companion object {
        fun moonshine(modelDir: File, mic: MicrophoneSource, vad: VoiceActivityDetector): SherpaSpeechToText {
            fun f(suffix: String) = modelDir.walkTopDown().first { it.isFile && it.name.endsWith(suffix) }.path
            val config = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    moonshine = OfflineMoonshineModelConfig(
                        preprocessor = f("preprocess.onnx"),
                        encoder = f("encode.int8.onnx"),
                        uncachedDecoder = f("uncached_decode.int8.onnx"),
                        cachedDecoder = f("cached_decode.int8.onnx"),
                    ),
                    tokens = f("tokens.txt"),
                    numThreads = 2,
                ),
            )
            return SherpaSpeechToText("Moonshine", OfflineRecognizer(null, config), mic, vad)
        }

        fun whisper(modelDir: File, mic: MicrophoneSource, vad: VoiceActivityDetector): SherpaSpeechToText {
            fun f(suffix: String) = modelDir.walkTopDown().first { it.isFile && it.name.endsWith(suffix) }.path
            val config = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    whisper = OfflineWhisperModelConfig(
                        encoder = f("encoder.int8.onnx"),
                        decoder = f("decoder.int8.onnx"),
                        language = "en",
                        task = "transcribe",
                    ),
                    tokens = f("tokens.txt"),
                    numThreads = 2,
                ),
            )
            return SherpaSpeechToText("Whisper", OfflineRecognizer(null, config), mic, vad)
        }
    }
}
