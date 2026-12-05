package com.speakpractice.core.llm

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Chat model running on LiteRT-LM (CPU backend: works on every arm64 phone).
 *
 * The model remembers the call through its LiteRT-LM conversation. The app also keeps its own
 * [ChatHistory]: when the model's state is lost (an interrupted reply) or its context window is
 * nearly full, the conversation is rebuilt from the most recent turns, so the partner never
 * "forgets" what was just said.
 */
@Singleton
class LiteRtLmChatModel @Inject constructor(
    @ApplicationContext private val context: Context,
) : ChatModel {
    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var systemPrompt: String = ""
    private val history = ChatHistory()

    /** Tokens the model can hold: the system prompt, the remembered turns and the reply. */
    private var contextTokens = FALLBACK_CONTEXT

    /** True when the live conversation no longer matches [history] and must be rebuilt. */
    @Volatile private var stale = false

    override var loadedModelId: String? = null
        private set

    override suspend fun load(modelId: String, modelPath: String) = withContext(Dispatchers.Default) {
        if (loadedModelId == modelId && engine != null) return@withContext
        unloadNow()
        // Ask for a roomy context window; some model files only allow less, so step down.
        var lastError: Throwable? = null
        for (tokens in CONTEXT_ATTEMPTS) {
            val e = Engine(
                EngineConfig(
                    modelPath = modelPath,
                    backend = Backend.CPU(),
                    maxNumTokens = tokens,
                    cacheDir = context.cacheDir.path,
                ),
            )
            try {
                e.initialize()
                engine = e
                contextTokens = minOf(tokens ?: FALLBACK_CONTEXT, HISTORY_CONTEXT_CAP)
                loadedModelId = modelId
                Log.i(TAG, "Loaded $modelId with context ${tokens ?: "default"}")
                return@withContext
            } catch (t: Throwable) {
                lastError = t
                runCatching { e.close() }
                Log.w(TAG, "Context ${tokens ?: "default"} not accepted for $modelId", t)
            }
        }
        throw lastError ?: IllegalStateException("Could not load $modelId")
    }

    override fun startConversation(systemPrompt: String, opener: String?) {
        this.systemPrompt = systemPrompt
        history.clear()
        if (!opener.isNullOrBlank()) history.add(fromUser = false, text = opener)
        rebuild(history.window(historyBudget()))
    }

    override fun reply(userText: String): Flow<String> = flow {
        history.add(fromUser = true, text = userText)
        var toSend = userText
        if (stale || nearlyFull(userText)) {
            // Give the model its memory back: the recent turns, then this message.
            val window = history.window(historyBudget())
            toSend = window.last().text
            rebuild(window.dropLast(1))
        }
        val c = checkNotNull(conversation) { "Conversation not started" }
        val filter = ThinkFilter()
        val said = StringBuilder()
        var finished = false
        try {
            c.sendMessageAsync(toSend).collect { message ->
                val piece = filter.add(message.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text })
                if (piece.isNotEmpty()) {
                    said.append(piece)
                    emit(piece)
                }
            }
            finished = true
        } finally {
            history.add(fromUser = false, text = said.toString())
            // An interrupted or empty reply leaves the model's own state out of step.
            if (!finished || said.isBlank()) stale = true
        }
    }.flowOn(Dispatchers.Default)

    override fun cancel() {
        runCatching { conversation?.cancelProcess() }
        stale = true
    }

    override suspend fun unload() = withContext(Dispatchers.Default) { unloadNow() }

    private fun rebuild(remembered: List<HistoryTurn>) {
        val e = checkNotNull(engine) { "Model not loaded" }
        runCatching { conversation?.close() }
        conversation = e.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(systemPrompt),
                initialMessages = remembered.map { if (it.fromUser) Message.user(it.text) else Message.model(it.text) },
                samplerConfig = SamplerConfig(40, 0.95, 0.7, 0),
                maxOutputToken = MAX_REPLY_TOKENS,
                // Qwen3.5 and Gemma 4 "think" before answering by default. Thinking text goes to a
                // separate channel, so the visible reply stayed empty until the token cap ran out.
                // A speaking partner must answer at once, so thinking is off.
                thinkingConfig = ThinkingConfig(false),
                extraContext = mapOf("enable_thinking" to false),
            ),
        )
        stale = false
    }

    /** True when this message and its reply might not fit in what is left of the context. */
    private fun nearlyFull(userText: String): Boolean {
        val used = runCatching { conversation?.getTokenCount() ?: 0 }.getOrDefault(0)
        return used + ChatHistory.estimateTokens(userText) + MAX_REPLY_TOKENS > contextTokens * FULL_AT
    }

    /** Room for remembered turns once the system prompt and the reply are set aside. */
    private fun historyBudget(): Int =
        (contextTokens * FULL_AT).toInt() - ChatHistory.estimateTokens(systemPrompt) - MAX_REPLY_TOKENS - SAFETY_TOKENS

    private fun unloadNow() {
        runCatching { conversation?.close() }
        runCatching { engine?.close() }
        conversation = null
        engine = null
        loadedModelId = null
    }

    private companion object {
        const val TAG = "LiteRtLmChat"

        /** Caps reply length so a long answer never stalls the conversation. */
        const val MAX_REPLY_TOKENS = 256

        /** Context sizes to try, largest first; null is the model file's own default. */
        val CONTEXT_ATTEMPTS = listOf<Int?>(4096, 2048, null)

        /** Assumed context when the model file's default is used. */
        const val FALLBACK_CONTEXT = 1024

        /** Remembering more than this makes every rebuild slow on a phone CPU. */
        const val HISTORY_CONTEXT_CAP = 2048

        /** Rebuild before the context is completely full. */
        const val FULL_AT = 0.85

        const val SAFETY_TOKENS = 64
    }
}
