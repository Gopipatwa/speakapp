package com.speakpractice.core.tts

import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.speakpractice.core.audio.AudioPlayback
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Offline neural voice (Piper / VITS) through sherpa-onnx, for live chat.
 *
 * Piper returns empty audio for text it cannot pronounce (punctuation, emoji) or when its
 * espeak data is missing. Such lines are spoken by [fallback] instead, so the call never
 * goes silent and never crashes.
 */
class PiperVoicePlayer private constructor(
    private val tts: OfflineTts,
    private val playback: AudioPlayback,
    private val fallback: VoicePlayer,
) : VoicePlayer {
    override val level: StateFlow<Float> = playback.level

    @Volatile private var speakingWithFallback = false

    private val generating = Mutex()

    override suspend fun speak(text: String, audioId: String?, rate: Float) {
        if (!SpeakableText.hasWords(text)) return
        val audio = try {
            // The engine is not safe to use from two threads at once: one line at a time.
            generating.withLock {
                withContext(Dispatchers.Default) { tts.generate(text, 0, rate.coerceIn(MIN_RATE, MAX_RATE)) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Piper failed on a line, using the system voice", e)
            null
        }
        if (audio == null || audio.samples.isEmpty() || audio.sampleRate <= 0) {
            speakingWithFallback = true
            try {
                fallback.speak(text, audioId, rate)
            } finally {
                speakingWithFallback = false
            }
            return
        }
        playback.playPcm(audio.samples, audio.sampleRate)
    }

    override fun stop() {
        playback.stop()
        if (speakingWithFallback) fallback.stop()
    }

    override fun release() = tts.release()

    companion object {
        private const val TAG = "PiperVoice"
        private const val MIN_RATE = 0.5f
        private const val MAX_RATE = 2f

        /**
         * Loads the voice from [modelDir] and checks it can really speak. Returns null when the
         * files are incomplete or the model does not work on this phone; call off the main thread.
         */
        fun load(modelDir: File, playback: AudioPlayback, fallback: VoicePlayer): PiperVoicePlayer? {
            val files = modelDir.walkTopDown().toList()
            val model = files.firstOrNull { it.isFile && it.extension == "onnx" }
            val tokens = files.firstOrNull { it.isFile && it.name == "tokens.txt" }
            val espeak = files.firstOrNull { it.isDirectory && it.name == "espeak-ng-data" }
            if (model == null || tokens == null || espeak == null) {
                Log.w(TAG, "Piper files missing in $modelDir: model=$model tokens=$tokens espeak=$espeak")
                return null
            }
            return try {
                val tts = OfflineTts(
                    null,
                    OfflineTtsConfig(
                        model = OfflineTtsModelConfig(
                            vits = OfflineTtsVitsModelConfig(
                                model = model.path,
                                tokens = tokens.path,
                                dataDir = espeak.path,
                            ),
                            numThreads = 2,
                        ),
                    ),
                )
                // A short test line proves the model and its espeak data really work.
                val probe = tts.generate("Hello.", 0, 1f)
                if (tts.sampleRate() <= 0 || probe.samples.isEmpty()) {
                    Log.w(TAG, "Piper model in $modelDir produced no audio")
                    tts.release()
                    null
                } else {
                    PiperVoicePlayer(tts, playback, fallback)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not load Piper model in $modelDir", e)
                null
            }
        }
    }
}

/** Helpers for deciding whether a line has anything a voice can say. */
object SpeakableText {
    fun hasWords(text: String): Boolean = text.any { it.isLetterOrDigit() }
}
