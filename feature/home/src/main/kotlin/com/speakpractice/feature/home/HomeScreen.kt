package com.speakpractice.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.core.design.components.MorphingChoiceCard
import com.speakpractice.core.model.PracticeMode
import com.speakpractice.core.model.SessionRecord
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    onPracticeScenario: () -> Unit,
    onJustTalk: () -> Unit,
    onOpenScenario: (String) -> Unit,
    onOpenConversation: (Long) -> Unit = {},
    onOpenHistory: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.home_greeting), style = MaterialTheme.typography.displaySmall)
        StreakCard(state.streak)
        MorphingChoiceCard(
            title = stringResource(R.string.home_scenario),
            subtitle = stringResource(R.string.home_scenario_sub, state.totalScenarios),
            icon = DesignR.drawable.ic_scenario,
            onClick = onPracticeScenario,
        )
        MorphingChoiceCard(
            title = stringResource(R.string.home_live),
            subtitle = stringResource(R.string.home_live_sub),
            icon = DesignR.drawable.ic_chat,
            onClick = onJustTalk,
            container = MaterialTheme.colorScheme.tertiaryContainer,
        )
        state.continueScenario?.let { s ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.home_continue), style = MaterialTheme.typography.labelLarge)
                        Text(s.title, style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(onClick = { onOpenScenario(s.id) }) { Text(stringResource(R.string.home_again)) }
                }
            }
        }
        if (state.recent.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.home_recent), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.home_see_all)) }
            }
            state.recent.forEach { r -> RecentRow(r) { onOpenConversation(r.startedAtMs) } }
        }
    }
}

private val whenFormat = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.getDefault())

@Composable
private fun RecentRow(r: SessionRecord, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val live = r.mode == PracticeMode.LIVE
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerHigh),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = if (live) scheme.tertiaryContainer else scheme.secondaryContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(if (live) DesignR.drawable.ic_call else DesignR.drawable.ic_scenario), null)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(r.partner ?: r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    Instant.ofEpochMilli(r.startedAtMs).atZone(ZoneId.systemDefault()).format(whenFormat),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A gently breathing card; the streak number rolls up when it grows. */
@Composable
private fun StreakCard(streak: Int) {
    val breath by rememberInfiniteTransition(label = "streak").animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
        label = "breath",
    )
    Card(
        Modifier.fillMaxWidth().graphicsLayer {
            scaleX = breath
            scaleY = breath
        },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(DesignR.drawable.ic_streak), null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(16.dp))
            AnimatedContent(
                targetState = streak,
                transitionSpec = { slideInVertically { it } togetherWith slideOutVertically { -it } },
                label = "streakCount",
            ) { n -> Text("$n", style = MaterialTheme.typography.displaySmall) }
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(if (streak == 0) R.string.home_streak_start else R.string.home_streak),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}
