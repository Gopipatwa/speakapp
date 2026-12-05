package com.speakpractice.feature.scripted.engine

import com.speakpractice.core.model.EngineMetrics
import com.speakpractice.core.model.PracticeMode
import com.speakpractice.core.model.Scenario
import com.speakpractice.core.model.SessionRecord
import com.speakpractice.core.model.Turn
import com.speakpractice.core.model.TurnStats
import com.speakpractice.core.model.Utterance
import kotlin.random.Random

/** Something the character says: text, plus the recorded file id when the line has no slot values. */
data class Line(val text: String, val audioId: String?, val hint: String? = null)

sealed interface Reply {
    val line: Line

    /** Understood: moved to the next turn. */
    data class Advance(override val line: Line, val match: Match) : Reply

    /** First miss: asks again and shows a hint. */
    data class Retry(override val line: Line) : Reply

    /** Second miss: moves on politely so the user is never stuck. */
    data class MoveOn(override val line: Line) : Reply
}

/**
 * The turn state machine for one scripted scenario. Plain Kotlin: no Android, no audio,
 * so it is instant and fully unit tested.
 */
class ScenarioSession(
    private val scenario: Scenario,
    private val matcher: IntentMatcher = IntentMatcher(),
    private val random: Random = Random.Default,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    var current: Turn = requireNotNull(scenario.turn(scenario.start)) { "Missing start turn" }
        private set
    private var misses = 0
    private val slots = mutableMapOf<String, String>()
    private val utterances = mutableListOf<Utterance>()
    private val hit = mutableListOf<String>()
    private val missed = mutableListOf<String>()
    private val startedAt = clock()
    private var firstTry = 0
    private var afterRetry = 0
    private var movedOn = 0
    private var skipped = 0
    private var hintsShown = 0

    val finished: Boolean get() = current.end
    val currentHint: String? get() = current.hint

    fun opening(): Line = lineFor(current)

    fun onUserSaid(text: String, durationMs: Long): Reply {
        utterances += Utterance(text, durationMs)
        val match = matcher.match(text, current.expects)
        if (match != null) {
            slots += match.slots
            match.reply.examples.firstOrNull()?.let { hit += it }
            if (misses == 0) firstTry++ else afterRetry++
            return Reply.Advance(goTo(match.reply.next), match)
        }
        return onMiss()
    }

    /** Silence counts as a miss, so the same gentle fallback runs. */
    fun onNoSpeech(): Reply = onMiss()

    /** The user chose to skip this turn. */
    fun skip(): Line {
        skipped++
        current.expects.firstOrNull()?.examples?.firstOrNull()?.let { missed += it }
        val next = current.expects.firstOrNull()?.next ?: return lineFor(current)
        return goTo(next)
    }

    /** The user opened the hint card themselves. */
    fun hintOpened() {
        hintsShown++
    }

    fun turnStats(): TurnStats = TurnStats(firstTry, afterRetry, movedOn, skipped, hintsShown, completed = finished)

    fun record(title: String = scenario.title, engine: EngineMetrics = EngineMetrics()): SessionRecord = SessionRecord(
        mode = PracticeMode.SCRIPTED,
        title = title,
        scenarioId = scenario.id,
        category = scenario.category,
        utterances = utterances.toList(),
        phrasesHit = hit.toList(),
        phrasesMissed = missed.toList(),
        startedAtMs = startedAt,
        endedAtMs = clock(),
        turns = turnStats(),
        engine = engine,
    )

    private fun onMiss(): Reply {
        misses++
        val fb = scenario.fallbacks
        if (misses == 1) {
            val hint = current.hint
            if (hint != null) hintsShown++
            val text = if (hint != null) "${fb.repeat} ${fb.hintPrefix} $hint" else fb.repeat
            return Reply.Retry(Line(text, audioId = null, hint = hint))
        }
        movedOn++
        current.expects.firstOrNull()?.examples?.firstOrNull()?.let { missed += it }
        val next = current.expects.firstOrNull()?.next
        val nextLine = if (next != null) goTo(next) else lineFor(current)
        return Reply.MoveOn(Line("${fb.moveOn} ${nextLine.text}", audioId = null, hint = nextLine.hint))
    }

    private fun goTo(turnId: String): Line {
        current = requireNotNull(scenario.turn(turnId)) { "Missing turn $turnId" }
        misses = 0
        return lineFor(current)
    }

    private fun lineFor(turn: Turn): Line {
        val forms = turn.spokenForms()
        val index = if (forms.size > 1) random.nextInt(forms.size) else 0
        val raw = forms[index]
        val filled = fill(raw)
        val audioId = if (filled == raw) turn.audioId(scenario.id, index) else null
        return Line(filled, audioId, turn.hint)
    }

    // The closing brace must be escaped: Android's ICU regex rejects a bare "}" that desktop Java accepts.
    private fun fill(text: String): String = Regex("\\{(\\w+)\\}").replace(text) { m -> slots[m.groupValues[1]] ?: "that" }
}
