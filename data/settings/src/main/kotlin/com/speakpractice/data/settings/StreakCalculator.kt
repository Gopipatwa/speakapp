package com.speakpractice.data.settings

object StreakCalculator {
    /** Same day keeps the streak, the next day grows it, a gap restarts it at 1. */
    fun next(streak: Int, lastDay: Long, today: Long): Int = when {
        lastDay == today -> maxOf(streak, 1)
        lastDay == today - 1 -> streak + 1
        else -> 1
    }

    /** The streak to show today: it is broken if the last practice was before yesterday. */
    fun current(streak: Int, lastDay: Long, today: Long): Int = if (lastDay >= today - 1) streak else 0
}
