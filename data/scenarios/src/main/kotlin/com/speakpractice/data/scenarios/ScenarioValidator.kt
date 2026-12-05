package com.speakpractice.data.scenarios

import com.speakpractice.core.model.Scenario

/** Checks that a scenario graph is complete, so a learner can never get stuck. */
object ScenarioValidator {
    fun validate(s: Scenario): List<String> {
        val problems = mutableListOf<String>()
        val ids = s.turns.map { it.id }
        ids.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { problems += "duplicate turn id '$it'" }
        if (s.turn(s.start) == null) problems += "start turn '${s.start}' does not exist"
        if (s.turns.none { it.end }) problems += "no turn has \"end\": true"
        for (t in s.turns) {
            if (!t.end && t.expects.isEmpty()) problems += "turn '${t.id}' is not an end turn but expects no reply"
            if (t.end && t.expects.isNotEmpty()) problems += "end turn '${t.id}' should not expect replies"
            for (e in t.expects) {
                if (e.next !in ids) problems += "turn '${t.id}' intent '${e.id}' points to missing turn '${e.next}'"
                if (e.keywords.isEmpty() && e.patterns.isEmpty() && e.examples.isEmpty()) {
                    problems += "turn '${t.id}' intent '${e.id}' has no keywords, patterns or examples"
                }
                e.patterns.forEach { p ->
                    runCatching { Regex(p) }.onFailure { problems += "turn '${t.id}' has invalid pattern '$p'" }
                }
            }
            val placeholders = Regex("\\{(\\w+)\\}").findAll(t.spokenForms().joinToString(" ")).map { it.groupValues[1] }.toSet()
            val slots = s.turns.flatMap { tt -> tt.expects.flatMap { e -> e.slots.map { it.name } } }.toSet()
            (placeholders - slots).forEach { problems += "turn '${t.id}' uses {$it} but no reply fills that slot" }
        }
        val reachable = mutableSetOf<String>()
        fun walk(id: String) {
            if (!reachable.add(id)) return
            s.turn(id)?.expects?.forEach { walk(it.next) }
        }
        walk(s.start)
        (ids.toSet() - reachable).forEach { problems += "turn '$it' can never be reached" }
        return problems
    }
}
