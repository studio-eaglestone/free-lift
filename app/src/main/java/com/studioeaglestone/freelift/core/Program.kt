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

/** Equipment used for a built-in exercise. Labels live in language packs. */
enum class ExerciseEquipment(val code: String) {
    BARBELL("barbell"),
    DUMBBELL("dumbbell"),
    MACHINE("machine"),
    CABLE("cable"),
    BODYWEIGHT("bodyweight"),
    OTHER("other"),
    ;

    companion object {
        fun fromCode(code: String?): ExerciseEquipment? = entries.firstOrNull { it.code == code }
    }
}

/** Main muscle group of a built-in exercise. Labels live in language packs. */
enum class ExerciseMuscle(val code: String) {
    LEGS("legs"),
    CHEST("chest"),
    BACK("back"),
    SHOULDERS("shoulders"),
    ARMS("arms"),
    CORE("core"),
    ;

    companion object {
        fun fromCode(code: String?): ExerciseMuscle? = entries.firstOrNull { it.code == code }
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
    val equipment: ExerciseEquipment? = null,
    val primaryMuscle: ExerciseMuscle? = null,
)

object Exercises {
    private fun builtIn(
        id: String,
        sets: Int,
        reps: Int,
        defaultWeightKg: Double,
        type: ExerciseType = ExerciseType.WEIGHT_REPS,
        equipment: ExerciseEquipment,
        primaryMuscle: ExerciseMuscle,
    ): Exercise =
        Exercise(
            id = id,
            nameKey = "exercise.$id",
            sets = sets,
            reps = reps,
            defaultWeightKg = defaultWeightKg,
            type = type,
            equipment = equipment,
            primaryMuscle = primaryMuscle,
        )

    val Squat = builtIn(
        "squat", sets = 5, reps = 5, defaultWeightKg = 20.0,
        equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.LEGS,
    )
    val BenchPress = builtIn(
        "bench", sets = 5, reps = 5, defaultWeightKg = 20.0,
        equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.CHEST,
    )
    val BarbellRow = builtIn(
        "row", sets = 5, reps = 5, defaultWeightKg = 30.0,
        equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.BACK,
    )
    val OverheadPress = builtIn(
        "ohp", sets = 5, reps = 5, defaultWeightKg = 20.0,
        equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.SHOULDERS,
    )
    val Deadlift = builtIn(
        "deadlift", sets = 1, reps = 5, defaultWeightKg = 40.0,
        equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.LEGS,
    )

    /** The five main lifts. Used for onboarding weights, the starter cycle, and Big 3 stats. */
    val all: List<Exercise> = listOf(Squat, BenchPress, BarbellRow, OverheadPress, Deadlift)

