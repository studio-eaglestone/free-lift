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

        assertFalse(WorkoutInsights.hasFailure(success))
        assertTrue(WorkoutInsights.hasFailure(markedFailed))
        assertTrue(WorkoutInsights.hasFailure(incomplete))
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
}
