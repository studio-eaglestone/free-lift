package com.studioeaglestone.freelift.core

import kotlin.math.max

/** Pure workout logic driven by a parsed workout program. No Android dependencies. */
class WorkoutEngine {

    fun exercisesFor(program: WorkoutProgram, dayIndex: Int): List<Exercise> =
        program.exercisesFor(dayIndex)

    fun startWorkout(data: AppData, now: Long): AppData {
        if (data.activeWorkout != null) return data
        return data.copy(activeWorkout = ActiveWorkout(dayIndex = data.nextDayIndex, startedAt = now))
    }

    fun cancelWorkout(data: AppData): AppData {
        if (data.activeWorkout == null) return data
        return data.copy(activeWorkout = null)
    }

    fun completeSet(
        data: AppData,
        exerciseId: String,
        now: Long,
        program: WorkoutProgram,
        reps: Int? = null,
    ): AppData {
        val updated = startWorkout(data, now)
        val active = updated.activeWorkout ?: return updated
        val exercise = currentExercise(program, active, exerciseId) ?: return updated
        val done = active.completedSets[exerciseId] ?: 0
        if (done >= active.totalSets(exercise)) return updated

        val target = updated.targetFor(exercise)
        val recorded = (reps ?: target).coerceIn(1, MAX_SET_VALUE)
        val prior = active.completedReps[exerciseId].orEmpty()
        val previous = List(done) { index -> prior.getOrNull(index) ?: target }
        val newReps = previous + recorded
        val newSets = active.completedSets + (exerciseId to done + 1)
        return updated.copy(
            activeWorkout = active.copy(
                completedSets = newSets,
                completedReps = active.completedReps + (exerciseId to newReps),
            ),
        )
    }

    /** Corrects the actual reps or seconds of a completed working set. */
    fun setCompletedReps(
        data: AppData,
        exerciseId: String,
        setIndex: Int,
        reps: Int,
        now: Long,
        program: WorkoutProgram,
    ): AppData {
        val updated = startWorkout(data, now)
        val active = updated.activeWorkout ?: return updated
        val exercise = currentExercise(program, active, exerciseId) ?: return updated
        val done = active.completedSets[exerciseId] ?: 0
        if (setIndex !in 0 until done) return updated

        val target = updated.targetFor(exercise)
        val prior = active.completedReps[exerciseId].orEmpty()
        val newReps = List(done) { index -> prior.getOrNull(index) ?: target }.toMutableList()
        newReps[setIndex] = reps.coerceIn(1, MAX_SET_VALUE)
        return updated.copy(
            activeWorkout = active.copy(
                completedReps = active.completedReps + (exerciseId to newReps),
            ),
        )
    }

    /** Adds one extra set after every planned and previously added set is done. */
    fun addExtraSet(data: AppData, exerciseId: String, now: Long, program: WorkoutProgram): AppData {
        val updated = startWorkout(data, now)
        val active = updated.activeWorkout ?: return updated
        val exercise = currentExercise(program, active, exerciseId) ?: return updated
        val done = active.completedSets[exerciseId] ?: 0
        val extra = active.extraSets[exerciseId] ?: 0
        if (done < active.totalSets(exercise) || extra >= MAX_EXTRA_SETS) return updated
        return updated.copy(
            activeWorkout = active.copy(
                extraSets = active.extraSets + (exerciseId to extra + 1),
            ),
        )
    }

    /** Removes one added set that is not completed yet. Planned sets cannot be removed. */
    fun removeExtraSet(data: AppData, exerciseId: String, now: Long, program: WorkoutProgram): AppData {
        val active = data.activeWorkout ?: return data
        val exercise = currentExercise(program, active, exerciseId) ?: return data
        val extra = active.extraSets[exerciseId] ?: 0
        if (extra <= 0) return data
        val done = active.completedSets[exerciseId] ?: 0
        if (done >= active.totalSets(exercise)) return data
        val newExtra = extra - 1
        val newExtraSets = if (newExtra == 0) {
            active.extraSets - exerciseId
        } else {
            active.extraSets + (exerciseId to newExtra)
        }
        return data.copy(activeWorkout = active.copy(extraSets = newExtraSets))
    }

