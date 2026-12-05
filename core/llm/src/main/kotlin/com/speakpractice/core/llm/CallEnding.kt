package com.speakpractice.core.llm

/**
 * How a practice call ends by itself: the partner writes [MARKER] after its goodbye, the
 * learner says goodbye, or the line stays silent.
 */
object CallEnding {
    /** Written by the model at the very end of its last reply; never spoken or shown. */
    const val MARKER = "END_CALL"

    private val goodbye = Regex(
        "\\b(good ?bye|bye|bye-bye|see you|see ya|talk (to you )?later|ta ?ta|" +
            "(i )?(have|got|need) to go|gotta go|hang up|end (the )?call|cut the call|that'?s all for today)\\b",
        RegexOption.IGNORE_CASE,
    )

    /**
     * True when a short utterance is clearly the learner ending the call. Long sentences are
     * ignored so "I said goodbye to my friend at the station" does not hang up.
     */
    fun userSaysGoodbye(text: String): Boolean {
        val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        return words in 1..MAX_GOODBYE_WORDS && goodbye.containsMatchIn(text)
    }

    private const val MAX_GOODBYE_WORDS = 10
}

/**
 * Removes [CallEnding.MARKER] (also written as "[END_CALL]" or "<END_CALL>") from a streamed
 * reply. Text that might be the start of the marker is held back until it is clear, and
 * anything after the marker is dropped.
 */
class EndCallFilter {
    var ended: Boolean = false
        private set

    private val pending = StringBuilder()

    fun add(piece: String): String {
        if (ended) return ""
        pending.append(piece)
        val text = pending.toString()
        val at = text.indexOf(CallEnding.MARKER, ignoreCase = true)
        if (at >= 0) {
            ended = true
            pending.clear()
            return text.substring(0, at).trimEnd(' ', '[', '<', '*', '_')
        }
        val hold = heldBack(text)
        pending.setLength(0)
        pending.append(text.takeLast(hold))
        return text.dropLast(hold)
    }

    /** Whatever was held back once the reply is complete (it was not the marker after all). */
    fun flush(): String {
        if (ended) return ""
        return pending.toString().also { pending.clear() }
    }

    /** Length of the longest ending of [text] that could still grow into the marker. */
    private fun heldBack(text: String): Int {
        for (k in minOf(text.length, LONGEST_START) downTo 1) {
            val tail = text.takeLast(k)
            if (STARTS.any { it.startsWith(tail, ignoreCase = true) }) return k
        }
        return 0
    }

    private companion object {
        val STARTS = listOf(CallEnding.MARKER, "[${CallEnding.MARKER}", "<${CallEnding.MARKER}")
        val LONGEST_START = STARTS.maxOf { it.length }
    }
}
