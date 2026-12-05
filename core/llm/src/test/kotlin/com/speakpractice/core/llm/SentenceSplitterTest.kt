package com.speakpractice.core.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SentenceSplitterTest {
    @Test
    fun emitsSentenceOnlyWhenFinished() {
        val s = SentenceSplitter()
        assertEquals(emptyList<String>(), s.add("Hello the"))
        assertEquals(emptyList<String>(), s.add("re."))
        assertEquals(listOf("Hello there."), s.add(" How"))
        assertEquals(listOf("How are you?"), s.add(" are you? "))
        assertNull(s.flush())
    }

    @Test
    fun keepsDecimalsTogether() {
        val s = SentenceSplitter()
        assertEquals(emptyList<String>(), s.add("It costs 3.5 rupees"))
        assertEquals("It costs 3.5 rupees", s.flush())
    }

    @Test
    fun stripsMarkdown() {
        val s = SentenceSplitter()
        assertEquals(listOf("Great job!"), s.add("**Great** job! "))
    }
}
