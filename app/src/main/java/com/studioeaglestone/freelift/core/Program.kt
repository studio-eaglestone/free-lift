package com.studioeaglestone.freelift.core

const val DEFAULT_PROGRAM_ID = "base-5x5"
const val MADCOW_PROGRAM_ID = "madcow-5x5"
const val ADVANCED_PROGRAM_ID = "advanced-531"

/** How an exercise is measured: weight × reps, bodyweight reps, or hold time in seconds. */
enum class ExerciseType(val code: String) {
    WEIGHT_REPS("weight"),
    REPS("reps"),
    TIME("time");

    companion object {
        fun fromCode(code: String?): ExerciseType =
            entries.firstOrNull { it.code == code } ?: WEIGHT_REPS
    }
}

data class Exercise(
    val id: String,
    val nameKey: String?,
    val sets: Int,
    /** Target reps per set, or target seconds per set when [type] is [ExerciseType.TIME]. */
    val reps: Int,
    val defaultWeightKg: Double,
    val name: String = "",
    val incrementKg: Double? = null,
    val restSeconds: Int? = null,
    val type: ExerciseType = ExerciseType.WEIGHT_REPS,
    /** Percent of the working weight used for this day, for example 72.5 for a light day. */
    val loadPercent: Double = 100.0,
)

object Exercises {
    private fun builtIn(id: String, sets: Int, reps: Int, defaultWeightKg: Double): Exercise =
        Exercise(
            id = id,
            nameKey = "exercise.$id",
            sets = sets,
            reps = reps,
            defaultWeightKg = defaultWeightKg,
        )

    val Squat = builtIn("squat", sets = 5, reps = 5, defaultWeightKg = 20.0)
    val BenchPress = builtIn("bench", sets = 5, reps = 5, defaultWeightKg = 20.0)
    val BarbellRow = builtIn("row", sets = 5, reps = 5, defaultWeightKg = 30.0)
    val OverheadPress = builtIn("ohp", sets = 5, reps = 5, defaultWeightKg = 20.0)
    val Deadlift = builtIn("deadlift", sets = 1, reps = 5, defaultWeightKg = 40.0)

    val all: List<Exercise> = listOf(Squat, BenchPress, BarbellRow, OverheadPress, Deadlift)

    fun byId(id: String): Exercise? = all.firstOrNull { it.id == id }
}

data class WorkoutDay(
    val title: String,
    val exercises: List<Exercise>,
)

data class WorkoutProgram(
    val id: String,
    val name: String,
    val description: String,
    val days: List<WorkoutDay>,
    val schedule: WorkoutScheduleSettings? = null,
) {
    fun exercisesFor(dayIndex: Int): List<Exercise> =
        days.getOrNull(dayIndex)?.exercises.orEmpty()

    fun dayTitle(dayIndex: Int): String =
        days.getOrNull(dayIndex)?.title.orEmpty()

    fun nextDayIndex(dayIndex: Int): Int =
        if (days.isEmpty()) 0 else (dayIndex.coerceAtLeast(0) + 1) % days.size

    fun normalizedDayIndex(dayIndex: Int): Int =
        if (days.isEmpty()) 0 else ((dayIndex % days.size) + days.size) % days.size

    fun allExercises(): List<Exercise> =
        days.flatMap { it.exercises }.distinctBy { it.id }
}

/** Legacy A/B day marker kept for cycle data and old backups. */
enum class ProgramDay(val code: String) {
    A("A"),
    B("B");

    fun next(): ProgramDay = if (this == A) B else A

    companion object {
        fun fromCode(code: String?): ProgramDay = entries.firstOrNull { it.code == code } ?: A
    }
}
