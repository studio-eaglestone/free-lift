package com.studioeaglestone.freelift.core

import java.util.Calendar
import kotlin.math.min

enum class ChartMetric(val code: String) {
    WEIGHT("weight"),
    E1RM("e1rm"),
    VOLUME("volume"),
    REPS("reps"),
    TIME("time");

    companion object {
        fun fromCode(code: String?): ChartMetric = entries.firstOrNull { it.code == code } ?: WEIGHT
    }
}

enum class ChartRange(val code: String, val days: Int?) {
    FOUR_WEEKS("4w", 28),
    SIX_MONTHS("6m", 183),
    ONE_YEAR("1y", 365),
    ALL("all", null);

    companion object {
        fun fromCode(code: String?): ChartRange = entries.firstOrNull { it.code == code } ?: SIX_MONTHS
    }
}

/** Virtual exercise id for the combined squat + bench press + deadlift total. */
const val BIG3_EXERCISE_ID = "__big3__"

private val BIG3_IDS = listOf("squat", "bench", "deadlift")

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
    /** A past day since the first workout with no session. */
    val rest: Boolean = false,
    /** The day has a session done during a planned recovery week. */
    val recovery: Boolean = false,
)

data class ExercisePoint(
    val time: Long,
    val weightKg: Double,
    val e1rmKg: Double?,
    val volumeKg: Double,
    val success: Boolean,
    val sessionId: Long,
    val totalReps: Int = 0,
    val totalSeconds: Int = 0,
) {
    fun valueFor(metric: ChartMetric): Double? = when (metric) {
        ChartMetric.WEIGHT -> weightKg
        ChartMetric.E1RM -> e1rmKg
        ChartMetric.VOLUME -> volumeKg
        ChartMetric.REPS -> totalReps.toDouble()
        ChartMetric.TIME -> totalSeconds.toDouble()
    }
}

data class ExerciseHistoryItem(
    val sessionId: Long,
    val finishedAt: Long,
    val dayTitle: String,
    val entry: SessionEntry,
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
    val hasLastWeek: Boolean,
)

data class Big3Best(
    val totalKg: Double,
    val time: Long,
)

/** Pure calculations for history graphs, attendance and achievements. */
object HistoryStats {

    fun hasBig3(data: AppData): Boolean {
        val recorded = data.history.flatMap { session -> session.entries }.map { it.exerciseId }.toSet()
        return BIG3_IDS.all { id -> id in recorded }
    }

    fun big3TotalKg(data: AppData): Double? {
        if (!hasBig3(data)) return null
        return BIG3_IDS.sumOf { id -> currentWeightKg(data, id) }
    }

    /** Highest recorded squat + bench press + deadlift total, with the first day it was reached. */
    fun big3Best(data: AppData): Big3Best? = big3Points(data)
        .maxByOrNull { it.weightKg }
        ?.let { point -> Big3Best(totalKg = point.weightKg, time = startOfDay(point.time)) }

    /**
     * Best successful working set for each strength-level lift, taken from all history.
     * Failed sets are ignored and the best set is the one with the highest estimated 1RM.
     */
    fun liftEvidence(data: AppData): Map<String, LiftEvidence> {
        val best = mutableMapOf<String, Pair<LiftEvidence, Double>>()
        for (session in data.history) {
            for (entry in session.entries) {
                if (entry.exerciseId !in LevelCalculator.LIFTS) continue
                if (entry.exerciseType != ExerciseType.WEIGHT_REPS) continue
                if (!isSuccess(entry) || entry.weightKg <= 0.0) continue
                val reps = entry.repsPerSet.maxOrNull() ?: entry.targetReps
                if (reps <= 0) continue
                val evidence = LiftEvidence(entry.weightKg, reps)
                val e1rm = estimateOneRepMax(entry.weightKg, min(reps, LevelCalculator.MAX_REPS_FOR_ESTIMATE))
                val existing = best[entry.exerciseId]
                if (existing == null || e1rm > existing.second) {
                    best[entry.exerciseId] = evidence to e1rm
                }
            }
        }
        return best.mapValues { it.value.first }
    }

