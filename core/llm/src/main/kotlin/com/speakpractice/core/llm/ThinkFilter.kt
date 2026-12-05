package com.speakpractice.core.llm

/**
 * Removes <think>...</think> blocks from a streamed reply, in case a model writes its reasoning
 * as plain text. Pieces may split a tag anywhere, so it keeps a small buffer between calls.
 */
class ThinkFilter {
    private val buffer = StringBuilder()
    private var thinking = false

    /** Feed the next streamed piece; returns the text that is safe to show and speak. */
    fun add(piece: String): String {
        buffer.append(piece)
        val out = StringBuilder()
        while (true) {
            if (thinking) {
                val end = buffer.indexOf(CLOSE)
                if (end < 0) {
                    // Keep only a tail that could be the start of the closing tag.
                    val keep = minOf(buffer.length, CLOSE.length - 1)
                    buffer.delete(0, buffer.length - keep)
                    return out.toString()
                }
                buffer.delete(0, end + CLOSE.length)
                thinking = false
            } else {
                val start = buffer.indexOf(OPEN)
                if (start < 0) {
                    val safe = buffer.length - partialTagLength()
                    out.append(buffer, 0, safe)
                    buffer.delete(0, safe)
                    return out.toString()
                }
                out.append(buffer, 0, start)
                buffer.delete(0, start + OPEN.length)
                thinking = true
            }
        }
    }

    /** Length of a suffix of the buffer that could still grow into "<think>". */
    private fun partialTagLength(): Int {
        for (n in minOf(OPEN.length - 1, buffer.length) downTo 1) {
            if (OPEN.startsWith(buffer.substring(buffer.length - n))) return n
        }
        return 0
    }

    private companion object {
        const val OPEN = "<think>"
        const val CLOSE = "</think>"
    }
}
