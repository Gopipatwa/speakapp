package com.speakpractice.feature.live

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.speakpractice.core.audio.AudioRouter
import com.speakpractice.core.design.orb.OrbState
import com.speakpractice.core.llm.CallEnding
import com.speakpractice.core.llm.ChatModel
import com.speakpractice.core.llm.EndCallFilter
import com.speakpractice.core.llm.PromptBuilder
import com.speakpractice.core.llm.SentenceSplitter
import com.speakpractice.core.model.ChatTurn
import com.speakpractice.core.model.EngineMeter
import com.speakpractice.core.model.LiveVoiceEngine
import com.speakpractice.core.model.ModelKind
import com.speakpractice.core.model.PracticeMode
import com.speakpractice.core.model.SessionRecord
import com.speakpractice.core.model.SpeechMetrics
import com.speakpractice.core.model.Utterance
import com.speakpractice.core.model.VoiceGender
import com.speakpractice.core.stt.SpeechToTextProvider
import com.speakpractice.core.stt.SttEvent
import com.speakpractice.core.tts.PiperVoicePlayer
import com.speakpractice.core.tts.VoicePlayer
import com.speakpractice.core.tts.VoicePlayerFactory
import com.speakpractice.data.models.ModelCatalogRepository
import com.speakpractice.data.models.ModelStore
import com.speakpractice.data.settings.SessionRepository
import com.speakpractice.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class LiveUiState(
    val phase: Phase = Phase.CONNECTING,
    val partner: Partner = Partners.all.first(),
    val modelName: String = "",
    val orb: OrbState = OrbState.IDLE,
    val level: Float = 0f,
    val transcript: List<ChatTurn> = emptyList(),
    /** What the partner is saying right now, shown as a caption. */
    val partnerLine: String = "",
    /** What the learner is saying right now (live partial transcript). */
    val userLine: String = "",
    val seconds: Int = 0,
    val muted: Boolean = false,
    val output: AudioRouter.Output = AudioRouter.Output.SPEAKER,
    val outputs: Set<AudioRouter.Output> = setOf(AudioRouter.Output.SPEAKER),
    val ended: Boolean = false,
    /** The call is ending by itself (goodbye said, or a long silence); shown for a moment. */
    val hangingUp: Boolean = false,
    val error: String? = null,
) {
    enum class Phase { CONNECTING, NO_MODEL, IN_CALL }
}

