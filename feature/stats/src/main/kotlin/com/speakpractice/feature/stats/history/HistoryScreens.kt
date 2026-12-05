package com.speakpractice.feature.stats.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.core.design.components.ConversationBubble
import com.speakpractice.core.design.components.FriendlyLoading
import com.speakpractice.core.model.PracticeMode
import com.speakpractice.core.model.SessionRecord
import com.speakpractice.core.model.SpeechMetrics
import com.speakpractice.data.settings.SessionHistoryRepository
import com.speakpractice.feature.stats.R
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object HistoryRoute

/** One saved conversation; sessions are identified by their start time. */
@Serializable
data class ConversationRoute(val startedAtMs: Long)

fun NavGraphBuilder.historyScreens(onOpen: (Long) -> Unit, onBack: () -> Unit) {
    composable<HistoryRoute> { HistoryScreen(onOpen, onBack) }
    composable<ConversationRoute> { entry -> ConversationScreen(entry.toRoute<ConversationRoute>().startedAtMs, onBack) }
}

@HiltViewModel
class HistoryViewModel @Inject constructor(private val history: SessionHistoryRepository) : ViewModel() {
    /** Newest first; null while loading. */
    val sessions: StateFlow<List<SessionRecord>?> = history.history
        .map { it?.sortedByDescending { r -> r.startedAtMs } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(startedAtMs: Long) = viewModelScope.launch { history.delete(startedAtMs) }
}

private val dateTime = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.getDefault())

fun formatWhen(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(dateTime)

fun formatDuration(ms: Long): String {
    val s = (ms / 1000).toInt()
    return if (s < 60) "${s}s" else "${s / 60} min ${s % 60}s"
}

@Composable
fun HistoryScreen(onOpen: (Long) -> Unit, onBack: () -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(DesignR.drawable.ic_back), stringResource(R.string.history_back)) }
                },
            )
        },
    ) { padding ->
        val list = sessions
        when {
            list == null -> FriendlyLoading(stringResource(R.string.stats_loading), Modifier.padding(padding))

            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }

            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(list, key = { it.startedAtMs }) { r ->
                    ConversationCard(r, Modifier.widthIn(max = 720.dp)) { onOpen(r.startedAtMs) }
                }
            }
        }
    }
}

/** A summary row for one conversation, used in the history list and on Home. */
@Composable
fun ConversationCard(r: SessionRecord, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val live = r.mode == PracticeMode.LIVE
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerHigh),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = if (live) scheme.tertiaryContainer else scheme.secondaryContainer,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(if (live) DesignR.drawable.ic_call else DesignR.drawable.ic_scenario), contentDescription = null)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(r.partner ?: r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (r.partner != null) {
                    Text(r.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    "${formatWhen(r.startedAtMs)} · ${formatDuration(r.durationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ConversationScreen(startedAtMs: Long, onBack: () -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val record = sessions?.firstOrNull { it.startedAtMs == startedAtMs }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    // Leave once the record is gone (after a delete).
    LaunchedEffect(sessions, record) { if (sessions != null && record == null) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(record?.partner ?: record?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(DesignR.drawable.ic_back), stringResource(R.string.history_back)) }
                },
                actions = {
                    if (record != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(painterResource(DesignR.drawable.ic_delete), stringResource(R.string.history_delete))
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (record == null) {
            FriendlyLoading(stringResource(R.string.stats_loading), Modifier.padding(padding))
            return@Scaffold
        }
        val partnerName = record.partner?.substringBefore(" · ") ?: stringResource(R.string.history_partner)
        val you = stringResource(R.string.history_you)
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Summary(record) }
            if (record.transcript.isNotEmpty()) {
                items(record.transcript) { t -> ConversationBubble(t.text, t.fromUser, if (t.fromUser) you else partnerName) }
            } else {
                // Sessions saved before transcripts existed only have what the learner said.
                items(record.utterances) { u -> ConversationBubble(u.text, true, you) }
            }
        }
    }

    if (confirmDelete && record != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.history_delete_title)) },
            text = { Text(stringResource(R.string.history_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete(record.startedAtMs)
                }) { Text(stringResource(R.string.history_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.stats_cancel)) } },
        )
    }
}

@Composable
private fun Summary(r: SessionRecord) {
    val words = SpeechMetrics.words(r.utterances)
    val fillers = SpeechMetrics.fillers(words).values.sum()
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (r.partner != null) Text(r.title, style = MaterialTheme.typography.titleMedium)
            Text("${formatWhen(r.startedAtMs)} · ${formatDuration(r.durationMs)}", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Metric(stringResource(R.string.history_pace), if (words.size >= 5) "${SpeechMetrics.wordsPerMinute(r.utterances)}" else "–")
                Metric(stringResource(R.string.history_words), "${words.size}")
                Metric(stringResource(R.string.history_fillers), "$fillers")
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
