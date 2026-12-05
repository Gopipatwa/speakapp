package com.speakpractice.core.stt

import android.content.Context
import com.speakpractice.core.audio.MicrophoneSource
import com.speakpractice.core.audio.vad.EnergyVad
import com.speakpractice.core.audio.vad.SileroVad
import com.speakpractice.core.audio.vad.VoiceActivityDetector
import com.speakpractice.core.model.SttEngine
import com.speakpractice.data.models.ModelStore
import com.speakpractice.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Picks the speech-to-text engine from Settings, falling back to the Android recogniser
 * when the chosen model has not been downloaded yet. Engines are created once and reused.
 */
@Singleton
class SpeechToTextProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val store: ModelStore,
    private val mic: MicrophoneSource,
) {
    private val lock = Mutex()
    private var cached: Pair<SttEngine, SpeechToText>? = null

    suspend fun get(): SpeechToText = lock.withLock {
        val wanted = resolve(settings.settings.first().sttEngine)
        cached?.let { (engine, stt) -> if (engine == wanted) return stt else stt.release() }
        val stt = when (wanted) {
            SttEngine.MOONSHINE -> SherpaSpeechToText.moonshine(store.dir(MOONSHINE_ID), mic, newVad())
            SttEngine.WHISPER -> SherpaSpeechToText.whisper(store.dir(WHISPER_ID), mic, newVad())
            SttEngine.SYSTEM -> SystemSpeechToText(context)
        }
        cached = wanted to stt
        stt
    }

    private fun resolve(engine: SttEngine): SttEngine = when {
        engine == SttEngine.MOONSHINE && store.isInstalled(MOONSHINE_ID) -> SttEngine.MOONSHINE
        engine == SttEngine.WHISPER && store.isInstalled(WHISPER_ID) -> SttEngine.WHISPER
        else -> SttEngine.SYSTEM
    }

    private fun newVad(): VoiceActivityDetector {
        val silero = store.findFile(SILERO_ID) { it.name == "silero_vad.onnx" }
        return if (silero != null) SileroVad(silero.path) else EnergyVad()
    }

    companion object {
        const val MOONSHINE_ID = "moonshine-tiny-en"
        const val WHISPER_ID = "whisper-tiny-en"
        const val SILERO_ID = "silero-vad"
    }
}
