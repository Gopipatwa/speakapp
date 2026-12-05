package com.speakpractice.feature.scripted.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class IntentMatcherTest {
    private val matcher = IntentMatcher()
    private val sizeTurn = cafe.turn("size")!!.expects

    @Test
    fun keywordMatchPicksIntent() {
        val m = matcher.match("Large, please.", sizeTurn)
        assertEquals("large", m?.reply?.id)
        assertEquals(Match.Method.KEYWORD, m?.method)
    }

    @Test
    fun toleratesSpeechToTextSpellingMistake() {
        val m = matcher.match("I'd like a capuccino", cafe.turn("greet")!!.expects)
        assertEquals("order", m?.reply?.id)
        assertEquals("cappuccino", m?.slots?.get("drink"))
    }

    @Test
    fun patternExtractsName() {
        val m = matcher.match("Yes, my name is Rahul", cafe.turn("name")!!.expects)
        assertNotNull(m)
        assertEquals(Match.Method.PATTERN, m!!.method)
        assertEquals("Rahul", m.slots["name"])
    }

    @Test
    fun fuzzyExampleMatchWithoutKeywords() {
        val expects = listOf(
            com.speakpractice.core.model.ExpectedReply(id = "help", examples = listOf("can you help me find the station"), next = "x"),
        )
        assertEquals("help", matcher.match("could you help me find station", expects)?.reply?.id)
    }

    @Test
    fun unrelatedReplyDoesNotMatch() {
        assertNull(matcher.match("the weather is nice today", sizeTurn))
    }

    @Test
    fun emptyTranscriptDoesNotMatch() {
        assertNull(matcher.match("  ", sizeTurn))
    }
}
