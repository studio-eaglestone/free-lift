package com.studioeaglestone.freelift.core

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeeklySummaryTest {

    private fun time(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun session(
        id: Long,
        day: Long,
        failed: Boolean = false,
        reps: List<Int> = listOf(5, 5, 5, 5, 5),
    ) = WorkoutSession(
        id = id,
        dayIndex = 0,
        dayTitle = "운동 A",
        startedAt = day - 1000,
        finishedAt = day,
        entries = listOf(
            SessionEntry(
                exerciseId = "squat",
                weightKg = 60.0,
                completedSets = reps.size,
                targetSets = 5,
                targetReps = 5,
                failed = failed,
                nextWeightKg = 60.0,
                repsPerSet = reps,
            ),
        ),
    )

    @Test
    fun `week summary marks done failed extra planned and rest days`() {
        val program = WorkoutProgram(
            id = "base-5x5",
            name = "Test",
            description = "",
            days = listOf(WorkoutDay("운동 A", emptyList()), WorkoutDay("운동 B", emptyList())),
        )
        val monday = time(2026, 12, 21)
        val wednesday = time(2026, 12, 23)
        val thursday = time(2026, 12, 24)
        val friday = time(2026, 12, 25)
        val data = AppData(
            history = listOf(
                session(1, monday, reps = listOf(5, 5, 5, 5, 6)),
                session(2, wednesday, failed = true, reps = listOf(5, 5, 5, 5)),
            ),
        )
        val summary = WeeklySummary.build(data, program, nextDate = friday, now = thursday)

        assertEquals(WeekDayStatus.OVER, summary.days[0].status)
        assertEquals(WeekDayStatus.REST, summary.days[1].status)
        assertEquals(WeekDayStatus.FAILED, summary.days[2].status)
        assertEquals(WeekDayStatus.REST, summary.days[3].status)
        assertEquals(WeekDayStatus.PLANNED, summary.days[4].status)
        assertEquals(WeekDayStatus.REST, summary.days[5].status)
        assertEquals(WeekDayStatus.REST, summary.days[6].status)
        assertEquals(2, summary.done)
        assertEquals(3, summary.target)
        assertEquals("운동 A", summary.days[0].dayTitle)
        assertNull(summary.days[1].dayTitle)
    }

    @Test
    fun `interval schedule plans the next interval days in the week`() {
        val program = WorkoutProgram(
            id = "base-5x5",
            name = "Test",
            description = "",
            days = listOf(WorkoutDay("운동 A", emptyList()), WorkoutDay("운동 B", emptyList())),
        )
        val monday = time(2026, 12, 21)
        val data = AppData(
            schedule = WorkoutScheduleSettings(
                mode = ScheduleMode.INTERVAL,
                intervalDays = 2,
            ),
        )
        val summary = WeeklySummary.build(data, program, nextDate = monday, now = monday)

        assertEquals(WeekDayStatus.PLANNED, summary.days[0].status)
        assertEquals(WeekDayStatus.REST, summary.days[1].status)
        assertEquals(WeekDayStatus.PLANNED, summary.days[2].status)
        assertEquals(WeekDayStatus.REST, summary.days[3].status)
        assertEquals(WeekDayStatus.PLANNED, summary.days[4].status)
        assertEquals(WeekDayStatus.REST, summary.days[5].status)
        assertEquals(WeekDayStatus.PLANNED, summary.days[6].status)
        assertEquals(0, summary.done)
        assertEquals(4, summary.target)
    }
}
