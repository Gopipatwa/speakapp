package com.speakpractice.core.model

/** Text measures shared by session feedback and long-term stats. Plain Kotlin, unit tested. */
object SpeechMetrics {
    private val singleFillers = setOf("um", "umm", "uh", "uhh", "er", "hmm", "like", "basically", "actually", "matlab", "accha")
    private val phraseFillers = listOf("you know", "i mean", "sort of", "kind of")

    fun words(text: String): List<String> = text.lowercase().split(Regex("[^a-z']+")).filter { it.isNotBlank() }

    fun words(utterances: List<Utterance>): List<String> = utterances.flatMap { words(it.text) }

    /** Words per minute of actual speaking time, or 0 when there is too little to measure. */
    fun wordsPerMinute(utterances: List<Utterance>): Int {
        val ms = utterances.sumOf { it.durationMs }
        return if (ms > 0) (words(utterances).size * 60_000L / ms).toInt() else 0
    }

    /** Each filler word or phrase and how often it was used. */
    fun fillers(words: List<String>): Map<String, Int> {
        val found = mutableMapOf<String, Int>()
        words.filter { it in singleFillers }.forEach { found[it] = (found[it] ?: 0) + 1 }
        val joined = " " + words.joinToString(" ") + " "
        phraseFillers.forEach { p ->
            val n = Regex(" ${Regex.escape(p)} ").findAll(joined).count()
            if (n > 0) found[p] = n
        }
        return found
    }

    /** Filler words per 100 words spoken. */
    fun fillersPer100(words: List<String>): Float =
        if (words.isEmpty()) 0f else fillers(words).values.sum() * 100f / words.size

    /** Pace bands used across the app: under 90 is slow, over 170 is fast. */
    const val SLOW_WPM = 90
    const val FAST_WPM = 170
}
