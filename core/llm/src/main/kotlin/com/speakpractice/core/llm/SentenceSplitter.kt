package com.speakpractice.core.llm

/**
 * Collects streamed text and hands back each finished sentence, so the voice can start
 * speaking the first sentence while the model is still writing the next.
 */
class SentenceSplitter {
    private val buffer = StringBuilder()

    /** Adds a streamed piece; returns any sentences that are now complete. */
    fun add(piece: String): List<String> {
        buffer.append(piece)
        val out = mutableListOf<String>()
        while (true) {
            val end = findEnd(buffer) ?: break
            val sentence = buffer.substring(0, end + 1).trim()
            buffer.delete(0, end + 1)
            if (sentence.isNotBlank()) out += clean(sentence)
        }
        return out
    }

    /** Returns whatever is left when the stream ends. */
    fun flush(): String? {
        val rest = clean(buffer.toString().trim())
        buffer.clear()
        return rest.ifBlank { null }
    }

    private fun findEnd(text: CharSequence): Int? {
        for (i in text.indices) {
            val c = text[i]
            if (c == '.' || c == '!' || c == '?' || c == '\n') {
                val next = text.getOrNull(i + 1) ?: return null // wait: could be "3.5" or "..."
                if (next.isWhitespace()) return i
            }
        }
        return null
    }

    /** Removes markdown and emoji that a voice should not read out. */
    private fun clean(s: String): String = s.replace(Regex("[*_#`>]"), "")
        .replace(Regex("[\\p{So}\\p{Cn}]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
}
