package com.speakpractice.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speakpractice.core.model.ModelInfo
import com.speakpractice.core.model.ModelKind
import com.speakpractice.core.model.VoiceGender
import com.speakpractice.core.tts.VoicePlayerFactory
import com.speakpractice.data.models.DeviceInfo
import com.speakpractice.data.models.ModelCatalogRepository
import com.speakpractice.data.models.ModelDownloader
import com.speakpractice.data.models.ModelStore
import com.speakpractice.data.models.PackStatus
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

data class OnboardingUiState(
    val voice: VoiceGender = VoiceGender.FEMALE,
    val ramGb: Int = 0,
    val recommended: ModelInfo? = null,
    val speechPack: List<ModelInfo> = emptyList(),
    val speechStatus: PackStatus = PackStatus.Idle,
    val chatStatus: PackStatus = PackStatus.Idle,
    /** Loudness of the voice sample playing now, so the orb can speak along; 0 when silent. */
    val sampleLevel: Float = 0f,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val voices: VoicePlayerFactory,
    private val downloader: ModelDownloader,
    store: ModelStore,
    catalog: ModelCatalogRepository,
    device: DeviceInfo,
) : ViewModel() {
    private val recommended = device.recommend(catalog.all(ModelKind.CHAT))

    /** Moonshine + Silero VAD: small, and makes listening fully offline. */
    private val speechPack = listOfNotNull(catalog.byId("moonshine-tiny-en"), catalog.byId("silero-vad"))

    private val sampleLevel = MutableStateFlow(0f)
    private var sampleJob: Job? = null

    val state: StateFlow<OnboardingUiState> = combine(settings.settings, downloader.states, store.installed, sampleLevel) {
            s,
            d,
            installed,
            level,
        ->
        OnboardingUiState(
            voice = s.voiceGender,
            ramGb = device.totalRamGb,
            recommended = recommended,
            speechPack = speechPack,
            speechStatus = PackStatus.of(speechPack, installed, d),
            chatStatus = PackStatus.of(listOfNotNull(recommended), installed, d),
            sampleLevel = level,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingUiState())

    fun pickVoice(g: VoiceGender) {
        sampleJob?.cancel()
        sampleJob = viewModelScope.launch {
            settings.setVoice(g)
            val player = voices.sample(g)
            val levels = launch { player.level.collect { sampleLevel.value = maxOf(it, 0.05f) } }
            sampleLevel.value = 0.05f
            try {
                player.speak(
                    if (g ==
                        VoiceGender.FEMALE
                    ) {
                        "Hi, I'm Asha. Let's practise together!"
                    } else {
                        "Hi, I'm Arjun. Let's practise together!"
                    },
                )
            } finally {
                levels.cancel()
                sampleLevel.value = 0f
            }
        }
    }

    fun downloadSpeech() = speechPack.forEach { downloader.start(it) }

    fun downloadChat() = recommended?.let {
        downloader.start(it)
        viewModelScope.launch { settings.setChatModel(it.id) }
    }

    fun finish() = viewModelScope.launch { settings.setOnboardingDone(true) }
}
