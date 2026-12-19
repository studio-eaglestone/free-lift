package com.studioeaglestone.freelift.core

/** Pure reminder timing math. Reminder offset is minutes from local midnight. */
object ReminderSchedule {

    fun nextTriggerMillis(
        data: AppData,
        now: Long,
        minuteOfDay: Int,
    ): Long {
        val safeMinute = minuteOfDay.coerceIn(0, 23 * 60 + 59)
        val todayStart = CycleMath.startOfDayMillis(now)
        val timeToday = todayStart + safeMinute * 60_000L
        val doneToday = data.history.any { CycleMath.startOfDayMillis(it.dayAnchorMillis()) == todayStart }
        val activeToday = data.activeWorkout?.let { CycleMath.startOfDayMillis(it.startedAt) == todayStart } == true
        val planned = CycleMath.startOfDayMillis(WorkoutSchedule.nextDate(data, now))

        if (planned <= todayStart) {
            val schedule = data.schedule
            val todayIsPlanned = when (schedule.mode) {
                ScheduleMode.WEEKDAYS -> WorkoutSchedule.isoWeekday(todayStart) in schedule.normalizedWeekdays
                ScheduleMode.INTERVAL -> true
            }
            if (todayIsPlanned && timeToday > now && !doneToday && !activeToday) return timeToday
            val nextDay = WorkoutSchedule.nextDateAfterDay(data, todayStart)
            return nextDay + safeMinute * 60_000L
        }
        return planned + safeMinute * 60_000L
    }
}
