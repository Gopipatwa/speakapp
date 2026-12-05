package com.speakpractice.feature.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.speakpractice.core.design.components.HapticButton
import kotlinx.serialization.Serializable

@Serializable
data object FeedbackRoute

fun NavGraphBuilder.feedbackScreen(onDone: () -> Unit) {
    composable<FeedbackRoute> { FeedbackScreen(onDone) }
}

@Composable
fun FeedbackScreen(onDone: () -> Unit, viewModel: FeedbackViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.feedback_title)) }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(state.title, style = MaterialTheme.typography.headlineMedium)
            val f = state.feedback
            if (f == null) {
                Text(stringResource(R.string.feedback_none))
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(stringResource(R.string.feedback_pace), "${f.wordsPerMinute}", paceText(f.paceLabel), Modifier.weight(1f))
                    StatCard(
                        stringResource(R.string.feedback_streak),
                        "${state.streak}",
                        stringResource(R.string.feedback_days),
                        Modifier.weight(1f),
                    )
                }
                Section(stringResource(R.string.feedback_fillers)) {
                    if (f.fillers.isEmpty()) {
                        Text(stringResource(R.string.feedback_no_fillers))
                    } else {
                        f.fillers.entries.sortedByDescending { it.value }.forEach { (w, n) -> Text("\"$w\" × $n") }
                    }
                }
                if (f.phrasesHit.isNotEmpty()) {
                    Section(stringResource(R.string.feedback_hit)) { f.phrasesHit.forEach { Text("✓ $it") } }
                }
                if (f.phrasesMissed.isNotEmpty()) {
                    Section(stringResource(R.string.feedback_missed)) { f.phrasesMissed.forEach { Text("• $it") } }
                }
                Section(stringResource(R.string.feedback_next), MaterialTheme.colorScheme.primaryContainer) {
                    Text(suggestionText(f.suggestion), style = MaterialTheme.typography.bodyLarge)
                }
            }
            HapticButton(stringResource(R.string.feedback_done), onDone, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, caption: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.displayMedium)
            Text(caption, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Section(title: String, container: Color = MaterialTheme.colorScheme.surfaceContainerHigh, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun paceText(p: PaceLabel) = stringResource(
    when (p) {
        PaceLabel.NO_DATA -> R.string.pace_no_data
        PaceLabel.SLOW -> R.string.pace_slow
        PaceLabel.GOOD -> R.string.pace_good
        PaceLabel.FAST -> R.string.pace_fast
    },
)

@Composable
private fun suggestionText(s: Suggestion) = stringResource(
    when (s) {
        Suggestion.SPEAK_MORE -> R.string.suggest_speak_more
        Suggestion.SLOW_DOWN -> R.string.suggest_slow_down
        Suggestion.SPEED_UP -> R.string.suggest_speed_up
        Suggestion.CUT_FILLERS -> R.string.suggest_fillers
        Suggestion.PRACTISE_MISSED -> R.string.suggest_missed
        Suggestion.TRY_HARDER -> R.string.suggest_harder
    },
)
