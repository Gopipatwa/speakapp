package com.speakpractice.core.llm

/** One spoken turn in a call. */
data class HistoryTurn(val fromUser: Boolean, val text: String)

/**
 * The conversation so far, kept by the app itself so the model can be given its memory back
 * whenever its own state is lost (an interrupted reply) or its context window is nearly full.
 *
 * Chat templates such as Gemma's need turns that alternate and start with the user, so
 * [window] always returns a list in that shape.
 */
class ChatHistory {
    private val turns = mutableListOf<HistoryTurn>()

    val size: Int get() = synchronized(turns) { turns.size }

    fun clear() = synchronized(turns) { turns.clear() }

    fun add(fromUser: Boolean, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        synchronized(turns) {
            val last = turns.lastOrNull()
            // Two turns from the same side in a row (e.g. a reply that never came) are merged.
            if (last != null && last.fromUser == fromUser) {
                turns[turns.lastIndex] = last.copy(text = "${last.text} $clean")
            } else {
                turns += HistoryTurn(fromUser, clean)
            }
        }
    }

    /**
     * The most recent turns that fit in [maxTokens], oldest first, starting with a user turn.
     * When the partner spoke first (the call opener), a short "Hello?" from the learner is
     * put in front, which is also what really happens when someone picks up a call.
     */
    fun window(maxTokens: Int): List<HistoryTurn> {
        val all = synchronized(turns) { turns.toList() }
        val picked = ArrayDeque<HistoryTurn>()
        var used = 0
        for (turn in all.asReversed()) {
            val cost = estimateTokens(turn.text)
            if (picked.isNotEmpty() && used + cost > maxTokens) break
            picked.addFirst(turn)
            used += cost
        }
        if (picked.firstOrNull()?.fromUser == false) picked.addFirst(HistoryTurn(true, PICK_UP))
        return picked.toList()
    }

    companion object {
        const val PICK_UP = "Hello?"

        /** Rough token count for English: about four characters per token, plus a little per turn. */
        fun estimateTokens(text: String): Int = text.length / 4 + 4
    }
}
