package com.speakpractice.core.llm

import javax.inject.Inject

/** Measures how fast the loaded model writes, in rough words per second. */
class SpeedTest @Inject constructor(private val model: ChatModel) {
    data class Result(val wordsPerSecond: Float, val firstWordMs: Long)

    suspend fun run(): Result {
        model.startConversation(PromptBuilder.partner())
        val start = System.currentTimeMillis()
        var first = -1L
        val text = StringBuilder()
        model.reply("Tell me about your favourite food in two sentences.").collect { piece ->
            if (first < 0 && piece.isNotBlank()) first = System.currentTimeMillis() - start
            text.append(piece)
        }
        val seconds = (System.currentTimeMillis() - start) / 1000f
        val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
        return Result(if (seconds > 0) words / seconds else 0f, first)
    }
}
