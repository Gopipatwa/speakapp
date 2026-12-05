package com.speakpractice.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class StreakCalculatorTest {
    @Test fun firstPracticeStartsAtOne() = assertEquals(1, StreakCalculator.next(0, -1, 100))

    @Test fun sameDayKeepsStreak() = assertEquals(3, StreakCalculator.next(3, 100, 100))

    @Test fun nextDayGrows() = assertEquals(4, StreakCalculator.next(3, 99, 100))

    @Test fun gapRestarts() = assertEquals(1, StreakCalculator.next(9, 90, 100))

    @Test fun shownStreakBreaksAfterMissedDay() = assertEquals(0, StreakCalculator.current(5, 97, 100))
}
