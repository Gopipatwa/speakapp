package com.speakpractice.core.tts

import android.content.Context
import com.speakpractice.core.audio.AudioPlayback
import com.speakpractice.core.audio.AudioRouter
import com.speakpractice.core.model.LiveVoiceEngine
import com.speakpractice.core.model.ModelKind
import com.speakpractice.core.model.VoiceGender
import com.speakpractice.data.models.ModelCatalogRepository
import com.speakpractice.data.models.ModelStore
import com.speakpractice.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Builds the right voice for scripted practice and for live chat from the user's settings. */
@Singleton
class VoicePlayerFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playback: AudioPlayback,
    private val router: AudioRouter,
    private val settings: SettingsRepository,
    private val store: ModelStore,
    private val catalog: ModelCatalogRepository,
) {
    private val systemVoices = mutableMapOf<VoiceGender, SystemVoicePlayer>()
    private var piper: Pair<String, PiperVoicePlayer>? = null

    /** Scripted practice: recorded lines first, the system voice for anything not recorded. */
    suspend fun scripted(gender: VoiceGender? = null): VoicePlayer {
        val g = gender ?: settings.settings.first().voiceGender
        return PrerecordedVoicePlayer(playback, g, system(g))
    }

    /**
     * Live chat: Piper if chosen and downloaded for this voice, otherwise the en-IN system voice.
     * When a partner's [gender] is given, only a Piper voice of that gender is used, so a woman
     * partner never speaks with a man's voice (and the other way round).
     *
     * @param preferredVoiceId the partner's own voice; used first when it is downloaded.
     */
    suspend fun live(gender: VoiceGender? = null, preferredVoiceId: String? = null): VoicePlayer {
        val s = settings.settings.first().let { if (gender != null) it.copy(voiceGender = gender) else it }
        if (s.liveVoiceEngine == LiveVoiceEngine.PIPER) {
            val installed = catalog.all(ModelKind.TTS).filter { store.isInstalled(it.id) }
            val model = installed.firstOrNull { it.id == preferredVoiceId }
                ?: installed.firstOrNull { it.voiceGender == s.voiceGender }
                ?: installed.firstOrNull().takeIf { gender == null }
            if (model != null) {
                piper?.let { (id, player) -> if (id == model.id) return player else player.release() }
                piper = null
                // Loading reads ~60 MB and runs a test line, so keep it off the main thread.
                val player = withContext(Dispatchers.Default) {
                    PiperVoicePlayer.load(store.dir(model.id), playback, system(s.voiceGender))
                }
                if (player != null) {
                    piper = model.id to player
                    return player
                }
                // The download is incomplete or the model does not run here: use the system voice.
            }
        }
        return system(s.voiceGender)
    }

    /** A voice for the onboarding sample. */
    fun sample(gender: VoiceGender): VoicePlayer = system(gender)

    private fun system(gender: VoiceGender): SystemVoicePlayer =
        synchronized(systemVoices) { systemVoices.getOrPut(gender) { SystemVoicePlayer(context, gender, router) } }
}
