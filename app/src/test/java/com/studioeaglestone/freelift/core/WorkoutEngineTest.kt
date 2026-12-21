package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutEngineTest {

    private val engine = WorkoutEngine()
    private val program = TestTemplates.load()

    @Test
    fun `completing every set increases weight and advances to day B`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        assertEquals(0, data.activeWorkout?.dayIndex)

        repeat(5) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        repeat(5) { data = engine.completeSet(data, "bench", now = 100L, program = program) }
        repeat(5) { data = engine.completeSet(data, "row", now = 100L, program = program) }

        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = program)

        assertNull(finished.activeWorkout)
        assertEquals(1, finished.nextDayIndex)
        assertEquals(22.5, finished.progress.getValue("squat").weightKg, 0.001)
        assertEquals(22.5, finished.progress.getValue("bench").weightKg, 0.001)
        assertEquals(32.5, finished.progress.getValue("row").weightKg, 0.001)
        assertEquals(0, finished.progress.getValue("squat").consecutiveFailures)
        assertEquals(1, finished.history.size)

        val session = finished.history.first()
        assertEquals(0, session.dayIndex)
        assertEquals("운동 A", session.dayTitle)
        assertTrue(session.entries.all { !it.failed })
        assertEquals(22.5, session.entries.first { it.exerciseId == "squat" }.nextWeightKg, 0.001)
    }

    @Test
    fun `incomplete workout counts as failure and keeps weight`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        repeat(5) { data = engine.completeSet(data, "bench", now = 100L, program = program) }
        data = engine.completeSet(data, "row", now = 100L, program = program)

        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = program)

        val rowProgress = finished.progress.getValue("row")
        assertEquals(30.0, rowProgress.weightKg, 0.001)
        assertEquals(1, rowProgress.consecutiveFailures)
        assertTrue(finished.history.first().entries.first { it.exerciseId == "row" }.failed)
        assertEquals(22.5, finished.progress.getValue("squat").weightKg, 0.001)
        assertEquals(1, finished.nextDayIndex)
    }

    @Test
    fun `three consecutive failures trigger a deload`() {
        var data = AppData()
        repeat(3) {
            data = engine.startWorkout(data, now = 100L)
            data = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = program)
        }
        val squat = data.progress.getValue("squat")
        assertEquals(20.0, squat.weightKg, 0.001)
        assertEquals(0, squat.consecutiveFailures)
        assertTrue(data.history.first().entries.first { it.exerciseId == "squat" }.deloaded)
    }

    @Test
    fun `failure increase option adds weight and skips the reactive deload`() {
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(100.0)))
        repeat(4) {
            data = engine.startWorkout(data, now = 100L)
            data = engine.finishWorkout(
                data,
                now = 200L,
                unit = WeightUnit.KG,
                program = program,
                increaseOnFailure = true,
            )
            val squat = data.progress.getValue("squat")
            assertTrue(data.history.first().entries.first { it.exerciseId == "squat" }.failed)
        }
        val squat = data.progress.getValue("squat")
        assertEquals(110.0, squat.weightKg, 0.001)
        assertEquals(0, squat.consecutiveFailures)
        assertFalse(data.history.first().entries.first { it.exerciseId == "squat" }.deloaded)
    }

    @Test
    fun `failure deload off repeats the weight without lowering`() {
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(100.0)))
        repeat(4) {
            data = engine.startWorkout(data, now = 100L)
            data = engine.finishWorkout(
                data,
                now = 200L,
                unit = WeightUnit.KG,
                program = program,
                deloadOnFailure = false,
            )
            val squat = data.progress.getValue("squat")
            assertEquals(100.0, squat.weightKg, 0.001)
            assertEquals(0, squat.consecutiveFailures)
        }
        assertFalse(data.history.first().entries.first { it.exerciseId == "squat" }.deloaded)
    }

    @Test
    fun `failed flag is kept even when all sets are complete`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        data = engine.toggleFailed(data, "squat", now = 100L, program = program)
        assertTrue(data.activeWorkout!!.failedExercises.contains("squat"))

        data = engine.toggleFailed(data, "squat", now = 100L, program = program)
        assertFalse(data.activeWorkout!!.failedExercises.contains("squat"))
    }

    @Test
    fun `completeSet ignores exercises that are not in the current day`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        data = engine.completeSet(data, "deadlift", now = 100L, program = program)
        assertNull(data.activeWorkout!!.completedSets["deadlift"])
    }

    @Test
    fun `cancelWorkout discards progress without saving history`() {
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(70.0)))
        data = engine.startWorkout(data, now = 100L)
        data = engine.completeSet(data, "squat", now = 100L, program = program)
        data = engine.completeWarmupSet(data, "squat", now = 100L, program = program, unit = WeightUnit.KG)

        val cancelled = engine.cancelWorkout(data)

        assertNull(cancelled.activeWorkout)
        assertTrue(cancelled.history.isEmpty())
        assertEquals(70.0, cancelled.progress.getValue("squat").weightKg, 0.001)
        assertEquals(0, cancelled.nextDayIndex)
    }

    @Test
    fun `warmup completion does not count as a working set and resets on weight change`() {
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(70.0)))
        data = engine.startWorkout(data, now = 100L)
        data = engine.completeWarmupSet(data, "squat", now = 100L, program = program, unit = WeightUnit.KG)

        assertEquals(1, data.activeWorkout!!.completedWarmupSets["squat"])
        assertNull(data.activeWorkout!!.completedSets["squat"])

        data = engine.adjustWeight(data, Exercises.Squat, 2.5, WeightUnit.KG)
        assertNull(data.activeWorkout!!.completedWarmupSets["squat"])
    }

    @Test
    fun `adjustWeight rounds and does not go below the bar`() {
        var data = AppData()
        data = engine.adjustWeight(data, Exercises.Squat, 2.5, WeightUnit.KG)
        assertEquals(22.5, data.progress.getValue("squat").weightKg, 0.001)

        data = engine.adjustWeight(data, Exercises.Squat, -100.0, WeightUnit.KG)
        assertEquals(20.0, data.progress.getValue("squat").weightKg, 0.001)
    }

    @Test
    fun `day B contains deadlift with one set`() {
        val dayB = engine.exercisesFor(program, 1)
        assertEquals(listOf("squat", "ohp", "deadlift"), dayB.map { it.id })
        val deadlift = dayB.first { it.id == "deadlift" }
        assertEquals(1, deadlift.sets)
        assertEquals(5, deadlift.reps)
    }

    @Test
    fun `pound mode increments by five pounds`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        repeat(5) { data = engine.completeSet(data, "bench", now = 100L, program = program) }
        repeat(5) { data = engine.completeSet(data, "row", now = 100L, program = program) }

        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.LB, program = program)
        val squatKg = finished.progress.getValue("squat").weightKg
        assertNotNull(finished.history.firstOrNull())
        assertEquals(50.0, WeightMath.displayWeight(squatKg, WeightUnit.LB), 0.001)
    }

    @Test
    fun `per exercise increment override controls the next weight`() {
        var data = AppData(
            progress = mapOf("squat" to ExerciseProgress(20.0)),
            incrementOverridesKg = mapOf("squat" to 5.0),
        )
        data = engine.startWorkout(data, now = 100L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        var finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = program)
        assertEquals(25.0, finished.progress.getValue("squat").weightKg, 0.001)

        var noIncrease = AppData(
            progress = mapOf("squat" to ExerciseProgress(20.0)),
            incrementOverridesKg = mapOf("squat" to 0.0),
        )
        noIncrease = engine.startWorkout(noIncrease, now = 300L)
        repeat(5) { noIncrease = engine.completeSet(noIncrease, "squat", now = 300L, program = program) }
        finished = engine.finishWorkout(noIncrease, now = 400L, unit = WeightUnit.KG, program = program)
        assertEquals(20.0, finished.progress.getValue("squat").weightKg, 0.001)
    }

    @Test
    fun `custom template increment and no increment are respected`() {
        val custom = ProgramTemplateParser.parse(
            "custom-test",
            """
            name: Custom
            ## Day 1
            Squat / 5x5 / 20kg / +5kg
            Wall Sit / 3x30 / 0kg / +0kg
            """.trimIndent(),
            "en",
            TestExercises.catalog,
        ).program!!

        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 100L, program = custom) }
        repeat(3) { data = engine.completeSet(data, "custom-wall-sit", now = 100L, program = custom) }
        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = custom)

        assertEquals(25.0, finished.progress.getValue("squat").weightKg, 0.001)
        assertEquals(0.0, finished.progress.getValue("custom-wall-sit").weightKg, 0.001)
        assertEquals(0, finished.nextDayIndex)
    }

    @Test
    fun `bodyweight exercise progresses reps and stores typed entry`() {
        val custom = ProgramTemplateParser.parse(
            "custom-bw",
            "name: BW\n## Day 1\nHanging Knee Raise / 3x8 / bw / 90s\n",
            "en",
            TestExercises.catalog,
        ).program!!
        val pullUp = custom.days.first().exercises.first()

        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(3) { data = engine.completeSet(data, "custom-hanging-knee-raise", now = 100L, program = custom) }
        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = custom)

        assertEquals(9, finished.targetFor(pullUp))
        val entry = finished.history.first().entries.first()
        assertEquals(ExerciseType.REPS, entry.exerciseType)
        assertEquals(8, entry.targetReps)
        assertEquals(9, entry.nextTargetValue)
        assertEquals(0.0, entry.weightKg, 0.001)
        assertEquals(0.0, finished.progress.getValue("custom-hanging-knee-raise").weightKg, 0.001)
    }

    @Test
    fun `timed exercise progresses seconds and failure keeps target`() {
        val custom = ProgramTemplateParser.parse(
            "custom-time",
            "name: Time\n## Day 1\nWall Sit / 3x30s / 60s\n",
            "en",
            TestExercises.catalog,
        ).program!!
        val plank = custom.days.first().exercises.first()

        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(3) { data = engine.completeSet(data, "custom-wall-sit", now = 100L, program = custom) }
        data = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = custom)
        assertEquals(35, data.targetFor(plank))
        assertEquals(35, data.history.first().entries.first().nextTargetValue)

        data = engine.startWorkout(data, now = 300L)
        val failed = engine.finishWorkout(data, now = 400L, unit = WeightUnit.KG, program = custom)
        val entry = failed.history.first().entries.first()
        assertTrue(entry.failed)
        assertFalse(entry.deloaded)
        assertEquals(35, failed.targetFor(plank))
        assertEquals(ExerciseType.TIME, entry.exerciseType)
    }

    @Test
    fun `custom zero weight exercise can be adjusted down to zero`() {
        val plank = ProgramTemplateParser.parse(
            "custom-test",
            "name: Custom\n## Day 1\nWall Sit / 3x30 / 0kg",
            "en",
            TestExercises.catalog,
        ).program!!.days.first().exercises.first()

        var data = AppData(progress = mapOf(plank.id to ExerciseProgress(0.0)))
        data = engine.adjustWeight(data, plank, -2.5, WeightUnit.KG)
        assertEquals(0.0, data.weightFor(plank), 0.001)
    }

    @Test
    fun `actual reps are stored per set and used for volume`() {
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(60.0)))
        data = engine.startWorkout(data, now = 100L)
        data = engine.completeSet(data, "squat", now = 100L, program = program, reps = 7)
        repeat(4) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = program)

        val entry = finished.history.first().entries.first { it.exerciseId == "squat" }
        assertEquals(listOf(7, 5, 5, 5, 5), entry.repsPerSet)
        assertEquals(5, entry.completedSets)
        assertEquals(0, entry.extraSets)
        assertFalse(entry.failed)
        assertEquals(60.0 * 27, HistoryStats.entryVolumeKg(entry), 0.001)
        assertEquals(62.5, finished.progress.getValue("squat").weightKg, 0.001)
    }

    @Test
    fun `reps below target mark the exercise failed and keep the weight`() {
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(60.0)))
        data = engine.startWorkout(data, now = 100L)
        data = engine.completeSet(data, "squat", now = 100L, program = program, reps = 4)
        repeat(4) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = program)

        val entry = finished.history.first().entries.first { it.exerciseId == "squat" }
        assertTrue(entry.failed)
        assertEquals(60.0, finished.progress.getValue("squat").weightKg, 0.001)
        assertEquals(1, finished.progress.getValue("squat").consecutiveFailures)
    }

    @Test
    fun `completed set reps can be corrected before finishing`() {
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        data = engine.completeSet(data, "squat", now = 100L, program = program)
        data = engine.setCompletedReps(data, "squat", setIndex = 0, reps = 8, now = 100L, program = program)
        assertEquals(listOf(8), data.activeWorkout?.completedReps?.get("squat"))

        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = program)
        assertEquals(8, finished.history.first().entries.first { it.exerciseId == "squat" }.repsPerSet.first())
    }

    @Test
    fun `extra set is available after planned sets and does not fail a short extra set`() {
        val squat = program.exercisesFor(0).first { it.id == "squat" }
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(60.0)))
        data = engine.startWorkout(data, now = 100L)
        repeat(2) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        assertEquals(data, engine.addExtraSet(data, "squat", now = 100L, program = program))

        repeat(3) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        data = engine.addExtraSet(data, "squat", now = 100L, program = program)
        assertEquals(1, data.activeWorkout?.extraSets?.get("squat"))
        assertEquals(6, data.activeWorkout?.totalSets(squat))
        assertEquals(data, engine.addExtraSet(data, "squat", now = 100L, program = program))

        data = engine.completeSet(data, "squat", now = 100L, program = program, reps = 3)
        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = program)
        val entry = finished.history.first().entries.first { it.exerciseId == "squat" }
        assertEquals(6, entry.completedSets)
        assertEquals(5, entry.targetSets)
        assertEquals(1, entry.extraSets)
        assertEquals(listOf(5, 5, 5, 5, 5, 3), entry.repsPerSet)
        assertFalse(entry.failed)
        assertEquals(62.5, finished.progress.getValue("squat").weightKg, 0.001)
    }

    @Test
    fun `remove extra set removes only an uncompleted added set`() {
        val squat = program.exercisesFor(0).first { it.id == "squat" }
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(60.0)))
        data = engine.startWorkout(data, now = 100L)
        assertEquals(data, engine.removeExtraSet(data, "squat", now = 100L, program = program))

        repeat(5) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        data = engine.addExtraSet(data, "squat", now = 100L, program = program)
        assertEquals(1, data.activeWorkout?.extraSets?.get("squat"))
        assertEquals(6, data.activeWorkout?.totalSets(squat))

        val removed = engine.removeExtraSet(data, "squat", now = 100L, program = program)
        assertNull(removed.activeWorkout?.extraSets?.get("squat"))
        assertEquals(5, removed.activeWorkout?.totalSets(squat))
        assertEquals(removed, engine.removeExtraSet(removed, "squat", now = 100L, program = program))

        var completedExtra = engine.addExtraSet(removed, "squat", now = 100L, program = program)
        completedExtra = engine.completeSet(completedExtra, "squat", now = 100L, program = program, reps = 7)
        assertEquals(6, completedExtra.activeWorkout?.completedSets?.get("squat"))
        assertEquals(completedExtra, engine.removeExtraSet(completedExtra, "squat", now = 100L, program = program))

        val finished = engine.finishWorkout(removed, now = 200L, unit = WeightUnit.KG, program = program)
        val entry = finished.history.first().entries.first { it.exerciseId == "squat" }
        assertEquals(0, entry.extraSets)
        assertEquals(5, entry.completedSets)
        assertFalse(entry.failed)
    }

    @Test
    fun `remove completed extra set deletes only a completed added set`() {
        var data = AppData(progress = mapOf("squat" to ExerciseProgress(60.0)))
        data = engine.startWorkout(data, now = 100L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        assertEquals(data, engine.removeCompletedExtraSet(data, "squat", setIndex = 4, now = 100L, program = program))

        data = engine.addExtraSet(data, "squat", now = 100L, program = program)
        data = engine.completeSet(data, "squat", now = 100L, program = program, reps = 7)
        assertEquals(data, engine.removeCompletedExtraSet(data, "squat", setIndex = 6, now = 100L, program = program))

        val removed = engine.removeCompletedExtraSet(data, "squat", setIndex = 5, now = 100L, program = program)
        assertEquals(5, removed.activeWorkout?.completedSets?.get("squat"))
        assertNull(removed.activeWorkout?.extraSets?.get("squat"))
        assertEquals(listOf(5, 5, 5, 5, 5), removed.activeWorkout?.completedReps?.get("squat"))
        val finished = engine.finishWorkout(removed, now = 200L, unit = WeightUnit.KG, program = program)
        val entry = finished.history.first().entries.first { it.exerciseId == "squat" }
        assertEquals(0, entry.extraSets)
        assertEquals(5, entry.completedSets)
        assertFalse(entry.failed)

        var twoExtras = engine.addExtraSet(data, "squat", now = 100L, program = program)
        twoExtras = engine.completeSet(twoExtras, "squat", now = 100L, program = program, reps = 8)
        val removedFirst = engine.removeCompletedExtraSet(twoExtras, "squat", setIndex = 5, now = 100L, program = program)
        assertEquals(1, removedFirst.activeWorkout?.extraSets?.get("squat"))
        assertEquals(6, removedFirst.activeWorkout?.completedSets?.get("squat"))
        assertEquals(listOf(5, 5, 5, 5, 5, 8), removedFirst.activeWorkout?.completedReps?.get("squat"))
    }

    @Test
    fun `weight lower limit follows the equipment bar weight`() {
        val squat = program.exercisesFor(0).first { it.id == "squat" }
        val data = AppData(progress = mapOf("squat" to ExerciseProgress(15.0)))
        val customBar = engine.adjustWeight(data, squat, -2.5, WeightUnit.KG, barWeightKg = 15.0)
        assertEquals(15.0, customBar.weightFor(squat), 0.001)
        val defaultBar = engine.adjustWeight(data, squat, -2.5, WeightUnit.KG)
        assertEquals(20.0, defaultBar.weightFor(squat), 0.001)
    }
}