    /** Removes one completed extra set from the edit dialog. Planned sets cannot be removed. */
    fun removeCompletedExtraSet(
        data: AppData,
        exerciseId: String,
        setIndex: Int,
        now: Long,
        program: WorkoutProgram,
    ): AppData {
        val active = data.activeWorkout ?: return data
        val exercise = currentExercise(program, active, exerciseId) ?: return data
        val extra = active.extraSets[exerciseId] ?: 0
        if (extra <= 0) return data
        val done = active.completedSets[exerciseId] ?: 0
        if (done < exercise.sets || setIndex < exercise.sets || setIndex >= done) return data
        val target = data.targetFor(exercise)
        val prior = active.completedReps[exerciseId].orEmpty()
        val newReps = List(done) { index -> prior.getOrNull(index) ?: target }.toMutableList()
        newReps.removeAt(setIndex)
        val newExtra = extra - 1
        val newExtraSets = if (newExtra == 0) {
            active.extraSets - exerciseId
        } else {
            active.extraSets + (exerciseId to newExtra)
        }
        return data.copy(
            activeWorkout = active.copy(
                completedSets = active.completedSets + (exerciseId to done - 1),
                completedReps = active.completedReps + (exerciseId to newReps),
                extraSets = newExtraSets,
            ),
        )
    }

    fun completeWarmupSet(
        data: AppData,
        exerciseId: String,
        now: Long,
        program: WorkoutProgram,
        unit: WeightUnit,
        workingWeightKg: Double? = null,
        barWeightKg: Double = WeightMath.barKg(unit),
    ): AppData {
        val updated = startWorkout(data, now)
        val active = updated.activeWorkout ?: return updated
        val exercise = currentExercise(program, active, exerciseId) ?: return updated
        if (exercise.type != ExerciseType.WEIGHT_REPS) return updated
        val warmups = WarmupCalculator.calculate(
            workingWeightKg ?: data.weightFor(exercise),
            unit,
            exercise.id,
            barWeightKg = barWeightKg,
        )
        if (warmups.isEmpty()) return updated
        val done = active.completedWarmupSets[exerciseId] ?: 0
        if (done >= warmups.size) return updated

        val newWarmups = active.completedWarmupSets + (exerciseId to done + 1)
        return updated.copy(activeWorkout = active.copy(completedWarmupSets = newWarmups))
    }

    fun toggleFailed(data: AppData, exerciseId: String, now: Long, program: WorkoutProgram): AppData {
        val updated = startWorkout(data, now)
        val active = updated.activeWorkout ?: return updated
        currentExercise(program, active, exerciseId) ?: return updated

        val newFailed = if (exerciseId in active.failedExercises) {
            active.failedExercises - exerciseId
        } else {
            active.failedExercises + exerciseId
        }
        return updated.copy(activeWorkout = active.copy(failedExercises = newFailed))
    }

    fun adjustWeight(
        data: AppData,
        exercise: Exercise,
        deltaKg: Double,
        unit: WeightUnit,
        barWeightKg: Double = WeightMath.barKg(unit),
    ): AppData {
        if (exercise.type != ExerciseType.WEIGHT_REPS) return data
        val minimum = minimumWeightKg(exercise, unit, barWeightKg)
        val next = WeightMath.roundToIncrement(max(minimum, data.weightFor(exercise) + deltaKg), unit)
        val progress = data.progress + (exercise.id to ExerciseProgress(next, 0))
        val active = data.activeWorkout?.let { workout ->
            workout.copy(completedWarmupSets = workout.completedWarmupSets - exercise.id)
        }
        return data.copy(progress = progress, activeWorkout = active)
    }