@HiltViewModel
class LiveViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val chat: ChatModel,
    private val catalog: ModelCatalogRepository,
    private val store: ModelStore,
    private val sttProvider: SpeechToTextProvider,
    private val voices: VoicePlayerFactory,
    private val settings: SettingsRepository,
    private val sessions: SessionRepository,
    private val router: AudioRouter,
) : ViewModel() {
    private val route = savedState.toRoute<LiveRoute>()
    private val partner = Partners.byId(route.partnerId, route.customTopic)

    private val _state = MutableStateFlow(LiveUiState(partner = partner))
    val state: StateFlow<LiveUiState> = _state

    private var voice: VoicePlayer? = null
    private var loop: Job? = null
    private var timer: Job? = null
    private val utterances = mutableListOf<Utterance>()
    private val transcript = mutableListOf<ChatTurn>()
    private var startedAt = System.currentTimeMillis()
    private val meter = EngineMeter()
    private var started = false
    private var ending = false

    /** Called once the microphone permission is granted. */
    fun start() {
        if (started) return
        started = true
        viewModelScope.launch {
            val s = settings.settings.first()
            val models = catalog.all(ModelKind.CHAT)
            val model = models.firstOrNull { it.id == s.chatModelId && store.isInstalled(it.id) }
                ?: models.firstOrNull { store.isInstalled(it.id) }
            if (model == null) {
                _state.update { it.copy(phase = LiveUiState.Phase.NO_MODEL) }
                return@launch
            }
            _state.update { it.copy(modelName = model.displayName) }
            runCatching {
                val file = requireNotNull(store.findFile(model.id) { it.extension == "litertlm" }) { "Model file missing" }
                val loadStart = meter.now()
                chat.load(model.id, file.path)
                meter.modelLoaded(meter.now() - loadStart)
                meter.chatModelId = model.id
                chat.startConversation(
                    PromptBuilder.partner(
                        name = partner.name,
                        isWoman = partner.voice == VoiceGender.FEMALE,
                        role = partner.role,
                        topic = partner.topic,
                        endable = true,
                    ),
                    opener = partner.opener,
                )
            }.onFailure { e ->
                _state.update { it.copy(phase = LiveUiState.Phase.NO_MODEL, error = e.message) }
                return@launch
            }
            voice = voices.live(partner.voice, partner.voiceId)
            val ownVoiceReady = s.liveVoiceEngine == LiveVoiceEngine.PIPER && partner.voiceId?.let(store::isInstalled) == true
            if (ownVoiceReady && voice !is PiperVoicePlayer) {
                _state.update {
                    it.copy(error = "${partner.name}'s downloaded voice could not start on this phone, so the phone's voice is used.")
                }
            }
            router.startCall(AudioRouter.Output.SPEAKER)
            startedAt = System.currentTimeMillis()
            _state.update {
                it.copy(phase = LiveUiState.Phase.IN_CALL, output = router.output.value, outputs = router.available())
            }
            timer = viewModelScope.launch {
                while (isActive) {
                    delay(1_000)
                    _state.update { it.copy(seconds = ((System.currentTimeMillis() - startedAt) / 1000).toInt()) }
                }
            }
            runLoop(partner.opener)
        }
    }

    /** Tapping the orb while the partner talks lets the learner answer right away. */
    fun interrupt() {
        val orb = _state.value.orb
        if (orb == OrbState.SPEAKING || orb == OrbState.THINKING) {
            chat.cancel()
            voice?.stop()
            runLoop(null)
        }
    }

    fun toggleMute() {
        val muted = !_state.value.muted
        _state.update { it.copy(muted = muted, userLine = "") }
        if (muted) {
            // Stop listening now; the loop waits until the learner unmutes.
            if (_state.value.orb == OrbState.LISTENING) runLoop(null)
        }
    }

    /** Cycles speaker → earpiece → headset (only the ones this phone has). */
    fun toggleOutput() {
        val outputs = router.available()
        val order = AudioRouter.Output.entries.filter { it in outputs }
        val next = order[(order.indexOf(_state.value.output) + 1) % order.size]
        router.setOutput(next)
        _state.update { it.copy(output = next, outputs = outputs) }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    fun end() {
        if (ending) return
        ending = true
        loop?.cancel()
        timer?.cancel()
        chat.cancel()
        voice?.stop()
        router.endCall()
        viewModelScope.launch {
            sessions.finish(
                SessionRecord(
                    mode = PracticeMode.LIVE,
                    title = partner.description,
                    partner = partner.label,
                    utterances = utterances.toList(),
                    startedAtMs = startedAt,
                    endedAtMs = System.currentTimeMillis(),
                    engine = meter.snapshot(),
                    transcript = transcript.toList(),
                ),
            )
            _state.update { it.copy(ended = true) }
        }
    }

    private fun runLoop(opener: String?) {
        loop?.cancel()
        loop = viewModelScope.launch {
            if (opener != null) {
                addTurn(ChatTurn(false, opener))
                speak(opener)
            }
            var silentRounds = 0
            while (isActive) {
                if (_state.value.muted) {
                    _state.update { it.copy(orb = OrbState.IDLE, level = 0f) }
                    _state.first { !it.muted }
                    silentRounds = 0
                }
                val heard = listen()
                if (heard == null) {
                    // Each listen waits about 15 s. Check in once, then hang up like a real call would.
                    silentRounds++
                    when (silentRounds) {
                        SILENT_ROUNDS_BEFORE_CHECK -> partnerSays(STILL_THERE)

                        SILENT_ROUNDS_BEFORE_HANG_UP -> {
                            partnerSays(LOST_LINE)
                            hangUp()
                            return@launch
                        }
                    }
                    continue
                }
                silentRounds = 0
                addTurn(ChatTurn(true, heard))
                val partnerEnded = respond(heard)
                if (partnerEnded || CallEnding.userSaysGoodbye(heard)) {
                    hangUp()
                    return@launch
                }
            }
        }
    }

    /** A line the app says for the partner without asking the model (it is still remembered in the transcript). */
    private suspend fun partnerSays(line: String) {
        addTurn(ChatTurn(false, line))
        speak(line)
    }

    /** The partner hangs up: show "call ended" for a moment, then save and leave like End call. */
    private suspend fun hangUp() {
        _state.update { it.copy(hangingUp = true, orb = OrbState.IDLE, level = 0f, userLine = "") }
        delay(HANG_UP_PAUSE_MS)
        end()
    }

    private suspend fun listen(): String? {
        _state.update { it.copy(orb = OrbState.LISTENING, level = 0f, userLine = "") }
        var text: String? = null
        var speechStartedAt = -1L
        val stt = sttProvider.get()
        meter.sttEngine = stt.name
        stt.listenOnce(timeoutMs = 15_000).collect { e ->
            when (e) {
                is SttEvent.Level -> _state.update { it.copy(level = e.value) }

                is SttEvent.Partial -> _state.update { it.copy(userLine = e.text) }

                SttEvent.SpeechStarted -> speechStartedAt = meter.now()

                is SttEvent.Final -> {
                    if (speechStartedAt > 0) meter.sttFinished(speechStartedAt, e.durationMs)
                    if (e.text.isNotBlank()) {
                        text = e.text
                        utterances += Utterance(e.text, e.durationMs)
                    }
                }

                is SttEvent.Error -> _state.update { it.copy(error = e.message) }

                else -> Unit
            }
        }
        _state.update { it.copy(userLine = "") }
        return text
    }

    /**
     * Streams the model's reply and speaks each finished sentence while the next is written.
     * If the model gives nothing back, the partner says so out loud and the learner can try again,
     * so the call never goes silent.
     *
     * @return true when the partner said goodbye and wants to hang up.
     */
    private suspend fun respond(userText: String): Boolean = coroutineScope {
        _state.update { it.copy(orb = OrbState.THINKING, partnerLine = "") }
        val sentences = Channel<String>(Channel.UNLIMITED)
        val full = StringBuilder()
        // A child of the call loop: interrupting or ending the call stops this reply's voice too.
        val speaker = launch { for (sentence in sentences) speak(sentence) }
        val splitter = SentenceSplitter()
        val sentAt = meter.now()
        var firstWordAt = -1L
        val ending = EndCallFilter()
        val result = runCatching {
            withTimeoutOrNull(REPLY_TIMEOUT_MS) {
                chat.reply(userText).collect { raw ->
                    val piece = ending.add(raw)
                    if (piece.isEmpty()) return@collect
                    if (firstWordAt < 0 && piece.isNotBlank()) {
                        firstWordAt = meter.now()
                        meter.firstWord(sentAt)
                    }
                    full.append(piece)
                    splitter.add(piece).forEach { sentences.send(it) }
                }
            }
        }
        // Interrupted or hung up: stop here instead of treating it as a failed reply.
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        ending.flush().takeIf { it.isNotEmpty() }?.let { rest ->
            full.append(rest)
            splitter.add(rest).forEach { sentences.send(it) }
        }
        if (firstWordAt > 0) meter.replyFinished(SpeechMetrics.words(full.toString()).size, firstWordAt)
        splitter.flush()?.let { sentences.send(it) }
        val reply = full.toString().trim()
        when {
            result.isFailure -> {
                _state.update { it.copy(error = "The model stopped: ${result.exceptionOrNull()?.message ?: "unknown error"}") }
                sentences.send(FALLBACK)
            }

            reply.isEmpty() -> {
                if (result.getOrNull() == null) chat.cancel() // timed out
                _state.update { it.copy(error = "No reply from ${_state.value.modelName}. Try again, or pick another model in Models.") }
                sentences.send(FALLBACK)
            }
        }
        sentences.close()
        addTurn(ChatTurn(false, reply.ifEmpty { FALLBACK }))
        speaker.join()
        ending.ended && reply.isNotEmpty()
    }

    private suspend fun speak(text: String) {
        val v = voice ?: return
        _state.update { it.copy(orb = OrbState.SPEAKING, partnerLine = text) }
        val askedAt = meter.now()
        var heard = false
        val levels = viewModelScope.launch {
            v.level.collect { l ->
                if (!heard && l > AUDIBLE) {
                    heard = true
                    meter.voiceStarted(askedAt)
                }
                _state.update { it.copy(level = l) }
            }
        }
        try {
            v.speak(text, rate = settings.settings.first().speechRate)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            // A voice problem must never end the call; the caption still shows the line.
            _state.update { it.copy(error = "The voice could not play this line: ${e.message ?: "unknown error"}") }
        } finally {
            levels.cancel()
        }
    }

    private fun addTurn(turn: ChatTurn) {
        transcript += turn
        _state.update { it.copy(transcript = transcript.takeLast(MAX_SHOWN)) }
    }

    override fun onCleared() {
        loop?.cancel()
        timer?.cancel()
        chat.cancel()
        voice?.stop()
        router.endCall()
        // Free the model's memory when leaving live mode (important on 4 GB phones).
        CoroutineScope(Dispatchers.Default).launch { chat.unload() }
    }

    private companion object {
        const val MAX_SHOWN = 50
        const val AUDIBLE = 0.02f
        const val REPLY_TIMEOUT_MS = 60_000L
        const val HANG_UP_PAUSE_MS = 1_500L
        const val SILENT_ROUNDS_BEFORE_CHECK = 2
        const val SILENT_ROUNDS_BEFORE_HANG_UP = 4
        const val STILL_THERE = "Hello? Are you still there?"
        const val LOST_LINE = "I think we lost the line. Let's talk again soon. Bye!"
        const val FALLBACK = "Sorry, I lost my words for a second. Could you say that again?"
    }
}