    fun summary(data: AppData, now: Long): WorkoutSummaryStats {
        val todayStart = startOfDay(now)
        val target = data.schedule.weeklyTarget()
        val weekStart = startOfWeek(now)
        val weekEnd = addDays(weekStart, 7)
        val thisWeek = data.history.count { it.dayAnchorMillis() >= weekStart && it.dayAnchorMillis() < weekEnd }
        val first = data.history.minByOrNull { it.finishedAt }?.dayAnchorMillis()
        val days = if (first == null) 0 else daysBetween(startOfDay(first), todayStart) + 1
        val totalVolume = data.history.sumOf { session ->
            session.entries.sumOf { entryVolumeKg(it) }
        }
        val fourWeeks = (0 until 4).count { back ->
            val start = addDays(weekStart, -7 * back)
            val end = addDays(start, 7)
            val count = data.history.count { it.dayAnchorMillis() >= start && it.dayAnchorMillis() < end }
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
        val weeks = data.history.map { startOfWeek(it.dayAnchorMillis()) }.toSet()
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
        val doneByDay = data.history.groupingBy { startOfDay(it.dayAnchorMillis()) }.eachCount()
        val recoveryDays = data.history
            .filter { it.recoveryWeek }
            .map { startOfDay(it.dayAnchorMillis()) }
            .toSet()
        val firstSessionDay = data.history.minOfOrNull { startOfDay(it.dayAnchorMillis()) }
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
            val sessionCount = doneByDay[date] ?: 0
            MonthDayInfo(
                dateMillis = date,
                dayOfMonth = cellCal.get(Calendar.DAY_OF_MONTH),
                inMonth = inMonth,
                isToday = isToday,
                sessionCount = sessionCount,
                scheduled = scheduled,
                inProgress = inMonth && activeStart == date,
                rest = inMonth && date < todayStart && sessionCount == 0 && activeStart != date &&
                    firstSessionDay != null && date >= firstSessionDay,
                recovery = inMonth && date in recoveryDays,
            )
        }
    }

    fun sessionsOnDay(data: AppData, dateMillis: Long): List<WorkoutSession> =
        data.history.filter { startOfDay(it.dayAnchorMillis()) == dateMillis }
            .sortedByDescending { it.finishedAt }

