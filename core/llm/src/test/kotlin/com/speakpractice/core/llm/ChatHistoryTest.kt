package com.speakpractice.core.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatHistoryTest {
    @Test fun openerGetsAPickUpLineInFront() {
        val h = ChatHistory()
        h.add(false, "Good morning. Tell me about yourself.")
        val w = h.window(1_000)
        assertEquals(listOf(true, false), w.map { it.fromUser })
        assertEquals(ChatHistory.PICK_UP, w.first().text)
    }

    @Test fun keepsTurnsInOrder() {
        val h = ChatHistory()
        h.add(false, "Hi, I am Asha.")
        h.add(true, "My name is Gopi.")
        h.add(false, "Nice to meet you, Gopi.")
        h.add(true, "What did I say my name was?")
        val w = h.window(1_000)
        assertEquals(5, w.size)
        assertEquals("My name is Gopi.", w[2].text)
        assertEquals("What did I say my name was?", w.last().text)
    }

    @Test fun sameSideTurnsAreMerged() {
        val h = ChatHistory()
        h.add(true, "I like cricket.")
        h.add(true, "And films.")
        assertEquals(1, h.size)
        assertEquals("I like cricket. And films.", h.window(1_000).single().text)
    }

    @Test fun blankTurnsAreIgnored() {
        val h = ChatHistory()
        h.add(true, "   ")
        assertEquals(0, h.size)
    }

    @Test fun trimsOldestTurnsToFit() {
        val h = ChatHistory()
        repeat(20) { i ->
            h.add(true, "User line number $i with some extra words to take up space.")
            h.add(false, "Partner line number $i with some extra words to take up space.")
        }
        val w = h.window(100)
        assertTrue(w.size < 40)
        assertTrue(w.sumOf { ChatHistory.estimateTokens(it.text) } <= 100 + ChatHistory.estimateTokens(ChatHistory.PICK_UP))
        assertTrue(w.first().fromUser)
        assertTrue(w.last().text.startsWith("Partner line number 19"))
    }

    @Test fun alwaysKeepsTheNewestTurnEvenIfLong() {
        val h = ChatHistory()
        h.add(true, "x".repeat(2_000))
        assertEquals(1, h.window(10).size)
    }
}
