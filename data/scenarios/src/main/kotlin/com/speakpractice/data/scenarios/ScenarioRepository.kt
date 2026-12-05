package com.speakpractice.data.scenarios

import android.content.Context
import android.util.Log
import com.speakpractice.core.model.Scenario
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Loads every scenario pack from the JSON files in assets/scenarios/(category)/, which is content/scenarios in the repo. */
@Singleton
class ScenarioRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Mutex()
    private var cache: List<Scenario>? = null

    suspend fun all(): List<Scenario> = lock.withLock {
        cache ?: withContext(Dispatchers.IO) { load() }.also { cache = it }
    }

    suspend fun byId(id: String): Scenario? = all().firstOrNull { it.id == id }

    suspend fun categories(): List<String> = all().map { it.category }.distinct().sorted()

    private fun load(): List<Scenario> {
        val assets = context.assets
        val out = mutableListOf<Scenario>()
        for (category in assets.list(ROOT).orEmpty()) {
            for (file in assets.list("$ROOT/$category").orEmpty().filter { it.endsWith(".json") }) {
                val path = "$ROOT/$category/$file"
                runCatching {
                    val scenario = ScenarioParser.parse(assets.open(path).bufferedReader().use { it.readText() })
                    val problems = ScenarioValidator.validate(scenario)
                    if (problems.isEmpty()) out += scenario else Log.w(TAG, "Skipping $path: $problems")
                }.onFailure { Log.w(TAG, "Could not read $path", it) }
            }
        }
        return out.sortedWith(compareBy({ it.category }, { it.difficulty }, { it.title }))
    }

    private companion object {
        const val ROOT = "scenarios"
        const val TAG = "ScenarioRepository"
    }
}
