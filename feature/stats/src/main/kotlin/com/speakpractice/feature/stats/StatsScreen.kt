package com.speakpractice.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.core.design.components.FriendlyLoading
import com.speakpractice.core.design.components.HapticButton
import com.speakpractice.core.design.components.formatMegabytes
import com.speakpractice.core.model.SpeechMetrics
import com.speakpractice.feature.stats.charts.BarChart
import com.speakpractice.feature.stats.charts.ChartCard
import com.speakpractice.feature.stats.charts.LineChart
import com.speakpractice.feature.stats.charts.RankedBars
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data object StatsRoute

fun NavGraphBuilder.statsScreen(onStartPractice: () -> Unit, onOpenModels: () -> Unit, onOpenHistory: () -> Unit = {}) {
    composable<StatsRoute> { StatsScreen(onStartPractice, onOpenModels, onOpenHistory) }
}

private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

private fun dateOf(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(dayMonth)

@Composable
fun StatsScreen(
    onStartPractice: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenHistory: () -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.refreshDevice() }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.stats_title)) }) }) { padding ->
        if (state.loading) {
            FriendlyLoading(stringResource(R.string.stats_loading), Modifier.padding(padding))
            return@Scaffold
        }
        val s = state.stats
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val wide = Modifier.widthIn(max = 720.dp).fillMaxWidth()
            if (s.sessions == 0) {
                item { EmptyState(onStartPractice, wide) }
            } else {
                item { SectionTitle(stringResource(R.string.stats_section_you), wide) }
                item { Overview(s, wide) }
                item { HistoryEntry(onOpenHistory, wide) }
                item { WeekChart(s, wide) }
                if (s.pace.isNotEmpty()) item { PaceChart(s, wide) }
                if (s.fillers.isNotEmpty()) item { FillerChart(s, wide) }
                s.understanding?.let { u -> item { UnderstandingCard(u, wide) } }
                if (s.categories.isNotEmpty()) item { CategoryCard(s.categories, wide) }
                item { BestsCard(s, wide) }
            }
            item { SectionTitle(stringResource(R.string.stats_section_engines), wide) }
            item { EngineCard(s.engine, state.names, onOpenModels, wide) }
            state.device?.let { d -> item { DeviceCard(d, wide) } }
            if (s.sessions > 0) {
                item {
                    TextButton(onClick = { confirmReset = true }) { Text(stringResource(R.string.stats_reset)) }
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.stats_reset_title)) },
            text = { Text(stringResource(R.string.stats_reset_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    confirmReset = false
                }) { Text(stringResource(R.string.stats_reset_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.stats_cancel)) } },
        )
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier) {
    Text(text, modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun EmptyState(onStart: () -> Unit, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(DesignR.drawable.ic_streak), contentDescription = null)
            Text(stringResource(R.string.stats_empty_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.stats_empty_body))
            HapticButton(stringResource(R.string.stats_empty_action), onStart)
        }
    }
}

