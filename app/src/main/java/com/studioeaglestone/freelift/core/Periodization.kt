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

/** How the working weights of a new cycle are chosen. */
enum class CycleWeightMode(val code: String) {
    /** Default: keep the pre-recovery weights and add any cycle increase. */
    PREVIOUS("previous"),
    /** Wave: return to the weight that started the finished cycle, then add the cycle increase. */
    CYCLE_START("cycle_start"),
    /** Start higher than the previous cycle start by a user-entered amount. */
    HIGHER("higher_from_start");

    companion object {
        fun fromCode(code: String?): CycleWeightMode =
            entries.firstOrNull { it.code == code } ?: PREVIOUS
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
    /** Working weights when this block started, used as the base of a wave cycle. */
    val startWeightsKg: Map<String, Double> = emptyMap(),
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
    val PRESET_TRAINING_WEEKS = listOf(8, 12, 16)
    val PRESET_DELOAD_WEEKS = listOf(1, 2)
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

    fun initialBlock(
        now: Long,
        startWeightsKg: Map<String, Double> = emptyMap(),
    ): DeloadBlock = DeloadBlock(
        blockNumber = 1,
        phase = DeloadPhase.TRAINING,
        startedAt = now,
        startWeightsKg = startWeightsKg,
    )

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
        val existing = data.deloadBlock ?: return data.copy(
            deloadBlock = initialBlock(now, data.progress.mapValues { it.value.weightKg }),
        )
        val block = if (existing.startWeightsKg.isEmpty()) {
            existing.copy(startWeightsKg = cycleStartWeights(data, existing))
        } else {
            existing
        }
        val synced = if (block !== existing) data.copy(deloadBlock = block) else data
        val weekly = synced.schedule.weeklyTarget()
        val trainTarget = trainingTarget(trainingWeeks, weekly)
        val recoveryTarget = deloadTarget(deloadWeeks, weekly)
        return when (block.phase) {
            DeloadPhase.TRAINING -> {
                if (block.completedTrainingSessions >= trainTarget) {
                    synced.copy(deloadBlock = snapshotForDeload(synced, block, early = false))
                } else {
                    synced
                }
            }
            DeloadPhase.DELOAD -> {
                if (block.completedDeloadSessions >= recoveryTarget) {
                    synced.copy(deloadBlock = block.copy(phase = DeloadPhase.COMPLETE))
                } else {
                    synced
                }
            }
            DeloadPhase.COMPLETE -> synced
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
        val earliest = earliestWeightsSince(data, startDayMillis)
        val startWeights = data.progress.mapValues { (id, value) ->
            earliest[id] ?: value.weightKg
        }
        return data.copy(
            deloadBlock = block.copy(
                startedAt = startDayMillis,
                phase = DeloadPhase.TRAINING,
                completedTrainingSessions = completed,
                completedDeloadSessions = 0,
                baseWeightsKg = emptyMap(),
                early = false,
                startWeightsKg = startWeights,
            ),
        )
    }

    /** Weights at the start of [block], falling back to the first sessions of the block. */
    fun cycleStartWeights(data: AppData, block: DeloadBlock): Map<String, Double> {
        if (block.startWeightsKg.isNotEmpty()) return block.startWeightsKg
        val earliest = earliestWeightsSince(data, block.startedAt)
        return data.progress.mapValues { (id, value) -> earliest[id] ?: value.weightKg }
    }

    private fun earliestWeightsSince(data: AppData, sinceDayMillis: Long): Map<String, Double> {
        val sessions = data.history
            .filter { session ->
                !session.recoveryWeek &&
                    CycleMath.startOfDayMillis(session.dayAnchorMillis()) >= sinceDayMillis
            }
            .sortedBy { it.dayAnchorMillis() }
        val earliest = mutableMapOf<String, Double>()
        sessions.forEach { session ->
            session.entries.forEach { entry ->
                if (entry.exerciseType == ExerciseType.WEIGHT_REPS &&
                    entry.weightKg > 0.0 &&
                    entry.exerciseId !in earliest
                ) {
                    earliest[entry.exerciseId] = entry.weightKg
                }
            }
        }
        return earliest
    }

    /**
     * Applies the new-cycle weight rule when a recovery week ends. [data] must already hold the
     * new block. In [CycleWeightMode.CYCLE_START] mode each weighted exercise returns to the
     * weight it started the finished cycle with; otherwise the current weight is used. The cycle
     * increase is added on top, failure streaks reset, and the new block records its start weights.
     */
    fun withCycleStartWeights(
        data: AppData,
        previousStartWeightsKg: Map<String, Double>,
        weightedExerciseIds: Set<String>,
        mode: CycleWeightMode,
        increaseKg: Double,
        unit: WeightUnit,
    ): AppData {
        val block = data.deloadBlock ?: return data
        val progress = data.progress.mapValues { (id, value) ->
            if (id in weightedExerciseIds) {
                val base = when (mode) {
                    CycleWeightMode.PREVIOUS -> value.weightKg
                    CycleWeightMode.CYCLE_START,
                    CycleWeightMode.HIGHER,
                    -> previousStartWeightsKg[id] ?: value.weightKg
                }
                value.copy(
                    weightKg = WeightMath.roundToIncrement(base + increaseKg, unit),
                    consecutiveFailures = 0,
                )
            } else {
                value
            }
        }
        val startWeights = progress.mapValues { it.value.weightKg }
        return data.copy(
            progress = progress,
            deloadBlock = block.copy(startWeightsKg = startWeights),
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
