package com.studioeaglestone.freelift.core

import java.util.Calendar
import kotlin.math.max
import kotlin.math.min

enum class ChartMetric(val code: String) {
    WEIGHT("weight"),
    E1RM("e1rm"),
    VOLUME("volume");

    companion object {
        fun fromCode(code: String?): ChartMetric = entries.firstOrNull { it.code == code } ?: WEIGHT
    }
}

enum class ChartRange(val code: String, val days: Int?) {
    FOUR_WEEKS("4w", 28),
    TWELVE_WEEKS("12w", 84),
    ALL("all", null);

    companion object {
        fun fromCode(code: String?): ChartRange = entries.firstOrNull { it.code == code } ?: TWELVE_WEEKS
    }
}

enum class RecordStatus {
    NONE,
    FIRST_RECORD,
    NEW_PR,
}

data class WorkoutSummaryStats(
    val totalSessions: Int,
    val firstSessionAt: Long?,
    val daysSinceStart: Int,
    val totalVolumeKg: Double,
    val weeklyStreak: Int,
    val currentWeekHasWorkout: Boolean,
    val thisWeekSessions: Int,
    val thisWeekTarget: Int,
    val recentFourWeekGoals: Int,
)

data class MonthDayInfo(
    val dateMillis: Long,
    val dayOfMonth: Int,
    val inMonth: Boolean,
    val isToday: Boolean,
    val sessionCount: Int,
    val scheduled: Boolean,
    val inProgress: Boolean,
)

data class ExercisePoint(
    val time: Long,
    val weightKg: Double,
    val e1rmKg: Double?,
    val volumeKg: Double,
    val success: Boolean,
    val isPr: Boolean,
    val sessionId: Long,
) {
    fun valueFor(metric: ChartMetric): Double? = when (metric) {
        ChartMetric.WEIGHT -> weightKg
        ChartMetric.E1RM -> e1rmKg
        ChartMetric.VOLUME -> volumeKg
    }
}

data class ExerciseHistoryItem(
    val sessionId: Long,
    val finishedAt: Long,
    val dayTitle: String,
    val entry: SessionEntry,
    val status: RecordStatus,
)

data class Achievement(
    val id: String,
    val titleKey: String,
    val descriptionKey: String,
    val unlocked: Boolean,
    val progress: Int,
    val target: Int,
)

data class WeeklyReport(
    val thisWeekSessions: Int,
    val lastWeekSessions: Int,
    val thisWeekVolumeKg: Double,
    val lastWeekVolumeKg: Double,
    val thisWeekPrCount: Int,
    val lastWeekPrCount: Int,
    val hasLastWeek: Boolean,
)

/** Pure calculations for history graphs, attendance, PRs and achievements. */
object HistoryStats {

    fun summary(data: AppData, now: Long): WorkoutSummaryStats {
        val todayStart = startOfDay(now)
        val target = data.schedule.weeklyTarget()
        val weekStart = startOfWeek(now)
        val weekEnd = addDays(weekStart, 7)
        val thisWeek = data.history.count { it.finishedAt >= weekStart && it.finishedAt < weekEnd }
        val first = data.history.minByOrNull { it.finishedAt }?.finishedAt
        val days = if (first == null) 0 else daysBetween(startOfDay(first), todayStart) + 1
        val totalVolume = data.history.sumOf { session ->
            session.entries.sumOf { entryVolumeKg(it) }
        }
        val fourWeeks = (0 until 4).count { back ->
            val start = addDays(weekStart, -7 * back)
            val end = addDays(start, 7)
            val count = data.history.count { it.finishedAt >= start && it.finishedAt < end }
            count >= target
        }
        return WorkoutSummaryStats(
            totalSessions = data.history.size,
            firstSessionAt = first,
            daysSinceStart = days.coerceAtLeast(0),
            totalVolumeKg = totalVolume,
            weeklyStreak = weeklyStreak(data, now),
            currentWeekHasWorkout = thisWeek > 0,
            thisWeekSessions = thisWeek,
            thisWeekTarget = target,
            recentFourWeekGoals = fourWeeks,
        )
    }

