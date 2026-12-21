package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutInsightsTest {

    private val squat = Exercise(
        id = "squat",
        nameKey = "exercise.squat",
        sets = 5,
        reps = 5,
        defaultWeightKg = 20.0,
    )
    private val bench = Exercise(
        id = "bench",
        nameKey = "exercise.bench",
        sets = 5,
        reps = 5,
        defaultWeightKg = 20.0,
    )
    private val pullup = Exercise(
        id = "pullup",
        nameKey = null,
        name = "Pull-Up",
        sets = 3,
        reps = 8,
        defaultWeightKg = 0.0,
        type = ExerciseType.REPS,
    )
    private val plank = Exercise(
        id = "plank",
        nameKey = null,
        name = "Plank",
        sets = 3,
        reps = 30,
        defaultWeightKg = 0.0,
        type = ExerciseType.TIME,
    )

    private fun entry(
        id: String,
        weightKg: Double = 60.0,
        completedSets: Int = 5,
        targetSets: Int = 5,
        targetReps: Int = 5,
        type: ExerciseType = ExerciseType.WEIGHT_REPS,
        failed: Boolean = false,
    ) = SessionEntry(
        exerciseId = id,
        weightKg = weightKg,
        completedSets = completedSets,
        targetSets = targetSets,
        targetReps = targetReps,
        failed = failed,
        nextWeightKg = weightKg,
        exerciseType = type,
    )

    private fun session(
        id: Long,
        finishedAt: Long,
        entries: List<SessionEntry>,
        recoveryWeek: Boolean = false,
    ) = WorkoutSession(
        id = id,
        dayIndex = 0,
        dayTitle = "Workout A",
        startedAt = finishedAt - 60_000L,
        finishedAt = finishedAt,
        entries = entries,
        recoveryWeek = recoveryWeek,
    )

    @Test
    fun `last normal entry uses latest non-deload session regardless of list order`() {
        val history = listOf(
            session(1, 1_000L, listOf(entry("squat", weightKg = 50.0))),
            session(2, 3_000L, listOf(entry("squat", weightKg = 62.5)), recoveryWeek = true),
            session(3, 2_000L, listOf(entry("squat", weightKg = 60.0, completedSets = 4))),
        )

        val last = WorkoutInsights.lastNormalEntry(history, "squat")!!

        assertEquals(60.0, last.weightKg, 0.001)
        assertEquals(4, last.completedSets)
        assertEquals(5, last.targetSets)
    }

    @Test
    fun `last normal entry handles reps timed and empty history`() {
        val history = listOf(
            session(1, 2_000L, listOf(entry("pullup", weightKg = 0.0, completedSets = 3, targetSets = 3, targetReps = 8, type = ExerciseType.REPS))),
            session(2, 1_000L, listOf(entry("plank", weightKg = 0.0, completedSets = 2, targetSets = 3, targetReps = 30, type = ExerciseType.TIME))),
        )

        val pullup = WorkoutInsights.lastNormalEntry(history, "pullup")!!
        assertEquals(ExerciseType.REPS, pullup.exerciseType)
        assertEquals(8, pullup.targetReps)

        val plank = WorkoutInsights.lastNormalEntry(history, "plank")!!
        assertEquals(ExerciseType.TIME, plank.exerciseType)
        assertEquals(30, plank.targetReps)

        assertNull(WorkoutInsights.lastNormalEntry(emptyList(), "squat"))
        assertNull(WorkoutInsights.lastNormalEntry(history, "missing"))
        assertNull(WorkoutInsights.lastNormalEntry(history, ""))
    }

    @Test
    fun `last normal entry ignores malformed entries but keeps older valid one`() {
        val malformed = listOf(
            session(1, 3_000L, listOf(entry("squat", weightKg = Double.NaN))),
            session(2, 4_000L, listOf(entry("squat", targetSets = 0))),
            session(3, 5_000L, listOf(entry("squat", completedSets = 6, targetSets = 5))),
        )

        assertNull(WorkoutInsights.lastNormalEntry(malformed, "squat"))

        val withOlder = malformed + session(4, 2_000L, listOf(entry("squat", weightKg = 57.5)))
        val last = WorkoutInsights.lastNormalEntry(withOlder, "squat")!!
        assertEquals(57.5, last.weightKg, 0.001)
    }

    @Test
    fun `set progress counts active deload sets and ignores excess`() {
        val exercises = listOf(squat.copy(sets = 3), bench.copy(sets = 3))
        val active = ActiveWorkout(
            dayIndex = 0,
            startedAt = 1_000L,
            completedSets = mapOf("squat" to 3, "bench" to 1, "other" to 9),
        )

        val progress = WorkoutInsights.setProgress(exercises, active)

        assertEquals(4, progress.done)
        assertEquals(6, progress.total)
        assertTrue(WorkoutInsights.hasRemainingSets(exercises, active))

        val done = active.copy(completedSets = mapOf("squat" to 3, "bench" to 3))
        assertFalse(WorkoutInsights.hasRemainingSets(exercises, done))
    }

    @Test
    fun `next rest target walks warmups then working sets then the next exercise`() {
        val exercises = listOf(squat, bench)
        val weights = mapOf("squat" to 67.5, "bench" to 62.5)
        val targets = mapOf("squat" to 5, "bench" to 5)
        val weightFor: (Exercise) -> Double = { weights.getValue(it.id) }
        val targetFor: (Exercise) -> Int = { targets.getValue(it.id) }

        val afterWarmup = ActiveWorkout(
            dayIndex = 0,
            startedAt = 1_000L,
            completedWarmupSets = mapOf("squat" to 1),
        )
        val warmupTarget = WorkoutInsights.nextRestTarget(
            exercises, afterWarmup, warmupEnabled = true, unit = WeightUnit.KG,
            weightFor = weightFor, targetFor = targetFor,
        )
        assertTrue(warmupTarget is WorkoutInsights.RestTarget.Warmup)
        assertEquals(2, (warmupTarget as WorkoutInsights.RestTarget.Warmup).setNumber)

        val warmupsDone = afterWarmup.copy(completedWarmupSets = mapOf("squat" to 3))
        val firstSet = WorkoutInsights.nextRestTarget(
            exercises, warmupsDone, warmupEnabled = true, unit = WeightUnit.KG,
            weightFor = weightFor, targetFor = targetFor,
        )
        assertTrue(firstSet is WorkoutInsights.RestTarget.WorkingSet)
        assertEquals(1, (firstSet as WorkoutInsights.RestTarget.WorkingSet).setNumber)

        val duringSets = warmupsDone.copy(completedSets = mapOf("squat" to 2))
        val thirdSet = WorkoutInsights.nextRestTarget(
            exercises, duringSets, warmupEnabled = true, unit = WeightUnit.KG,
            weightFor = weightFor, targetFor = targetFor,
        )
        assertTrue(thirdSet is WorkoutInsights.RestTarget.WorkingSet)
        assertEquals(3, (thirdSet as WorkoutInsights.RestTarget.WorkingSet).setNumber)
        assertEquals(5, (thirdSet as WorkoutInsights.RestTarget.WorkingSet).totalSets)

        val squatDone = warmupsDone.copy(completedSets = mapOf("squat" to 5))
        val nextExercise = WorkoutInsights.nextRestTarget(
            exercises, squatDone, warmupEnabled = true, unit = WeightUnit.KG,
            weightFor = weightFor, targetFor = targetFor,
        )
        assertTrue(nextExercise is WorkoutInsights.RestTarget.NextExercise)
        assertEquals("bench", (nextExercise as WorkoutInsights.RestTarget.NextExercise).exercise.id)
        assertEquals(62.5, nextExercise.weightKg!!, 0.001)

        val benchWarmupDone = squatDone.copy(completedWarmupSets = mapOf("squat" to 3, "bench" to 1))
        val benchWarmup = WorkoutInsights.nextRestTarget(
            exercises, benchWarmupDone, warmupEnabled = true, unit = WeightUnit.KG,
            weightFor = weightFor, targetFor = targetFor,
        )
        assertTrue(benchWarmup is WorkoutInsights.RestTarget.Warmup)
        assertEquals(2, (benchWarmup as WorkoutInsights.RestTarget.Warmup).setNumber)

        val final = benchWarmupDone.copy(completedSets = mapOf("squat" to 5, "bench" to 5))
        assertNull(
            WorkoutInsights.nextRestTarget(
                exercises, final, warmupEnabled = true, unit = WeightUnit.KG,
                weightFor = weightFor, targetFor = targetFor,
            ),
        )
    }

    @Test
    fun `next rest target supports bodyweight and timed exercises`() {
        val exercises = listOf(pullup, plank)
        val targetFor: (Exercise) -> Int = { exercise -> if (exercise.id == pullup.id) 8 else 30 }
        val active = ActiveWorkout(
            dayIndex = 0,
            startedAt = 1_000L,
            completedSets = mapOf("pullup" to 3),
        )

        val target = WorkoutInsights.nextRestTarget(
            exercises = exercises,
            active = active,
            warmupEnabled = true,
            unit = WeightUnit.KG,
            weightFor = { 0.0 },
            targetFor = targetFor,
        )

        assertTrue(target is WorkoutInsights.RestTarget.NextExercise)
        target as WorkoutInsights.RestTarget.NextExercise
        assertNull(target.weightKg)
        assertEquals(ExerciseType.TIME, target.exercise.type)
        assertEquals(30, target.targetValue)
    }

    @Test
    fun `goal remaining hides reached or missing goals`() {
        assertEquals(7.5, WorkoutInsights.goalRemainingKg(67.5, 60.0)!!, 0.001)
        assertNull(WorkoutInsights.goalRemainingKg(60.0, 60.0))
        assertNull(WorkoutInsights.goalRemainingKg(55.0, 60.0))
        assertNull(WorkoutInsights.goalRemainingKg(null, 60.0))
        assertNull(WorkoutInsights.goalRemainingKg(Double.NaN, 60.0))
    }

    @Test
    fun `has failure detects failed and incomplete sets`() {
        val success = session(
            id = 1,
            finishedAt = 1_000L,
            entries = listOf(entry("squat", completedSets = 5, targetSets = 5)),
        )
        val markedFailed = session(
            id = 2,
            finishedAt = 2_000L,
            entries = listOf(entry("squat", completedSets = 5, targetSets = 5).copy(failed = true)),
        )
        val incomplete = session(
            id = 3,
            finishedAt = 3_000L,
            entries = listOf(entry("squat", completedSets = 4, targetSets = 5)),
        )

        val missed = session(
            id = 4,
            finishedAt = 4_000L,
            entries = listOf(
                entry("squat", completedSets = 5, targetSets = 5)
                    .copy(repsPerSet = listOf(5, 5, 5, 5, 3)),
            ),
        )

        assertFalse(WorkoutInsights.hasFailure(success))
        assertTrue(WorkoutInsights.hasFailure(markedFailed))
        assertTrue(WorkoutInsights.hasFailure(incomplete))
        assertTrue(WorkoutInsights.hasFailure(missed))
    }

    @Test
    fun `summary stats use duration volume and completed sets`() {
        val session = session(
            id = 1,
            finishedAt = 42 * 60_000L,
            entries = listOf(
                entry("squat", weightKg = 60.0, completedSets = 5, targetSets = 5, targetReps = 5),
                entry("bench", weightKg = 50.0, completedSets = 4, targetSets = 5, targetReps = 5),
            ),
        ).copy(startedAt = 0L)

        val stats = WorkoutInsights.summaryStats(session)

        assertEquals(42L, stats.minutes)
        assertEquals(60.0 * 5 * 5 + 50.0 * 4 * 5, stats.volumeKg, 0.001)
        assertEquals(9, stats.sets)

        val bodyweightSession = session(
            id = 2,
            finishedAt = 10 * 60_000L,
            entries = listOf(entry("pullup", weightKg = 0.0, completedSets = 3, targetSets = 3, targetReps = 8, type = ExerciseType.REPS)),
        ).copy(startedAt = 0L)
        val bodyweightStats = WorkoutInsights.summaryStats(bodyweightSession)
        assertEquals(10L, bodyweightStats.minutes)
        assertEquals(0.0, bodyweightStats.volumeKg, 0.001)
        assertEquals(3, bodyweightStats.sets)
    }

    private fun outcomeEntry(
        id: String = "squat",
        weightKg: Double = 60.0,
        targetSets: Int = 5,
        targetReps: Int = 5,
        completedSets: Int = 5,
        repsPerSet: List<Int> = listOf(5, 5, 5, 5, 5),
        failed: Boolean = false,
        type: ExerciseType = ExerciseType.WEIGHT_REPS,
    ) = SessionEntry(
        exerciseId = id,
        weightKg = weightKg,
        completedSets = completedSets,
        targetSets = targetSets,
        targetReps = targetReps,
        failed = failed,
        nextWeightKg = weightKg,
        exerciseType = type,
        repsPerSet = repsPerSet,
        extraSets = (completedSets - targetSets).coerceAtLeast(0),
    )

    @Test
    fun `entry outcomes cover met above missed incomplete and marked failed`() {
        val met = WorkoutInsights.entryOutcome(outcomeEntry())
        assertEquals(WorkoutOutcome.MET_PLAN, met.outcome)
        assertEquals(25, met.plannedValue)
        assertEquals(25, met.actualValue)
        assertEquals(0, met.bonusValue)
        assertEquals(0.0, met.bonusVolumeKg, 0.001)

        val above = WorkoutInsights.entryOutcome(outcomeEntry(repsPerSet = listOf(7, 5, 5, 5, 5)))
        assertEquals(WorkoutOutcome.ABOVE_PLAN, above.outcome)
        assertEquals(27, above.actualValue)
        assertEquals(2, above.bonusValue)
        assertEquals(120.0, above.bonusVolumeKg, 0.001)

        val missed = WorkoutInsights.entryOutcome(outcomeEntry(repsPerSet = listOf(5, 5, 5, 5, 3)))
        assertEquals(WorkoutOutcome.MISSED_REPS, missed.outcome)
        assertEquals(23, missed.actualValue)
        assertEquals(0, missed.bonusValue)

        val missedWithEqualTotal = WorkoutInsights.entryOutcome(
            outcomeEntry(repsPerSet = listOf(7, 5, 5, 5, 3)),
        )
        assertEquals(WorkoutOutcome.MISSED_REPS, missedWithEqualTotal.outcome)
        assertEquals(25, missedWithEqualTotal.actualValue)
        assertEquals(0, missedWithEqualTotal.bonusValue)

        val incomplete = WorkoutInsights.entryOutcome(
            outcomeEntry(completedSets = 4, repsPerSet = listOf(5, 5, 5, 5)),
        )
        assertEquals(WorkoutOutcome.INCOMPLETE, incomplete.outcome)
        assertEquals(0, incomplete.bonusValue)

        val marked = WorkoutInsights.entryOutcome(outcomeEntry(failed = true))
        assertEquals(WorkoutOutcome.MARKED_FAILED, marked.outcome)
        assertEquals(0, marked.bonusValue)

        val extraShortSet = WorkoutInsights.entryOutcome(
            outcomeEntry(completedSets = 6, repsPerSet = listOf(5, 5, 5, 5, 5, 3)),
        )
        assertEquals(WorkoutOutcome.ABOVE_PLAN, extraShortSet.outcome)
        assertEquals(1, extraShortSet.completedExtraSets)
        assertEquals(3, extraShortSet.bonusValue)
        assertEquals(180.0, extraShortSet.bonusVolumeKg, 0.001)
    }

    @Test
    fun `session bonus totals reps seconds volume and ignores failed sessions`() {
        val weighted = session(
            id = 1,
            finishedAt = 1_000L,
            entries = listOf(
                outcomeEntry("squat", weightKg = 60.0, repsPerSet = listOf(7, 5, 5, 5, 5)),
                outcomeEntry("bench", weightKg = 50.0, repsPerSet = listOf(5, 5, 5, 5, 6)),
            ),
        )
        val weightedBonus = WorkoutInsights.sessionBonus(weighted)
        assertEquals(WorkoutOutcome.ABOVE_PLAN, weightedBonus.outcome)
        assertTrue(weightedBonus.hasBonus)
        assertEquals(3, weightedBonus.bonusReps)
        assertEquals(0, weightedBonus.bonusSeconds)
        assertEquals(170.0, weightedBonus.bonusVolumeKg, 0.001)

        val mixedFailure = session(
            id = 2,
            finishedAt = 2_000L,
            entries = listOf(
                outcomeEntry("squat", repsPerSet = listOf(7, 5, 5, 5, 5)),
                outcomeEntry("bench", repsPerSet = listOf(5, 5, 5, 5, 3), failed = true),
            ),
        )
        val failedBonus = WorkoutInsights.sessionBonus(mixedFailure)
        assertNull(failedBonus.outcome)
        assertFalse(failedBonus.hasBonus)
        assertEquals(0, failedBonus.bonusReps)
        assertEquals(0.0, failedBonus.bonusVolumeKg, 0.001)

        val timed = session(
            id = 3,
            finishedAt = 3_000L,
            entries = listOf(
                outcomeEntry(
                    "plank",
                    weightKg = 0.0,
                    targetSets = 3,
                    targetReps = 60,
                    completedSets = 3,
                    repsPerSet = listOf(60, 60, 70),
                    type = ExerciseType.TIME,
                ),
            ),
        )
        val timedBonus = WorkoutInsights.sessionBonus(timed)
        assertEquals(WorkoutOutcome.ABOVE_PLAN, timedBonus.outcome)
        assertEquals(0, timedBonus.bonusReps)
        assertEquals(10, timedBonus.bonusSeconds)
        assertEquals(0.0, timedBonus.bonusVolumeKg, 0.001)

        val bodyweight = session(
            id = 4,
            finishedAt = 4_000L,
            entries = listOf(
                outcomeEntry(
                    "pullup",
                    weightKg = 0.0,
                    targetSets = 3,
                    targetReps = 8,
                    completedSets = 3,
                    repsPerSet = listOf(8, 8, 10),
                    type = ExerciseType.REPS,
                ),
            ),
        )
        val bodyweightBonus = WorkoutInsights.sessionBonus(bodyweight)
        assertEquals(WorkoutOutcome.ABOVE_PLAN, bodyweightBonus.outcome)
        assertEquals(2, bodyweightBonus.bonusReps)
        assertEquals(0.0, bodyweightBonus.bonusVolumeKg, 0.001)

        val legacy = session(
            id = 5,
            finishedAt = 5_000L,
            entries = listOf(outcomeEntry(repsPerSet = emptyList())),
        )
        val legacyBonus = WorkoutInsights.sessionBonus(legacy)
        assertEquals(WorkoutOutcome.MET_PLAN, legacyBonus.outcome)
        assertFalse(legacyBonus.hasBonus)
        assertEquals(0, legacyBonus.bonusReps)
    }
}
