package com.speakpractice.feature.scripted

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.speakpractice.core.design.orb.OrbState
import com.speakpractice.core.model.ChatTurn
import com.speakpractice.core.model.EngineMeter
import com.speakpractice.core.stt.SpeechToTextProvider
import com.speakpractice.core.stt.SttEvent
import com.speakpractice.core.tts.VoicePlayer
import com.speakpractice.core.tts.VoicePlayerFactory
import com.speakpractice.data.scenarios.ScenarioRepository
import com.speakpractice.data.settings.SessionRepository
import com.speakpractice.data.settings.SettingsRepository
import com.speakpractice.feature.scripted.engine.Line
import com.speakpractice.feature.scripted.engine.Reply
import com.speakpractice.feature.scripted.engine.ScenarioSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ScriptedUiState(
    val title: String = "",
    val characterName: String = "",
    val orb: OrbState = OrbState.IDLE,
    val level: Float = 0f,
    val characterLine: String = "",
    val userLine: String = "",
    val hint: String? = null,
    val hindiHint: String? = null,
    val showHint: Boolean = false,
    val slow: Boolean = false,
    val loading: Boolean = true,
    val finished: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class ScriptedViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val scenarios: ScenarioRepository,
    private val sttProvider: SpeechToTextProvider,
    private val voices: VoicePlayerFactory,
    private val settings: SettingsRepository,
    private val sessions: SessionRepository,
) : ViewModel() {
    private val route = savedState.toRoute<ScriptedRoute>()
    private val _state = MutableStateFlow(ScriptedUiState())
    val state: StateFlow<ScriptedUiState> = _state

    private var session: ScenarioSession? = null
    private var voice: VoicePlayer? = null
    private var lastLine: Line? = null
    private var loop: Job? = null
    private var levelJob: Job? = null
    private val meter = EngineMeter()
    private val transcript = mutableListOf<ChatTurn>()
    private var partnerLabel: String? = null

    /** Called once the microphone permission is granted. */
    fun start() {
        if (session != null) return
        viewModelScope.launch {
            val scenario = scenarios.byId(route.scenarioId)
            if (scenario == null) {
                _state.update { it.copy(loading = false, error = "Scenario not found") }
                return@launch
            }
            val s = settings.settings.first()
            session = ScenarioSession(scenario, random = Random(System.nanoTime()))
            partnerLabel = "${scenario.character.name} · ${scenario.character.role}"
            voice = voices.scripted(scenario.character.voice ?: s.voiceGender)
            _state.update {
                it.copy(
                    title = scenario.title,
                    characterName = scenario.character.name,
                    hindiHint = scenario.hindiHint.takeIf { s.hindiHints },
                    loading = false,
                )
            }
            runFrom(session!!.opening())
        }
    }

    fun replay() = lastLine?.let { runFrom(it) }

    fun toggleSlow() {
        _state.update { it.copy(slow = !it.slow) }
        replay()
    }

    fun toggleHint() {
        if (!_state.value.showHint) session?.hintOpened()
        _state.update { it.copy(showHint = !it.showHint) }
    }

    fun skip() {
        val s = session ?: return
        runFrom(s.skip())
    }

    /** Tapping the orb while the character talks lets the user answer right away. */
    fun interrupt() {
        if (_state.value.orb == OrbState.SPEAKING) {
            voice?.stop()
            runFrom(null)
        }
    }

    private fun runFrom(first: Line?) {
        loop?.cancel()
        loop = viewModelScope.launch {
            val s = session ?: return@launch
            var next = first
            while (isActive) {
                if (next != null) speak(next)
                if (s.finished) {
                    finish(s)
                    return@launch
                }
                next = listenAndRespond(s)
            }
        }
    }

    private suspend fun speak(line: Line) {
        lastLine = line
        if (transcript.lastOrNull()?.let { !it.fromUser && it.text == line.text } != true) transcript += ChatTurn(false, line.text)
        val v = voice ?: return
        _state.update { it.copy(orb = OrbState.SPEAKING, characterLine = line.text, userLine = "", hint = line.hint ?: it.hint) }
        levelJob?.cancel()
        val askedAt = meter.now()
        var heard = false
        levelJob = viewModelScope.launch {
            v.level.collect { l ->
                if (!heard && l > AUDIBLE) {
                    heard = true
                    meter.voiceStarted(askedAt)
                }
                _state.update { it.copy(level = l) }
            }
        }
        v.speak(line.text, line.audioId, rate = if (_state.value.slow) 0.75f else settings.settings.first().speechRate)
        levelJob?.cancel()
    }

    private suspend fun listenAndRespond(s: ScenarioSession): Line {
        _state.update { it.copy(orb = OrbState.LISTENING, level = 0f, hint = s.currentHint) }
        val stt = sttProvider.get()
        meter.sttEngine = stt.name
        var reply: Reply? = null
        var speechStartedAt = -1L
        stt.listenOnce().collect { e ->
            when (e) {
                is SttEvent.Level -> _state.update { it.copy(level = e.value) }

                is SttEvent.Partial -> _state.update { it.copy(userLine = e.text) }

                is SttEvent.Final -> {
                    if (speechStartedAt > 0) meter.sttFinished(speechStartedAt, e.durationMs)
                    if (e.text.isNotBlank()) transcript += ChatTurn(true, e.text)
                    _state.update { it.copy(userLine = e.text, orb = OrbState.THINKING) }
                    reply = s.onUserSaid(e.text, e.durationMs)
                }

                SttEvent.NoSpeech -> reply = s.onNoSpeech()

                is SttEvent.Error -> _state.update { it.copy(error = e.message) }

                SttEvent.SpeechStarted -> speechStartedAt = meter.now()
            }
        }
        val r = reply ?: s.onNoSpeech()
        if (r is Reply.Retry) _state.update { it.copy(showHint = true) }
        _state.update { it.copy(orb = OrbState.THINKING) }
        delay(Random.nextLong(300, 600)) // a short natural pause before replying
        return r.line
    }

    private suspend fun finish(s: ScenarioSession) {
        sessions.finish(s.record(engine = meter.snapshot()).copy(transcript = transcript.toList(), partner = partnerLabel))
        _state.update { it.copy(orb = OrbState.IDLE, finished = true, level = 0f) }
    }

    override fun onCleared() {
        loop?.cancel()
        voice?.stop()
    }

    private companion object {
        /** Playback level above which the voice counts as having started. */
        const val AUDIBLE = 0.02f
    }
}
