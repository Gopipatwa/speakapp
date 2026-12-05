package com.speakpractice.feature.models

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speakpractice.core.audio.AudioPlayback
import com.speakpractice.core.llm.ChatModel
import com.speakpractice.core.llm.SpeedTest
import com.speakpractice.core.model.LiveVoiceEngine
import com.speakpractice.core.model.ModelInfo
import com.speakpractice.core.model.ModelKind
import com.speakpractice.data.models.DeviceInfo
import com.speakpractice.data.models.DownloadState
import com.speakpractice.data.models.ModelCatalogRepository
import com.speakpractice.data.models.ModelDownloader
import com.speakpractice.data.models.ModelImporter
import com.speakpractice.data.models.ModelStore
import com.speakpractice.data.models.licencePage
import com.speakpractice.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ModelCard(
    val info: ModelInfo,
    val installed: Boolean,
    val selected: Boolean,
    val fitsRam: Boolean,
    val recommended: Boolean,
    val download: DownloadState?,
)

data class ModelsUiState(
    val ramGb: Int = 0,
    val chat: List<ModelCard> = emptyList(),
    val speech: List<ModelCard> = emptyList(),
    val voices: List<ModelCard> = emptyList(),
    val hasToken: Boolean = false,
    val speedTest: String? = null,
    val message: String? = null,
    /** A gated model the user tried to download: shows the steps to accept its licence. */
    val licenceHelp: LicenceHelp? = null,
    /** The voice whose sample is playing, if any. */
    val playingSample: String? = null,
)

/** What the user must do on Hugging Face before a gated model can download. */
data class LicenceHelp(val modelName: String, val modelPage: String?, val hasToken: Boolean)

private data class Extra(
    val speedTest: String? = null,
    val message: String? = null,
    val licenceHelp: LicenceHelp? = null,
    val playingSample: String? = null,
)

@HiltViewModel
class ModelsViewModel @Inject constructor(
    private val catalog: ModelCatalogRepository,
    private val store: ModelStore,
    private val downloader: ModelDownloader,
    private val importer: ModelImporter,
    private val device: DeviceInfo,
    private val settings: SettingsRepository,
    private val chat: ChatModel,
    private val speedTestRunner: SpeedTest,
    private val playback: AudioPlayback,
) : ViewModel() {
    private val extra = MutableStateFlow(Extra())
    private var sampleJob: Job? = null

    val state: StateFlow<ModelsUiState> = combine(
        store.installed,
        downloader.states,
        settings.settings,
        extra,
    ) { installed, downloads, s, x ->
        val chatModels = catalog.all(ModelKind.CHAT)
        val recommended = device.recommend(chatModels)?.id
        fun card(m: ModelInfo) = ModelCard(
            info = m,
            installed = m.id in installed,
            selected = m.id == s.chatModelId,
            fitsRam = m.minRamGb <= device.totalRamGb,
            recommended = m.id == recommended,
            download = downloads[m.id],
        )
        ModelsUiState(
            ramGb = device.totalRamGb,
            chat = chatModels.map(::card),
            speech = (catalog.all(ModelKind.STT) + catalog.all(ModelKind.VAD)).map(::card),
            voices = catalog.all(ModelKind.TTS).map(::card),
            hasToken = s.huggingFaceToken.isNotBlank(),
            speedTest = x.speedTest,
            message = x.message,
            licenceHelp = x.licenceHelp,
            playingSample = x.playingSample,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ModelsUiState())

    fun download(model: ModelInfo) = viewModelScope.launch {
        val token = settings.settings.first().huggingFaceToken
        if (model.requiresToken && token.isBlank()) {
            showLicenceHelp(model, hasToken = false)
            return@launch
        }
        downloader.start(model, token)
        // Downloading a voice means the learner wants to hear it in calls.
        if (model.kind == ModelKind.TTS) settings.setLiveVoiceEngine(LiveVoiceEngine.PIPER)
    }

    fun cancel(model: ModelInfo) = downloader.cancel(model.id)

    fun delete(model: ModelInfo) = viewModelScope.launch {
        if (chat.loadedModelId == model.id) chat.unload()
        store.delete(model.id)
        if (settings.settings.first().chatModelId == model.id) settings.setChatModel(null)
    }

    fun select(model: ModelInfo) = viewModelScope.launch { settings.setChatModel(model.id) }

    fun import(model: ModelInfo, uri: Uri) = viewModelScope.launch {
        importer.import(model, uri)
            .onSuccess { settings.setChatModel(model.id) }
            .onFailure { e -> extra.update { it.copy(message = e.message) } }
    }

    fun runSpeedTest(model: ModelInfo) = viewModelScope.launch {
        extra.update { it.copy(speedTest = "Testing ${model.displayName}…") }
        val result = runCatching {
            val file = requireNotNull(store.findFile(model.id) { it.extension == "litertlm" }) { "Model file missing" }
            chat.load(model.id, file.path)
            speedTestRunner.run()
        }
        extra.update {
            it.copy(
                speedTest = result.fold(
                    { r -> "%s: %.1f words/s, first word after %d ms".format(model.displayName, r.wordsPerSecond, r.firstWordMs) },
                    { e -> "Speed test failed: ${e.message}" },
                ),
            )
        }
    }

    fun dismissMessage() = extra.update { it.copy(message = null) }

    fun showLicenceHelp(model: ModelInfo, hasToken: Boolean = state.value.hasToken) =
        extra.update { it.copy(licenceHelp = LicenceHelp(model.displayName, model.licencePage(), hasToken)) }

    fun dismissLicenceHelp() = extra.update { it.copy(licenceHelp = null) }

    /** Plays a voice's online sample, or stops it if it is already playing. */
    fun toggleSample(model: ModelInfo) {
        val url = model.sampleUrl ?: return
        val playingThis = extra.value.playingSample == model.id
        sampleJob?.cancel()
        playback.stop()
        if (playingThis) {
            extra.update { it.copy(playingSample = null) }
            return
        }
        extra.update { it.copy(playingSample = model.id) }
        sampleJob = viewModelScope.launch {
            val ok = playback.playUrl(url)
            extra.update {
                it.copy(playingSample = null, message = if (ok) it.message else "Could not play the sample. It needs the internet.")
            }
        }
    }

    override fun onCleared() {
        sampleJob?.cancel()
        playback.stop()
    }
}
