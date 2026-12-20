package com.studioeaglestone.freelift.core

import kotlin.math.ceil

enum class DeloadPhase(val code: String) {
    TRAINING("training"),
    DELOAD("deload"),
    COMPLETE("complete");

    companion object {
        fun fromCode(code: String?): DeloadPhase =
            entries.firstOrNull { it.code == code } ?: TRAINING
    }
}

/** Stored state for the repeating training block and its planned recovery week. */
data class DeloadBlock(
    val blockNumber: Int = 1,
    val phase: DeloadPhase = DeloadPhase.TRAINING,
    val startedAt: Long = 0L,
    val completedTrainingSessions: Int = 0,
    val completedDeloadSessions: Int = 0,
    /** Working weights just before the recovery week, kept so normal weights return afterward. */
    val baseWeightsKg: Map<String, Double> = emptyMap(),
    val early: Boolean = false,
)

data class PeriodizationStatus(
    val enabled: Boolean,
    val blockNumber: Int,
    val phase: DeloadPhase,
    val trainingTarget: Int,
    val trainingCompleted: Int,
    val deloadTarget: Int,
    val deloadCompleted: Int,
    val trainingRemaining: Int,
    val deloadRemaining: Int,
    val early: Boolean,
)

/**
 * Pure rules for planned recovery weeks. The normal working weights in [AppData.progress] are never
 * changed by a recovery week; only the session snapshot uses the reduced load and sets.
 */
object PeriodizationCalculator {
    const val MIN_TRAINING_WEEKS = 1
    const val MAX_TRAINING_WEEKS = 24
    const val DEFAULT_TRAINING_WEEKS = 8
    const val MIN_DELOAD_WEEKS = 1
    const val MAX_DELOAD_WEEKS = 8
    const val DEFAULT_DELOAD_WEEKS = 1
    val PRESET_TRAINING_WEEKS = 4..8
    val PRESET_DELOAD_WEEKS = 1..2
    const val DELOAD_LOAD_PERCENT = 90
    const val DELOAD_SET_PERCENT = 60

    fun normalizedTrainingWeeks(weeks: Int): Int =
        weeks.coerceIn(MIN_TRAINING_WEEKS, MAX_TRAINING_WEEKS)

    fun normalizedDeloadWeeks(weeks: Int): Int =
        weeks.coerceIn(MIN_DELOAD_WEEKS, MAX_DELOAD_WEEKS)

    fun trainingTarget(trainingWeeks: Int, weeklySessions: Int): Int =
        normalizedTrainingWeeks(trainingWeeks) * weeklySessions.coerceAtLeast(1)

    fun deloadTarget(deloadWeeks: Int, weeklySessions: Int): Int =
        normalizedDeloadWeeks(deloadWeeks) * weeklySessions.coerceAtLeast(1)

    /** Rough calendar days needed to finish [remainingSessions] at the current weekly pace. */
    fun estimatedDays(remainingSessions: Int, weeklySessions: Int): Int =
        if (remainingSessions <= 0) {
            0
        } else {
            ceil(remainingSessions * 7.0 / weeklySessions.coerceAtLeast(1)).toInt()
        }

    fun isDeloadPhase(
        data: AppData,
        periodicDeloadEnabled: Boolean,
    ): Boolean = periodicDeloadEnabled && data.deloadBlock?.phase == DeloadPhase.DELOAD

    fun initialBlock(now: Long): DeloadBlock =
        DeloadBlock(blockNumber = 1, phase = DeloadPhase.TRAINING, startedAt = now)

    fun status(
        data: AppData,
        periodicDeloadEnabled: Boolean,
        trainingWeeks: Int,
        deloadWeeks: Int,
        schedule: WorkoutScheduleSettings = data.schedule,
    ): PeriodizationStatus {
        val block = data.deloadBlock
        val weekly = schedule.weeklyTarget()
        val trainTarget = trainingTarget(trainingWeeks, weekly)
        val recoveryTarget = deloadTarget(deloadWeeks, weekly)
        val trainDone = block?.completedTrainingSessions ?: 0
        val recoveryDone = block?.completedDeloadSessions ?: 0
        return PeriodizationStatus(
            enabled = periodicDeloadEnabled,
            blockNumber = block?.blockNumber ?: 1,
            phase = block?.phase ?: DeloadPhase.TRAINING,
            trainingTarget = trainTarget,
            trainingCompleted = trainDone,
            deloadTarget = recoveryTarget,
            deloadCompleted = recoveryDone,
            trainingRemaining = (trainTarget - trainDone).coerceAtLeast(0),
            deloadRemaining = (recoveryTarget - recoveryDone).coerceAtLeast(0),
            early = block?.early ?: false,
        )
    }

    /** Keeps the stored block in sync with the current settings and schedule. */
    fun reconcile(
        data: AppData,
        periodicDeloadEnabled: Boolean,
        trainingWeeks: Int,
        deloadWeeks: Int,
        now: Long,
    ): AppData {
        if (!periodicDeloadEnabled) {
            return if (data.deloadBlock != null) data.copy(deloadBlock = null) else data
        }
        val block = data.deloadBlock ?: return data.copy(deloadBlock = initialBlock(now))
        val weekly = data.schedule.weeklyTarget()
        val trainTarget = trainingTarget(trainingWeeks, weekly)
        val recoveryTarget = deloadTarget(deloadWeeks, weekly)
        return when (block.phase) {
            DeloadPhase.TRAINING -> {
                if (block.completedTrainingSessions >= trainTarget) {
                    data.copy(deloadBlock = snapshotForDeload(data, block, early = false))
                } else {
                    data
                }
            }
            DeloadPhase.DELOAD -> {
                if (block.completedDeloadSessions >= recoveryTarget) {
                    data.copy(deloadBlock = block.copy(phase = DeloadPhase.COMPLETE))
                } else {
                    data
                }
            }
            DeloadPhase.COMPLETE -> data
        }
    }

