package com.speakpractice.feature.scripted.engine

import com.speakpractice.core.model.SlotSpec
import com.speakpractice.core.model.SlotType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SlotExtractorTest {
    private fun one(text: String, type: SlotType, options: List<String> = emptyList()) =
        SlotExtractor.extract(text, listOf(SlotSpec("x", type, options)))["x"]

    @Test fun nameAfterLead() = assertEquals("Priya", one("Hi, I'm Priya", SlotType.NAME))

    @Test fun shortReplyIsName() = assertEquals("Rahul Sharma", one("Rahul Sharma", SlotType.NAME))

    @Test fun notANameAfterIAmFine() = assertNull(one("I am fine thank you very much", SlotType.NAME))

    @Test fun numberFromWords() = assertEquals("25", one("twenty five people", SlotType.NUMBER))

    @Test fun numberFromDigits() = assertEquals("3", one("table for 3", SlotType.NUMBER))

    @Test fun timeWithPm() = assertEquals("7 pm", one("around 7 pm please", SlotType.TIME))

    @Test fun timeWordsSpelled() = assertEquals("7 pm", one("seven pm", SlotType.TIME))

    @Test fun timeOfDay() = assertEquals("tomorrow", one("can we do it tomorrow", SlotType.TIME))

    @Test fun oneOfOption() = assertEquals(
        "masala dosa",
        one("I will have the masala dosa", SlotType.ONE_OF, listOf("idli", "masala dosa")),
    )
}
