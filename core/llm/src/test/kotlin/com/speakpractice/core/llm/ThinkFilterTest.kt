package com.speakpractice.core.llm

import org.junit.Assert.assertEquals
import org.junit.Test

class ThinkFilterTest {
    private fun run(vararg pieces: String): String {
        val f = ThinkFilter()
        return pieces.joinToString("") { f.add(it) }
    }

    @Test
    fun plainTextPassesThrough() = assertEquals("Hello there!", run("Hel", "lo there!"))

    @Test
    fun removesThinkBlock() = assertEquals("Hi! How are you?", run("<think>The user said hi.</think>", "Hi! How are you?"))

    @Test
    fun handlesTagsSplitAcrossPieces() = assertEquals("Sure.", run("<thi", "nk>reason", "ing</th", "ink>Sure."))

    @Test
    fun lessThanSignIsKept() = assertEquals("2 < 3 is true", run("2 <", " 3 is true"))
}