/** Headline numbers: a stat tile is clearer than a chart for a single value. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Overview(s: Stats, modifier: Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        maxItemsInEachRow = 2,
    ) {
        val tile = Modifier.weight(1f)
        StatTile(
            stringResource(R.string.stats_sessions),
            "${s.sessions}",
            stringResource(R.string.stats_sessions_split, s.scripted, s.live),
            tile,
        )
        StatTile(
            stringResource(R.string.stats_minutes),
            "${s.minutesPractised}",
            stringResource(R.string.stats_minutes_speaking, s.minutesSpeaking),
            tile,
        )
        StatTile(
            stringResource(R.string.stats_streak),
            "${s.currentStreak}",
            stringResource(R.string.stats_streak_best, s.bestStreak),
            tile,
        )
        StatTile(stringResource(R.string.stats_words), "${s.totalWords}", stringResource(R.string.stats_active_days, s.activeDays), tile)
    }
}

@Composable
private fun StatTile(label: String, value: String, caption: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.displaySmall)
            Text(caption, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun WeekChart(s: Stats, modifier: Modifier) {
    val labels = s.week.map { it.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    val total = s.week.sumOf { it.minutes.toDouble() }.roundToInt()
    val daysActive = s.week.count { it.minutes > 0 }
    fun mins(v: Float) = if (v > 0 && v < 1) "<1" else "${v.roundToInt()}"
    val readouts = s.week.mapIndexed { i, d -> stringResource(R.string.stats_week_readout, labels[i], mins(d.minutes)) }
    ChartCard(
        title = stringResource(R.string.stats_week_title),
        takeaway = stringResource(R.string.stats_week_takeaway, total, daysActive),
        table = s.week.mapIndexed { i, d -> labels[i] to stringResource(R.string.stats_minutes_value, mins(d.minutes)) },
        modifier = modifier,
    ) {
        BarChart(
            values = s.week.map { it.minutes },
            labels = labels,
            readout = { readouts[it] },
            description = stringResource(R.string.stats_week_takeaway, total, daysActive),
        )
    }
}

@Composable
private fun PaceChart(s: Stats, modifier: Modifier) {
    val avg = s.averageWpm ?: 0
    val status = when {
        avg < SpeechMetrics.SLOW_WPM -> R.string.stats_pace_slow
        avg > SpeechMetrics.FAST_WPM -> R.string.stats_pace_fast
        else -> R.string.stats_pace_good
    }
    val change = s.paceChange
    val takeaway = buildString {
        append(stringResource(R.string.stats_pace_takeaway, avg))
        if (change != null &&
            change != 0
        ) {
            append(" · ").append(
                stringResource(
                    if (change >
                        0
                    ) {
                        R.string.stats_pace_up
                    } else {
                        R.string.stats_pace_down
                    },
                    kotlin.math.abs(change),
                ),
            )
        }
    }
    val readouts = s.pace.map { stringResource(R.string.stats_pace_readout, dateOf(it.atMs), it.value.roundToInt()) }
    ChartCard(
        title = stringResource(R.string.stats_pace_title),
        takeaway = takeaway,
        table = s.pace.map { dateOf(it.atMs) to stringResource(R.string.stats_wpm_value, it.value.roundToInt()) },
        modifier = modifier,
        footer = { StatusLabel(stringResource(status), good = status == R.string.stats_pace_good) },
    ) {
        LineChart(
            values = s.pace.map { it.value },
            readout = { readouts[it] },
            axisText = { "${it.roundToInt()}" },
            startLabel = dateOf(s.pace.first().atMs),
            endLabel = dateOf(s.pace.last().atMs),
            description = takeaway,
            band = SpeechMetrics.SLOW_WPM.toFloat()..SpeechMetrics.FAST_WPM.toFloat(),
            bandLabel = stringResource(R.string.stats_pace_band, SpeechMetrics.SLOW_WPM, SpeechMetrics.FAST_WPM),
            floor = 0f,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FillerChart(s: Stats, modifier: Modifier) {
    val avg = s.averageFillersPer100 ?: 0f
    val takeaway = stringResource(R.string.stats_fillers_takeaway, "%.1f".format(avg))
    val readouts = s.fillers.map { stringResource(R.string.stats_fillers_readout, dateOf(it.atMs), "%.1f".format(it.value)) }
    ChartCard(
        title = stringResource(R.string.stats_fillers_title),
        takeaway = takeaway,
        table = s.fillers.map { dateOf(it.atMs) to "%.1f".format(it.value) },
        modifier = modifier,
        footer = {
            if (s.topFillers.isNotEmpty()) {
                Text(stringResource(R.string.stats_fillers_top), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    s.topFillers.forEach { (w, n) -> SuggestionChip(onClick = {}, label = { Text("“$w” × $n") }) }
                }
            }
        },
    ) {
        LineChart(
            values = s.fillers.map { it.value },
            readout = { readouts[it] },
            axisText = { "%.0f".format(it) },
            startLabel = dateOf(s.fillers.first().atMs),
            endLabel = dateOf(s.fillers.last().atMs),
            description = takeaway,
            band = 0f..3f,
            bandLabel = stringResource(R.string.stats_fillers_band),
            floor = 0f,
        )
    }
}

@Composable
private fun UnderstandingCard(u: Understanding, modifier: Modifier) {
    ChartCard(
        title = stringResource(R.string.stats_understood_title),
        takeaway = stringResource(R.string.stats_understood_takeaway, u.scenariosCompleted, u.distinctScenarios),
        table = emptyList(),
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${u.firstTryPercent}%", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.padding(4.dp))
                Text(
                    stringResource(R.string.stats_first_try),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            KeyValue(stringResource(R.string.stats_first_try_count), "${u.firstTry}")
            KeyValue(stringResource(R.string.stats_after_retry), "${u.afterRetry}")
            KeyValue(stringResource(R.string.stats_moved_on), "${u.movedOn}")
            KeyValue(stringResource(R.string.stats_skipped), "${u.skipped}")
            KeyValue(stringResource(R.string.stats_hints), "${u.hintsShown}")
        }
    }
}

@Composable
private fun CategoryCard(categories: List<Pair<String, Int>>, modifier: Modifier) {
    fun pretty(c: String) = c.replace('-', ' ').replaceFirstChar { it.uppercase() }
    ChartCard(
        title = stringResource(R.string.stats_categories_title),
        takeaway = stringResource(R.string.stats_categories_takeaway, pretty(categories.first().first)),
        table = categories.map { pretty(it.first) to "${it.second}" },
        modifier = modifier,
    ) {
        RankedBars(categories.map { pretty(it.first) to it.second }, valueText = { "$it" })
    }
}

@Composable
private fun BestsCard(s: Stats, modifier: Modifier) {
    val b = s.bests
    ChartCard(stringResource(R.string.stats_bests_title), null, emptyList(), modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyValue(stringResource(R.string.stats_best_streak), stringResource(R.string.stats_days_value, s.bestStreak))
            b.fastestComfortableWpm?.let {
                KeyValue(stringResource(R.string.stats_best_pace), stringResource(R.string.stats_wpm_value, it))
            }
            KeyValue(
                stringResource(R.string.stats_best_longest),
                stringResource(R.string.stats_minutes_value, "${b.longestSessionMinutes}"),
            )
            KeyValue(stringResource(R.string.stats_best_words), "${b.mostWordsInSession}")
            b.cleanestFillersPer100?.let {
                KeyValue(stringResource(R.string.stats_best_clean), stringResource(R.string.stats_per100_value, "%.1f".format(it)))
            }
        }
    }
}

private enum class Speed { FAST, OK, SLOW }

private fun rateMs(ms: Long, fast: Long, ok: Long) = when {
    ms <= fast -> Speed.FAST
    ms <= ok -> Speed.OK
    else -> Speed.SLOW
}

@Composable
private fun EngineCard(e: EngineSummary, names: Map<String, String>, onOpenModels: () -> Unit, modifier: Modifier) {
    ChartCard(
        title = stringResource(R.string.stats_engine_title),
        takeaway = stringResource(if (e.isEmpty) R.string.stats_engine_empty else R.string.stats_engine_takeaway),
        table = emptyList(),
        modifier = modifier,
        footer = {
            OutlinedButton(onClick = onOpenModels) { Text(stringResource(R.string.stats_engine_speed_test)) }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            e.stt.forEach { (engine, t) ->
                EngineRow(stringResource(R.string.stats_engine_stt, names[engine] ?: engine), t, rateMs(t.averageMs, 500, 1_200))
            }
            e.voiceStart?.let { EngineRow(stringResource(R.string.stats_engine_voice), it, rateMs(it.averageMs, 300, 800)) }
            e.firstWord.forEach { (model, t) ->
                EngineRow(stringResource(R.string.stats_engine_first_word, names[model] ?: model), t, rateMs(t.averageMs, 1_000, 2_500))
            }
            e.wordsPerSecond.forEach { (model, wps) ->
                // People speak about 2.5 words a second, so the model should write faster than that.
                val speed = when {
                    wps >= 6f -> Speed.FAST
                    wps >= 3f -> Speed.OK
                    else -> Speed.SLOW
                }
                MetricRow(
                    stringResource(R.string.stats_engine_wps, names[model] ?: model),
                    stringResource(R.string.stats_wps_value, "%.1f".format(wps)),
                    null,
                    speed,
                )
            }
            e.modelLoad.forEach { (model, t) ->
                EngineRow(stringResource(R.string.stats_engine_load, names[model] ?: model), t, rateMs(t.averageMs, 3_000, 8_000))
            }
        }
    }
}

@Composable
private fun EngineRow(label: String, t: Timing, speed: Speed) {
    MetricRow(
        label = label,
        value = stringResource(R.string.stats_ms_value, t.averageMs),
        detail = stringResource(R.string.stats_ms_detail, t.p90Ms, t.count),
        speed = speed,
    )
}

/** One measured engine number. The rating is a word, never colour alone. */
@Composable
private fun MetricRow(label: String, value: String, detail: String?, speed: Speed) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.padding(4.dp))
            SpeedLabel(speed)
        }
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SpeedLabel(speed: Speed) {
    val (text, good) = when (speed) {
        Speed.FAST -> stringResource(R.string.stats_speed_fast) to true
        Speed.OK -> stringResource(R.string.stats_speed_ok) to true
        Speed.SLOW -> stringResource(R.string.stats_speed_slow) to false
    }
    StatusLabel(text, good)
}

