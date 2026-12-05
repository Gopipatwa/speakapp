package com.speakpractice.data.scenarios

import com.speakpractice.core.model.Scenario
import kotlinx.serialization.json.Json

object ScenarioParser {
    private val json = Json {
        ignoreUnknownKeys = false
        isLenient = false
    }

    fun parse(text: String): Scenario = json.decodeFromString(Scenario.serializer(), text)
}