    /** Every built-in exercise, including the accessory and isolation lifts in the templates. */
    val library: List<Exercise> = all + listOf(
        builtIn(
            "sit-up", sets = 3, reps = 8, defaultWeightKg = 0.0,
            type = ExerciseType.REPS, equipment = ExerciseEquipment.BODYWEIGHT, primaryMuscle = ExerciseMuscle.CORE,
        ),
        builtIn(
            "dip", sets = 5, reps = 5, defaultWeightKg = 0.0,
            type = ExerciseType.REPS, equipment = ExerciseEquipment.BODYWEIGHT, primaryMuscle = ExerciseMuscle.ARMS,
        ),
        builtIn(
            "plank", sets = 3, reps = 30, defaultWeightKg = 0.0,
            type = ExerciseType.TIME, equipment = ExerciseEquipment.BODYWEIGHT, primaryMuscle = ExerciseMuscle.CORE,
        ),
        builtIn(
            "incline-bench", sets = 3, reps = 8, defaultWeightKg = 20.0,
            equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.CHEST,
        ),
        builtIn(
            "pull-up", sets = 3, reps = 8, defaultWeightKg = 0.0,
            type = ExerciseType.REPS, equipment = ExerciseEquipment.BODYWEIGHT, primaryMuscle = ExerciseMuscle.BACK,
        ),
        builtIn(
            "db-bench", sets = 3, reps = 8, defaultWeightKg = 10.0,
            equipment = ExerciseEquipment.DUMBBELL, primaryMuscle = ExerciseMuscle.CHEST,
        ),
        builtIn(
            "db-row", sets = 3, reps = 8, defaultWeightKg = 10.0,
            equipment = ExerciseEquipment.DUMBBELL, primaryMuscle = ExerciseMuscle.BACK,
        ),
        builtIn(
            "skullcrusher", sets = 3, reps = 8, defaultWeightKg = 10.0,
            equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.ARMS,
        ),
        builtIn(
            "barbell-curl", sets = 3, reps = 8, defaultWeightKg = 20.0,
            equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.ARMS,
        ),
        builtIn(
            "calf-raise", sets = 3, reps = 8, defaultWeightKg = 20.0,
            equipment = ExerciseEquipment.MACHINE, primaryMuscle = ExerciseMuscle.LEGS,
        ),
        builtIn(
            "pallof-press", sets = 3, reps = 8, defaultWeightKg = 10.0,
            equipment = ExerciseEquipment.CABLE, primaryMuscle = ExerciseMuscle.CORE,
        ),
        builtIn(
            "power-clean", sets = 5, reps = 3, defaultWeightKg = 20.0,
            equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.LEGS,
        ),
        builtIn(
            "db-shoulder-press", sets = 3, reps = 10, defaultWeightKg = 7.5,
            equipment = ExerciseEquipment.DUMBBELL, primaryMuscle = ExerciseMuscle.SHOULDERS,
        ),
        builtIn(
            "incline-db-press", sets = 3, reps = 10, defaultWeightKg = 7.5,
            equipment = ExerciseEquipment.DUMBBELL, primaryMuscle = ExerciseMuscle.CHEST,
        ),
        builtIn(
            "lateral-raise", sets = 3, reps = 15, defaultWeightKg = 5.0,
            equipment = ExerciseEquipment.DUMBBELL, primaryMuscle = ExerciseMuscle.SHOULDERS,
        ),
        builtIn(
            "triceps-pushdown", sets = 3, reps = 12, defaultWeightKg = 10.0,
            equipment = ExerciseEquipment.CABLE, primaryMuscle = ExerciseMuscle.ARMS,
        ),
        builtIn(
            "lat-pulldown", sets = 3, reps = 10, defaultWeightKg = 20.0,
            equipment = ExerciseEquipment.CABLE, primaryMuscle = ExerciseMuscle.BACK,
        ),
        builtIn(
            "face-pull", sets = 3, reps = 15, defaultWeightKg = 10.0,
            equipment = ExerciseEquipment.CABLE, primaryMuscle = ExerciseMuscle.SHOULDERS,
        ),
        builtIn(
            "db-curl", sets = 3, reps = 10, defaultWeightKg = 7.5,
            equipment = ExerciseEquipment.DUMBBELL, primaryMuscle = ExerciseMuscle.ARMS,
        ),
        builtIn(
            "romanian-deadlift", sets = 3, reps = 8, defaultWeightKg = 30.0,
            equipment = ExerciseEquipment.BARBELL, primaryMuscle = ExerciseMuscle.LEGS,
        ),
        builtIn(
            "leg-press", sets = 3, reps = 10, defaultWeightKg = 40.0,
            equipment = ExerciseEquipment.MACHINE, primaryMuscle = ExerciseMuscle.LEGS,
        ),
        builtIn(
            "leg-curl", sets = 3, reps = 12, defaultWeightKg = 20.0,
            equipment = ExerciseEquipment.MACHINE, primaryMuscle = ExerciseMuscle.LEGS,
        ),
        builtIn(
            "leg-extension", sets = 3, reps = 12, defaultWeightKg = 20.0,
            equipment = ExerciseEquipment.MACHINE, primaryMuscle = ExerciseMuscle.LEGS,
        ),
    )

    fun byId(id: String): Exercise? = library.firstOrNull { it.id == id }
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
