package com.studioeaglestone.freelift.core

enum class WeekDayStatus {
    DONE,
    FAILED,
    OVER,
    IN_PROGRESS,
    PLANNED,
    MISSED,
    REST,
}

data class WeekSummaryDay(
    val dateMillis: Long,
    val weekdayIndex: Int,
    val dayOfMonth: Int,
    val isToday: Boolean,
    val status: WeekDayStatus,
    val dayTitle: String?,
)

data class WeekSummary(
    val days: List<WeekSummaryDay>,
    val done: Int,
    val target: Int,
)

/** Summarizes Monday to Sunday of the current week with each day's workout status. */
object WeeklySummary {

    fun build(
        data: AppData,
        program: WorkoutProgram,
        nextDate: Long,
        now: Long,
    ): WeekSummary {
        val calendarDays = CycleMath.weekDays(data, now)
        val sessionsByDay = data.history.groupBy { CycleMath.startOfDayMillis(it.dayAnchorMillis()) }
        val activeDay = data.activeWorkout?.startedAt?.let { CycleMath.startOfDayMillis(it) }
        val nextDay = CycleMath.startOfDayMillis(nextDate)
        val today = CycleMath.startOfDayMillis(now)
        val schedule = data.schedule
        val weekEnd = calendarDays.last().dateMillis
        val intervalDays = schedule.normalizedIntervalDays
        val intervalPlanned = buildSet {
            if (schedule.mode == ScheduleMode.INTERVAL) {
                var cursor = nextDay
                while (cursor <= weekEnd) {
                    add(cursor)
                    cursor = addDays(cursor, intervalDays)
                }
            }
        }

        val days = calendarDays.mapIndexed { index, day ->
            val date = CycleMath.startOfDayMillis(day.dateMillis)
            val sessions = sessionsByDay[date].orEmpty()
            val sessionStatus = when {
                sessions.isEmpty() -> null
                sessions.any { isFailed(it) } -> WeekDayStatus.FAILED
                sessions.any { isOver(it) } -> WeekDayStatus.OVER
                else -> WeekDayStatus.DONE
            }
            val planned = when (schedule.mode) {
                ScheduleMode.WEEKDAYS -> (index + 1) in schedule.normalizedWeekdays
                ScheduleMode.INTERVAL -> date in intervalPlanned
            }
            val status = sessionStatus ?: when {
                date == activeDay -> WeekDayStatus.IN_PROGRESS
                planned && date < today -> WeekDayStatus.MISSED
                planned -> WeekDayStatus.PLANNED
                else -> WeekDayStatus.REST
            }
            val title = sessions.maxByOrNull { it.finishedAt }?.dayTitle
                ?: if (date == nextDay) program.dayTitle(program.normalizedDayIndex(data.nextDayIndex)) else null
            WeekSummaryDay(
                dateMillis = date,
                weekdayIndex = index,
                dayOfMonth = day.dayOfMonth,
                isToday = day.isToday,
                status = status,
                dayTitle = title.takeIf { it?.isNotBlank() == true },
            )
        }
        val done = days.count {
            it.status == WeekDayStatus.DONE ||
                it.status == WeekDayStatus.FAILED ||
                it.status == WeekDayStatus.OVER
        }
        val target = days.count {
            it.status != WeekDayStatus.REST
        }
        return WeekSummary(days = days, done = done, target = target)
    }

    private fun addDays(day: Long, days: Int): Long =
        java.util.Calendar.getInstance().apply {
            timeInMillis = day
            add(java.util.Calendar.DAY_OF_MONTH, days)
        }.timeInMillis

    private fun isFailed(session: WorkoutSession): Boolean =
        session.entries.any { it.failed || it.completedSets < it.targetSets }

    private fun isOver(session: WorkoutSession): Boolean =
        session.entries.any { entry ->
            entry.extraSets > 0 || entry.repsPerSet.any { it > entry.targetReps }
        }
}