    fun weeklyStreak(data: AppData, now: Long): Int {
        if (data.history.isEmpty()) return 0
        val weeks = data.history.map { startOfWeek(it.finishedAt) }.toSet()
        val currentWeek = startOfWeek(now)
        var cursor = if (currentWeek in weeks) currentWeek else addDays(currentWeek, -7)
        var streak = 0
        while (cursor in weeks) {
            streak += 1
            cursor = addDays(cursor, -7)
        }
        return streak
    }

    fun monthDays(data: AppData, year: Int, month: Int, now: Long): List<MonthDayInfo> {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthStart = calendar.timeInMillis
        val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        val isoFirst = WorkoutSchedule.isoWeekday(monthStart)
        val leading = isoFirst - 1
        val totalCells = ((leading + daysInMonth + 6) / 7) * 7
        val todayStart = startOfDay(now)
        val doneByDay = data.history.groupingBy { startOfDay(it.finishedAt) }.eachCount()
        val activeStart = data.activeWorkout?.startedAt?.let { startOfDay(it) }
        val schedule = data.schedule
        val weekdays = schedule.normalizedWeekdays

        return (0 until totalCells).map { index ->
            val date = addDays(monthStart, index - leading)
            val cellCal = Calendar.getInstance().apply { timeInMillis = date }
            val inMonth = cellCal.get(Calendar.YEAR) == year && cellCal.get(Calendar.MONTH) == month
            val isToday = date == todayStart
            val scheduled = inMonth && schedule.mode == ScheduleMode.WEEKDAYS &&
                WorkoutSchedule.isoWeekday(date) in weekdays
            MonthDayInfo(
                dateMillis = date,
                dayOfMonth = cellCal.get(Calendar.DAY_OF_MONTH),
                inMonth = inMonth,
                isToday = isToday,
                sessionCount = doneByDay[date] ?: 0,
                scheduled = scheduled,
                inProgress = inMonth && activeStart == date,
            )
        }
    }

    fun sessionsOnDay(data: AppData, dateMillis: Long): List<WorkoutSession> =
        data.history.filter { startOfDay(it.finishedAt) == dateMillis }
            .sortedByDescending { it.finishedAt }

    fun exerciseIds(data: AppData, program: WorkoutProgram?): List<String> {
        val recorded = LinkedHashSet<String>()
        data.history.forEach { session ->
            session.entries.forEach { entry -> recorded += entry.exerciseId }
        }
        if (recorded.isEmpty()) return emptyList()
        val ordered = LinkedHashSet<String>()
        program?.allExercises()?.forEach { exercise ->
            if (exercise.id in recorded) ordered += exercise.id
        }
        recorded.forEach { id -> if (id !in ordered) ordered += id }
        return ordered.toList()
    }

    fun exerciseName(id: String, program: WorkoutProgram?, history: List<WorkoutSession>): String {
        program?.allExercises()?.firstOrNull { it.id == id }?.let { exercise ->
            return exercise.name.ifBlank { exercise.nameKey ?: id }
        }
        Exercises.byId(id)?.let { exercise ->
            return exercise.name.ifBlank { exercise.nameKey ?: id }
        }
        history.forEach { session ->
            session.entries.firstOrNull { it.exerciseId == id }?.let { entry ->
                return entry.exerciseName.ifBlank { entry.exerciseNameKey ?: id }
            }
        }
        return id
    }

    fun points(
        data: AppData,
        exerciseId: String,
        range: ChartRange,
        now: Long,
    ): List<ExercisePoint> {
        val sorted = data.history.sortedBy { it.finishedAt }
        var bestWeight: Double? = null
        val merged = LinkedHashMap<Long, ExercisePoint>()
        for (session in sorted) {
            val entry = session.entries.firstOrNull { it.exerciseId == exerciseId } ?: continue
            val success = isSuccess(entry)
            val status = recordStatus(entry, bestWeight)
            val volume = entryVolumeKg(entry)
            val e1rm = if (success) estimateOneRepMax(entry.weightKg, entry.targetReps) else null
            val day = startOfDay(session.finishedAt)
            val previous = merged[day]
            val point = if (previous == null) {
                ExercisePoint(
                    time = session.finishedAt,
                    weightKg = entry.weightKg,
                    e1rmKg = e1rm,
                    volumeKg = volume,
                    success = success,
                    isPr = status == RecordStatus.NEW_PR,
                    sessionId = session.id,
                )
            } else {
                ExercisePoint(
                    time = session.finishedAt,
                    weightKg = entry.weightKg,
                    e1rmKg = e1rm ?: previous.e1rmKg,
                    volumeKg = previous.volumeKg + volume,
                    success = previous.success || success,
                    isPr = previous.isPr || status == RecordStatus.NEW_PR,
                    sessionId = session.id,
                )
            }
            merged[day] = point
            if (success) {
                bestWeight = max(bestWeight ?: entry.weightKg, entry.weightKg)
            }
        }
        val cutoff = range.days?.let { addDays(startOfDay(now), -(it - 1)) }
        return merged.values
            .filter { point -> cutoff == null || startOfDay(point.time) >= cutoff }
            .sortedBy { it.time }
    }

