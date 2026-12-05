package com.speakpractice.core.llm

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {
    private val prompt = PromptBuilder.partner(
        name = "Ms Kapoor",
        isWoman = true,
        role = "a polite HR interviewer",
        topic = "a job interview",
        opener = "Good morning. Please tell me about yourself.",
    )

    @Test fun includesName() = assertTrue(prompt.contains("Your name is Ms Kapoor."))

    @Test fun answersToNameWhenAsked() = assertTrue(prompt.contains("asks your name, say Ms Kapoor"))

    @Test fun includesGender() = assertTrue(prompt.contains("You are a woman."))

    @Test fun includesRoleAndTopic() {
        assertTrue(prompt.contains("a polite HR interviewer"))
        assertTrue(prompt.contains("a job interview"))
    }

    @Test fun remembersOpener() = assertTrue(prompt.contains("Please tell me about yourself."))

    @Test fun worksWithoutName() = assertFalse(PromptBuilder.partner().contains("Your name is"))

    @Test fun endableAsksForMarker() = assertTrue(PromptBuilder.partner(name = "Asha", endable = true).contains(CallEnding.MARKER))

    @Test fun notEndableByDefault() = assertFalse(prompt.contains(CallEnding.MARKER))
}
