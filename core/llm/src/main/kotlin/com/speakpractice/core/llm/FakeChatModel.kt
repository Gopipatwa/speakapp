package com.speakpractice.core.llm

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow

/** Echo-style replies, streamed word by word. For tests and previews; needs no model file. */
class FakeChatModel : ChatModel {
    override var loadedModelId: String? = null
        private set

    override suspend fun load(modelId: String, modelPath: String) {
        loadedModelId = modelId
    }

    override fun startConversation(systemPrompt: String, opener: String?) = Unit

    override fun reply(userText: String): Flow<String> =
        "That sounds interesting. Tell me more about $userText.".split(" ").map { "$it " }.asFlow()

    override fun cancel() = Unit

    override suspend fun unload() {
        loadedModelId = null
    }
}