    fun recordStatus(entry: SessionEntry, priorBestKg: Double?): RecordStatus {
        if (!isSuccess(entry)) return RecordStatus.NONE
        if (priorBestKg == null) return RecordStatus.FIRST_RECORD
        return if (entry.weightKg > priorBestKg) RecordStatus.NEW_PR else RecordStatus.NONE
    }

    fun entryRecordStatus(
        entry: SessionEntry,
        session: WorkoutSession,
        history: List<WorkoutSession>,
    ): RecordStatus {
        val prior = history.filter { it.id != session.id && it.finishedAt <= session.finishedAt }
        var best: Double? = null
        for (other in prior.sortedBy { it.finishedAt }) {
            other.entries.filter { it.exerciseId == entry.exerciseId }.forEach { candidate ->
                if (isSuccess(candidate)) {
                    best = max(best ?: candidate.weightKg, candidate.weightKg)
                }
            }
        }
        return recordStatus(entry, best)
    }

    fun exerciseHistory(
        data: AppData,
        exerciseId: String,
    ): List<ExerciseHistoryItem> {
        var best: Double? = null
        val items = mutableListOf<ExerciseHistoryItem>()
        for (session in data.history.sortedBy { it.finishedAt }) {
            val entry = session.entries.firstOrNull { it.exerciseId == exerciseId } ?: continue
            val status = recordStatus(entry, best)
            items += ExerciseHistoryItem(
                sessionId = session.id,
                finishedAt = session.finishedAt,
                dayTitle = session.dayTitle,
                entry = entry,
                status = status,
            )
            if (isSuccess(entry)) {
                best = max(best ?: entry.weightKg, entry.weightKg)
            }
        }
        return items.asReversed()
    }

    fun weeklyReport(data: AppData, now: Long): WeeklyReport {
        val thisStart = startOfWeek(now)
        val thisEnd = addDays(thisStart, 7)
        val lastStart = addDays(thisStart, -7)
        var best = mutableMapOf<String, Double>()
        var thisPrs = 0
        var lastPrs = 0
        for (session in data.history.sortedBy { it.finishedAt }) {
            val inThisWeek = session.finishedAt >= thisStart && session.finishedAt < thisEnd
            val inLastWeek = session.finishedAt >= lastStart && session.finishedAt < thisStart
            for (entry in session.entries) {
                if (!isSuccess(entry)) continue
                val prior = best[entry.exerciseId]
                if (prior != null && entry.weightKg > prior) {
                    if (inThisWeek) thisPrs += 1
                    if (inLastWeek) lastPrs += 1
                }
                best[entry.exerciseId] = max(prior ?: entry.weightKg, entry.weightKg)
            }
        }
        val thisSessions = data.history.filter { it.finishedAt >= thisStart && it.finishedAt < thisEnd }
        val lastSessions = data.history.filter { it.finishedAt >= lastStart && it.finishedAt < thisStart }
        return WeeklyReport(
            thisWeekSessions = thisSessions.size,
            lastWeekSessions = lastSessions.size,
            thisWeekVolumeKg = thisSessions.sumOf { session -> session.entries.sumOf { entryVolumeKg(it) } },
            lastWeekVolumeKg = lastSessions.sumOf { session -> session.entries.sumOf { entryVolumeKg(it) } },
            thisWeekPrCount = thisPrs,
            lastWeekPrCount = lastPrs,
            hasLastWeek = lastSessions.isNotEmpty(),
        )
    }

