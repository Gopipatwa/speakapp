package com.speakpractice.data.settings

import android.content.Context
import com.speakpractice.core.model.SessionRecord
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Every finished session, kept on the phone only, one JSON object per line in
 * files/history/sessions.jsonl. Powers the stats screen. Keeps the newest [MAX_RECORDS].
 */
@Singleton
class SessionHistoryRepository internal constructor(
    private val file: File,
    scope: CoroutineScope,
) {
    @Inject
    constructor(@ApplicationContext context: Context) :
        this(File(context.filesDir, "history/sessions.jsonl"), CoroutineScope(SupervisorJob() + Dispatchers.IO))

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }
    private val lock = Mutex()
    private val _history = MutableStateFlow<List<SessionRecord>?>(null)

    /** Oldest first; null until the file has been read. */
    val history: StateFlow<List<SessionRecord>?> = _history

    init {
        scope.launch { lock.withLock { _history.value = read() } }
    }

    suspend fun add(record: SessionRecord) = withContext(Dispatchers.IO) {
        lock.withLock {
            val all = ((_history.value ?: read()) + record).takeLast(MAX_RECORDS)
            if (all.size == MAX_RECORDS) {
                write(all)
            } else {
                file.parentFile?.mkdirs()
                file.appendText(json.encodeToString(SessionRecord.serializer(), record) + "\n")
            }
            _history.value = all
        }
    }

    /** Deletes one saved session, found by its start time. */
    suspend fun delete(startedAtMs: Long) = withContext(Dispatchers.IO) {
        lock.withLock {
            val all = (_history.value ?: read()).filterNot { it.startedAtMs == startedAtMs }
            write(all)
            _history.value = all
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        lock.withLock {
            file.delete()
            _history.value = emptyList()
        }
    }

    private fun read(): List<SessionRecord> {
        if (!file.exists()) return emptyList()
        // A damaged line (for example after a crash mid-write) is skipped, not fatal.
        return file.readLines().mapNotNull { line ->
            line.takeIf { it.isNotBlank() }?.let { runCatching { json.decodeFromString(SessionRecord.serializer(), it) }.getOrNull() }
        }
    }

    private fun write(all: List<SessionRecord>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(all.joinToString("") { json.encodeToString(SessionRecord.serializer(), it) + "\n" })
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    companion object {
        const val MAX_RECORDS = 1000
    }
}
