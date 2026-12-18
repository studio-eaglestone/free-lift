package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppDataCodecTest {

    @Test
    fun `round trip keeps active workout, progress, and history`() {
        val engine = WorkoutEngine()
        var data = AppData()
        data = engine.startWorkout(data, now = 1_000L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 1_000L) }
        repeat(5) { data = engine.completeSet(data, "bench", now = 1_000L) }
        repeat(5) { data = engine.completeSet(data, "row", now = 1_000L) }
        data = engine.finishWorkout(data, now = 2_000L, unit = WeightUnit.KG)
        data = engine.startWorkout(data, now = 3_000L)
        data = engine.completeSet(data, "squat", now = 3_000L)
        data = engine.toggleFailed(data, "ohp", now = 3_000L)

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(ProgramDay.B, decoded.nextDay)
        assertEquals(data.progress, decoded.progress)
        assertEquals(activeWorkout(data), activeWorkout(decoded))
        assertEquals(data.history, decoded.history)
    }

    @Test
    fun `decoding empty json falls back to defaults`() {
        val decoded = AppDataCodec.decode("{}")

        assertEquals(ProgramDay.A, decoded.nextDay)
        assertEquals(AppData.defaultProgress(), decoded.progress)
        assertNull(decoded.activeWorkout)
        assertEquals(0, decoded.history.size)
    }

    private fun activeWorkout(data: AppData): ActiveWorkout? = data.activeWorkout
}