    fun finishWorkout(
        data: AppData,
        now: Long,
        unit: WeightUnit,
        program: WorkoutProgram,
        weightFor: ((Exercise) -> Double)? = null,
        advanceProgress: Boolean = true,
        increaseOnFailure: Boolean = false,
        deloadOnFailure: Boolean = true,
        recoveryWeek: Boolean = false,
        weeklyProgram: Boolean = false,
        advancedProgram: Boolean = false,
        barWeightKg: Double = WeightMath.barKg(unit),
    ): AppData {
        val active = data.activeWorkout ?: return data
        val progress = data.progress.toMutableMap()

        val entries = program.exercisesFor(active.dayIndex).map { exercise ->
            val current = progress[exercise.id] ?: ExerciseProgress(exercise.defaultWeightKg)
            val currentTarget = current.targetValue ?: exercise.reps
            val totalSets = active.totalSets(exercise)
            val completed = (active.completedSets[exercise.id] ?: 0).coerceIn(0, totalSets)
            val recordedReps = List(completed) { index ->
                active.completedReps[exercise.id]?.getOrNull(index) ?: currentTarget
            }
            val plannedReps = recordedReps.take(exercise.sets)
            val failed = exercise.id in active.failedExercises ||
                completed < exercise.sets ||
                plannedReps.any { value -> value < currentTarget }
            val (next, deloaded) = if (advanceProgress) {
                if (weeklyProgram) {
                    advanceWeekly(
                        current = current,
                        failed = failed,
                        unit = unit,
                        exercise = exercise,
                        isLastDayForExercise = !hasLaterDayWithExercise(program, active.dayIndex, exercise.id),
                        fixedStepKg = if (advancedProgram) data.incrementFor(exercise, unit) else null,
                        deloadOnFailure = deloadOnFailure,
                        barWeightKg = barWeightKg,
                    )
                } else {
                    advance(
                        current,
                        failed,
                        unit,
                        exercise,
                        data.incrementFor(exercise, unit),
                        increaseOnFailure,
                        deloadOnFailure,
                        barWeightKg,
                    )
                }
            } else {
                current to false
            }
            if (advanceProgress) progress[exercise.id] = next

            SessionEntry(
                exerciseId = exercise.id,
                weightKg = weightFor?.invoke(exercise) ?: current.weightKg,
                completedSets = completed,
                targetSets = exercise.sets,
                targetReps = currentTarget,
                failed = failed,
                nextWeightKg = next.weightKg,
                deloaded = deloaded,
                exerciseNameKey = exercise.nameKey,
                exerciseName = exercise.name,
                exerciseType = exercise.type,
                nextTargetValue = next.targetValue.takeIf { exercise.type != ExerciseType.WEIGHT_REPS },
                repsPerSet = recordedReps,
                extraSets = totalSets - exercise.sets,
            )
        }

        val session = WorkoutSession(
            id = now,
            dayIndex = active.dayIndex,
            dayTitle = program.dayTitle(active.dayIndex),
            startedAt = active.startedAt,
            finishedAt = now,
            entries = entries,
            recoveryWeek = recoveryWeek,
        )

        return data.copy(
            nextDayIndex = program.nextDayIndex(active.dayIndex),
            progress = progress,
            activeWorkout = null,
            history = listOf(session) + data.history,
        )
    }

    private fun currentExercise(program: WorkoutProgram, active: ActiveWorkout, exerciseId: String): Exercise? =
        program.exercisesFor(active.dayIndex).firstOrNull { it.id == exerciseId }

    /** True when a later day in the same program week trains [exerciseId] again. */
    private fun hasLaterDayWithExercise(program: WorkoutProgram, dayIndex: Int, exerciseId: String): Boolean =
        program.days.drop(dayIndex + 1).any { day -> day.exercises.any { it.id == exerciseId } }

