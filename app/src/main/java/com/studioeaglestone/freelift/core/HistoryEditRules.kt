package com.studioeaglestone.freelift.core

/** Pure rules for correcting a stored history session. Current progression data is never touched. */
object HistoryEditRules {
    fun clampWeightKg(weightKg: Double): Double =
        if (weightKg.isFinite()) weightKg.coerceAtLeast(0.0) else 0.0

    fun clampTargetValue(value: Int): Int = value.coerceAtLeast(1)

    fun clampCompletedSets(completedSets: Int, targetSets: Int, extraSets: Int = 0): Int =
        completedSets.coerceIn(0, (targetSets + extraSets.coerceAtLeast(0)).coerceAtLeast(0))

    fun editEntry(
        entry: SessionEntry,
        weightKg: Double = entry.weightKg,
        targetReps: Int = entry.targetReps,
        completedSets: Int = entry.completedSets,
        failed: Boolean = entry.failed,
    ): SessionEntry {
        val safeTarget = clampTargetValue(targetReps)
        val safeCompleted = clampCompletedSets(completedSets, entry.targetSets, entry.extraSets)
        val syncedReps = if (entry.repsPerSet.isEmpty()) {
            emptyList()
        } else {
            List(safeCompleted) { index -> entry.repsPerSet.getOrNull(index) ?: safeTarget }
        }
        return entry.copy(
            weightKg = if (entry.exerciseType == ExerciseType.WEIGHT_REPS) clampWeightKg(weightKg) else entry.weightKg,
            targetReps = safeTarget,
            completedSets = safeCompleted,
            failed = failed,
            repsPerSet = syncedReps,
        )
    }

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
