package com.studioeaglestone.freelift.core

import java.util.Calendar
import kotlin.math.roundToInt

enum class ScheduleMode(val code: String) {
    WEEKDAYS("weekdays"),
    INTERVAL("interval");

    companion object {
        fun fromCode(code: String?): ScheduleMode =
            entries.firstOrNull { it.code == code } ?: WEEKDAYS
    }
}

/**
 * How often the user trains. Weekdays use ISO numbers: Monday = 1 ... Sunday = 7.
 * Interval means calendar days from one workout to the next (2 = every other day).
 */
data class WorkoutScheduleSettings(
    val mode: ScheduleMode = ScheduleMode.WEEKDAYS,
    val weekdays: Set<Int> = DEFAULT_WEEKDAYS,
    val intervalDays: Int = 2,
) {
    val normalizedWeekdays: Set<Int>
        get() = weekdays.filter { it in 1..7 }.toSet().ifEmpty { DEFAULT_WEEKDAYS }

    val normalizedIntervalDays: Int
        get() = intervalDays.coerceIn(1, 7)

    fun weeklyTarget(): Int = when (mode) {
        ScheduleMode.WEEKDAYS -> normalizedWeekdays.size
        ScheduleMode.INTERVAL -> (7.0 / normalizedIntervalDays).roundToInt().coerceIn(1, 7)
    }

    companion object {
        const val MONDAY = 1
        const val TUESDAY = 2
        const val WEDNESDAY = 3
        const val THURSDAY = 4
        const val FRIDAY = 5
        const val SATURDAY = 6
        const val SUNDAY = 7
        val DEFAULT_WEEKDAYS: Set<Int> = setOf(MONDAY, WEDNESDAY, FRIDAY)
    }
}

/** Suggests the next workout date from the user's schedule. */
object WorkoutSchedule {

    fun nextDate(data: AppData, now: Long): Long {
        val today = CycleMath.startOfDayMillis(now)
        val lastSession = data.history.maxByOrNull { it.finishedAt } ?: return today
        val lastDay = CycleMath.startOfDayMillis(lastSession.dayAnchorMillis())
        val schedule = data.schedule

        return when (schedule.mode) {
            ScheduleMode.INTERVAL -> {
                val candidate = addDays(lastDay, schedule.normalizedIntervalDays)
                if (candidate > today) candidate else today
            }

            ScheduleMode.WEEKDAYS -> {
                val weekdays = schedule.normalizedWeekdays
                var candidate = addDays(lastDay, 1)
                var attempts = 0
                while (isoWeekday(candidate) !in weekdays && attempts < 14) {
                    candidate = addDays(candidate, 1)
                    attempts += 1
                }
                when {
                    candidate > today -> candidate
                    isoWeekday(today) in weekdays -> today
                    else -> {
                        var next = addDays(today, 1)
                        var tries = 0
                        while (isoWeekday(next) !in weekdays && tries < 7) {
                            next = addDays(next, 1)
                            tries += 1
                        }
                        next
                    }
                }
            }
        }
    }

    /** First planned workout day strictly after [dayMillis]; used for reminders. */
    fun nextDateAfterDay(data: AppData, dayMillis: Long): Long {
        val day = CycleMath.startOfDayMillis(dayMillis)
        val schedule = data.schedule
        return when (schedule.mode) {
            ScheduleMode.WEEKDAYS -> {
                val weekdays = schedule.normalizedWeekdays
                var next = addDays(day, 1)
                var tries = 0
                while (isoWeekday(next) !in weekdays && tries < 7) {
                    next = addDays(next, 1)
                    tries += 1
                }
                next
            }

            ScheduleMode.INTERVAL -> {
                val last = data.history.maxByOrNull { it.finishedAt }?.dayAnchorMillis()
                val candidate = if (last == null) {
                    addDays(day, 1)
                } else {
                    addDays(CycleMath.startOfDayMillis(last), schedule.normalizedIntervalDays)
                }
                maxOf(candidate, addDays(day, 1))
            }
        }
    }

    /** Full rest days between the latest finished workout and [nextDate]. */
    fun restDaysAfterLast(data: AppData, nextDate: Long): Int {
        val last = data.history.maxByOrNull { it.finishedAt }?.dayAnchorMillis() ?: return 0
        val lastDay = CycleMath.startOfDayMillis(last)
        val nextDay = CycleMath.startOfDayMillis(nextDate)
        if (nextDay <= lastDay) return 0
        return (daysUntil(lastDay, nextDay) - 1).coerceAtLeast(0)
    }

    /** Calendar days from [fromDay] to [toDay]. */
    fun daysUntil(fromDay: Long, toDay: Long): Int {
        val start = CycleMath.startOfDayMillis(fromDay)
        val end = CycleMath.startOfDayMillis(toDay)
        if (end <= start) return 0
        var days = 0
        var cursor = start
        while (cursor < end) {
            cursor = addDays(cursor, 1)
            days += 1
        }
        return days
    }

    fun isoWeekday(time: Long): Int {
        val calendarDay = Calendar.getInstance().apply { timeInMillis = time }.get(Calendar.DAY_OF_WEEK)
        return if (calendarDay == Calendar.SUNDAY) 7 else calendarDay - 1
    }

    private fun addDays(startOfDay: Long, days: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = startOfDay
        calendar.add(Calendar.DAY_OF_MONTH, days)
        return CycleMath.startOfDayMillis(calendar.timeInMillis)
    }
}
