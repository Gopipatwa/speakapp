package com.speakpractice.data.settings

import com.speakpractice.core.model.SessionRecord
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Holds the session that just finished for the feedback screen, saves it to history and records the streak. */
@Singleton
class SessionRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val history: SessionHistoryRepository,
) {
    private val _last = MutableStateFlow<SessionRecord?>(null)
    val last: StateFlow<SessionRecord?> = _last

    suspend fun finish(record: SessionRecord) {
        _last.value = record
        if (record.utterances.isNotEmpty()) {
            settings.recordPractice()
            history.add(record)
        }
    }
}
