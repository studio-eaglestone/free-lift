package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CycleMathTest {

    @Test
    fun `fresh cycle starts at zero of thirty six and 84 days`() {
        val now = at(2026, Calendar.DECEMBER, 18, 12)
        val cycle = CycleMath.newCycle(now, ProgramDay.A, sampleStartWeights())
        val data = AppData(cycle = cycle)

        val progress = CycleMath.progress(data, now)

        assertEquals(0, progress.completedSessions)
        assertEquals(36, progress.targetSessions)
        assertEquals(36, progress.remainingSessions)
        assertEquals(84, progress.remainingDays)
        assertEquals(0, progress.percent)
        assertEquals(0, progress.thisWeekCompleted)
        assertFalse(progress.completedAll)
    }

    @Test
    fun `twelve completed sessions show 33 percent and 56 days left`() {
        val now = at(2026, Calendar.DECEMBER, 18, 12)
        val startedAt = at(2026, Calendar.NOVEMBER, 1, 9)
        val history = (0 until 12).map { index ->
            session(startedAt + index * 86_400_000L + 20 * 3_600_000L)
        }
        val data = AppData(
            cycle = CycleMath.newCycle(at(2026, Calendar.NOVEMBER, 1, 8), ProgramDay.A, sampleStartWeights()),
            history = history,
        )

        val progress = CycleMath.progress(data, now)

        assertEquals(12, progress.completedSessions)
        assertEquals(24, progress.remainingSessions)
        assertEquals(56, progress.remainingDays)
        assertEquals(33, progress.percent)
    }

    @Test
    fun `completed sessions are capped at thirty six`() {
        val now = at(2026, Calendar.DECEMBER, 18, 12)
        val startedAt = at(2026, Calendar.JANUARY, 1, 9)
        val history = (0 until 40).map { index -> session(startedAt + index * 86_400_000L) }
        val data = AppData(
            cycle = CycleMath.newCycle(startedAt, ProgramDay.A, sampleStartWeights()),
            history = history,
        )

        val progress = CycleMath.progress(data, now)

        assertEquals(36, progress.completedSessions)
        assertEquals(0, progress.remainingSessions)
        assertEquals(0, progress.remainingDays)
        assertEquals(100, progress.percent)
        assertTrue(progress.completedAll)
    }

    @Test
    fun `week starts on Monday and this week counts only sessions since Monday`() {
        val now = at(2026, Calendar.DECEMBER, 18, 12)
        val weekStart = CycleMath.startOfWeekMillis(now)
        val weekStartCalendar = Calendar.getInstance().apply { timeInMillis = weekStart }
        assertEquals(Calendar.MONDAY, weekStartCalendar.get(Calendar.DAY_OF_WEEK))
        assertEquals(14, weekStartCalendar.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, weekStartCalendar.get(Calendar.HOUR_OF_DAY))

        val cycleStart = at(2026, Calendar.NOVEMBER, 1, 9)
        val history = listOf(
            session(at(2026, Calendar.DECEMBER, 13, 23) + 59 * 60_000L + 59_000L),
            session(at(2026, Calendar.DECEMBER, 14, 10)),
            session(at(2026, Calendar.DECEMBER, 16, 10)),
            session(at(2026, Calendar.DECEMBER, 18, 10)),
        )
        val data = AppData(
            cycle = CycleMath.newCycle(cycleStart, ProgramDay.A, sampleStartWeights()),
            history = history,
        )

        val progress = CycleMath.progress(data, now)

        assertEquals(3, progress.thisWeekCompleted)
        assertEquals(4, progress.completedSessions)
    }

    @Test
    fun `days left in week counts after today and sunday is zero`() {
        assertEquals(6, CycleMath.daysLeftInWeek(at(2026, Calendar.DECEMBER, 14, 12)))
        assertEquals(4, CycleMath.daysLeftInWeek(at(2026, Calendar.DECEMBER, 16, 12)))
        assertEquals(1, CycleMath.daysLeftInWeek(at(2026, Calendar.DECEMBER, 19, 12)))
        assertEquals(0, CycleMath.daysLeftInWeek(at(2026, Calendar.DECEMBER, 20, 12)))
    }

    @Test
    fun `week days mark done days today and active workout`() {
        val now = at(2026, Calendar.DECEMBER, 18, 12)
        val cycleStart = at(2026, Calendar.DECEMBER, 1, 9)
        val monday = session(at(2026, Calendar.DECEMBER, 14, 10))
        val data = AppData(
            cycle = CycleMath.newCycle(cycleStart, ProgramDay.A, sampleStartWeights()),
            history = listOf(monday),
            activeWorkout = ActiveWorkout(dayIndex = 1, startedAt = at(2026, Calendar.DECEMBER, 18, 9)),
        )

        val days = CycleMath.weekDays(data, now)

        assertEquals(7, days.size)
        assertEquals(14, days.first().dayOfMonth)
        assertEquals(20, days.last().dayOfMonth)
        assertTrue(days.first().done)
        assertFalse(days.first().inProgress)
        val today = days[4]
        assertEquals(18, today.dayOfMonth)
        assertTrue(today.isToday)
        assertTrue(today.inProgress)
        assertFalse(today.done)
        assertFalse(days[1].done)
    }

    @Test
    fun `goal weights follow planned sessions and increments in kg`() {
        val cycle = CycleMath.newCycle(1_000L, ProgramDay.A, sampleStartWeights())

        val goals = Exercises.all.associate { exercise ->
            exercise.id to WeightMath.format(CycleMath.goalWeightKg(cycle, exercise, WeightUnit.KG), WeightUnit.KG)
        }

        assertEquals("112.5 kg", goals["squat"])
        assertEquals("65 kg", goals["bench"])
        assertEquals("75 kg", goals["row"])
        assertEquals("65 kg", goals["ohp"])
        assertEquals("85 kg", goals["deadlift"])
    }

    @Test
    fun `goal weight in pounds uses five pound increments`() {
        val cycle = CycleMath.newCycle(1_000L, ProgramDay.A, sampleStartWeights())

        val goal = CycleMath.goalWeightKg(cycle, Exercises.Squat, WeightUnit.LB)

        assertEquals("230 lb", WeightMath.format(goal, WeightUnit.LB))
    }

    @Test
    fun `ensure cycle uses the oldest session for existing records`() {
        val oldest = WorkoutSession(
            id = 1_000L,
            dayIndex = 1,
            dayTitle = "운동 B",
            startedAt = 1_000L,
            finishedAt = 2_000L,
            entries = listOf(
                SessionEntry("squat", 30.0, 5, 5, 5, false, 32.5),
                SessionEntry("bench", 25.0, 5, 5, 5, false, 27.5),
            ),
        )
        val newer = oldest.copy(id = 3_000L, dayIndex = 0, dayTitle = "운동 A", startedAt = 3_000L, finishedAt = 4_000L)
        val data = AppData(
            nextDayIndex = 1,
            history = listOf(newer, oldest),
            onboardingDone = true,
        )

        val migrated = CycleMath.ensureCycle(data, now = 10_000L)

        val cycle = migrated.cycle
        assertEquals(1_000L, cycle?.startedAt)
        assertEquals(ProgramDay.B, cycle?.startDay)
        assertEquals(36, cycle?.targetSessions)
        assertEquals(30.0, cycle?.startWeightsKg?.get("squat"))
        assertEquals(25.0, cycle?.startWeightsKg?.get("bench"))
        assertEquals(data.nextDayIndex, migrated.nextDayIndex)
        assertEquals(data.history, migrated.history)
    }

    @Test
    fun `ensure cycle fills a cycle for onboarding done users without history`() {
        val data = AppData(
            nextDayIndex = 1,
            progress = AppData.defaultProgress() + ("squat" to ExerciseProgress(40.0)),
            onboardingDone = true,
        )

        val migrated = CycleMath.ensureCycle(data, now = 5_000L)

        assertEquals(5_000L, migrated.cycle?.startedAt)
        assertEquals(ProgramDay.B, migrated.cycle?.startDay)
        assertEquals(40.0, migrated.cycle?.startWeightsKg?.get("squat"))
        assertEquals(20.0, migrated.cycle?.startWeightsKg?.get("bench"))
    }

    @Test
    fun `ensure cycle leaves a brand new user untouched`() {
        val fresh = AppData()

        assertNull(CycleMath.ensureCycle(fresh, now = 5_000L).cycle)
    }

    private fun sampleStartWeights(): Map<String, Double> = mapOf(
        "squat" to 22.5,
        "bench" to 20.0,
        "row" to 30.0,
        "ohp" to 20.0,
        "deadlift" to 40.0,
    )

    private fun session(finishedAt: Long): WorkoutSession = WorkoutSession(
        id = finishedAt,
        dayIndex = 0,
        dayTitle = "운동 A",
        startedAt = finishedAt - 3_600_000L,
        finishedAt = finishedAt,
        entries = emptyList(),
    )

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
