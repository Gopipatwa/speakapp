package com.speakpractice.feature.stats

import com.speakpractice.core.model.PracticeMode
import com.speakpractice.core.model.SessionRecord
import com.speakpractice.core.model.SpeechMetrics
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Minutes practised on one calendar day. */
data class DayMinutes(val date: LocalDate, val minutes: Float)

/** One session's value on a trend chart; [atMs] is when the session started. */
data class TrendPoint(val atMs: Long, val value: Float)

/** Average and the slowest 10% of one timing, plus how many events it came from. */
data class Timing(val averageMs: Long, val p90Ms: Long, val count: Int)

data class Understanding(
    val firstTryPercent: Int,
    val firstTry: Int,
    val afterRetry: Int,
    val movedOn: Int,
    val skipped: Int,
    val hintsShown: Int,
    val scenariosCompleted: Int,
    val distinctScenarios: Int,
)

data class Bests(
    val fastestComfortableWpm: Int?,
    val longestSessionMinutes: Int,
    val mostWordsInSession: Int,
    val cleanestFillersPer100: Float?,
)

/** Engine timings across sessions, grouped by engine or model id. */
data class EngineSummary(
    val stt: Map<String, Timing>,
    val voiceStart: Timing?,
    val firstWord: Map<String, Timing>,
    val wordsPerSecond: Map<String, Float>,
    val modelLoad: Map<String, Timing>,
) {
    val isEmpty: Boolean get() = stt.isEmpty() && voiceStart == null && firstWord.isEmpty() && wordsPerSecond.isEmpty() &&
        modelLoad.isEmpty()
}

data class Stats(
    val sessions: Int,
    val scripted: Int,
    val live: Int,
    val minutesPractised: Int,
    val minutesSpeaking: Int,
    val totalWords: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val activeDays: Int,
    val week: List<DayMinutes>,
    val pace: List<TrendPoint>,
    val averageWpm: Int?,
    /** Average pace of the last 5 sessions minus the 5 before; null without 10 measured sessions. */
    val paceChange: Int?,
    val fillers: List<TrendPoint>,
    val averageFillersPer100: Float?,
    val topFillers: List<Pair<String, Int>>,
    val understanding: Understanding?,
    val categories: List<Pair<String, Int>>,
    val bests: Bests,
    val engine: EngineSummary,
) {
    companion object {
        val EMPTY = StatsCalculator.compute(emptyList(), LocalDate.of(2000, 1, 1), ZoneId.of("UTC"))
    }
}

/**
 * Turns saved sessions into the numbers on the stats screen. Plain Kotlin: everything is
 * computed on the phone, from history that never leaves it.
 */
object StatsCalculator {
    /** Sessions with less speech than this are left out of pace and filler trends. */
    private const val MIN_WORDS = 5
    private const val MIN_SPEAKING_MS = 2_000L
    private const val TREND_LENGTH = 20
    private const val MIN_WORDS_FOR_CLEANEST = 30

