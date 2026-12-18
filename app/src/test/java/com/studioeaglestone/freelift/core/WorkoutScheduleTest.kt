package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class WorkoutScheduleTest {

    @Test
    fun `no history suggests today`() {
        val now = at(2026, Calendar.DECEMBER, 18, 12)

        val next = WorkoutSchedule.nextDate(AppData(), now)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 18), next)
    }

    @Test
    fun `saturday workout suggests monday with one rest day`() {
        val saturday = at(2026, Calendar.DECEMBER, 19, 10)
        val data = AppData(history = listOf(session(saturday)))

        val next = WorkoutSchedule.nextDate(data, saturday)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 21), next)
        assertEquals(1, WorkoutSchedule.restDaysAfterLast(data, next))
    }

    @Test
    fun `friday workout suggests monday with two rest days`() {
        val friday = at(2026, Calendar.DECEMBER, 18, 10)
        val data = AppData(history = listOf(session(friday)))

        val next = WorkoutSchedule.nextDate(data, friday)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 21), next)
        assertEquals(2, WorkoutSchedule.restDaysAfterLast(data, next))
    }

    @Test
    fun `monday workout suggests wednesday`() {
        val monday = at(2026, Calendar.DECEMBER, 14, 10)
        val data = AppData(history = listOf(session(monday)))

        val next = WorkoutSchedule.nextDate(data, monday)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 16), next)
        assertEquals(1, WorkoutSchedule.restDaysAfterLast(data, next))
    }

    @Test
    fun `tuesday workout skips wednesday and suggests friday`() {
        val tuesday = at(2026, Calendar.DECEMBER, 15, 10)
        val data = AppData(history = listOf(session(tuesday)))

        val next = WorkoutSchedule.nextDate(data, tuesday)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 18), next)
        assertEquals(2, WorkoutSchedule.restDaysAfterLast(data, next))
    }

    @Test
    fun `old workout suggests today instead of a past date`() {
        val old = at(2026, Calendar.DECEMBER, 1, 10)
        val now = at(2026, Calendar.DECEMBER, 18, 12)
        val data = AppData(history = listOf(session(old)))

        val next = WorkoutSchedule.nextDate(data, now)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 18), next)
    }

    @Test
    fun `rest day after monday workout suggests wednesday when opened on tuesday`() {
        val monday = at(2026, Calendar.DECEMBER, 14, 10)
        val tuesday = at(2026, Calendar.DECEMBER, 15, 12)
        val data = AppData(history = listOf(session(monday)))

        val next = WorkoutSchedule.nextDate(data, tuesday)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 16), next)
        assertEquals(1, WorkoutSchedule.restDaysAfterLast(data, next))
    }

    private fun session(finishedAt: Long): WorkoutSession = WorkoutSession(
        id = finishedAt,
        dayIndex = 0,
        dayTitle = "운동 A",
        startedAt = finishedAt - 3_600_000L,
        finishedAt = finishedAt,
        entries = emptyList(),
    )

    private fun workoutDay(year: Int, month: Int, day: Int): Long =
        CycleMath.startOfDayMillis(at(year, month, day, 12))

    private fun at(year: Int, month: Int, day: Int, hour: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
