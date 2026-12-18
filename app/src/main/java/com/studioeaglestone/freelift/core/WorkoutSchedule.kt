package com.studioeaglestone.freelift.core

import java.util.Calendar

/** Suggests the next workout date: at least one rest day, preferring Mon/Wed/Fri. */
object WorkoutSchedule {
    private val WORKOUT_DAYS = setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY)

    fun nextDate(data: AppData, now: Long): Long {
        val today = CycleMath.startOfDayMillis(now)
        val last = data.history.maxByOrNull { it.finishedAt }?.finishedAt ?: return today
        val lastDay = CycleMath.startOfDayMillis(last)
        var candidate = addDays(lastDay, 2)
        var attempts = 0
        while (dayOfWeek(candidate) !in WORKOUT_DAYS && attempts < 7) {
            candidate = addDays(candidate, 1)
            attempts += 1
        }
        return if (candidate <= today) today else candidate
    }

    /** Full rest days between the latest finished workout and [nextDate]. */
    fun restDaysAfterLast(data: AppData, nextDate: Long): Int {
        val last = data.history.maxByOrNull { it.finishedAt }?.finishedAt ?: return 0
        val lastDay = CycleMath.startOfDayMillis(last)
        val nextDay = CycleMath.startOfDayMillis(nextDate)
        if (nextDay <= lastDay) return 0
        var days = 0
        var cursor = lastDay
        while (cursor < nextDay) {
            cursor = addDays(cursor, 1)
            days += 1
        }
        return (days - 1).coerceAtLeast(0)
    }

    private fun dayOfWeek(time: Long): Int =
        Calendar.getInstance().apply { timeInMillis = time }.get(Calendar.DAY_OF_WEEK)

    private fun addDays(startOfDay: Long, days: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = startOfDay
        calendar.add(Calendar.DAY_OF_MONTH, days)
        return CycleMath.startOfDayMillis(calendar.timeInMillis)
    }
}
