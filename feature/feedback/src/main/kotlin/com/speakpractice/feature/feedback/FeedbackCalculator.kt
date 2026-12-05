package com.speakpractice.feature.feedback

import com.speakpractice.core.model.SessionRecord
import com.speakpractice.core.model.SpeechMetrics

data class Feedback(
    val wordsPerMinute: Int,
    val totalWords: Int,
    val fillers: Map<String, Int>,
    val phrasesHit: List<String>,
    val phrasesMissed: List<String>,
    val paceLabel: PaceLabel,
    val suggestion: Suggestion,
)

enum class PaceLabel { NO_DATA, SLOW, GOOD, FAST }

enum class Suggestion { SPEAK_MORE, SLOW_DOWN, SPEED_UP, CUT_FILLERS, PRACTISE_MISSED, TRY_HARDER }

/** Computes feedback on the phone from the transcript alone. */
object FeedbackCalculator {
    fun compute(record: SessionRecord): Feedback {
        val words = SpeechMetrics.words(record.utterances)
        val speakingMs = record.speakingMs
        val wpm = SpeechMetrics.wordsPerMinute(record.utterances)
        val fillers = SpeechMetrics.fillers(words)

        val pace = when {
            words.size < 5 || speakingMs < 2_000 -> PaceLabel.NO_DATA
            wpm < SpeechMetrics.SLOW_WPM -> PaceLabel.SLOW
            wpm > SpeechMetrics.FAST_WPM -> PaceLabel.FAST
            else -> PaceLabel.GOOD
        }
        val fillerRate = if (words.isNotEmpty()) fillers.values.sum().toFloat() / words.size else 0f
        val suggestion = when {
            words.size < 5 -> Suggestion.SPEAK_MORE
            record.phrasesMissed.isNotEmpty() -> Suggestion.PRACTISE_MISSED
            fillerRate > 0.06f -> Suggestion.CUT_FILLERS
            pace == PaceLabel.FAST -> Suggestion.SLOW_DOWN
            pace == PaceLabel.SLOW -> Suggestion.SPEED_UP
            else -> Suggestion.TRY_HARDER
        }
        return Feedback(wpm, words.size, fillers, record.phrasesHit, record.phrasesMissed, pace, suggestion)
    }
}
