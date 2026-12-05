package com.speakpractice.feature.scripted.engine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenarioSessionTest {
    private fun session() = ScenarioSession(cafe, random = Random(1), clock = { 1000L })

    @Test
    fun happyPathFillsSlotsAndFinishes() {
        val s = session()
        assertEquals("Hi! What can I get you?", s.opening().text)
        assertEquals("cafe.greet.0", s.opening().audioId)

        val r1 = s.onUserSaid("I want a latte", 1200)
        assertTrue(r1 is Reply.Advance)
        assertEquals("One latte. Small or large?", r1.line.text)
        assertNull("Filled lines have no recording", r1.line.audioId)

        s.onUserSaid("small please", 800)
        val r3 = s.onUserSaid("my name is Asha", 900)
        assertEquals("Thanks Asha, it will be ready soon!", r3.line.text)
        assertTrue(s.finished)

        val record = s.record()
        assertEquals(3, record.utterances.size)
        assertEquals(3, record.phrasesHit.size)
        assertTrue(record.phrasesMissed.isEmpty())
    }

    @Test
    fun firstMissRetriesWithHintSecondMissMovesOn() {
        val s = session()
        val miss1 = s.onUserSaid("what is the time", 500)
        assertTrue(miss1 is Reply.Retry)
        assertTrue(miss1.line.text.contains("Say the drink you want."))
        assertEquals("greet", s.current.id)

        val miss2 = s.onUserSaid("hmm", 300)
        assertTrue(miss2 is Reply.MoveOn)
        assertEquals("size", s.current.id)
        assertEquals(listOf("I would like a cappuccino"), s.record().phrasesMissed)
    }

    @Test
    fun silenceCountsAsMiss() {
        val s = session()
        assertTrue(s.onNoSpeech() is Reply.Retry)
        assertTrue(s.onNoSpeech() is Reply.MoveOn)
    }

    @Test
    fun matchResetsMissCounter() {
        val s = session()
        s.onUserSaid("nothing", 100)
        s.onUserSaid("a chai please", 100)
        assertEquals("size", s.current.id)
        assertTrue(s.onUserSaid("blah", 100) is Reply.Retry)
    }

    @Test
    fun skipAdvancesAndRecordsMissedPhrase() {
        val s = session()
        s.skip()
        assertEquals("size", s.current.id)
        assertFalse(s.finished)
        assertEquals(1, s.record().phrasesMissed.size)
    }
}
