package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodizationTest {

    private val program = TestTemplates.load()

    @Test
    fun `custom training and recovery weeks accept wider ranges and clamp`() {
        assertEquals(12, PeriodizationCalculator.normalizedTrainingWeeks(12))
        assertEquals(24, PeriodizationCalculator.normalizedTrainingWeeks(99))
        assertEquals(1, PeriodizationCalculator.normalizedTrainingWeeks(0))
        assertEquals(4, PeriodizationCalculator.normalizedDeloadWeeks(4))
        assertEquals(8, PeriodizationCalculator.normalizedDeloadWeeks(99))
        assertEquals(1, PeriodizationCalculator.normalizedDeloadWeeks(0))

        val data = AppData(schedule = WorkoutScheduleSettings(mode = ScheduleMode.WEEKDAYS, weekdays = setOf(1, 3, 5)))
        val status = PeriodizationCalculator.status(data, true, 12, 3)
        assertEquals(36, status.trainingTarget)
        assertEquals(9, status.deloadTarget)
    }

    @Test
    fun `estimated days follow the weekly session pace`() {
        assertEquals(0, PeriodizationCalculator.estimatedDays(0, 3))
        assertEquals(7, PeriodizationCalculator.estimatedDays(3, 3))
        assertEquals(5, PeriodizationCalculator.estimatedDays(2, 3))
        assertEquals(3, PeriodizationCalculator.estimatedDays(1, 3))
    }

    @Test
    fun `deload sets drop by at least one and never increase`() {
        assertEquals(3, PeriodizationCalculator.deloadSets(5))
        assertEquals(2, PeriodizationCalculator.deloadSets(3))
        assertEquals(1, PeriodizationCalculator.deloadSets(2))
        assertEquals(1, PeriodizationCalculator.deloadSets(1))
    }

    @Test
    fun `deload weight is ninety percent rounded to unit increment`() {
        assertEquals(90.0, PeriodizationCalculator.deloadWeightKg(100.0, WeightUnit.KG), 0.001)
        assertEquals(92.5, PeriodizationCalculator.deloadWeightKg(102.5, WeightUnit.KG), 0.001)
        assertEquals(45.0, PeriodizationCalculator.deloadWeightKg(50.0, WeightUnit.KG), 0.001)
    }

    @Test
    fun `targets use completed sessions from schedule`() {
        val data = AppData(schedule = WorkoutScheduleSettings(mode = ScheduleMode.WEEKDAYS, weekdays = setOf(1, 3, 5)))
        val status = PeriodizationCalculator.status(
            data = data,
            periodicDeloadEnabled = true,
            trainingWeeks = 8,
            deloadWeeks = 1,
        )
        assertEquals(24, status.trainingTarget)
        assertEquals(3, status.deloadTarget)
        val short = PeriodizationCalculator.status(
            data = data,
            periodicDeloadEnabled = true,
            trainingWeeks = 4,
            deloadWeeks = 2,
        )
        assertEquals(12, short.trainingTarget)
        assertEquals(6, short.deloadTarget)
    }

    @Test
    fun `finishing training workouts snapshots weights and advances phases`() {
        var data = AppData(
            progress = mapOf(
                "squat" to ExerciseProgress(100.0),
                "bench" to ExerciseProgress(60.0),
                "row" to ExerciseProgress(70.0),
            ),
            schedule = WorkoutScheduleSettings(mode = ScheduleMode.WEEKDAYS, weekdays = setOf(1, 2, 3)),
        )
        data = PeriodizationCalculator.reconcile(data, true, 4, 1, now = 1L)
        assertEquals(DeloadPhase.TRAINING, data.deloadBlock?.phase)

        val weekly = data.schedule.weeklyTarget()
        val trainingTarget = PeriodizationCalculator.trainingTarget(4, weekly)
        repeat(trainingTarget - 1) { index ->
            val before = data
            data = PeriodizationCalculator.onWorkoutFinished(before, before, true, 4, 1)
            assertEquals(DeloadPhase.TRAINING, data.deloadBlock?.phase)
            assertEquals(index + 1, data.deloadBlock?.completedTrainingSessions)
        }
        val beforeDeload = data
        data = PeriodizationCalculator.onWorkoutFinished(beforeDeload, beforeDeload, true, 4, 1)
        assertEquals(DeloadPhase.DELOAD, data.deloadBlock?.phase)
        assertEquals(100.0, data.deloadBlock?.baseWeightsKg?.get("squat") ?: 0.0, 0.001)
        assertFalse(data.deloadBlock?.early ?: true)

        val recoveryTarget = PeriodizationCalculator.deloadTarget(1, weekly)
        repeat(recoveryTarget) {
            val before = data
            data = PeriodizationCalculator.onWorkoutFinished(before, before, true, 4, 1)
        }
        assertEquals(DeloadPhase.COMPLETE, data.deloadBlock?.phase)

        val next = PeriodizationCalculator.startNextBlockAfterComplete(data, true, now = 99L)
        assertEquals(DeloadPhase.TRAINING, next.deloadBlock?.phase)
        assertEquals(2, next.deloadBlock?.blockNumber)
        assertEquals(0, next.deloadBlock?.completedTrainingSessions)
        assertTrue(next.deloadBlock?.baseWeightsKg?.isEmpty() ?: false)
    }

    @Test
    fun `setting a cycle start date recounts training sessions from that day`() {
        val day = 24 * 60 * 60 * 1000L
        val base = AppData(
            schedule = WorkoutScheduleSettings(mode = ScheduleMode.WEEKDAYS, weekdays = setOf(1, 2, 3)),
            deloadBlock = DeloadBlock(
                blockNumber = 2,
                phase = DeloadPhase.DELOAD,
                startedAt = 10 * day,
                completedTrainingSessions = 24,
                completedDeloadSessions = 1,
                baseWeightsKg = mapOf("squat" to 100.0),
            ),
            history = listOf(
                WorkoutSession(1L, 0, "A", 2 * day, 2 * day + 1000, emptyList()),
                WorkoutSession(2L, 1, "B", 3 * day, 3 * day + 1000, emptyList(), recoveryWeek = true),
                WorkoutSession(3L, 0, "A", 5 * day, 5 * day + 1000, emptyList()),
            ),
        )

        val updated = PeriodizationCalculator.withStartDate(base, 4 * day)
        assertEquals(4 * day, updated.deloadBlock?.startedAt)
        assertEquals(DeloadPhase.TRAINING, updated.deloadBlock?.phase)
        assertEquals(1, updated.deloadBlock?.completedTrainingSessions)
        assertEquals(0, updated.deloadBlock?.completedDeloadSessions)
        assertTrue(updated.deloadBlock?.baseWeightsKg?.isEmpty() ?: false)
    }

    @Test
    fun `next cycle increase adds weight to weighted exercises only`() {
        val progress = mapOf(
            "squat" to ExerciseProgress(100.0, consecutiveFailures = 2),
            "bench" to ExerciseProgress(60.0),
            "plank" to ExerciseProgress(0.0),
        )
        val updated = PeriodizationCalculator.withCycleIncrease(
            progress = progress,
            weightedExerciseIds = setOf("squat", "bench"),
            increaseKg = 5.0,
            unit = WeightUnit.KG,
        )
        assertEquals(105.0, updated.getValue("squat").weightKg, 0.001)
        assertEquals(0, updated.getValue("squat").consecutiveFailures)
        assertEquals(65.0, updated.getValue("bench").weightKg, 0.001)
        assertEquals(0.0, updated.getValue("plank").weightKg, 0.001)
    }

    @Test
    fun `wave cycle returns to the cycle start weight plus the increase`() {
        val data = AppData(
            progress = mapOf(
                "squat" to ExerciseProgress(80.0, consecutiveFailures = 2),
                "bench" to ExerciseProgress(60.0),
                "plank" to ExerciseProgress(0.0),
            ),
            deloadBlock = DeloadBlock(
                blockNumber = 2,
                phase = DeloadPhase.TRAINING,
                startedAt = 1L,
                startWeightsKg = mapOf("squat" to 60.0, "bench" to 40.0),
            ),
        )
        val wave = PeriodizationCalculator.withCycleStartWeights(
            data = data,
            previousStartWeightsKg = data.deloadBlock!!.startWeightsKg,
            weightedExerciseIds = setOf("squat", "bench"),
            mode = CycleWeightMode.CYCLE_START,
            increaseKg = 2.5,
            unit = WeightUnit.KG,
        )
        assertEquals(62.5, wave.progress.getValue("squat").weightKg, 0.001)
        assertEquals(0, wave.progress.getValue("squat").consecutiveFailures)
        assertEquals(42.5, wave.progress.getValue("bench").weightKg, 0.001)
        assertEquals(0.0, wave.progress.getValue("plank").weightKg, 0.001)
        assertEquals(62.5, wave.deloadBlock?.startWeightsKg?.get("squat") ?: 0.0, 0.001)
        assertEquals(42.5, wave.deloadBlock?.startWeightsKg?.get("bench") ?: 0.0, 0.001)
    }

    @Test
    fun `previous-weight cycle adds the increase to the current weight`() {
        val data = AppData(
            progress = mapOf(
                "squat" to ExerciseProgress(80.0),
                "bench" to ExerciseProgress(60.0),
            ),
            deloadBlock = DeloadBlock(blockNumber = 2, phase = DeloadPhase.TRAINING, startedAt = 1L),
        )
        val next = PeriodizationCalculator.withCycleStartWeights(
            data = data,
            previousStartWeightsKg = mapOf("squat" to 60.0, "bench" to 40.0),
            weightedExerciseIds = setOf("squat", "bench"),
            mode = CycleWeightMode.PREVIOUS,
            increaseKg = 5.0,
            unit = WeightUnit.KG,
        )
        assertEquals(85.0, next.progress.getValue("squat").weightKg, 0.001)
        assertEquals(65.0, next.progress.getValue("bench").weightKg, 0.001)
        assertEquals(85.0, next.deloadBlock?.startWeightsKg?.get("squat") ?: 0.0, 0.001)
    }

    @Test
    fun `reconcile stores start weights and backfills a legacy block`() {
        val fresh = AppData(progress = mapOf("squat" to ExerciseProgress(60.0)))
        val reconciled = PeriodizationCalculator.reconcile(fresh, true, 8, 1, now = 10L)
        assertEquals(60.0, reconciled.deloadBlock?.startWeightsKg?.get("squat") ?: 0.0, 0.001)

        val legacy = AppData(
            progress = mapOf("squat" to ExerciseProgress(70.0)),
            deloadBlock = DeloadBlock(blockNumber = 1, phase = DeloadPhase.TRAINING, startedAt = 0L),
            history = listOf(
                WorkoutSession(
                    id = 1L,
                    dayIndex = 0,
                    dayTitle = "A",
                    startedAt = 86_400_000L,
                    finishedAt = 86_401_000L,
                    entries = listOf(
                        SessionEntry("squat", 60.0, 5, 5, 5, false, 62.5),
                    ),
                ),
            ),
        )
        val backfilled = PeriodizationCalculator.reconcile(legacy, true, 8, 1, now = 10L)
        assertEquals(60.0, backfilled.deloadBlock?.startWeightsKg?.get("squat") ?: 0.0, 0.001)
    }

    @Test
    fun `cycle start date captures the first session weights from that day`() {
        val day = 24 * 60 * 60 * 1000L
        val data = AppData(
            progress = mapOf("squat" to ExerciseProgress(70.0)),
            deloadBlock = DeloadBlock(blockNumber = 2, phase = DeloadPhase.TRAINING, startedAt = 10 * day),
            history = listOf(
                WorkoutSession(
                    id = 1L,
                    dayIndex = 0,
                    dayTitle = "A",
                    startedAt = 5 * day,
                    finishedAt = 5 * day + 1000,
                    entries = listOf(SessionEntry("squat", 60.0, 5, 5, 5, false, 62.5)),
                ),
                WorkoutSession(
                    id = 2L,
                    dayIndex = 0,
                    dayTitle = "A",
                    startedAt = 6 * day,
                    finishedAt = 6 * day + 1000,
                    entries = listOf(SessionEntry("squat", 65.0, 5, 5, 5, false, 67.5)),
                ),
            ),
        )
        val updated = PeriodizationCalculator.withStartDate(data, 4 * day)
        assertEquals(60.0, updated.deloadBlock?.startWeightsKg?.get("squat") ?: 0.0, 0.001)
    }

    @Test
    fun `early recovery ends training and cannot run twice`() {
        var data = AppData(
            progress = mapOf("squat" to ExerciseProgress(100.0)),
            deloadBlock = DeloadBlock(blockNumber = 1, phase = DeloadPhase.TRAINING, startedAt = 1L),
        )
        data = PeriodizationCalculator.startDeloadEarly(data, true)
        assertEquals(DeloadPhase.DELOAD, data.deloadBlock?.phase)
        assertTrue(data.deloadBlock?.early ?: false)
        assertEquals(100.0, data.deloadBlock?.baseWeightsKg?.get("squat") ?: 0.0, 0.001)

        val unchanged = PeriodizationCalculator.startDeloadEarly(data, true)
        assertEquals(data, unchanged)
    }

    @Test
    fun `disabling clears the block and enabling starts one`() {
        val active = PeriodizationCalculator.reconcile(AppData(), true, 8, 1, now = 5L)
        assertEquals(1, active.deloadBlock?.blockNumber)
        assertEquals(5L, active.deloadBlock?.startedAt)
        assertEquals(DeloadPhase.TRAINING, active.deloadBlock?.phase)

        val off = PeriodizationCalculator.reconcile(active, false, 8, 1, now = 6L)
        assertNull(off.deloadBlock)
    }

    @Test
    fun `shortening training period transitions to recovery immediately`() {
        val data = AppData(
            deloadBlock = DeloadBlock(
                blockNumber = 1,
                phase = DeloadPhase.TRAINING,
                startedAt = 1L,
                completedTrainingSessions = 18,
            ),
            progress = mapOf("squat" to ExerciseProgress(100.0)),
        )
        val reconciled = PeriodizationCalculator.reconcile(data, true, 4, 1, now = 10L)
        assertEquals(DeloadPhase.DELOAD, reconciled.deloadBlock?.phase)
        assertEquals(100.0, reconciled.deloadBlock?.baseWeightsKg?.get("squat") ?: 0.0, 0.001)
    }

    @Test
    fun `recovery program has fewer sets and finish freezes progress`() {
        val deloadProgram = PeriodizationCalculator.withDeloadSets(program, active = true)
        val squat = deloadProgram.exercisesFor(0).first { it.id == "squat" }
        assertEquals(3, squat.sets)
        val deadlift = deloadProgram.exercisesFor(1).first { it.id == "deadlift" }
        assertEquals(1, deadlift.sets)

        val engine = WorkoutEngine()
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(100.0)))
        data = engine.startWorkout(data, now = 100L)
        val exercise = deloadProgram.exercisesFor(0).first { it.id == "squat" }
        val workingWeight = PeriodizationCalculator.deloadWeightKg(data.weightFor(exercise), WeightUnit.KG)
        repeat(exercise.sets) {
            data = engine.completeSet(data, "squat", now = 100L, program = deloadProgram)
        }
        val finished = engine.finishWorkout(
            data = data,
            now = 200L,
            unit = WeightUnit.KG,
            program = deloadProgram,
            weightFor = { 90.0 },
            advanceProgress = false,
            recoveryWeek = true,
        )
        assertEquals(100.0, finished.progress.getValue("squat").weightKg, 0.001)
        assertEquals(0, finished.progress.getValue("squat").consecutiveFailures)
        assertTrue(finished.history.first().recoveryWeek)
        val entry = finished.history.first().entries.first { it.exerciseId == "squat" }
        assertEquals(90.0, entry.weightKg, 0.001)
        assertEquals(3, entry.targetSets)
        assertEquals(workingWeight, entry.weightKg, 0.001)
    }
}
