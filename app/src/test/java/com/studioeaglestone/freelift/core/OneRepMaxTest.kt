package com.studioeaglestone.freelift.core

import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.data.cycleWeeksFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OneRepMaxTest {

    private fun entry(
        id: String,
        weightKg: Double,
        reps: Int,
        completed: Int = 5,
        target: Int = 5,
        failed: Boolean = false,
    ) = SessionEntry(
        exerciseId = id,
        weightKg = weightKg,
        completedSets = completed,
        targetSets = target,
        targetReps = reps,
        failed = failed,
        nextWeightKg = weightKg,
        repsPerSet = List(completed) { reps },
    )

    @Test
    fun `auto records use the best successful set of the last workout with estimate source`() {
        val session = WorkoutSession(
            id = 1L,
            dayIndex = 0,
            dayTitle = "A",
            startedAt = 10L,
            finishedAt = 20L,
            entries = listOf(
                entry("squat", 100.0, 5),
                entry("bench", 60.0, 5, failed = true),
                entry("row", 70.0, 5),
            ),
        )
        val data = OneRepMaxCalculator.withAutoRecords(AppData(), session, now = 20L)
        val squat = data.oneRepMaxes.getValue("squat")
        assertEquals(OneRepMaxSource.ESTIMATE, squat.source)
        assertEquals("estimate", squat.source.code)
        assertEquals(100.0 * (1 + 5 / 30.0), squat.weightKg, 0.001)
        assertEquals(20L, squat.updatedAt)
        // Failed entries and lifts missing from the session are not saved.
        assertNull(data.oneRepMaxes["bench"])
        assertEquals(70.0 * (1 + 5 / 30.0), data.oneRepMaxes.getValue("row").weightKg, 0.001)
    }

    @Test
    fun `estimate caps reps at ten and keeps old records for missing lifts`() {
        val previous = mapOf(
            "squat" to OneRepMaxRecord("squat", 120.0, OneRepMaxSource.ESTIMATE, 1L),
        )
        val session = WorkoutSession(
            id = 2L,
            dayIndex = 0,
            dayTitle = "A",
            startedAt = 30L,
            finishedAt = 40L,
            entries = listOf(entry("bench", 50.0, 12, completed = 5)),
        )
        val records = OneRepMaxCalculator.recordsFromSession(session, previous, now = 40L)
        assertEquals(120.0, records.getValue("squat").weightKg, 0.001)
        val bench = records.getValue("bench")
        assertEquals(50.0 * (1 + 10 / 30.0), bench.weightKg, 0.001)
        assertEquals(OneRepMaxSource.ESTIMATE, bench.source)
    }

    @Test
    fun `manual records are saved as user_input and ignore bad values and non main lifts`() {
        val data = OneRepMaxCalculator.withManualRecords(
            data = AppData(),
            valuesKg = mapOf("squat" to 110.0, "bench" to 0.0, "row" to 80.0),
            now = 50L,
        )
        val squat = data.oneRepMaxes.getValue("squat")
        assertEquals(OneRepMaxSource.USER_INPUT, squat.source)
        assertEquals("user_input", squat.source.code)
        assertEquals(110.0, squat.weightKg, 0.001)
        assertFalse(data.oneRepMaxes.containsKey("bench"))
        assertFalse(data.oneRepMaxes.containsKey("row"))
    }

    @Test
    fun `one rep max records survive app data codec round trip`() {
        val data = AppData(
            oneRepMaxes = mapOf(
                "squat" to OneRepMaxRecord("squat", 110.0, OneRepMaxSource.USER_INPUT, 50L),
                "bench" to OneRepMaxRecord("bench", 70.0, OneRepMaxSource.ESTIMATE, 60L),
            ),
        )
        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))
        assertEquals(data.oneRepMaxes, decoded.oneRepMaxes)
    }

    @Test
    fun `built-in programs have recommended cycle lengths and per-program overrides`() {
        assertEquals(12, ProgramCycleDefaults.recommendedWeeks(DEFAULT_PROGRAM_ID))
        assertEquals(8, ProgramCycleDefaults.recommendedWeeks(MADCOW_PROGRAM_ID))
        assertEquals(4, ProgramCycleDefaults.recommendedWeeks(ADVANCED_PROGRAM_ID))
        assertNull(ProgramCycleDefaults.recommendedWeeks("custom-1"))
        assertEquals(listOf(8, 12, 16), PeriodizationCalculator.PRESET_TRAINING_WEEKS)

        val settings = UserSettings().copy(
            trainingWeeks = 8,
            programTrainingWeeks = mapOf(ADVANCED_PROGRAM_ID to 16),
        )
        assertEquals(12, settings.cycleWeeksFor(DEFAULT_PROGRAM_ID))
        assertEquals(8, settings.cycleWeeksFor(MADCOW_PROGRAM_ID))
        assertEquals(16, settings.cycleWeeksFor(ADVANCED_PROGRAM_ID))
        assertEquals(8, settings.cycleWeeksFor("custom-1"))
    }

    @Test
    fun `higher start adds the entered amount to the previous cycle start`() {
        val data = AppData(
            progress = mapOf(
                "squat" to ExerciseProgress(100.0, consecutiveFailures = 2),
                "bench" to ExerciseProgress(70.0),
            ),
            deloadBlock = DeloadBlock(
                blockNumber = 2,
                phase = DeloadPhase.TRAINING,
                startedAt = 1L,
                startWeightsKg = mapOf("squat" to 80.0, "bench" to 55.0),
            ),
        )
        val next = PeriodizationCalculator.withCycleStartWeights(
            data = data,
            previousStartWeightsKg = data.deloadBlock!!.startWeightsKg,
            weightedExerciseIds = setOf("squat", "bench"),
            mode = CycleWeightMode.HIGHER,
            increaseKg = 5.0,
            unit = WeightUnit.KG,
        )
        assertEquals(85.0, next.progress.getValue("squat").weightKg, 0.001)
        assertEquals(60.0, next.progress.getValue("bench").weightKg, 0.001)
        assertEquals(0, next.progress.getValue("squat").consecutiveFailures)
    }

    @Test
    fun `default higher start amount is twice the smallest plate`() {
        val kg = EquipmentProfile.typical(WeightUnit.KG)
        assertEquals(2.5, ProgramCycleDefaults.defaultIncreaseKg(kg, WeightUnit.KG), 0.001)
        val lb = EquipmentProfile.typical(WeightUnit.LB)
        assertEquals(2.26796, ProgramCycleDefaults.defaultIncreaseKg(lb, WeightUnit.LB), 0.001)
        assertTrue(ProgramCycleDefaults.defaultIncreaseKg(kg, WeightUnit.KG) > 0.0)
    }
}
