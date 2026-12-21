package com.studioeaglestone.freelift.core

/** Display outcome for a finished exercise. Progression still uses the stored failed flag. */
enum class WorkoutOutcome {
    MET_PLAN,
    ABOVE_PLAN,
    MISSED_REPS,
    INCOMPLETE,
    MARKED_FAILED,
}

/** Derived outcome and bonus for one exercise in a finished session. */
data class EntryOutcome(
    val outcome: WorkoutOutcome,
    val plannedValue: Int,
    val actualValue: Int,
    val completedExtraSets: Int,
    val bonusValue: Int,
    val bonusVolumeKg: Double,
)

/** Derived bonus for a finished session. Only clean sessions can earn a bonus. */
data class SessionBonus(
    val outcome: WorkoutOutcome?,
    val bonusReps: Int,
    val bonusSeconds: Int,
    val bonusVolumeKg: Double,
    val extraSets: Int,
) {
    val hasBonus: Boolean get() = outcome == WorkoutOutcome.ABOVE_PLAN
}

/** Derived information for the workout tab. Pure functions over stored state. */
object WorkoutInsights {

    data class SetProgress(
        val done: Int,
        val total: Int,
    )

    /** One side of the rest panel's "next" line. */
    sealed interface RestTarget {
        data class Warmup(
            val setNumber: Int,
            val totalSets: Int,
            val weightKg: Double,
            val reps: Int,
        ) : RestTarget

        data class WorkingSet(
            val exercise: Exercise,
            val setNumber: Int,
            val totalSets: Int,
            val weightKg: Double?,
            val targetValue: Int,
        ) : RestTarget

        data class NextExercise(
            val exercise: Exercise,
            val weightKg: Double?,
            val targetValue: Int,
        ) : RestTarget
    }

    data class SummaryStats(
        val minutes: Long,
        val volumeKg: Double,
        val sets: Int,
    )

    /**
     * Latest finished normal (non-deload) result for [exerciseId]. Returns null when the entry is
     * missing or malformed.
     */
    fun lastNormalEntry(history: List<WorkoutSession>, exerciseId: String): SessionEntry? {
        if (exerciseId.isBlank()) return null
        return history
            .asSequence()
            .filter { session -> !session.recoveryWeek && session.finishedAt > 0L }
            .sortedByDescending { session -> session.finishedAt }
            .mapNotNull { session -> session.entries.firstOrNull { it.exerciseId == exerciseId } }
            .firstOrNull { entry -> isValidEntry(entry) }
    }

    private fun isValidEntry(entry: SessionEntry): Boolean {
        if (entry.targetSets <= 0 || entry.completedSets < 0 || entry.extraSets < 0) {
            return false
        }
        if (entry.completedSets > entry.targetSets + entry.extraSets) return false
        if (entry.targetReps <= 0) return false
        return when (entry.exerciseType) {
            ExerciseType.WEIGHT_REPS -> entry.weightKg.isFinite() && entry.weightKg > 0.0
            ExerciseType.REPS, ExerciseType.TIME -> true
        }
    }

    fun setProgress(exercises: List<Exercise>, active: ActiveWorkout): SetProgress {
        val total = exercises.sumOf { exercise -> active.totalSets(exercise).coerceAtLeast(0) }
        val done = exercises.sumOf { exercise ->
            (active.completedSets[exercise.id] ?: 0).coerceIn(0, active.totalSets(exercise).coerceAtLeast(0))
        }
        return SetProgress(done = done, total = total)
    }

    fun hasRemainingSets(exercises: List<Exercise>, active: ActiveWorkout): Boolean =
        exercises.any { exercise ->
            (active.completedSets[exercise.id] ?: 0) < active.totalSets(exercise)
        }

    /**
     * The next action shown while resting. Returns null when every working set is complete.
     * The state itself is enough to restore the line after an app restart.
     */
    fun nextRestTarget(
        exercises: List<Exercise>,
        active: ActiveWorkout,
        warmupEnabled: Boolean,
        unit: WeightUnit,
        weightFor: (Exercise) -> Double,
        targetFor: (Exercise) -> Int,
        barWeightKg: Double = WeightMath.barKg(unit),
    ): RestTarget? {
        val index = exercises.indexOfFirst { exercise ->
            (active.completedSets[exercise.id] ?: 0) < active.totalSets(exercise)
        }
        if (index < 0) return null
        val exercise = exercises[index]
        val doneSets = (active.completedSets[exercise.id] ?: 0).coerceAtLeast(0)
        val totalSets = active.totalSets(exercise)
        val weightKg = weightFor(exercise).takeIf { exercise.type == ExerciseType.WEIGHT_REPS }
        val targetValue = targetFor(exercise)

        if (doneSets > 0) {
            return RestTarget.WorkingSet(
                exercise = exercise,
                setNumber = doneSets + 1,
                totalSets = totalSets,
                weightKg = weightKg,
                targetValue = targetValue,
            )
        }

        if (exercise.type == ExerciseType.WEIGHT_REPS && warmupEnabled) {
            val workingWeight = weightFor(exercise)
            val warmups = WarmupCalculator.calculate(
                workingWeight,
                unit,
                exercise.id,
                barWeightKg = barWeightKg,
            )
            val doneWarmups = (active.completedWarmupSets[exercise.id] ?: 0).coerceAtLeast(0)
            if (doneWarmups > 0) {
                if (doneWarmups < warmups.size) {
                    val next = warmups[doneWarmups]
                    return RestTarget.Warmup(
                        setNumber = doneWarmups + 1,
                        totalSets = warmups.size,
                        weightKg = next.weightKg,
                        reps = next.reps,
                    )
                }
                return RestTarget.WorkingSet(
                    exercise = exercise,
                    setNumber = 1,
                    totalSets = totalSets,
                    weightKg = weightKg,
                    targetValue = targetValue,
                )
            }
        }

        if (index > 0) {
            return RestTarget.NextExercise(
                exercise = exercise,
                weightKg = weightKg,
                targetValue = targetValue,
            )
        }

        return RestTarget.WorkingSet(
            exercise = exercise,
            setNumber = 1,
            totalSets = totalSets,
            weightKg = weightKg,
            targetValue = targetValue,
        )
    }

