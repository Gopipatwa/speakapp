package com.speakpractice.feature.live

import com.speakpractice.core.model.VoiceGender
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every partner's own voice must exist in models.json and match the partner's gender. */
class PartnerVoicesTest {
    private val catalog: String = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "content/models.json") }
        .first { it.exists() }
        .readText()

    /** voiceGender of the model with this id, read from its JSON object. */
    private fun genderOf(id: String): String? {
        val start = catalog.indexOf("\"id\": \"$id\"")
        if (start < 0) return null
        val end = catalog.indexOf("\"files\"", start)
        return Regex("\"voiceGender\": \"(\\w+)\"").find(catalog.substring(start, end))?.groupValues?.get(1)
    }

    @Test fun everyPartnerHasAVoice() {
        Partners.all.forEach { assertNotNull("${it.name} has no voice", it.voiceId) }
    }

    @Test fun voicesExistAndMatchGender() {
        Partners.all.forEach { p ->
            val gender = genderOf(p.voiceId!!)
            assertNotNull("${p.voiceId} for ${p.name} is not in models.json", gender)
            val expected = if (p.voice == VoiceGender.FEMALE) "female" else "male"
            assertEquals("${p.name} is $expected but ${p.voiceId} is $gender", expected, gender)
        }
    }

    @Test fun everyPartnerSoundsDifferent() {
        val ids = Partners.all.map { it.voiceId }
        assertTrue("two partners share a voice: $ids", ids.toSet().size == ids.size)
    }
}
