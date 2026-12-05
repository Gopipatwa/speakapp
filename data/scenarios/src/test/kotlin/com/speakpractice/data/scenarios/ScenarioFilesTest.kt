package com.speakpractice.data.scenarios

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Every scenario file in content/scenarios must parse and pass validation. */
class ScenarioFilesTest {
    private val dir = File(System.getProperty("scenarios.dir") ?: "../../content/scenarios")

    @Test
    fun allScenarioFilesAreValid() {
        val files = dir.walkTopDown().filter { it.isFile && it.extension == "json" }.toList()
        assertTrue("No scenario files found in $dir", files.isNotEmpty())
        val ids = mutableSetOf<String>()
        val errors = mutableListOf<String>()
        for (f in files) {
            val scenario = runCatching { ScenarioParser.parse(f.readText()) }
                .getOrElse {
                    errors += "${f.name}: ${it.message}"
                    continue
                }
            if (!ids.add(scenario.id)) errors += "${f.name}: duplicate scenario id ${scenario.id}"
            if (f.parentFile.name != scenario.category) errors += "${f.name}: category must match folder ${f.parentFile.name}"
            ScenarioValidator.validate(scenario).forEach { errors += "${f.name}: $it" }
        }
        if (errors.isNotEmpty()) fail(errors.joinToString("\n"))
    }
}