    /** Remaining kilograms to a goal, or null when no goal is set or it is already reached. */
    fun goalRemainingKg(goalKg: Double?, workingWeightKg: Double): Double? {
        if (goalKg == null || !goalKg.isFinite() || goalKg <= 0.0) return null
        if (!workingWeightKg.isFinite()) return null
        val remaining = goalKg - workingWeightKg
        return remaining.takeIf { it > 1e-9 }
    }

    /** True when any set in the session failed, missed its target, or was left incomplete. */
    fun hasFailure(session: WorkoutSession): Boolean = session.entries.any { entry ->
        entry.failed || entry.targetSets <= 0 || entry.completedSets < entry.targetSets ||
            entryOutcome(entry).outcome == WorkoutOutcome.MISSED_REPS
    }

    /**
     * Derives the display outcome and bonus for one exercise from stored sets and reps.
     * Missed reps and incomplete sets still count as failure for progression.
     */
    fun entryOutcome(entry: SessionEntry): EntryOutcome {
        val plannedSets = entry.targetSets.coerceAtLeast(0)
        val targetReps = entry.targetReps.coerceAtLeast(0)
        val plannedValue = plannedSets * targetReps
        val recorded = HistoryStats.repsPerSet(entry)
        val actualValue = recorded.sum()
        val plannedRecorded = recorded.take(plannedSets)
        val incomplete = plannedSets <= 0 || entry.completedSets < plannedSets
        val missed = plannedRecorded.any { reps -> reps < targetReps }
        val outcome = when {
            incomplete -> WorkoutOutcome.INCOMPLETE
            missed -> WorkoutOutcome.MISSED_REPS
            entry.failed -> WorkoutOutcome.MARKED_FAILED
            actualValue > plannedValue -> WorkoutOutcome.ABOVE_PLAN
            else -> WorkoutOutcome.MET_PLAN
        }
        val bonusAllowed = outcome == WorkoutOutcome.MET_PLAN || outcome == WorkoutOutcome.ABOVE_PLAN
        val bonusValue = if (bonusAllowed) (actualValue - plannedValue).coerceAtLeast(0) else 0
        val bonusVolumeKg = if (bonusAllowed && entry.exerciseType == ExerciseType.WEIGHT_REPS) {
            bonusValue * entry.weightKg.coerceAtLeast(0.0)
        } else {
            0.0
        }
        return EntryOutcome(
            outcome = outcome,
            plannedValue = plannedValue,
            actualValue = actualValue,
            completedExtraSets = (entry.completedSets - plannedSets).coerceAtLeast(0),
            bonusValue = bonusValue,
            bonusVolumeKg = bonusVolumeKg,
        )
    }

    /** Total extra reps, seconds, volume, and extra sets for a clean session. */
    fun sessionBonus(session: WorkoutSession): SessionBonus {
        if (hasFailure(session)) {
            return SessionBonus(
                outcome = null,
                bonusReps = 0,
                bonusSeconds = 0,
                bonusVolumeKg = 0.0,
                extraSets = 0,
            )
        }
        var bonusReps = 0
        var bonusSeconds = 0
        var bonusVolumeKg = 0.0
        var extraSets = 0
        session.entries.forEach { entry ->
            val result = entryOutcome(entry)
            extraSets += result.completedExtraSets
            if (result.outcome != WorkoutOutcome.MET_PLAN && result.outcome != WorkoutOutcome.ABOVE_PLAN) {
                return@forEach
            }
            if (entry.exerciseType == ExerciseType.TIME) {
                bonusSeconds += result.bonusValue
            } else {
                bonusReps += result.bonusValue
            }
            bonusVolumeKg += result.bonusVolumeKg
        }
        val abovePlan = bonusReps > 0 || bonusSeconds > 0
        return SessionBonus(
            outcome = if (abovePlan) WorkoutOutcome.ABOVE_PLAN else WorkoutOutcome.MET_PLAN,
            bonusReps = bonusReps,
            bonusSeconds = bonusSeconds,
            bonusVolumeKg = bonusVolumeKg,
            extraSets = extraSets,
        )
    }

    fun summaryStats(session: WorkoutSession): SummaryStats = SummaryStats(
        minutes = ((session.finishedAt - session.startedAt).coerceAtLeast(0L) / 60_000L),
        volumeKg = HistoryStats.sessionVolumeKg(session),
        sets = session.entries.sumOf { entry -> entry.completedSets.coerceAtLeast(0) },
    )
}
