package com.speakpractice.core.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.speakpractice.core.audio.AudioRouter
import com.speakpractice.core.model.VoiceGender
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine

/** The phone's own text-to-speech, set to Indian English, with a female or male voice. */
class SystemVoicePlayer(
    context: Context,
    private val gender: VoiceGender,
    private val router: AudioRouter? = null,
) : VoicePlayer {
    private val ready = CompletableDeferred<Boolean>()
    private val pending = mutableMapOf<String, () -> Unit>()
    private val _level = MutableStateFlow(0f)
    override val level: StateFlow<Float> = _level

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready.complete(status == TextToSpeech.SUCCESS)
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _level.value = 0.55f
            }

            override fun onDone(utteranceId: String?) = finish(utteranceId)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finish(utteranceId)

            override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId)
        })
    }

    private fun finish(id: String?) {
        _level.value = 0f
        synchronized(pending) { pending.remove(id) }?.invoke()
    }

    override suspend fun speak(text: String, audioId: String?, rate: Float) {
        if (!ready.await()) return
        configure()
        router?.let { tts.setAudioAttributes(it.attributes()) }
        tts.setSpeechRate(rate)
        val id = UUID.randomUUID().toString()
        suspendCancellableCoroutine { cont ->
            synchronized(pending) { pending[id] = { if (cont.isActive) cont.resume(Unit) } }
            cont.invokeOnCancellation { tts.stop() }
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        }
    }

    private var configured = false

    private fun configure() {
        if (configured) return
        configured = true
        val indian = Locale.Builder().setLanguage("en").setRegion("IN").build()
        tts.language = indian
        pickVoice(tts.voices.orEmpty(), gender)?.let { tts.voice = it }
    }

    override fun stop() {
        tts.stop()
        _level.value = 0f
    }

    override fun release() = tts.shutdown()

    companion object {
        // Known Google en-IN voices; names are not documented, so fall back to any en-IN voice.
        private val FEMALE_HINTS = listOf("female", "en-in-x-ahp", "en-in-x-cxx", "en-in-x-ena")
        private val MALE_HINTS = listOf("male", "en-in-x-end", "en-in-x-aed")

        fun pickVoice(voices: Set<Voice>, gender: VoiceGender): Voice? {
            val indian = voices.filter { it.locale.language == "en" && it.locale.country == "IN" && !it.isNetworkConnectionRequired }
            val hints = if (gender == VoiceGender.FEMALE) FEMALE_HINTS else MALE_HINTS
            val avoid = if (gender == VoiceGender.FEMALE) MALE_HINTS else FEMALE_HINTS
            return indian.firstOrNull { v ->
                hints.any { v.name.contains(it, true) } &&
                    avoid.none { v.name.contains(it, true) && it.length > 6 }
            }
                ?: indian.firstOrNull()
        }
    }
}
