package com.speakpractice.core.llm

import kotlinx.coroutines.flow.Flow

/** A small on-device chat model. Every runtime (LiteRT-LM now, llama.cpp later) implements this. */
interface ChatModel {
    val loadedModelId: String?

    /** Loads a model file; slow, call off the main thread once per session. */
    suspend fun load(modelId: String, modelPath: String)

    /**
     * Starts a fresh conversation with the given system prompt. [opener] is the line the
     * partner already said out loud, so it is part of the model's memory from the start.
     */
    fun startConversation(systemPrompt: String, opener: String? = null)

    /** Streams the reply to [userText] piece by piece. */
    fun reply(userText: String): Flow<String>

    fun cancel()

    suspend fun unload()
}
