package com.studioeaglestone.freelift.core

data class ExerciseProgress(
    val weightKg: Double,
    val consecutiveFailures: Int = 0,
)

data class ActiveWorkout(
    val programDay: ProgramDay,
    val startedAt: Long,
    val completedSets: Map<String, Int> = emptyMap(),
    val failedExercises: Set<String> = emptySet(),
)

data class SessionEntry(
    val exerciseId: String,
    val weightKg: Double,
    val completedSets: Int,
    val targetSets: Int,
    val targetReps: Int,
    val failed: Boolean,
    val nextWeightKg: Double,
    val deloaded: Boolean = false,
)

data class WorkoutSession(
    val id: Long,
    val programDay: ProgramDay,
    val startedAt: Long,
    val finishedAt: Long,
    val entries: List<SessionEntry>,
)

data class ProgramCycle(
    val startedAt: Long,
    val startDay: ProgramDay,
    val startWeightsKg: Map<String, Double>,
    val targetSessions: Int = CycleMath.TARGET_SESSIONS,
)

data class AppData(
    val nextDay: ProgramDay = ProgramDay.A,
    val progress: Map<String, ExerciseProgress> = defaultProgress(),
    val activeWorkout: ActiveWorkout? = null,
    val history: List<WorkoutSession> = emptyList(),
    val profile: UserProfile? = null,
    val onboardingDone: Boolean = false,
    val cycle: ProgramCycle? = null,
) {
    companion object {
        fun defaultProgress(): Map<String, ExerciseProgress> =
            Exercises.all.associate { it.id to ExerciseProgress(it.defaultWeightKg) }
    }
}

fun AppData.weightFor(exercise: Exercise): Double =
    progress[exercise.id]?.weightKg ?: exercise.defaultWeightKg
