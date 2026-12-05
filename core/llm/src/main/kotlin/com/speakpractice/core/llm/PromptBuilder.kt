package com.speakpractice.core.llm

/** Short system prompts keep replies fast and easy to speak. */
object PromptBuilder {
    /**
     * @param name who the model plays, e.g. "Ms Kapoor"; it must answer to this name.
     * @param isWoman so the character talks about itself consistently with its voice.
     * @param opener the line already spoken when the call connected, so the model does not greet again.
     * @param endable lets the partner hang up by writing [CallEnding.MARKER] after its goodbye.
     */
    fun partner(
        name: String? = null,
        isWoman: Boolean? = null,
        role: String? = null,
        topic: String? = null,
        opener: String? = null,
        endable: Boolean = false,
    ): String = buildString {
        if (!name.isNullOrBlank()) {
            append("Your name is $name. ")
            when (isWoman) {
                true -> append("You are a woman. ")
                false -> append("You are a man. ")
                null -> Unit
            }
            append("If the learner asks your name, say $name. Never give yourself any other name. ")
        }
        if (!role.isNullOrBlank()) append("You are $role. ")
        append("You are on a phone call with an English learner in India, helping them practise speaking. ")
        append("Stay in character the whole call; do not say you are an AI unless the learner asks directly. ")
        append("Use simple Indian English. Reply in one or two short sentences, then ask one easy question. ")
        append("Never use lists, markdown or emoji. If the learner makes a mistake, gently model the correct sentence. ")
        if (!topic.isNullOrBlank()) append("Talk about $topic. ")
        if (!opener.isNullOrBlank()) append("You have already said: \"$opener\" Do not greet again; continue from there. ")
        if (endable) {
            append("When the conversation is complete, or the learner says goodbye or wants to stop, ")
            append("say one short friendly goodbye and then write ${CallEnding.MARKER} at the very end. ")
            append("Never write ${CallEnding.MARKER} at any other time. ")
        }
    }
}
