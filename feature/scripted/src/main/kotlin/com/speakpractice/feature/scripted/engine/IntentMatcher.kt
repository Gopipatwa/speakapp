package com.speakpractice.feature.scripted.engine

import com.speakpractice.core.model.ExpectedReply

data class Match(
    val reply: ExpectedReply,
    val confidence: Float,
    val slots: Map<String, String>,
    val method: Method,
) {
    enum class Method { PATTERN, KEYWORD, FUZZY }
}

/**
 * Understands the user's reply, in order: patterns, keywords, then fuzzy match against
 * example phrases. The first result above [threshold] wins; otherwise null (fallback runs).
 */
class IntentMatcher(private val threshold: Float = 0.5f) {

    fun match(transcript: String, expects: List<ExpectedReply>): Match? {
        val normalized = TextNormalizer.normalize(transcript)
        val words = normalized.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return null

        // 1. Rules: regular-expression patterns, then keywords.
        for (reply in expects) {
            if (reply.patterns.any { Regex(it, RegexOption.IGNORE_CASE).containsMatchIn(normalized) }) {
                return Match(reply, 1f, SlotExtractor.extract(transcript, reply.slots), Match.Method.PATTERN)
            }
        }
        val keywordHits = expects.map { reply ->
            reply to reply.keywords.count { Fuzzy.containsPhrase(words, TextNormalizer.words(it)) }
        }.filter { it.second > 0 }
        keywordHits.maxByOrNull { it.second }?.let { (reply, hits) ->
            val confidence = (0.75f + 0.1f * hits).coerceAtMost(0.95f)
            return Match(reply, confidence, SlotExtractor.extract(transcript, reply.slots), Match.Method.KEYWORD)
        }

        // 2. Fuzzy match against example phrases.
        val best = expects.flatMap { reply ->
            reply.examples.map { ex -> reply to Fuzzy.similarity(words, TextNormalizer.words(ex)) }
        }.maxByOrNull { it.second } ?: return null
        if (best.second < threshold) return null
        return Match(best.first, best.second, SlotExtractor.extract(transcript, best.first.slots), Match.Method.FUZZY)
    }
}
