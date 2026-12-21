package com.studioeaglestone.freelift.core

data class ExerciseProgress(
    val weightKg: Double,
    val consecutiveFailures: Int = 0,
    /** Current target reps or seconds for bodyweight and timed exercises. */
    val targetValue: Int? = null,
)

data class ActiveWorkout(
    val dayIndex: Int,
    val startedAt: Long,
    val completedSets: Map<String, Int> = emptyMap(),
    val failedExercises: Set<String> = emptySet(),
    /** Completed warm-up sets per exercise. Warm-ups never count as working sets or history. */
    val completedWarmupSets: Map<String, Int> = emptyMap(),
    /** Actual reps or seconds for each completed working set, in set order. */
    val completedReps: Map<String, List<Int>> = emptyMap(),
    /** Extra working sets added beyond the planned sets, per exercise. */
    val extraSets: Map<String, Int> = emptyMap(),
) {
    fun totalSets(exercise: Exercise): Int =
        exercise.sets + (extraSets[exercise.id] ?: 0).coerceAtLeast(0)
}

data class SessionEntry(
    val exerciseId: String,
    val weightKg: Double,
    val completedSets: Int,
    val targetSets: Int,
    val targetReps: Int,
    val failed: Boolean,
    val nextWeightKg: Double,
    val deloaded: Boolean = false,
    val exerciseNameKey: String? = null,
    val exerciseName: String = "",
    val exerciseType: ExerciseType = ExerciseType.WEIGHT_REPS,
    val nextTargetValue: Int? = null,
    /** Actual reps or seconds for each completed set, in set order. */
    val repsPerSet: List<Int> = emptyList(),
    /** Extra completed sets beyond [targetSets]. */
    val extraSets: Int = 0,
)

data class WorkoutSession(
    val id: Long,
    val dayIndex: Int,
    val dayTitle: String,
    val startedAt: Long,
    val finishedAt: Long,
    val entries: List<SessionEntry>,
    /** True when the session was done during a planned recovery week. */
    val recoveryWeek: Boolean = false,
)

/** The calendar day a workout belongs to. A session that starts before midnight counts for its start day. */
fun WorkoutSession.dayAnchorMillis(): Long = if (startedAt > 0L) startedAt else finishedAt

data class ProgramCycle(
    val startedAt: Long,
    val startDay: ProgramDay,
    val startWeightsKg: Map<String, Double>,
    val targetSessions: Int = CycleMath.TARGET_SESSIONS,
)

data class AppData(
    val nextDayIndex: Int = 0,
    val progress: Map<String, ExerciseProgress> = defaultProgress(),
    val activeWorkout: ActiveWorkout? = null,
    val history: List<WorkoutSession> = emptyList(),
    val profile: UserProfile? = null,
    val onboardingDone: Boolean = false,
    val cycle: ProgramCycle? = null,
    val activeProgramId: String = DEFAULT_PROGRAM_ID,
    val customPrograms: Map<String, String> = emptyMap(),
    val schedule: WorkoutScheduleSettings = WorkoutScheduleSettings(),
    val seenAchievements: Set<String> = emptySet(),
    val goalWeightsKg: Map<String, Double> = emptyMap(),
    /** Per-exercise progression increments chosen by the user, stored in kilograms. */
    val incrementOverridesKg: Map<String, Double> = emptyMap(),
    /** Repeating training block and planned recovery week state, when enabled. */
    val deloadBlock: DeloadBlock? = null,
    /** The user's current place on the 5×5 roadmap. Independent of training style. */
    val roadmapStage: RoadmapStage = RoadmapStage.BEGINNER,
    /** Highest roadmap stage the user has reached. Never decreases. */
    val highestStage: RoadmapStage = RoadmapStage.BEGINNER,
    /** Highest strength level the user has reached. Never decreases. */
    val highestLevel: LevelRank? = null,
    /** Built-in program id that each custom program was copied from. Optional for old data. */
    val customProgramOrigins: Map<String, String> = emptyMap(),
    /** Stored one-rep max records by exercise id, each marked estimate or user_input. */
    val oneRepMaxes: Map<String, OneRepMaxRecord> = emptyMap(),
) {
    companion object {
        fun defaultProgress(): Map<String, ExerciseProgress> =
            Exercises.all.associate { exercise -> exercise.id to ExerciseProgress(exercise.defaultWeightKg) }
    }
}

fun AppData.weightFor(exercise: Exercise): Double =
    progress[exercise.id]?.weightKg ?: exercise.defaultWeightKg

fun AppData.targetFor(exercise: Exercise): Int =
    progress[exercise.id]?.targetValue ?: exercise.reps

fun AppData.incrementFor(exercise: Exercise, unit: WeightUnit): Double =
    incrementOverridesKg[exercise.id] ?: exercise.incrementKg ?: WeightMath.incrementKg(unit)

/** Applies the day load percent to a base working weight, rounded to the plate increment. */
fun loadAdjustedWeightKg(baseKg: Double, exercise: Exercise, unit: WeightUnit): Double {
    if (exercise.type != ExerciseType.WEIGHT_REPS || exercise.loadPercent >= 99.999) return baseKg
    return WeightMath.roundToIncrement(baseKg * exercise.loadPercent / 100.0, unit)
}

/** Working weight for this day, including a day load percent such as 72.5%. */
fun AppData.dayWeightFor(exercise: Exercise, unit: WeightUnit): Double =
    loadAdjustedWeightKg(weightFor(exercise), exercise, unit)