    /** Advances the block after a finished workout. [after] contains the updated history. */
    fun onWorkoutFinished(
        before: AppData,
        after: AppData,
        periodicDeloadEnabled: Boolean,
        trainingWeeks: Int,
        deloadWeeks: Int,
    ): AppData {
        if (!periodicDeloadEnabled) return after
        val block = before.deloadBlock ?: return after
        val weekly = before.schedule.weeklyTarget()
        val nextBlock = when (block.phase) {
            DeloadPhase.TRAINING -> {
                val completed = block.completedTrainingSessions + 1
                if (completed >= trainingTarget(trainingWeeks, weekly)) {
                    snapshotForDeload(after, block.copy(completedTrainingSessions = completed), early = false)
                } else {
                    block.copy(completedTrainingSessions = completed)
                }
            }
            DeloadPhase.DELOAD -> {
                val completed = block.completedDeloadSessions + 1
                if (completed >= deloadTarget(deloadWeeks, weekly)) {
                    block.copy(completedDeloadSessions = completed, phase = DeloadPhase.COMPLETE)
                } else {
                    block.copy(completedDeloadSessions = completed)
                }
            }
            DeloadPhase.COMPLETE -> block
        }
        return after.copy(deloadBlock = nextBlock)
    }

    /**
     * Moves the current cycle start to [startDayMillis] (local midnight) and counts the finished
     * training workouts since that day as this cycle's completed training sessions.
     */
    fun withStartDate(data: AppData, startDayMillis: Long): AppData {
        val block = data.deloadBlock ?: return data
        val completed = data.history.count { session ->
            !session.recoveryWeek && CycleMath.startOfDayMillis(session.dayAnchorMillis()) >= startDayMillis
        }
        return data.copy(
            deloadBlock = block.copy(
                startedAt = startDayMillis,
                phase = DeloadPhase.TRAINING,
                completedTrainingSessions = completed,
                completedDeloadSessions = 0,
                baseWeightsKg = emptyMap(),
                early = false,
            ),
        )
    }

    /** Adds [increaseKg] to the working weight of every weighted exercise for a new cycle. */
    fun withCycleIncrease(
        progress: Map<String, ExerciseProgress>,
        weightedExerciseIds: Set<String>,
        increaseKg: Double,
        unit: WeightUnit,
    ): Map<String, ExerciseProgress> {
        if (increaseKg <= 0.0) return progress
        return progress.mapValues { (id, value) ->
            if (id in weightedExerciseIds) {
                value.copy(
                    weightKg = WeightMath.roundToIncrement(value.weightKg + increaseKg, unit),
                    consecutiveFailures = 0,
                )
            } else {
                value
            }
        }
    }

    /** Ends the current training block early and starts its recovery week. */
    fun startDeloadEarly(
        data: AppData,
        periodicDeloadEnabled: Boolean,
    ): AppData {
        if (!periodicDeloadEnabled) return data
        val block = data.deloadBlock ?: return data
        if (block.phase != DeloadPhase.TRAINING) return data
        return data.copy(deloadBlock = snapshotForDeload(data, block, early = true))
    }

    /** Starts the next block when the user begins training after a finished recovery week. */
    fun startNextBlockAfterComplete(
        data: AppData,
        periodicDeloadEnabled: Boolean,
        now: Long,
    ): AppData {
        if (!periodicDeloadEnabled) return data
        val block = data.deloadBlock ?: return data
        if (block.phase != DeloadPhase.COMPLETE) return data
        return data.copy(
            deloadBlock = DeloadBlock(
                blockNumber = block.blockNumber + 1,
                phase = DeloadPhase.TRAINING,
                startedAt = now,
                baseWeightsKg = emptyMap(),
                early = false,
            ),
        )
    }

    /** 5 sets become 3, 3 become 2, and 1 stays 1 so a recovery week is never harder. */
    fun deloadSets(normalSets: Int): Int {
        if (normalSets <= 1) return 1
        val reduced = ceil(normalSets * DELOAD_SET_PERCENT / 100.0).toInt()
        return minOf(normalSets - 1, maxOf(1, reduced))
    }

    fun deloadWeightKg(baseKg: Double, unit: WeightUnit): Double =
        WeightMath.roundToIncrement(baseKg * DELOAD_LOAD_PERCENT / 100.0, unit)

    fun deloadWorkingWeight(
        data: AppData,
        exercise: Exercise,
        unit: WeightUnit,
    ): Double {
        if (exercise.type != ExerciseType.WEIGHT_REPS) return data.weightFor(exercise)
        val base = data.deloadBlock?.baseWeightsKg?.get(exercise.id) ?: data.weightFor(exercise)
        return deloadWeightKg(base, unit)
    }

    fun withDeloadSets(program: WorkoutProgram, active: Boolean): WorkoutProgram {
        if (!active) return program
        return program.copy(
            days = program.days.map { day ->
                day.copy(exercises = day.exercises.map { it.copy(sets = deloadSets(it.sets)) })
            },
        )
    }

    private fun snapshotForDeload(
        source: AppData,
        block: DeloadBlock,
        early: Boolean,
    ): DeloadBlock = block.copy(
        phase = DeloadPhase.DELOAD,
        completedDeloadSessions = 0,
        baseWeightsKg = source.progress.mapValues { it.value.weightKg },
        early = early,
    )
}