@Composable
private fun StatusLabel(text: String, good: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (good) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (good) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (good) Icon(painterResource(DesignR.drawable.ic_check), contentDescription = null, modifier = Modifier.padding(end = 4.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun DeviceCard(d: DeviceSummary, modifier: Modifier) {
    ChartCard(stringResource(R.string.stats_device_title), stringResource(R.string.stats_device_takeaway), emptyList(), modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyValue(stringResource(R.string.stats_device_phone), d.phone)
            KeyValue(stringResource(R.string.stats_device_chip), d.chip)
            KeyValue(stringResource(R.string.stats_device_cores), "${d.cores}")
            KeyValue(stringResource(R.string.stats_device_ram), stringResource(R.string.stats_ram_value, d.ramGb, d.freeRamMb))
            KeyValue(stringResource(R.string.stats_device_abi), d.abi)
            KeyValue(stringResource(R.string.stats_device_android), d.android)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            KeyValue(stringResource(R.string.stats_device_models), formatMegabytes(d.modelsBytes))
            KeyValue(stringResource(R.string.stats_device_free), formatMegabytes(d.freeBytes))
            KeyValue(stringResource(R.string.stats_device_chat), d.chatModel ?: stringResource(R.string.stats_none))
            KeyValue(stringResource(R.string.stats_device_stt), d.sttEngine)
        }
    }
}

@Composable
private fun KeyValue(key: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(key, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun HistoryEntry(onClick: () -> Unit, modifier: Modifier) {
    androidx.compose.material3.Card(
        onClick = onClick,
        modifier = modifier,
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        androidx.compose.foundation.layout.Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(
                androidx.compose.ui.res.painterResource(com.speakpractice.core.design.R.drawable.ic_history),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.width(16.dp))
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.history_open), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.history_open_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
