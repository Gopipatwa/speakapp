package com.speakpractice.feature.feedback

import com.speakpractice.core.model.PracticeMode
import com.speakpractice.core.model.SessionRecord
import com.speakpractice.core.model.Utterance
import org.junit.Assert.assertEquals
import org.junit.Test

class FeedbackCalculatorTest {
    private fun record(vararg u: Utterance, missed: List<String> = emptyList()) =
        SessionRecord(PracticeMode.LIVE, "t", utterances = u.toList(), phrasesMissed = missed, startedAtMs = 0, endedAtMs = 1)

    @Test
    fun computesWordsPerMinute() {
        // 10 words in 5 seconds = 120 wpm
        val f = FeedbackCalculator.compute(record(Utterance("one two three four five six seven eight nine ten", 5_000)))
        assertEquals(120, f.wordsPerMinute)
        assertEquals(PaceLabel.GOOD, f.paceLabel)
    }

    @Test
    fun countsFillersIncludingPhrases() {
        val f = FeedbackCalculator.compute(record(Utterance("um I mean I like um tea you know", 4_000)))
        assertEquals(2, f.fillers["um"])
        assertEquals(1, f.fillers["i mean"])
        assertEquals(1, f.fillers["you know"])
        assertEquals(Suggestion.CUT_FILLERS, f.suggestion)
    }

    @Test
    fun missedPhrasesComeFirst() {
        val f = FeedbackCalculator.compute(record(Utterance("I would like a large coffee please", 3_000), missed = listOf("x")))
        assertEquals(Suggestion.PRACTISE_MISSED, f.suggestion)
    }

    @Test
    fun tooLittleSpeech() {
        val f = FeedbackCalculator.compute(record(Utterance("yes", 500)))
        assertEquals(PaceLabel.NO_DATA, f.paceLabel)
        assertEquals(Suggestion.SPEAK_MORE, f.suggestion)
    }
}
