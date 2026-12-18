package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutEngineTest {

    private val engine = WorkoutEngine()

    @Test
    fun `completing every set increases weight and advances to day B`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        assertEquals(ProgramDay.A, data.activeWorkout?.programDay)

        repeat(5) { data = engine.completeSet(data, "squat", now = 100L) }
        repeat(5) { data = engine.completeSet(data, "bench", now = 100L) }
        repeat(5) { data = engine.completeSet(data, "row", now = 100L) }

        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG)

        assertNull(finished.activeWorkout)
        assertEquals(ProgramDay.B, finished.nextDay)
        assertEquals(22.5, finished.progress.getValue("squat").weightKg, 0.001)
        assertEquals(22.5, finished.progress.getValue("bench").weightKg, 0.001)
        assertEquals(32.5, finished.progress.getValue("row").weightKg, 0.001)
        assertEquals(0, finished.progress.getValue("squat").consecutiveFailures)
        assertEquals(1, finished.history.size)

        val session = finished.history.first()
        assertEquals(ProgramDay.A, session.programDay)
        assertTrue(session.entries.all { !it.failed })
        assertEquals(22.5, session.entries.first { it.exerciseId == "squat" }.nextWeightKg, 0.001)
    }

    @Test
    fun `incomplete workout counts as failure and keeps weight`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 100L) }
        repeat(5) { data = engine.completeSet(data, "bench", now = 100L) }
        data = engine.completeSet(data, "row", now = 100L)

        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG)

        val rowProgress = finished.progress.getValue("row")
        assertEquals(30.0, rowProgress.weightKg, 0.001)
        assertEquals(1, rowProgress.consecutiveFailures)
        assertTrue(finished.history.first().entries.first { it.exerciseId == "row" }.failed)
        assertEquals(22.5, finished.progress.getValue("squat").weightKg, 0.001)
        assertEquals(ProgramDay.B, finished.nextDay)
    }

    @Test
    fun `three consecutive failures trigger a deload`() {
        var data = AppData()
        repeat(3) {
            data = engine.startWorkout(data, now = 100L)
            data = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG)
        }
        val squat = data.progress.getValue("squat")
        assertEquals(20.0, squat.weightKg, 0.001)
        assertEquals(0, squat.consecutiveFailures)
        assertTrue(data.history.first().entries.first { it.exerciseId == "squat" }.deloaded)
    }

    @Test
    fun `failed flag is kept even when all sets are complete`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 100L) }
        data = engine.toggleFailed(data, "squat", now = 100L)
        assertTrue(data.activeWorkout!!.failedExercises.contains("squat"))

        data = engine.toggleFailed(data, "squat", now = 100L)
        assertFalse(data.activeWorkout!!.failedExercises.contains("squat"))
    }

    @Test
    fun `completeSet ignores exercises that are not in the current day`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        data = engine.completeSet(data, "deadlift", now = 100L)
        assertNull(data.activeWorkout!!.completedSets["deadlift"])
    }

    @Test
    fun `adjustWeight rounds and does not go below the bar`() {
        var data = AppData()
        data = engine.adjustWeight(data, "squat", 2.5, WeightUnit.KG)
        assertEquals(22.5, data.progress.getValue("squat").weightKg, 0.001)

        data = engine.adjustWeight(data, "squat", -100.0, WeightUnit.KG)
        assertEquals(20.0, data.progress.getValue("squat").weightKg, 0.001)
    }

    @Test
    fun `day B contains deadlift with one set`() {
        val dayB = engine.exercisesFor(ProgramDay.B)
        assertEquals(listOf("squat", "ohp", "deadlift"), dayB.map { it.id })
        val deadlift = dayB.first { it.id == "deadlift" }
        assertEquals(1, deadlift.sets)
        assertEquals(5, deadlift.reps)
    }

    @Test
    fun `pound mode increments by five pounds`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 100L) }
        repeat(5) { data = engine.completeSet(data, "bench", now = 100L) }
        repeat(5) { data = engine.completeSet(data, "row", now = 100L) }

        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.LB)
        val squatKg = finished.progress.getValue("squat").weightKg
        assertNotNull(finished.history.firstOrNull())
        assertEquals(50.0, WeightMath.displayWeight(squatKg, WeightUnit.LB), 0.001)
    }
}
