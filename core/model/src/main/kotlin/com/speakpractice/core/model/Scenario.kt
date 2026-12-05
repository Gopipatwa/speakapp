package com.speakpractice.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One practice scenario: a graph of turns, loaded from a JSON file in scenarios/<category>/. */
@Serializable
data class Scenario(
    val id: String,
    val title: String,
    val category: String,
    val difficulty: Difficulty,
    val estimatedMinutes: Int,
    val description: String = "",
    val hindiHint: String? = null,
    val character: Character,
    val start: String,
    val turns: List<Turn>,
    val fallbacks: Fallbacks = Fallbacks(),
) {
    fun turn(id: String): Turn? = turns.firstOrNull { it.id == id }

    /** Every phrase the user was expected to say, used for feedback. */
    fun expectedPhrases(): List<String> = turns.flatMap { t -> t.expects.flatMap { it.examples.take(1) } }
}

@Serializable
data class Character(
    val name: String,
    val role: String,
    val voice: VoiceGender? = null,
)

@Serializable
enum class Difficulty {
    @SerialName("easy")
    EASY,

    @SerialName("medium")
    MEDIUM,

    @SerialName("hard")
    HARD,
}

/** What the character says, plus what the user may answer. */
@Serializable
data class Turn(
    val id: String,
    val line: String,
    val variants: List<String> = emptyList(),
    val hint: String? = null,
    val expects: List<ExpectedReply> = emptyList(),
    val end: Boolean = false,
) {
    /** All spoken forms of the line: index 0 is [line], then [variants]. */
    fun spokenForms(): List<String> = listOf(line) + variants

    /** Audio file id for a spoken form: <scenarioId>.<turnId>.<index>. */
    fun audioId(scenarioId: String, index: Int): String = "$scenarioId.$id.$index"
}

@Serializable
data class ExpectedReply(
    val id: String,
    val keywords: List<String> = emptyList(),
    val patterns: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val slots: List<SlotSpec> = emptyList(),
    val next: String,
)

@Serializable
data class SlotSpec(
    val name: String,
    val type: SlotType,
    val options: List<String> = emptyList(),
)

@Serializable
enum class SlotType {
    @SerialName("name")
    NAME,

    @SerialName("number")
    NUMBER,

    @SerialName("time")
    TIME,

    @SerialName("oneOf")
    ONE_OF,
}

@Serializable
data class Fallbacks(
    val repeat: String = "Sorry, could you say that again?",
    val hintPrefix: String = "Here is a hint.",
    val moveOn: String = "No problem, let's keep going.",
)