    fun exerciseIds(data: AppData, program: WorkoutProgram?): List<String> {
        val recorded = LinkedHashSet<String>()
        data.history.forEach { session ->
            session.entries.forEach { entry -> recorded += entry.exerciseId }
        }
        if (recorded.isEmpty()) return emptyList()
        val ordered = LinkedHashSet<String>()
        if (hasBig3(data)) ordered += BIG3_EXERCISE_ID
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

    fun exerciseType(data: AppData, exerciseId: String, program: WorkoutProgram?): ExerciseType {
        if (exerciseId == BIG3_EXERCISE_ID) return ExerciseType.WEIGHT_REPS
        program?.allExercises()?.firstOrNull { it.id == exerciseId }?.let { return it.type }
        Exercises.byId(exerciseId)?.let { return it.type }
        data.history.forEach { session ->
            session.entries.firstOrNull { it.exerciseId == exerciseId }?.let { return it.exerciseType }
        }
        return ExerciseType.WEIGHT_REPS
    }

    /** Number of points visible on the chart. Long ranges are grouped so the graph stays readable. */
    const val MAX_CHART_POINTS = 36

    fun points(
        data: AppData,
        exerciseId: String,
        range: ChartRange,
        now: Long,
    ): List<ExercisePoint> = downsample(filteredPoints(data, exerciseId, range, now))

    fun isAggregated(
        data: AppData,
        exerciseId: String,
        range: ChartRange,
        now: Long,
    ): Boolean = filteredPoints(data, exerciseId, range, now).size > MAX_CHART_POINTS

    private fun filteredPoints(
        data: AppData,
        exerciseId: String,
        range: ChartRange,
        now: Long,
    ): List<ExercisePoint> {
        val all = if (exerciseId == BIG3_EXERCISE_ID) big3Points(data) else exercisePoints(data, exerciseId)
        val cutoff = range.days?.let { addDays(startOfDay(now), -(it - 1)) }
        return all
            .filter { point -> cutoff == null || startOfDay(point.time) >= cutoff }
            .sortedBy { it.time }
    }

    private fun big3Points(data: AppData): List<ExercisePoint> {
        val weights = mutableMapOf<String, Double>()
        val e1rms = mutableMapOf<String, Double>()
        val byDay = LinkedHashMap<Long, ExercisePoint>()
        for (session in data.history.sortedBy { it.finishedAt }) {
            val entries = session.entries.filter { it.exerciseId in BIG3_IDS && it.exerciseType == ExerciseType.WEIGHT_REPS }
            if (entries.isEmpty()) continue
            for (entry in entries) {
                weights[entry.exerciseId] = entry.weightKg
                val e1rm = estimateOneRepMax(entry.weightKg, bestReps(entry))
                if (isSuccess(entry) || entry.exerciseId !in e1rms) e1rms[entry.exerciseId] = e1rm
            }
            if (!BIG3_IDS.all { it in weights }) continue
            byDay[startOfDay(session.dayAnchorMillis())] = ExercisePoint(
                time = session.dayAnchorMillis(),
                weightKg = BIG3_IDS.sumOf { weights.getValue(it) },
                e1rmKg = BIG3_IDS.sumOf { id -> e1rms[id] ?: weights.getValue(id) },
                volumeKg = entries.sumOf { entryVolumeKg(it) },
                success = entries.all { isSuccess(it) },
                sessionId = session.id,
            )
        }
        return byDay.values.sortedBy { it.time }
    }

    private fun downsample(points: List<ExercisePoint>, maxPoints: Int = MAX_CHART_POINTS): List<ExercisePoint> {
        if (points.size <= maxPoints) return points
        val start = points.first().time
        val end = points.last().time
        if (end <= start) return listOf(points.last())
        val span = end - start + 1
        return points
            .groupBy { point -> (((point.time - start).toDouble() / span) * maxPoints).toInt().coerceIn(0, maxPoints - 1) }
            .toSortedMap()
            .values
            .map { group ->
                val last = group.last()
                ExercisePoint(
                    time = last.time,
                    weightKg = last.weightKg,
                    e1rmKg = last.e1rmKg ?: group.lastOrNull { it.e1rmKg != null }?.e1rmKg,
                    volumeKg = group.sumOf { it.volumeKg },
                    success = last.success,
                    sessionId = last.sessionId,
                    totalReps = group.sumOf { it.totalReps },
                    totalSeconds = group.sumOf { it.totalSeconds },
                )
            }
    }

    private fun exercisePoints(data: AppData, exerciseId: String): List<ExercisePoint> {
        val sorted = data.history.sortedBy { it.finishedAt }
        val merged = LinkedHashMap<Long, ExercisePoint>()
        for (session in sorted) {
            val entry = session.entries.firstOrNull { it.exerciseId == exerciseId } ?: continue
            val success = isSuccess(entry)
            val weighted = entry.exerciseType == ExerciseType.WEIGHT_REPS
            val volume = if (weighted) entryVolumeKg(entry) else 0.0
            val e1rm = if (weighted && success) estimateOneRepMax(entry.weightKg, bestReps(entry)) else null
            val totalCount = totalReps(entry)
            val reps = if (entry.exerciseType == ExerciseType.REPS) totalCount else 0
            val seconds = if (entry.exerciseType == ExerciseType.TIME) totalCount else 0
            val day = startOfDay(session.dayAnchorMillis())
            val previous = merged[day]
            val point = if (previous == null) {
                ExercisePoint(
                    time = session.dayAnchorMillis(),
                    weightKg = entry.weightKg,
                    e1rmKg = e1rm,
                    volumeKg = volume,
                    success = success,
                    sessionId = session.id,
                    totalReps = reps,
                    totalSeconds = seconds,
                )
            } else {
                ExercisePoint(
                    time = session.dayAnchorMillis(),
                    weightKg = entry.weightKg,
                    e1rmKg = e1rm ?: previous.e1rmKg,
                    volumeKg = previous.volumeKg + volume,
                    success = previous.success || success,
                    sessionId = session.id,
                    totalReps = previous.totalReps + reps,
                    totalSeconds = previous.totalSeconds + seconds,
                )
            }
            merged[day] = point
        }
        return merged.values.sortedBy { it.time }
    }

    fun exerciseHistory(
        data: AppData,
        exerciseId: String,
    ): List<ExerciseHistoryItem> = data.history
        .sortedBy { it.finishedAt }
        .mapNotNull { session ->
            val entry = session.entries.firstOrNull { it.exerciseId == exerciseId } ?: return@mapNotNull null
            ExerciseHistoryItem(
                sessionId = session.id,
                finishedAt = session.finishedAt,
                dayTitle = session.dayTitle,
                entry = entry,
            )
        }
        .asReversed()

    fun weeklyReport(data: AppData, now: Long): WeeklyReport {
        val thisStart = startOfWeek(now)
        val thisEnd = addDays(thisStart, 7)
        val lastStart = addDays(thisStart, -7)
        val thisSessions = data.history.filter { it.finishedAt >= thisStart && it.finishedAt < thisEnd }
        val lastSessions = data.history.filter { it.finishedAt >= lastStart && it.finishedAt < thisStart }
        return WeeklyReport(
            thisWeekSessions = thisSessions.size,
            lastWeekSessions = lastSessions.size,
            thisWeekVolumeKg = thisSessions.sumOf { session -> session.entries.sumOf { entryVolumeKg(it) } },
            lastWeekVolumeKg = lastSessions.sumOf { session -> session.entries.sumOf { entryVolumeKg(it) } },
            hasLastWeek = lastSessions.isNotEmpty(),
        )
    }

    fun achievements(data: AppData, now: Long): List<Achievement> {
        val sessions = data.history.size
        val streak = weeklyStreak(data, now)
        val volume = data.history.sumOf { session -> session.entries.sumOf { entryVolumeKg(it) } }
        val goalReached = data.goalWeightsKg.any { (id, target) ->
            target > 0.0 && currentWeightKg(data, id) >= target
        }
        val entries = data.history.flatMap { it.entries }
        val reactiveDeload = if (entries.any { it.deloaded }) 1 else 0
        val plannedDeload = if (data.history.any { it.recoveryWeek }) 1 else 0
        return listOf(
            achievement("first_workout", "history.badge_first_workout_title", "history.badge_first_workout_desc", sessions, 1),
            achievement("sessions_10", "history.badge_sessions_10_title", "history.badge_sessions_10_desc", sessions, 10),
            achievement("sessions_25", "history.badge_sessions_25_title", "history.badge_sessions_25_desc", sessions, 25),
            achievement("sessions_50", "history.badge_sessions_50_title", "history.badge_sessions_50_desc", sessions, 50),
            achievement("sessions_100", "history.badge_sessions_100_title", "history.badge_sessions_100_desc", sessions, 100),
            achievement("streak_4", "history.badge_streak_4_title", "history.badge_streak_4_desc", streak, 4),
            achievement("streak_12", "history.badge_streak_12_title", "history.badge_streak_12_desc", streak, 12),
            achievement("volume_1t", "history.badge_volume_1t_title", "history.badge_volume_1t_desc", if (volume >= 1_000.0) 1 else 0, 1),
            achievement("volume_10t", "history.badge_volume_10t_title", "history.badge_volume_10t_desc", if (volume >= 10_000.0) 1 else 0, 1),
            achievement("goal_reached", "history.badge_goal_title", "history.badge_goal_desc", if (goalReached) 1 else 0, 1),
            achievement("first_reactive_deload", "history.badge_first_reactive_deload_title", "history.badge_first_reactive_deload_desc", reactiveDeload, 1),
            achievement("first_planned_deload", "history.badge_first_planned_deload_title", "history.badge_first_planned_deload_desc", plannedDeload, 1),
            achievement("stage_intermediate", "history.badge_stage_intermediate_title", "history.badge_stage_intermediate_desc", data.highestStage.rank, RoadmapStage.INTERMEDIATE.rank),
            achievement("stage_advanced", "history.badge_stage_advanced_title", "history.badge_stage_advanced_desc", data.highestStage.rank, RoadmapStage.ADVANCED.rank),
        )
    }

    fun unlockedAchievementIds(data: AppData, now: Long): Set<String> =
        achievements(data, now).filter { it.unlocked }.map { it.id }.toSet()

    fun currentWeightKg(data: AppData, exerciseId: String): Double {
        if (exerciseId == BIG3_EXERCISE_ID) return big3TotalKg(data) ?: 0.0
        data.progress[exerciseId]?.weightKg?.let { return it }
        val latest = data.history
            .sortedByDescending { it.finishedAt }
            .firstNotNullOfOrNull { session -> session.entries.firstOrNull { it.exerciseId == exerciseId }?.weightKg }
        return latest ?: 0.0
    }

    /** Actual reps or seconds for each completed set, falling back to target reps for old data. */
    fun repsPerSet(entry: SessionEntry): List<Int> {
        val count = entry.completedSets.coerceAtLeast(0)
        if (count == 0) return emptyList()
        return List(count) { index -> entry.repsPerSet.getOrNull(index) ?: entry.targetReps }
    }

    fun totalReps(entry: SessionEntry): Int = repsPerSet(entry).sum()

    fun bestReps(entry: SessionEntry): Int = repsPerSet(entry).maxOrNull() ?: entry.targetReps

    /** True when recorded sets differ from the plan, or extra sets were added. */
    fun hasCustomReps(entry: SessionEntry): Boolean {
        if (entry.completedSets <= 0) return false
        if (entry.extraSets > 0) return true
        val reps = repsPerSet(entry)
        return reps.any { it != entry.targetReps } ||
            (entry.repsPerSet.isNotEmpty() && entry.repsPerSet.size != entry.completedSets)
    }

    fun entryVolumeKg(entry: SessionEntry): Double =
        entry.weightKg * totalReps(entry)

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
