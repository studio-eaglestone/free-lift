package com.studioeaglestone.freelift.core

/** Pure rules for correcting a stored history session. Current progression data is never touched. */
object HistoryEditRules {
    fun clampWeightKg(weightKg: Double): Double =
        if (weightKg.isFinite()) weightKg.coerceAtLeast(0.0) else 0.0

    fun clampTargetValue(value: Int): Int = value.coerceAtLeast(1)

    fun clampCompletedSets(completedSets: Int, targetSets: Int): Int =
        completedSets.coerceIn(0, targetSets.coerceAtLeast(0))

    fun editEntry(
        entry: SessionEntry,
        weightKg: Double = entry.weightKg,
        targetReps: Int = entry.targetReps,
        completedSets: Int = entry.completedSets,
        failed: Boolean = entry.failed,
    ): SessionEntry = entry.copy(
        weightKg = if (entry.exerciseType == ExerciseType.WEIGHT_REPS) clampWeightKg(weightKg) else entry.weightKg,
        targetReps = clampTargetValue(targetReps),
        completedSets = clampCompletedSets(completedSets, entry.targetSets),
        failed = failed,
    )

    fun editSessionEntry(
        session: WorkoutSession,
        exerciseId: String,
        weightKg: Double = session.entries.firstOrNull { it.exerciseId == exerciseId }?.weightKg ?: 0.0,
        targetReps: Int = session.entries.firstOrNull { it.exerciseId == exerciseId }?.targetReps ?: 1,
        completedSets: Int = session.entries.firstOrNull { it.exerciseId == exerciseId }?.completedSets ?: 0,
        failed: Boolean = session.entries.firstOrNull { it.exerciseId == exerciseId }?.failed ?: false,
    ): WorkoutSession = session.copy(
        entries = session.entries.map { entry ->
            if (entry.exerciseId != exerciseId) {
                entry
            } else {
                editEntry(
                    entry = entry,
                    weightKg = weightKg,
                    targetReps = targetReps,
                    completedSets = completedSets,
                    failed = failed,
                )
            }
        },
    )
}
