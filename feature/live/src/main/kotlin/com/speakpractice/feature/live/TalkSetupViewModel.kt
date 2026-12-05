package com.speakpractice.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speakpractice.core.audio.AudioPlayback
import com.speakpractice.core.model.LiveVoiceEngine
import com.speakpractice.core.model.ModelInfo
import com.speakpractice.core.model.ModelKind
import com.speakpractice.data.models.DownloadState
import com.speakpractice.data.models.ModelCatalogRepository
import com.speakpractice.data.models.ModelDownloader
import com.speakpractice.data.models.ModelStore
import com.speakpractice.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A partner's own neural voice and where it stands on this phone. */
data class PartnerVoice(
    val model: ModelInfo,
    val status: Status,
    /** 0..1 while downloading, when the size is known. */
    val progress: Float? = null,
    val failure: String? = null,
) {
    enum class Status {
        /** Not on the phone yet. */
        MISSING,
        DOWNLOADING,

        /** Downloaded, but Settings says calls use the phone's own voice. */
        READY_OFF,

        /** Downloaded and used in calls. */
        IN_USE,
        FAILED,
    }
}

data class TalkSetupUiState(
    /** Partner id → that partner's voice (only partners whose voice is in the catalog). */
    val voices: Map<String, PartnerVoice> = emptyMap(),
    /** The voice whose sample is playing, if any. */
    val playingSample: String? = null,
    val sampleFailed: Boolean = false,
)

@HiltViewModel
class TalkSetupViewModel @Inject constructor(
    private val catalog: ModelCatalogRepository,
    private val store: ModelStore,
    private val downloader: ModelDownloader,
    private val settings: SettingsRepository,
    private val playback: AudioPlayback,
) : ViewModel() {
    private val sample = MutableStateFlow<Pair<String?, Boolean>>(null to false)
    private var sampleJob: Job? = null

    val state: StateFlow<TalkSetupUiState> = combine(
        store.installed,
        downloader.states,
        settings.settings,
        sample,
    ) { installed, downloads, s, (playing, failed) ->
        val byId = catalog.all(ModelKind.TTS).associateBy { it.id }
        val usePiper = s.liveVoiceEngine == LiveVoiceEngine.PIPER
        val voices = Partners.all.mapNotNull { p ->
            val model = p.voiceId?.let(byId::get) ?: return@mapNotNull null
            p.id to voiceOf(model, model.id in installed, downloads[model.id], usePiper)
        }.toMap()
        TalkSetupUiState(voices = voices, playingSample = playing, sampleFailed = failed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TalkSetupUiState())

    /** Downloads the voice and switches calls to neural voices, since that is what the learner asked for. */
    fun download(voice: PartnerVoice) {
        downloader.start(voice.model)
        useNeuralVoices()
    }

    fun useNeuralVoices() = viewModelScope.launch { settings.setLiveVoiceEngine(LiveVoiceEngine.PIPER) }

    fun toggleSample(voice: PartnerVoice) {
        val url = voice.model.sampleUrl ?: return
        val playingThis = sample.value.first == voice.model.id
        sampleJob?.cancel()
        playback.stop()
        if (playingThis) {
            sample.value = null to false
            return
        }
        sample.value = voice.model.id to false
        sampleJob = viewModelScope.launch {
            val ok = playback.playUrl(url)
            sample.value = null to !ok
        }
    }

    override fun onCleared() {
        sampleJob?.cancel()
        playback.stop()
    }

    private fun voiceOf(model: ModelInfo, installed: Boolean, download: DownloadState?, usePiper: Boolean): PartnerVoice = when {
        installed -> PartnerVoice(model, if (usePiper) PartnerVoice.Status.IN_USE else PartnerVoice.Status.READY_OFF)

        download is DownloadState.Downloading -> PartnerVoice(
            model,
            PartnerVoice.Status.DOWNLOADING,
            progress = download.fraction.takeIf { download.total > 0 },
        )

        // Done but not yet seen as installed: keep showing progress instead of "Download" again.
        download != null && (download.isBusy || download is DownloadState.Done) ->
            PartnerVoice(model, PartnerVoice.Status.DOWNLOADING)

        download is DownloadState.Failed -> PartnerVoice(model, PartnerVoice.Status.FAILED, failure = download.reason)

        else -> PartnerVoice(model, PartnerVoice.Status.MISSING)
    }
}
