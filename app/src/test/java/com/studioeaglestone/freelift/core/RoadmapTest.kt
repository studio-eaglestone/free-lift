package com.studioeaglestone.freelift.core

import com.studioeaglestone.freelift.core.ADVANCED_PROGRAM_ID
import com.studioeaglestone.freelift.data.TrainingPreset
import com.studioeaglestone.freelift.data.trainingPreset
import com.studioeaglestone.freelift.data.withPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadmapTest {

    @Test
    fun `stages are ordered by progression frequency`() {
        assertEquals(1, RoadmapStage.BEGINNER.rank)
        assertEquals(2, RoadmapStage.INTERMEDIATE.rank)
        assertEquals(3, RoadmapStage.ADVANCED.rank)
        assertEquals(RoadmapStage.INTERMEDIATE, RoadmapStage.BEGINNER.next())
        assertEquals(RoadmapStage.ADVANCED, RoadmapStage.INTERMEDIATE.next())
        assertNull(RoadmapStage.ADVANCED.next())
    }

    @Test
    fun `highest stage never goes down`() {
        assertEquals(
            RoadmapStage.INTERMEDIATE,
            RoadmapStage.highest(RoadmapStage.INTERMEDIATE, RoadmapStage.BEGINNER),
        )
        assertEquals(
            RoadmapStage.ADVANCED,
            RoadmapStage.highest(RoadmapStage.INTERMEDIATE, RoadmapStage.ADVANCED),
        )
        assertEquals(
            RoadmapStage.BEGINNER,
            RoadmapStage.highest(RoadmapStage.BEGINNER, RoadmapStage.BEGINNER),
        )
    }

    @Test
    fun `stage code decoding falls back to beginner`() {
        assertEquals(RoadmapStage.BEGINNER, RoadmapStage.fromCode("BEGINNER"))
        assertEquals(RoadmapStage.INTERMEDIATE, RoadmapStage.fromCode("intermediate"))
        assertEquals(RoadmapStage.ADVANCED, RoadmapStage.fromCode("ADVANCED"))
        assertEquals(RoadmapStage.BEGINNER, RoadmapStage.fromCode(null))
        assertEquals(RoadmapStage.BEGINNER, RoadmapStage.fromCode(""))
        assertEquals(RoadmapStage.BEGINNER, RoadmapStage.fromCode("UNKNOWN"))
    }

    @Test
    fun `new data starts on the beginner stage`() {
        val data = AppData()
        assertEquals(RoadmapStage.BEGINNER, data.roadmapStage)
        assertEquals(RoadmapStage.BEGINNER, data.highestStage)
    }

    @Test
    fun `training style is not the roadmap stage`() {
        val data = AppData(roadmapStage = RoadmapStage.INTERMEDIATE)
        val style = com.studioeaglestone.freelift.data.UserSettings()
            .withPreset(TrainingPreset.WAVE_5X5)
        assertEquals(TrainingPreset.WAVE_5X5, style.trainingPreset())
        assertEquals(RoadmapStage.INTERMEDIATE, data.copy().roadmapStage)
    }

    @Test
    fun `roadmap programs include base madcow and copies of them`() {
        assertTrue(isRoadmapProgram(DEFAULT_PROGRAM_ID))
        assertTrue(isRoadmapProgram(MADCOW_PROGRAM_ID))
        assertTrue(isRoadmapProgram(ADVANCED_PROGRAM_ID))
        assertFalse(isRoadmapProgram("base-5x5-plus"))
        assertFalse(isRoadmapProgram("custom-123"))
        assertTrue(isRoadmapProgram("custom-123", mapOf("custom-123" to MADCOW_PROGRAM_ID)))
        assertFalse(isRoadmapProgram("custom-456", mapOf("custom-123" to MADCOW_PROGRAM_ID)))
    }

    @Test
    fun `all three stages are available and suggest the next one`() {
        assertEquals(DEFAULT_PROGRAM_ID, roadmapStageProgramId(RoadmapStage.BEGINNER))
        assertEquals(MADCOW_PROGRAM_ID, roadmapStageProgramId(RoadmapStage.INTERMEDIATE))
        assertEquals(ADVANCED_PROGRAM_ID, roadmapStageProgramId(RoadmapStage.ADVANCED))
        assertTrue(isStageAvailable(RoadmapStage.INTERMEDIATE))
        assertTrue(isStageAvailable(RoadmapStage.ADVANCED))
        assertEquals(RoadmapStage.INTERMEDIATE, RoadmapAdvisor.suggestedNextStage(RoadmapStage.BEGINNER))
        assertEquals(RoadmapStage.ADVANCED, RoadmapAdvisor.suggestedNextStage(RoadmapStage.INTERMEDIATE))
        assertNull(RoadmapAdvisor.suggestedNextStage(RoadmapStage.ADVANCED))
    }

    @Test
    fun `stall needs three sessions at the current weight and one failure`() {
        val program = TestTemplates.load()
        val current = 60.0
        fun session(id: Long, weight: Double, failed: Boolean, recovery: Boolean = false) = WorkoutSession(
            id = id,
            dayIndex = 0,
            dayTitle = "A",
            startedAt = id - 1000,
            finishedAt = id,
            entries = listOf(
                SessionEntry(
                    exerciseId = "squat",
                    weightKg = weight,
                    completedSets = 5,
                    targetSets = 5,
                    targetReps = 5,
                    failed = failed,
                    nextWeightKg = weight,
                ),
            ),
            recoveryWeek = recovery,
        )
        fun stalled(vararg sessions: WorkoutSession): Exercise? = RoadmapAdvisor.stalledExercise(
            AppData(
                history = sessions.toList(),
                progress = mapOf("squat" to ExerciseProgress(current)),
            ),
            program,
        )

        assertNull(stalled(session(3, current, true), session(2, current, true)))
        assertNull(stalled(session(3, current, false), session(2, current, false), session(1, current, false)))
        assertNull(stalled(session(4, 57.5, true), session(3, current, false), session(2, current, false), session(1, current, false)))
        assertEquals("squat", stalled(session(3, current, true), session(2, current, false), session(1, current, false))?.id)
        assertEquals(
            "squat",
            stalled(session(5, current, false), session(4, current, true, recovery = true), session(3, current, true), session(2, current, false), session(1, current, false))?.id,
        )
    }

    @Test
    fun `madcow light day does not break the weekly stall count`() {
        val program = TestTemplates.load("madcow-5x5")
        fun session(id: Long, dayIndex: Int, weight: Double, failed: Boolean) = WorkoutSession(
            id = id,
            dayIndex = dayIndex,
            dayTitle = program.dayTitle(dayIndex),
            startedAt = id - 1000,
            finishedAt = id,
            entries = listOf(
                SessionEntry(
                    exerciseId = "squat",
                    weightKg = weight,
                    completedSets = 5,
                    targetSets = 5,
                    targetReps = 5,
                    failed = failed,
                    nextWeightKg = weight,
                ),
            ),
        )
        val data = AppData(
            history = listOf(
                session(6, 2, 60.0, true),
                session(5, 1, 42.5, false),
                session(4, 2, 60.0, false),
                session(3, 1, 42.5, false),
                session(2, 2, 60.0, false),
                session(1, 1, 42.5, false),
            ),
            progress = mapOf("squat" to ExerciseProgress(60.0)),
        )
        assertEquals("squat", RoadmapAdvisor.stalledExercise(data, program)?.id)
    }

    @Test
    fun `madcow weekly progression adds 2_5 percent only on the last day of the week`() {
        val program = TestTemplates.load("madcow-5x5")
        val engine = WorkoutEngine()
        fun finish(dayIndex: Int, weightKg: Double = 60.0): Pair<WorkoutSession, AppData> {
            var data = AppData(
                nextDayIndex = dayIndex,
                progress = mapOf("squat" to ExerciseProgress(weightKg)),
            )
            data = engine.startWorkout(data, now = 1000L)
            program.exercisesFor(dayIndex).forEach { exercise ->
                repeat(exercise.sets) {
                    data = engine.completeSet(data, exercise.id, now = 2000L, program = program)
                }
            }
            val finished = engine.finishWorkout(
                data = data,
                now = 3000L,
                unit = WeightUnit.KG,
                program = program,
                weightFor = { exercise ->
                    if (exercise.type == ExerciseType.WEIGHT_REPS) {
                        loadAdjustedWeightKg(weightKg, exercise, WeightUnit.KG)
                    } else {
                        0.0
                    }
                },
                weeklyProgram = true,
            )
            return finished.history.first() to finished
        }

        val (monday, afterMonday) = finish(0)
        assertEquals(60.0, afterMonday.progress.getValue("squat").weightKg, 0.001)
        assertEquals(60.0, monday.entries.first { it.exerciseId == "squat" }.weightKg, 0.001)

        val (wednesday, afterWednesday) = finish(1)
        assertEquals(60.0, afterWednesday.progress.getValue("squat").weightKg, 0.001)
        assertEquals(42.5, wednesday.entries.first { it.exerciseId == "squat" }.weightKg, 0.001)
        assertTrue(afterWednesday.progress.getValue("ohp").weightKg > 20.0)

        val (friday, afterFriday) = finish(2)
        assertEquals(60.0, friday.entries.first { it.exerciseId == "squat" }.weightKg, 0.001)
        assertEquals(62.5, afterFriday.progress.getValue("squat").weightKg, 0.001)
    }

    @Test
    fun `madcow missed lift holds the same weight`() {
        val program = TestTemplates.load("madcow-5x5")
        val engine = WorkoutEngine()
        var data = AppData(
            nextDayIndex = 2,
            progress = mapOf("squat" to ExerciseProgress(60.0)),
        )
        data = engine.startWorkout(data, now = 1000L)
        program.exercisesFor(2).forEach { exercise -> repeat(exercise.sets) { data = engine.completeSet(data, exercise.id, now = 2000L, program = program) } }
        data = engine.toggleFailed(data, "squat", now = 2500L, program = program)
        val finished = engine.finishWorkout(
            data = data,
            now = 3000L,
            unit = WeightUnit.KG,
            program = program,
            weeklyProgram = true,
        )
        assertEquals(60.0, finished.progress.getValue("squat").weightKg, 0.001)
        assertEquals(1, finished.progress.getValue("squat").consecutiveFailures)
    }

    @Test
    fun `progress shows starter cycle sessions and current weights`() {
        val program = TestTemplates.load()
        fun session(id: Long, weight: Double) = WorkoutSession(
            id = id,
            dayIndex = 0,
            dayTitle = program.dayTitle(0),
            startedAt = id - 1000,
            finishedAt = id,
            entries = listOf(
                SessionEntry(
                    exerciseId = "squat",
                    weightKg = weight,
                    completedSets = 5,
                    targetSets = 5,
                    targetReps = 5,
                    failed = false,
                    nextWeightKg = weight,
                ),
            ),
        )
        val data = AppData(
            cycle = CycleMath.newCycle(startedAt = 0L, startDay = ProgramDay.A, startWeightsKg = emptyMap()),
            history = listOf(session(2, 60.0), session(1, 60.0)),
            progress = mapOf("squat" to ExerciseProgress(60.0)),
        )
        val beginner = RoadmapAdvisor.progress(data, program, RoadmapStage.BEGINNER, now = 10L)
        assertEquals(2, beginner.done)
        assertEquals(36, beginner.target)
        assertEquals(34, beginner.remaining)
        assertEquals(RoadmapStage.INTERMEDIATE, beginner.nextStage)
        assertEquals(60.0, beginner.weights.first { it.first.id == "squat" }.second, 0.001)

        val intermediate = RoadmapAdvisor.progress(data, TestTemplates.load("madcow-5x5"), RoadmapStage.INTERMEDIATE, now = 10L)
        assertEquals(0, intermediate.done)
        assertEquals(24, intermediate.target)
        assertEquals(RoadmapStage.ADVANCED, intermediate.nextStage)

        val advanced = RoadmapAdvisor.progress(data, TestTemplates.load("advanced-531"), RoadmapStage.ADVANCED, now = 10L)
        assertEquals(16, advanced.target)
        assertNull(advanced.nextStage)
    }

    @Test
    fun `advanced cycle increases the weight only after the last week for that lift`() {
        val program = TestTemplates.load("advanced-531")
        val engine = WorkoutEngine()
        fun finish(dayIndex: Int, weightKg: Double = 100.0): AppData {
            var data = AppData(nextDayIndex = dayIndex, progress = mapOf("squat" to ExerciseProgress(weightKg)))
            data = engine.startWorkout(data, now = 1000L)
            program.exercisesFor(dayIndex).forEach { exercise ->
                repeat(exercise.sets) { data = engine.completeSet(data, exercise.id, now = 2000L, program = program) }
            }
            return engine.finishWorkout(
                data = data,
                now = 3000L,
                unit = WeightUnit.KG,
                program = program,
                weightFor = { exercise ->
                    if (exercise.type == ExerciseType.WEIGHT_REPS) loadAdjustedWeightKg(weightKg, exercise, WeightUnit.KG) else 0.0
                },
                weeklyProgram = true,
                advancedProgram = true,
            )
        }
        val afterWeek1 = finish(0)
        assertEquals(100.0, afterWeek1.progress.getValue("squat").weightKg, 0.001)
        assertEquals(85.0, afterWeek1.history.first().entries.first { it.exerciseId == "squat" }.weightKg, 0.001)
        val afterDeload = finish(12)
        assertEquals(60.0, afterDeload.history.first().entries.first { it.exerciseId == "squat" }.weightKg, 0.001)
        assertEquals(105.0, afterDeload.progress.getValue("squat").weightKg, 0.001)
    }
}
