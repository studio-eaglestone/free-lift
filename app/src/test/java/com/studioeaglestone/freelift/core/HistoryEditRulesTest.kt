package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryEditRulesTest {

    private val session = WorkoutSession(
        id = 10L,
        dayIndex = 0,
        dayTitle = "Workout A",
        startedAt = 1_000L,
        finishedAt = 2_000L,
        entries = listOf(
            SessionEntry(
                exerciseId = "squat",
                weightKg = 100.0,
                completedSets = 5,
                targetSets = 5,
                targetReps = 5,
                failed = false,
                nextWeightKg = 102.5,
                exerciseType = ExerciseType.WEIGHT_REPS,
                nextTargetValue = 5,
            ),
            SessionEntry(
                exerciseId = "plank",
                weightKg = 0.0,
                completedSets = 3,
                targetSets = 3,
                targetReps = 30,
                failed = false,
                nextWeightKg = 0.0,
                exerciseType = ExerciseType.TIME,
                nextTargetValue = 35,
            ),
        ),
    )

    @Test
    fun `weight is clamped to zero and target to at least one`() {
        assertEquals(0.0, HistoryEditRules.clampWeightKg(-10.0), 0.001)
        assertEquals(1, HistoryEditRules.clampTargetValue(0))
        assertEquals(5, HistoryEditRules.clampTargetValue(5))
        assertEquals(0, HistoryEditRules.clampCompletedSets(-2, 5))
        assertEquals(5, HistoryEditRules.clampCompletedSets(8, 5))
        assertEquals(6, HistoryEditRules.clampCompletedSets(8, 5, extraSets = 1))
    }

    @Test
    fun `editing completed sets keeps extra allowance and syncs recorded reps`() {
        val original = SessionEntry(
            exerciseId = "squat",
            weightKg = 60.0,
            completedSets = 6,
            targetSets = 5,
            targetReps = 5,
            failed = false,
            nextWeightKg = 62.5,
            repsPerSet = listOf(5, 7, 5, 5, 5, 3),
            extraSets = 1,
        )
        val shortened = HistoryEditRules.editEntry(original, completedSets = 4)
        assertEquals(4, shortened.completedSets)
        assertEquals(listOf(5, 7, 5, 5), shortened.repsPerSet)

        val expanded = HistoryEditRules.editEntry(original, targetReps = 8)
        assertEquals(listOf(5, 7, 5, 5, 5, 3), expanded.repsPerSet)
    }

    @Test
    fun `editing entry clamps values and keeps progression fields`() {
        val squat = session.entries.first()
        val edited = HistoryEditRules.editEntry(
            entry = squat,
            weightKg = 95.0,
            targetReps = 6,
            completedSets = 9,
            failed = true,
        )
        assertEquals(95.0, edited.weightKg, 0.001)
        assertEquals(6, edited.targetReps)
        assertEquals(5, edited.completedSets)
        assertTrue(edited.failed)
        assertEquals(102.5, edited.nextWeightKg, 0.001)
        assertEquals(5, edited.nextTargetValue)
        assertEquals(100.0, squat.weightKg, 0.001)
    }

    @Test
    fun `non weighted entry keeps zero weight even if weight is edited`() {
        val plank = session.entries.first { it.exerciseId == "plank" }
        val edited = HistoryEditRules.editEntry(plank, weightKg = 50.0, targetReps = 45, completedSets = 2)
        assertEquals(0.0, edited.weightKg, 0.001)
        assertEquals(45, edited.targetReps)
        assertEquals(2, edited.completedSets)
        assertEquals(35, edited.nextTargetValue)
    }

    @Test
    fun `editing session changes only the target exercise`() {
        val updated = HistoryEditRules.editSessionEntry(
            session = session,
            exerciseId = "squat",
            weightKg = 97.5,
            targetReps = 5,
            completedSets = 4,
            failed = false,
        )
        assertEquals(10L, updated.id)
        assertEquals(97.5, updated.entries.first { it.exerciseId == "squat" }.weightKg, 0.001)
        assertEquals(4, updated.entries.first { it.exerciseId == "squat" }.completedSets)
        assertEquals(session.entries.first { it.exerciseId == "plank" }, updated.entries.first { it.exerciseId == "plank" })
        assertFalse(updated.entries.first { it.exerciseId == "squat" }.failed)
    }
}
