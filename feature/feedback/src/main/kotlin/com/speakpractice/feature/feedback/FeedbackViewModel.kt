package com.speakpractice.feature.feedback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speakpractice.data.settings.SessionRepository
import com.speakpractice.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class FeedbackUiState(
    val title: String = "",
    val feedback: Feedback? = null,
    val streak: Int = 0,
)

@HiltViewModel
class FeedbackViewModel @Inject constructor(
    sessions: SessionRepository,
    settings: SettingsRepository,
) : ViewModel() {
    val state: StateFlow<FeedbackUiState> = combine(sessions.last, settings.settings) { record, s ->
        FeedbackUiState(
            title = record?.title.orEmpty(),
            feedback = record?.let(FeedbackCalculator::compute),
            streak = s.streakDays,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FeedbackUiState())
}
