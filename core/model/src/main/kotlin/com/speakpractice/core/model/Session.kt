package com.speakpractice.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class PracticeMode { SCRIPTED, LIVE }

/** One thing the user said, with how long they spoke. */
@Serializable
data class Utterance(
    val text: String,
    val durationMs: Long,
)

/**
 * The record of a finished practice session. It is saved to history, so every field
 * has a default: older saved records still load when fields are added.
 */
@Serializable
data class SessionRecord(
    val mode: PracticeMode,
    val title: String,
    val scenarioId: String? = null,
    val category: String? = null,
    val utterances: List<Utterance> = emptyList(),
    val phrasesHit: List<String> = emptyList(),
    val phrasesMissed: List<String> = emptyList(),
    val startedAtMs: Long,
    val endedAtMs: Long,
    /** Scripted only: how the user did turn by turn. */
    val turns: TurnStats = TurnStats(),
    /** How fast the on-device engines ran during this session. */
    val engine: EngineMetrics = EngineMetrics(),
    /** Both sides of the conversation, for the history screen. */
    val transcript: List<ChatTurn> = emptyList(),
    /** Who the learner talked to, for example "Asha · Friend". */
    val partner: String? = null,
) {
    val durationMs: Long get() = (endedAtMs - startedAtMs).coerceAtLeast(0)
    val speakingMs: Long get() = utterances.sumOf { it.durationMs }
}

/** Scripted turn outcomes: understood first time, needed a retry, moved on, or skipped. */
@Serializable
data class TurnStats(
    val firstTry: Int = 0,
    val afterRetry: Int = 0,
    val movedOn: Int = 0,
    val skipped: Int = 0,
    val hintsShown: Int = 0,
    val completed: Boolean = false,
) {
    val total: Int get() = firstTry + afterRetry + movedOn + skipped
}

/**
 * Timings measured on the phone during one session. Lists hold one value per event,
 * so averages and the slowest case can both be shown later.
 */
@Serializable
data class EngineMetrics(
    val sttEngine: String? = null,
    val chatModelId: String? = null,
    /** From the end of the user's speech to the final transcript. */
    val sttLatencyMs: List<Long> = emptyList(),
    /** From asking the voice to speak to the first sound. */
    val voiceStartMs: List<Long> = emptyList(),
    /** From sending the user's words to the model's first word. */
    val firstWordMs: List<Long> = emptyList(),
    /** How fast the model wrote once it started, in words per second. */
    val wordsPerSecond: List<Float> = emptyList(),
    /** Time to load the chat model into memory. */
    val modelLoadMs: Long? = null,
)

/** Collects engine timings while a session runs. Call from one coroutine scope (the main thread). */
class EngineMeter(
    private val clock: () -> Long = System::currentTimeMillis,
) {
    var sttEngine: String? = null
    private val stt = mutableListOf<Long>()
    private val voice = mutableListOf<Long>()
    private val firstWord = mutableListOf<Long>()
    private val wps = mutableListOf<Float>()
    private var load: Long? = null
    var chatModelId: String? = null

    fun now(): Long = clock()

    /** [speechStartedAt] is when speech began; [speechMs] is how long it lasted. */
    fun sttFinished(speechStartedAt: Long, speechMs: Long) {
        val latency = clock() - (speechStartedAt + speechMs)
        if (latency in 0..MAX_PLAUSIBLE_MS) stt += latency
    }

    fun voiceStarted(askedAt: Long) {
        val ms = clock() - askedAt
        if (ms in 0..MAX_PLAUSIBLE_MS) voice += ms
    }

    fun firstWord(sentAt: Long) {
        val ms = clock() - sentAt
        if (ms in 0..MAX_PLAUSIBLE_MS) firstWord += ms
    }

    fun replyFinished(words: Int, firstWordAt: Long) {
        val seconds = (clock() - firstWordAt) / 1000f
        if (words >= 3 && seconds > 0.2f) wps += words / seconds
    }

    fun modelLoaded(ms: Long) {
        load = ms
    }

    fun snapshot(): EngineMetrics = EngineMetrics(
        sttEngine,
        chatModelId,
        stt.toList(),
        voice.toList(),
        firstWord.toList(),
        wps.toList(),
        load,
    )

    private companion object {
        const val MAX_PLAUSIBLE_MS = 60_000L
    }
}

/** One line of a conversation: the learner's or the partner's. */
@Serializable
data class ChatTurn(
    val fromUser: Boolean,
    val text: String,
)
