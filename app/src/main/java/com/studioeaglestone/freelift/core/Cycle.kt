package com.studioeaglestone.freelift.core

import java.util.Calendar
import kotlin.math.ceil

data class WeekDayInfo(
    val dateMillis: Long,
    val dayOfMonth: Int,
    val dayIndex: Int,
    val isToday: Boolean,
    val done: Boolean,
    val inProgress: Boolean,
)

data class CycleProgress(
    val completedSessions: Int,
    val targetSessions: Int,
    val remainingSessions: Int,
    val remainingDays: Int,
    val percent: Int,
    val thisWeekCompleted: Int,
    val targetThisWeek: Int,
    val startedAt: Long,
) {
    val completedAll: Boolean get() = completedSessions >= targetSessions
}

/** Pure calculations for the 12-week starter block and the current week strip. */
object CycleMath {
    const val TARGET_SESSIONS = 36
    const val WEEKS = 12
    const val SESSIONS_PER_WEEK = 3

    fun newCycle(
        startedAt: Long,
        startDay: ProgramDay,
        startWeightsKg: Map<String, Double>,
    ): ProgramCycle = ProgramCycle(
        startedAt = startedAt,
        startDay = startDay,
        startWeightsKg = startWeightsKg,
        targetSessions = TARGET_SESSIONS,
    )

    fun progress(data: AppData, now: Long): CycleProgress {
        val cycle = data.cycle
        val target = cycle?.targetSessions ?: TARGET_SESSIONS
        val sessions = if (cycle == null) {
            emptyList()
        } else {
            data.history.filter { it.finishedAt >= cycle.startedAt }
        }
        val completed = sessions.size.coerceAtMost(target)
        val remaining = (target - completed).coerceAtLeast(0)
        val weekStart = startOfWeekMillis(now)
        val weekEnd = nextWeekStartMillis(weekStart)
        val thisWeek = data.history.count { it.dayAnchorMillis() >= weekStart && it.dayAnchorMillis() < weekEnd }
        val weeklyTarget = data.schedule.weeklyTarget()
        return CycleProgress(
            completedSessions = completed,
            targetSessions = target,
            remainingSessions = remaining,
            remainingDays = remainingDays(remaining, weeklyTarget),
            percent = if (target == 0) 0 else completed * 100 / target,
            thisWeekCompleted = thisWeek,
            targetThisWeek = weeklyTarget,
            startedAt = cycle?.startedAt ?: now,
        )
    }

    fun remainingDays(remainingSessions: Int, sessionsPerWeek: Int = SESSIONS_PER_WEEK): Int =
        if (remainingSessions <= 0) 0 else ceil(remainingSessions * 7.0 / sessionsPerWeek.coerceAtLeast(1)).toInt()

    fun plannedSessions(exerciseId: String, targetSessions: Int = TARGET_SESSIONS): Int =
        if (exerciseId == Exercises.Squat.id) targetSessions else targetSessions / 2

    fun goalWeightKg(cycle: ProgramCycle, exercise: Exercise, unit: WeightUnit): Double {
        val startKg = cycle.startWeightsKg[exercise.id] ?: exercise.defaultWeightKg
        val planned = plannedSessions(exercise.id, cycle.targetSessions)
        return WeightMath.roundToIncrement(startKg + planned * WeightMath.incrementKg(unit), unit)
    }

    fun startWeightsKg(data: AppData): Map<String, Double> =
        Exercises.all.associate { exercise -> exercise.id to data.weightFor(exercise) }

    /** Creates a cycle for existing users who have records but no stored cycle yet. */
    fun ensureCycle(data: AppData, now: Long): AppData {
        if (data.cycle != null) return data
        val hasUser = data.onboardingDone || data.profile != null || data.history.isNotEmpty() || data.activeWorkout != null
        if (!hasUser) return data
        val oldest = data.history.minByOrNull { it.finishedAt }
        val startedAt = oldest?.dayAnchorMillis() ?: now
        val startDayIndex = oldest?.dayIndex ?: data.nextDayIndex
        val startDay = if (startDayIndex % 2 == 0) ProgramDay.A else ProgramDay.B
        val startWeights = if (oldest != null) {
            Exercises.all.associate { exercise ->
                val firstWeight = oldest.entries.firstOrNull { it.exerciseId == exercise.id }?.weightKg
                exercise.id to (firstWeight ?: data.weightFor(exercise))
            }
        } else {
            startWeightsKg(data)
        }
        return data.copy(cycle = newCycle(startedAt, startDay, startWeights))
    }

    /** Seven days from Monday to Sunday for the week that contains [now]. */
    fun weekDays(data: AppData, now: Long): List<WeekDayInfo> {
        val weekStart = startOfWeekMillis(now)
        val todayStart = startOfDayMillis(now)
        val doneDays = data.history
            .map { startOfDayMillis(it.dayAnchorMillis()) }
            .toSet()
        val activeStart = data.activeWorkout?.startedAt?.let { startOfDayMillis(it) }
        return (0 until 7).map { index ->
            val date = addDaysMillis(weekStart, index)
            WeekDayInfo(
                dateMillis = date,
                dayOfMonth = Calendar.getInstance().apply { timeInMillis = date }.get(Calendar.DAY_OF_MONTH),
                dayIndex = index,
                isToday = date == todayStart,
                done = date in doneDays,
                inProgress = date == activeStart,
            )
        }
    }

    fun startOfDayMillis(time: Long): Long = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Days after today until the end of the current Monday-Sunday week. Sunday returns 0. */
    fun daysLeftInWeek(now: Long): Int {
        val calendar = Calendar.getInstance().apply { timeInMillis = now }
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val isoIndex = (dayOfWeek + 5) % 7
        return 6 - isoIndex
    }

    fun startOfWeekMillis(time: Long): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = startOfDayMillis(time)
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = (dayOfWeek + 5) % 7
        calendar.add(Calendar.DAY_OF_MONTH, -daysFromMonday)
        return calendar.timeInMillis
    }

    private fun nextWeekStartMillis(weekStart: Long): Long = addDaysMillis(weekStart, 7)

    private fun addDaysMillis(startOfDay: Long, days: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = startOfDay
        calendar.add(Calendar.DAY_OF_MONTH, days)
        return startOfDayMillis(calendar.timeInMillis)
    }
}
