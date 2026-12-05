package com.speakpractice.core.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallEndingTest {
    private fun run(vararg pieces: String): Pair<String, Boolean> {
        val f = EndCallFilter()
        val out = (pieces.joinToString("") { f.add(it) } + f.flush()).trim()
        return out to f.ended
    }

    @Test fun plainReplyPassesThrough() {
        assertEquals("Nice to meet you. Where are you from?" to false, run("Nice to meet ", "you. Where are you from?"))
    }

    @Test fun markerIsRemovedAndEnds() {
        assertEquals("Thank you for coming. Goodbye!" to true, run("Thank you for coming. Goodbye! END_CALL"))
    }

    @Test fun markerSplitAcrossPieces() {
        assertEquals("Bye, take care!" to true, run("Bye, take care! [EN", "D_CA", "LL]"))
    }

    @Test fun textAfterMarkerIsDropped() {
        assertEquals("Bye!" to true, run("Bye! <END_CALL> some extra"))
    }

    @Test fun lookalikeTextIsKept() {
        assertEquals("We will END soon, then." to false, run("We will EN", "D soon, then."))
    }

    @Test fun shortGoodbyeEndsCall() {
        assertTrue(CallEnding.userSaysGoodbye("Okay bye"))
        assertTrue(CallEnding.userSaysGoodbye("Thank you, talk to you later"))
        assertTrue(CallEnding.userSaysGoodbye("Sorry, I have to go now"))
        assertTrue(CallEnding.userSaysGoodbye("Goodbye ma'am"))
    }

    @Test fun normalSentencesDoNot() {
        assertFalse(CallEnding.userSaysGoodbye("I live in Pune with my family"))
        assertFalse(CallEnding.userSaysGoodbye("Yesterday at the station I said goodbye to my friend who was leaving for Delhi"))
        assertFalse(CallEnding.userSaysGoodbye("I bought a new byke"))
    }
}
