package com.speakpractice.feature.scripted.engine

/** Word-level similarity that tolerates small speech-to-text spelling mistakes. */
object Fuzzy {
    fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val t = prev
            prev = cur
            cur = t
        }
        return prev[b.length]
    }

    /** Two words count as the same if they are close enough for their length. */
    fun sameWord(a: String, b: String): Boolean {
        if (a == b) return true
        val len = maxOf(a.length, b.length)
        val allowed = when {
            len >= 8 -> 2
            len >= 4 -> 1
            else -> 0
        }
        return allowed > 0 && editDistance(a, b) <= allowed
    }

    /** F1-style overlap of two word lists, 0..1. */
    fun similarity(said: List<String>, example: List<String>): Float {
        if (said.isEmpty() || example.isEmpty()) return 0f
        val remaining = said.toMutableList()
        var matched = 0
        for (w in example) {
            val idx = remaining.indexOfFirst { sameWord(it, w) }
            if (idx >= 0) {
                matched++
                remaining.removeAt(idx)
            }
        }
        return 2f * matched / (said.size + example.size)
    }

    /** True if [phrase] (one or more words) appears in [words] in order. */
    fun containsPhrase(words: List<String>, phrase: List<String>): Boolean {
        if (phrase.isEmpty() || phrase.size > words.size) return false
        for (start in 0..words.size - phrase.size) {
            if (phrase.indices.all { sameWord(words[start + it], phrase[it]) }) return true
        }
        return false
    }
}
