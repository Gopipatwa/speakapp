package com.speakpractice.feature.stats

import com.speakpractice.core.model.EngineMetrics
import com.speakpractice.core.model.PracticeMode
import com.speakpractice.core.model.SessionRecord
import com.speakpractice.core.model.TurnStats
import com.speakpractice.core.model.Utterance
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsCalculatorTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 5)

    private fun at(date: LocalDate, hour: Int = 19): Long = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun session(
        date: LocalDate,
        text: String = "I would like a masala chai please",
        speakingMs: Long = 3_000,
        minutes: Int = 3,
        mode: PracticeMode = PracticeMode.SCRIPTED,
        turns: TurnStats = TurnStats(),
        engine: EngineMetrics = EngineMetrics(),
        category: String? = "food",
    ) = SessionRecord(
        mode = mode,
        title = "t",
        scenarioId = "s1",
        category = category,
        utterances = listOf(Utterance(text, speakingMs)),
        startedAtMs = at(date),
        endedAtMs = at(date) + minutes * 60_000L,
        turns = turns,
        engine = engine,
    )

    @Test
    fun emptyHistoryHasNoTrends() {
        val s = StatsCalculator.compute(emptyList(), today, zone)
        assertEquals(0, s.sessions)
        assertEquals(0, s.currentStreak)
        assertNull(s.averageWpm)
        assertNull(s.understanding)
        assertEquals(7, s.week.size)
        assertEquals(true, s.engine.isEmpty)
    }

    @Test
    fun streaksCountConsecutiveDays() {
        val days = listOf(0L, 1, 2, 5, 6, 7, 8).map { today.minusDays(it) }.toSet()
        assertEquals(3, StatsCalculator.currentStreak(days, today))
        assertEquals(4, StatsCalculator.bestStreak(days))
    }

    @Test
    fun streakSurvivesUntilTodayIsPractised() {
        val days = setOf(today.minusDays(1), today.minusDays(2))
        assertEquals(2, StatsCalculator.currentStreak(days, today))
        assertEquals(0, StatsCalculator.currentStreak(setOf(today.minusDays(2)), today))
    }

    @Test
    fun paceIsWordsPerSpeakingMinute() {
        // 7 words in 3 seconds = 140 wpm
        val s = StatsCalculator.compute(listOf(session(today)), today, zone)
        assertEquals(140, s.averageWpm)
        assertEquals(1, s.pace.size)
        assertEquals(7, s.totalWords)
    }

    @Test
    fun tooLittleSpeechIsLeftOutOfTrends() {
        val s = StatsCalculator.compute(listOf(session(today, text = "yes", speakingMs = 500)), today, zone)
        assertEquals(1, s.sessions)
        assertEquals(0, s.pace.size)
        assertNull(s.averageWpm)
    }

    @Test
    fun weekBucketsMinutesByDay() {
        val history = listOf(session(today, minutes = 4), session(today, minutes = 2), session(today.minusDays(3), minutes = 5))
        val s = StatsCalculator.compute(history, today, zone)
        assertEquals(today, s.week.last().date)
        assertEquals(6f, s.week.last().minutes, 0.01f)
        assertEquals(5f, s.week[3].minutes, 0.01f)
        assertEquals(0f, s.week[0].minutes, 0.01f)
    }

    @Test
    fun fillersAreCountedPer100Words() {
        // 10 words, 2 fillers ("um", "like")
        val s = StatsCalculator.compute(listOf(session(today, text = "um I would like to book a table for two")), today, zone)
        assertEquals(20f, s.averageFillersPer100!!, 0.01f)
        assertEquals(listOf("um" to 1, "like" to 1).toSet(), s.topFillers.toSet())
    }

    @Test
    fun firstTryRateCombinesScriptedSessions() {
        val history = listOf(
            session(today, turns = TurnStats(firstTry = 3, afterRetry = 1, completed = true)),
            session(today, turns = TurnStats(firstTry = 3, movedOn = 1, skipped = 2, hintsShown = 2, completed = false)),
            session(today, mode = PracticeMode.LIVE, category = null),
        )
        val u = StatsCalculator.compute(history, today, zone).understanding!!
        assertEquals(60, u.firstTryPercent) // 6 of 10 turns
        assertEquals(1, u.scenariosCompleted)
        assertEquals(1, u.distinctScenarios)
        assertEquals(2, u.hintsShown)
    }

    @Test
    fun paceChangeComparesLastFiveWithFiveBefore() {
        val slow = (1..5).map { session(today.minusDays(it + 5L), speakingMs = 4_200) } // 100 wpm
        val fast = (1..5).map { session(today.minusDays(it.toLong()), speakingMs = 3_000) } // 140 wpm
        assertEquals(40, StatsCalculator.compute(slow + fast, today, zone).paceChange)
    }

    @Test
    fun timingUsesNearestRankP90() {
        val t = StatsCalculator.timing((1..10).map { it * 100L })!!
        assertEquals(550, t.averageMs)
        assertEquals(900, t.p90Ms)
        assertEquals(10, t.count)
    }

    @Test
    fun engineTimingsGroupByEngine() {
        val history = listOf(
            session(today, engine = EngineMetrics(sttEngine = "Moonshine", sttLatencyMs = listOf(200, 400))),
            session(
                today,
                engine = EngineMetrics(
                    sttEngine = "Whisper",
                    sttLatencyMs = listOf(900),
                    chatModelId = "qwen",
                    wordsPerSecond = listOf(6f, 8f),
                    modelLoadMs = 3000,
                ),
            ),
        )
        val e = StatsCalculator.compute(history, today, zone).engine
        assertEquals(300, e.stt.getValue("Moonshine").averageMs)
        assertEquals(900, e.stt.getValue("Whisper").averageMs)
        assertEquals(7f, e.wordsPerSecond.getValue("qwen"), 0.01f)
        assertEquals(3000, e.modelLoad.getValue("qwen").averageMs)
    }
}