    /**
     * Madcow-style weekly progression: a missed lift holds its weight and resets 10% after three
     * failures in a row. A successful lift adds about 2.5% only on its last training day of the week.
     */
    private fun advanceWeekly(
        current: ExerciseProgress,
        failed: Boolean,
        unit: WeightUnit,
        exercise: Exercise,
        isLastDayForExercise: Boolean,
        fixedStepKg: Double?,
        deloadOnFailure: Boolean,
        barWeightKg: Double,
    ): Pair<ExerciseProgress, Boolean> {
        if (exercise.type != ExerciseType.WEIGHT_REPS) {
            return advance(
                current = current,
                failed = failed,
                unit = unit,
                exercise = exercise,
                stepKg = 0.0,
                deloadOnFailure = deloadOnFailure,
                barWeightKg = barWeightKg,
            )
        }
        if (!failed) {
            val next = if (isLastDayForExercise && current.weightKg > 0.0) {
                val increase = fixedStepKg ?: max(
                    WeightMath.incrementKg(unit),
                    current.weightKg * (WEEKLY_INCREASE_FACTOR - 1.0),
                )
                WeightMath.roundToIncrement(current.weightKg + increase, unit)
            } else {
                current.weightKg
            }
            return ExerciseProgress(next) to false
        }
        return advance(
            current = current,
            failed = true,
            unit = unit,
            exercise = exercise,
            stepKg = 0.0,
            deloadOnFailure = deloadOnFailure,
            barWeightKg = barWeightKg,
        )
    }

    private fun advance(
        current: ExerciseProgress,
        failed: Boolean,
        unit: WeightUnit,
        exercise: Exercise,
        stepKg: Double,
        increaseOnFailure: Boolean = false,
        deloadOnFailure: Boolean = true,
        barWeightKg: Double = WeightMath.barKg(unit),
    ): Pair<ExerciseProgress, Boolean> {
        if (exercise.type != ExerciseType.WEIGHT_REPS) {
            val currentTarget = current.targetValue ?: exercise.reps
            val failures = if (failed) current.consecutiveFailures + 1 else 0
            val nextTarget = if (failed) {
                currentTarget
            } else {
                currentTarget + when (exercise.type) {
                    ExerciseType.REPS -> REPS_INCREMENT
                    ExerciseType.TIME -> TIME_INCREMENT_SECONDS
                    ExerciseType.WEIGHT_REPS -> 0
                }
            }
            return ExerciseProgress(current.weightKg, failures, nextTarget) to false
        }
        if (!failed) {
            if (stepKg <= 0.0) return ExerciseProgress(current.weightKg) to false
            val next = WeightMath.roundToIncrement(current.weightKg + stepKg, unit)
            return ExerciseProgress(next) to false
        }

        if (increaseOnFailure && stepKg > 0.0) {
            val next = WeightMath.roundToIncrement(
                max(minimumWeightKg(exercise, unit, barWeightKg), current.weightKg + stepKg),
                unit,
            )
            return ExerciseProgress(next) to false
        }

        if (!deloadOnFailure) {
            return ExerciseProgress(current.weightKg) to false
        }

        val failures = current.consecutiveFailures + 1
        if (failures < MAX_CONSECUTIVE_FAILURES) {
            return ExerciseProgress(current.weightKg, failures) to false
        }

        val next = WeightMath.roundToIncrement(
            max(minimumWeightKg(exercise, unit, barWeightKg), current.weightKg * DELOAD_FACTOR),
            unit,
        )
        return ExerciseProgress(next) to true
    }

    private fun minimumWeightKg(
        exercise: Exercise,
        unit: WeightUnit,
        barWeightKg: Double = WeightMath.barKg(unit),
    ): Double {
        val builtIn = Exercises.byId(exercise.id) != null
        val safeBar = barWeightKg.takeIf { it.isFinite() && it > 0.0 } ?: WeightMath.barKg(unit)
        return if (builtIn || exercise.defaultWeightKg >= WeightMath.barKg(WeightUnit.KG)) {
            safeBar
        } else {
            0.0
        }
    }

    companion object {
        const val MAX_CONSECUTIVE_FAILURES = 3
        const val MAX_EXTRA_SETS = 10
        const val MAX_SET_VALUE = 999
        const val REPS_INCREMENT = 1
        const val TIME_INCREMENT_SECONDS = 5
        const val WEEKLY_INCREASE_FACTOR = 1.025
        private const val DELOAD_FACTOR = 0.9
    }
}
