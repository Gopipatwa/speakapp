package com.speakpractice.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speakpractice.core.model.Difficulty
import com.speakpractice.core.model.Scenario
import com.speakpractice.core.model.SessionRecord
import com.speakpractice.data.scenarios.ScenarioRepository
import com.speakpractice.data.settings.SessionHistoryRepository
import com.speakpractice.data.settings.SessionRepository
import com.speakpractice.data.settings.SettingsRepository
import com.speakpractice.data.settings.StreakCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class BrowserFilter(
    val query: String = "",
    val category: String? = null,
    val difficulty: Difficulty? = null,
)

data class HomeUiState(
    val streak: Int = 0,
    val continueScenario: Scenario? = null,
    val categories: List<String> = emptyList(),
    val filter: BrowserFilter = BrowserFilter(),
    val results: List<Scenario> = emptyList(),
    val totalScenarios: Int = 0,
    /** The last few conversations, newest first. */
    val recent: List<SessionRecord> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    repo: ScenarioRepository,
    settings: SettingsRepository,
    sessions: SessionRepository,
    history: SessionHistoryRepository,
) : ViewModel() {
    private val filter = MutableStateFlow(BrowserFilter())
    private val all = flow { emit(repo.all()) }

    val state: StateFlow<HomeUiState> = combine(all, settings.settings, sessions.last, filter, history.history) {
            scenarios,
            s,
            last,
            f,
            past,
        ->
        HomeUiState(
            streak = StreakCalculator.current(s.streakDays, s.lastPracticeEpochDay, LocalDate.now().toEpochDay()),
            continueScenario = last?.scenarioId?.let { id -> scenarios.firstOrNull { it.id == id } },
            categories = scenarios.map { it.category }.distinct().sorted(),
            filter = f,
            results = applyFilter(scenarios, f),
            totalScenarios = scenarios.size,
            recent = past.orEmpty().sortedByDescending { it.startedAtMs }.take(RECENT),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun setQuery(q: String) = filter.update { it.copy(query = q) }

    fun setCategory(c: String?) = filter.update { it.copy(category = if (it.category == c) null else c) }

    fun setDifficulty(d: Difficulty?) = filter.update { it.copy(difficulty = if (it.difficulty == d) null else d) }

    companion object {
        const val RECENT = 3

        fun applyFilter(list: List<Scenario>, f: BrowserFilter): List<Scenario> = list.filter { s ->
            (f.category == null || s.category == f.category) &&
                (f.difficulty == null || s.difficulty == f.difficulty) &&
                (f.query.isBlank() || s.title.contains(f.query, true) || s.description.contains(f.query, true))
        }
    }
}
