package com.studioeaglestone.freelift.core

const val DEFAULT_PROGRAM_ID = "base-5x5"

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
)

object Exercises {
    val Squat = Exercise("squat", "exercise.squat", sets = 5, reps = 5, defaultWeightKg = 20.0)
    val BenchPress = Exercise("bench", "exercise.bench", sets = 5, reps = 5, defaultWeightKg = 20.0)
    val BarbellRow = Exercise("row", "exercise.row", sets = 5, reps = 5, defaultWeightKg = 30.0)
    val OverheadPress = Exercise("ohp", "exercise.ohp", sets = 5, reps = 5, defaultWeightKg = 20.0)
    val Deadlift = Exercise("deadlift", "exercise.deadlift", sets = 1, reps = 5, defaultWeightKg = 40.0)

    val all: List<Exercise> = listOf(Squat, BenchPress, BarbellRow, OverheadPress, Deadlift)

    private val nameAliases: Map<String, Exercise> = mapOf(
        "squat" to Squat,
        "back squat" to Squat,
        "스쿼트" to Squat,
        "gánh đùi" to Squat,
        "bench press" to BenchPress,
        "bench" to BenchPress,
        "벤치프레스" to BenchPress,
        "벤치 프레스" to BenchPress,
        "đẩy ngực" to BenchPress,
        "barbell row" to BarbellRow,
        "bent over row" to BarbellRow,
        "row" to BarbellRow,
        "바벨 로우" to BarbellRow,
        "바벨로우" to BarbellRow,
        "로우" to BarbellRow,
        "kéo tạ đòn" to BarbellRow,
        "overhead press" to OverheadPress,
        "ohp" to OverheadPress,
        "press" to OverheadPress,
        "오버헤드 프레스" to OverheadPress,
        "오버헤드프레스" to OverheadPress,
        "đẩy vai" to OverheadPress,
        "deadlift" to Deadlift,
        "데드리프트" to Deadlift,
        "kéo tạ đất" to Deadlift,
    )

    fun byId(id: String): Exercise? = all.firstOrNull { it.id == id }

    fun findByName(raw: String): Exercise? {
        val key = raw.trim().lowercase().replace(Regex("\\s+"), " ")
        return nameAliases[key]
    }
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
