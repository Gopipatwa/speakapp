package com.speakpractice.feature.scripted.engine

import com.speakpractice.core.model.Character
import com.speakpractice.core.model.Difficulty
import com.speakpractice.core.model.ExpectedReply
import com.speakpractice.core.model.Scenario
import com.speakpractice.core.model.SlotSpec
import com.speakpractice.core.model.SlotType
import com.speakpractice.core.model.Turn

val cafe = Scenario(
    id = "cafe",
    title = "Order a coffee",
    category = "food",
    difficulty = Difficulty.EASY,
    estimatedMinutes = 2,
    character = Character("Priya", "Barista"),
    start = "greet",
    turns = listOf(
        Turn(
            id = "greet",
            line = "Hi! What can I get you?",
            hint = "Say the drink you want.",
            expects = listOf(
                ExpectedReply(
                    id = "order",
                    keywords = listOf("coffee", "cappuccino", "latte", "chai"),
                    examples = listOf("I would like a cappuccino"),
                    slots = listOf(SlotSpec("drink", SlotType.ONE_OF, listOf("cappuccino", "latte", "chai", "coffee"))),
                    next = "size",
                ),
            ),
        ),
        Turn(
            id = "size",
            line = "One {drink}. Small or large?",
            expects = listOf(
                ExpectedReply(id = "small", keywords = listOf("small"), examples = listOf("Small please"), next = "name"),
                ExpectedReply(id = "large", keywords = listOf("large", "big"), examples = listOf("A large one"), next = "name"),
            ),
        ),
        Turn(
            id = "name",
            line = "Can I have your name?",
            expects = listOf(
                ExpectedReply(
                    id = "name",
                    patterns = listOf("my name is \\w+"),
                    examples = listOf("My name is Rahul"),
                    slots = listOf(SlotSpec("name", SlotType.NAME)),
                    next = "bye",
                ),
            ),
        ),
        Turn(id = "bye", line = "Thanks {name}, it will be ready soon!", end = true),
    ),
)