    fun totalPrCount(data: AppData): Int {
        var count = 0
        val best = mutableMapOf<String, Double>()
        for (session in data.history.sortedBy { it.finishedAt }) {
            for (entry in session.entries) {
                if (!isSuccess(entry)) continue
                val prior = best[entry.exerciseId]
                if (prior != null && entry.weightKg > prior) count += 1
                best[entry.exerciseId] = max(prior ?: entry.weightKg, entry.weightKg)
            }
        }
        return count
    }

    fun achievements(data: AppData, now: Long): List<Achievement> {
        val sessions = data.history.size
        val streak = weeklyStreak(data, now)
        val prs = totalPrCount(data)
        val volume = data.history.sumOf { session -> session.entries.sumOf { entryVolumeKg(it) } }
        val goalReached = data.goalWeightsKg.any { (id, target) ->
            target > 0.0 && currentWeightKg(data, id) >= target
        }
        return listOf(
            achievement("first_workout", "history.badge_first_workout_title", "history.badge_first_workout_desc", sessions, 1),
            achievement("sessions_10", "history.badge_sessions_10_title", "history.badge_sessions_10_desc", sessions, 10),
            achievement("sessions_25", "history.badge_sessions_25_title", "history.badge_sessions_25_desc", sessions, 25),
            achievement("sessions_50", "history.badge_sessions_50_title", "history.badge_sessions_50_desc", sessions, 50),
            achievement("sessions_100", "history.badge_sessions_100_title", "history.badge_sessions_100_desc", sessions, 100),
            achievement("streak_4", "history.badge_streak_4_title", "history.badge_streak_4_desc", streak, 4),
            achievement("streak_12", "history.badge_streak_12_title", "history.badge_streak_12_desc", streak, 12),
            achievement("pr_first", "history.badge_pr_first_title", "history.badge_pr_first_desc", prs, 1),
            achievement("pr_10", "history.badge_pr_10_title", "history.badge_pr_10_desc", prs, 10),
            achievement("volume_1t", "history.badge_volume_1t_title", "history.badge_volume_1t_desc", if (volume >= 1_000.0) 1 else 0, 1),
            achievement("volume_10t", "history.badge_volume_10t_title", "history.badge_volume_10t_desc", if (volume >= 10_000.0) 1 else 0, 1),
            achievement("goal_reached", "history.badge_goal_title", "history.badge_goal_desc", if (goalReached) 1 else 0, 1),
        )
    }

    fun unlockedAchievementIds(data: AppData, now: Long): Set<String> =
        achievements(data, now).filter { it.unlocked }.map { it.id }.toSet()

    fun currentWeightKg(data: AppData, exerciseId: String): Double {
        data.progress[exerciseId]?.weightKg?.let { return it }
        val latest = data.history
            .sortedByDescending { it.finishedAt }
            .firstNotNullOfOrNull { session -> session.entries.firstOrNull { it.exerciseId == exerciseId }?.weightKg }
        return latest ?: 0.0
    }

    fun entryVolumeKg(entry: SessionEntry): Double =
        entry.weightKg * entry.completedSets * entry.targetReps

    fun sessionVolumeKg(session: WorkoutSession): Double =
        session.entries.sumOf { entryVolumeKg(it) }

    fun isSuccess(entry: SessionEntry): Boolean =
        !entry.failed && entry.targetSets > 0 && entry.completedSets >= entry.targetSets

    fun estimateOneRepMax(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0.0 || reps <= 0) return weightKg
        return weightKg * (1.0 + reps / 30.0)
    }

    private fun achievement(
        id: String,
        titleKey: String,
        descriptionKey: String,
        value: Int,
        target: Int,
    ): Achievement = Achievement(
        id = id,
        titleKey = titleKey,
        descriptionKey = descriptionKey,
        unlocked = value >= target,
        progress = min(value, target),
        target = target,
    )

    private fun startOfDay(time: Long): Long = CycleMath.startOfDayMillis(time)

    private fun startOfWeek(time: Long): Long = CycleMath.startOfWeekMillis(time)

    private fun addDays(startOfDay: Long, days: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = startOfDay
        calendar.add(Calendar.DAY_OF_MONTH, days)
        return CycleMath.startOfDayMillis(calendar.timeInMillis)
    }

    private fun daysBetween(fromDay: Long, toDay: Long): Int {
        if (toDay <= fromDay) return 0
        var count = 0
        var cursor = fromDay
        while (cursor < toDay) {
            cursor = addDays(cursor, 1)
            count += 1
        }
        return count
    }
}
