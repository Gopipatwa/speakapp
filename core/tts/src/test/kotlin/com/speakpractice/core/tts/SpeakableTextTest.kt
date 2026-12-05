package com.speakpractice.core.tts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakableTextTest {
    @Test fun wordsAreSpeakable() = assertTrue(SpeakableText.hasWords("Hello there."))

    @Test fun numbersAreSpeakable() = assertTrue(SpeakableText.hasWords("42"))

    @Test fun hindiIsSpeakable() = assertTrue(SpeakableText.hasWords("नमस्ते"))

    @Test fun punctuationIsNot() = assertFalse(SpeakableText.hasWords("... — !"))

    @Test fun emojiIsNot() = assertFalse(SpeakableText.hasWords("😊 🙏"))

    @Test fun blankIsNot() = assertFalse(SpeakableText.hasWords("   "))
}
