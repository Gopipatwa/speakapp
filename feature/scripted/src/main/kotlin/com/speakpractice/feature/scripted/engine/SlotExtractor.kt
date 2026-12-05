package com.speakpractice.feature.scripted.engine

import com.speakpractice.core.model.SlotSpec
import com.speakpractice.core.model.SlotType

/** Picks values such as a name, number, time or menu item out of what the user said. */
object SlotExtractor {
    private val nameLeads = listOf(listOf("my", "name", "is"), listOf("i", "am"), listOf("this", "is"), listOf("call", "me"))
    private val notNames = setOf("a", "an", "the", "fine", "good", "ok", "not", "very", "here", "looking", "going", "from", "so")
    private val timeWords = listOf("morning", "afternoon", "evening", "tonight", "tomorrow", "today", "noon", "now")

    fun extract(raw: String, specs: List<SlotSpec>): Map<String, String> {
        val words = TextNormalizer.words(raw)
        return specs.mapNotNull { spec ->
            val value = when (spec.type) {
                SlotType.NAME -> name(raw, words)
                SlotType.NUMBER -> number(words)
                SlotType.TIME -> time(words)
                SlotType.ONE_OF -> oneOf(words, spec.options)
            }
            value?.let { spec.name to it }
        }.toMap()
    }

    private fun name(raw: String, words: List<String>): String? {
        for (lead in nameLeads) {
            for (i in 0..words.size - lead.size - 1) {
                if (lead.indices.all { words[i + it] == lead[it] }) {
                    val candidate = words[i + lead.size]
                    if (candidate !in notNames && candidate.all { it.isLetter() }) return capitalize(candidate)
                }
            }
        }
        // A one- or two-word reply is probably just the name.
        val rawWords = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (rawWords.size in 1..2 && words.firstOrNull()?.let { it !in notNames && it.all(Char::isLetter) } == true) {
            return rawWords.joinToString(" ") { capitalize(it.lowercase().filter(Char::isLetter)) }
        }
        return null
    }

    private fun number(words: List<String>): String? {
        var total: Int? = null
        for (w in words) {
            val n = TextNormalizer.numberValue(w) ?: if (total != null) break else continue
            total = when {
                total != null && n == 100 -> total * 100
                total != null && total >= 20 && n < 10 -> total + n
                else -> n
            }
        }
        return total?.toString()
    }

    private fun time(words: List<String>): String? {
        val text = words.joinToString(" ")
        Regex("\\b(\\d{1,2})(:\\d{2})?\\s*(am|pm|o'clock|oclock)?(?=\\s|$)").find(text)?.let { m ->
            if (m.groupValues[2].isNotEmpty() || m.groupValues[3].isNotEmpty()) return m.value.trim()
        }
        words.forEachIndexed { i, w ->
            val n = TextNormalizer.numberValue(w)
            val next = words.getOrNull(i + 1)
            if (n != null && n in 1..12 && next != null && next in listOf("am", "pm", "o'clock", "oclock")) {
                return "$n $next"
            }
        }
        return words.firstOrNull { it in timeWords }
    }

    private fun oneOf(words: List<String>, options: List<String>): String? = options.firstOrNull { option ->
        Fuzzy.containsPhrase(words, TextNormalizer.words(option))
    }

    private fun capitalize(s: String) = s.replaceFirstChar { it.uppercase() }
}
