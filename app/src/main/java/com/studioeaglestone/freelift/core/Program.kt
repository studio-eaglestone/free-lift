package com.studioeaglestone.freelift.core

data class Exercise(
    val id: String,
    val nameKey: String,
    val sets: Int,
    val reps: Int,
    val defaultWeightKg: Double,
)

object Exercises {
    val Squat = Exercise("squat", "exercise.squat", sets = 5, reps = 5, defaultWeightKg = 20.0)
    val BenchPress = Exercise("bench", "exercise.bench", sets = 5, reps = 5, defaultWeightKg = 20.0)
    val BarbellRow = Exercise("row", "exercise.row", sets = 5, reps = 5, defaultWeightKg = 30.0)
    val OverheadPress = Exercise("ohp", "exercise.ohp", sets = 5, reps = 5, defaultWeightKg = 20.0)
    val Deadlift = Exercise("deadlift", "exercise.deadlift", sets = 1, reps = 5, defaultWeightKg = 40.0)

    val all: List<Exercise> = listOf(Squat, BenchPress, BarbellRow, OverheadPress, Deadlift)

    fun byId(id: String): Exercise? = all.firstOrNull { it.id == id }
}

enum class ProgramDay(val code: String) {
    A("A"),
    B("B");

    fun next(): ProgramDay = if (this == A) B else A

    companion object {
        fun fromCode(code: String?): ProgramDay = entries.firstOrNull { it.code == code } ?: A
    }
}

data class WorkoutProgram(
    val id: String,
    val nameKey: String,
    val dayA: List<Exercise>,
    val dayB: List<Exercise>,
) {
    fun exercisesFor(day: ProgramDay): List<Exercise> = if (day == ProgramDay.A) dayA else dayB
}

val StrongLifts5x5: WorkoutProgram = WorkoutProgram(
    id = "stronglifts_5x5",
    nameKey = "program.stronglifts_5x5",
    dayA = listOf(Exercises.Squat, Exercises.BenchPress, Exercises.BarbellRow),
    dayB = listOf(Exercises.Squat, Exercises.OverheadPress, Exercises.Deadlift),
)