    fun compute(history: List<SessionRecord>, today: LocalDate, zone: ZoneId): Stats {
        val sessions = history.sortedBy { it.startedAtMs }
        fun dayOf(r: SessionRecord): LocalDate = Instant.ofEpochMilli(r.startedAtMs).atZone(zone).toLocalDate()

        val measured = sessions.mapNotNull { r ->
            val words = SpeechMetrics.words(r.utterances)
            if (words.size < MIN_WORDS ||
                r.speakingMs < MIN_SPEAKING_MS
            ) {
                null
            } else {
                Triple(r, words, SpeechMetrics.wordsPerMinute(r.utterances))
            }
        }
        val pace = measured.map { (r, _, wpm) -> TrendPoint(r.startedAtMs, wpm.toFloat()) }
        val fillerTrend = measured.map { (r, words, _) -> TrendPoint(r.startedAtMs, SpeechMetrics.fillersPer100(words)) }
        val allWords = sessions.flatMap { SpeechMetrics.words(it.utterances) }

        val days = sessions.map(::dayOf).toSortedSet()
        val week = (6 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            DayMinutes(d, sessions.filter { dayOf(it) == d }.sumOf { it.durationMs } / 60_000f)
        }

        return Stats(
            sessions = sessions.size,
            scripted = sessions.count { it.mode == PracticeMode.SCRIPTED },
            live = sessions.count { it.mode == PracticeMode.LIVE },
            minutesPractised = (sessions.sumOf { it.durationMs } / 60_000.0).roundToInt(),
            minutesSpeaking = (sessions.sumOf { it.speakingMs } / 60_000.0).roundToInt(),
            totalWords = allWords.size,
            currentStreak = currentStreak(days, today),
            bestStreak = bestStreak(days),
            activeDays = days.size,
            week = week,
            pace = pace.takeLast(TREND_LENGTH),
            averageWpm = pace.takeIf { it.isNotEmpty() }?.map { it.value }?.average()?.roundToInt(),
            paceChange = if (pace.size >= 10) {
                (pace.takeLast(5).map { it.value }.average() - pace.dropLast(5).takeLast(5).map { it.value }.average()).roundToInt()
            } else {
                null
            },
            fillers = fillerTrend.takeLast(TREND_LENGTH),
            averageFillersPer100 = if (allWords.size >= MIN_WORDS) SpeechMetrics.fillersPer100(allWords) else null,
            topFillers = SpeechMetrics.fillers(allWords).entries.sortedByDescending { it.value }.take(3).map { it.key to it.value },
            understanding = understanding(sessions),
            categories = sessions.mapNotNull { it.category }.groupingBy { it }.eachCount().entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { it.key to it.value },
            bests = Bests(
                fastestComfortableWpm = measured.map {
                    it.third
                }.filter { it in SpeechMetrics.SLOW_WPM..SpeechMetrics.FAST_WPM }.maxOrNull(),
                longestSessionMinutes = ((sessions.maxOfOrNull { it.durationMs } ?: 0L) / 60_000.0).roundToInt(),
                mostWordsInSession = measured.maxOfOrNull { it.second.size } ?: 0,
                cleanestFillersPer100 = measured.filter { it.second.size >= MIN_WORDS_FOR_CLEANEST }
                    .minOfOrNull { SpeechMetrics.fillersPer100(it.second) },
            ),
            engine = engine(sessions),
        )
    }

    /** Days in a row ending today, or ending yesterday when today has no practice yet. */
    fun currentStreak(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    fun bestStreak(days: Set<LocalDate>): Int {
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in days.sorted()) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return best
    }

    private fun understanding(sessions: List<SessionRecord>): Understanding? {
        val scripted = sessions.filter { it.mode == PracticeMode.SCRIPTED && it.turns.total > 0 }
        if (scripted.isEmpty()) return null
        val first = scripted.sumOf { it.turns.firstTry }
        val total = scripted.sumOf { it.turns.total }
        return Understanding(
            firstTryPercent = (first * 100f / total).roundToInt(),
            firstTry = first,
            afterRetry = scripted.sumOf { it.turns.afterRetry },
            movedOn = scripted.sumOf { it.turns.movedOn },
            skipped = scripted.sumOf { it.turns.skipped },
            hintsShown = scripted.sumOf { it.turns.hintsShown },
            scenariosCompleted = scripted.count { it.turns.completed },
            distinctScenarios = scripted.filter { it.turns.completed }.mapNotNull { it.scenarioId }.distinct().size,
        )
    }

    private fun engine(sessions: List<SessionRecord>): EngineSummary {
        val e = sessions.map { it.engine }
        fun <K> groupTimings(pairs: List<Pair<K, Long>>): Map<K, Timing> =
            pairs.groupBy({ it.first }, { it.second }).mapValues { (_, v) -> timing(v)!! }
        return EngineSummary(
            stt = groupTimings(e.flatMap { m -> m.sttLatencyMs.map { (m.sttEngine ?: "unknown") to it } }),
            voiceStart = timing(e.flatMap { it.voiceStartMs }),
            firstWord = groupTimings(e.flatMap { m -> m.firstWordMs.map { (m.chatModelId ?: "unknown") to it } }),
            wordsPerSecond = e.flatMap { m -> m.wordsPerSecond.map { (m.chatModelId ?: "unknown") to it } }
                .groupBy({ it.first }, { it.second }).mapValues { (_, v) -> v.average().toFloat() },
            modelLoad = groupTimings(e.mapNotNull { m -> m.modelLoadMs?.let { (m.chatModelId ?: "unknown") to it } }),
        )
    }

    /** Nearest-rank 90th percentile, so it is always a real measured value. */
    fun timing(values: List<Long>): Timing? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val rank = ceil(0.9 * sorted.size).toInt().coerceIn(1, sorted.size)
        return Timing(sorted.average().roundToInt().toLong(), sorted[rank - 1], sorted.size)
    }
}
