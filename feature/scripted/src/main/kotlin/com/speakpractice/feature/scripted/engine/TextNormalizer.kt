package com.speakpractice.feature.scripted.engine

/** Cleans a speech-to-text transcript so rules and fuzzy matching see consistent words. */
object TextNormalizer {
    private val contractions = mapOf(
        "i'm" to "i am", "im" to "i am", "i'd" to "i would", "i'll" to "i will", "i've" to "i have",
        "you're" to "you are", "it's" to "it is", "that's" to "that is", "what's" to "what is",
        "can't" to "cannot", "won't" to "will not", "don't" to "do not", "didn't" to "did not",
        "isn't" to "is not", "wanna" to "want to", "gonna" to "going to", "gimme" to "give me",
        "lemme" to "let me", "let's" to "let us",
    )

    /** Common spoken variations, including Hindi words often mixed into Indian English. */
    private val synonyms = mapOf(
        "yeah" to "yes", "yep" to "yes", "ya" to "yes", "yah" to "yes", "haan" to "yes", "ha" to "yes",
        "sure" to "yes", "okay" to "ok", "okey" to "ok", "nope" to "no", "nah" to "no", "nahi" to "no",
        "nahin" to "no", "thanks" to "thank you", "thx" to "thank you", "pls" to "please", "plz" to "please",
    )

    private val numberWords = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19, "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "hundred" to 100,
    )

    fun normalize(text: String): String {
        val lowered = text.lowercase()
            .replace('’', '\'')
            .replace(Regex("[^a-z0-9':\\s]"), " ")
        val words = lowered.split(Regex("\\s+")).filter { it.isNotBlank() }.flatMap { w ->
            val c = contractions[w] ?: synonyms[w] ?: w.trim('\'')
            c.split(" ")
        }
        return words.joinToString(" ")
    }

    fun words(text: String): List<String> = normalize(text).split(" ").filter { it.isNotBlank() }

    fun numberValue(word: String): Int? = word.toIntOrNull() ?: numberWords[word]
}
