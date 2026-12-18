package com.studioeaglestone.freelift.core

import kotlin.math.max

/** Pure StrongLifts 5x5 workout logic. No Android dependencies. */
class WorkoutEngine(private val program: WorkoutProgram = StrongLifts5x5) {

    fun exercisesFor(day: ProgramDay): List<Exercise> = program.exercisesFor(day)

    fun startWorkout(data: AppData, now: Long): AppData {
        if (data.activeWorkout != null) return data
        return data.copy(activeWorkout = ActiveWorkout(programDay = data.nextDay, startedAt = now))
    }

    fun completeSet(data: AppData, exerciseId: String, now: Long): AppData {
        val updated = startWorkout(data, now)
        val active = updated.activeWorkout ?: return updated
        val exercise = Exercises.byId(exerciseId) ?: return updated
        if (exercise !in exercisesFor(active.programDay)) return updated

        val done = active.completedSets[exerciseId] ?: 0
        if (done >= exercise.sets) return updated

        val newSets = active.completedSets + (exerciseId to done + 1)
        return updated.copy(activeWorkout = active.copy(completedSets = newSets))
    }

    fun toggleFailed(data: AppData, exerciseId: String, now: Long): AppData {
        val updated = startWorkout(data, now)
        val active = updated.activeWorkout ?: return updated
        val exercise = Exercises.byId(exerciseId) ?: return updated
        if (exercise !in exercisesFor(active.programDay)) return updated

        val newFailed = if (exerciseId in active.failedExercises) {
            active.failedExercises - exerciseId
        } else {
            active.failedExercises + exerciseId
        }
        return updated.copy(activeWorkout = active.copy(failedExercises = newFailed))
    }

    fun adjustWeight(data: AppData, exerciseId: String, deltaKg: Double, unit: WeightUnit): AppData {
        val exercise = Exercises.byId(exerciseId) ?: return data
        val current = data.progress[exerciseId]?.weightKg ?: exercise.defaultWeightKg
        val minimum = WeightMath.barKg(unit)
        val next = WeightMath.roundToIncrement(max(minimum, current + deltaKg), unit)
        val progress = data.progress + (exerciseId to ExerciseProgress(next, 0))
        return data.copy(progress = progress)
    }

    fun finishWorkout(data: AppData, now: Long, unit: WeightUnit): AppData {
        val active = data.activeWorkout ?: return data
        val exercises = exercisesFor(active.programDay)
        val progress = data.progress.toMutableMap()

        val entries = exercises.map { exercise ->
            val current = progress[exercise.id] ?: ExerciseProgress(exercise.defaultWeightKg)
            val completed = (active.completedSets[exercise.id] ?: 0).coerceAtMost(exercise.sets)
            val failed = exercise.id in active.failedExercises || completed < exercise.sets

            var nextWeight = current.weightKg
            var failures = current.consecutiveFailures
            var deloaded = false

            if (failed) {
                failures += 1
                if (failures >= MAX_CONSECUTIVE_FAILURES) {
                    nextWeight = WeightMath.roundToIncrement(
                        max(WeightMath.barKg(unit), current.weightKg * DELOAD_FACTOR),
                        unit,
                    )
                    failures = 0
                    deloaded = true
                }
            } else {
                nextWeight = WeightMath.roundToIncrement(
                    current.weightKg + WeightMath.incrementKg(unit),
                    unit,
                )
                failures = 0
            }

            progress[exercise.id] = ExerciseProgress(nextWeight, failures)
            SessionEntry(
                exerciseId = exercise.id,
                weightKg = current.weightKg,
                completedSets = completed,
                targetSets = exercise.sets,
                targetReps = exercise.reps,
                failed = failed,
                nextWeightKg = nextWeight,
                deloaded = deloaded,
            )
        }

        val session = WorkoutSession(
            id = now,
            programDay = active.programDay,
            startedAt = active.startedAt,
            finishedAt = now,
            entries = entries,
        )

        return data.copy(
            nextDay = active.programDay.next(),
            progress = progress,
            activeWorkout = null,
            history = listOf(session) + data.history,
        )
    }

    companion object {
        const val MAX_CONSECUTIVE_FAILURES = 3
        private const val DELOAD_FACTOR = 0.9
    }
}
