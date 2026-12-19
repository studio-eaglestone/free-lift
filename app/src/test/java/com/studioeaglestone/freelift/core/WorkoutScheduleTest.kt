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
    fun `tuesday workout follows the selected schedule on wednesday`() {
        val tuesday = at(2026, Calendar.DECEMBER, 15, 10)
        val data = AppData(history = listOf(session(tuesday)))

        val next = WorkoutSchedule.nextDate(data, tuesday)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 16), next)
        assertEquals(0, WorkoutSchedule.restDaysAfterLast(data, next))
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

    @Test
    fun `every other day schedule suggests the day after tomorrow`() {
        val monday = at(2026, Calendar.DECEMBER, 14, 10)
        val data = AppData(
            history = listOf(session(monday)),
            schedule = WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = 2),
        )

        val next = WorkoutSchedule.nextDate(data, monday)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 16), next)
        assertEquals(1, WorkoutSchedule.restDaysAfterLast(data, next))
    }

    @Test
    fun `interval schedule with four day gap counts three rest days`() {
        val monday = at(2026, Calendar.DECEMBER, 14, 10)
        val data = AppData(
            history = listOf(session(monday)),
            schedule = WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = 4),
        )

        val next = WorkoutSchedule.nextDate(data, monday)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 18), next)
        assertEquals(3, WorkoutSchedule.restDaysAfterLast(data, next))
    }

    @Test
    fun `workout started before midnight counts for its start day`() {
        val now = at(2026, Calendar.DECEMBER, 19, 14)
        val lateSession = WorkoutSession(
            id = 1L,
            dayIndex = 0,
            dayTitle = "Workout A",
            startedAt = at(2026, Calendar.DECEMBER, 18, 23),
            finishedAt = at(2026, Calendar.DECEMBER, 19, 0),
            entries = emptyList(),
        )
        val data = AppData(
            history = listOf(lateSession),
            schedule = WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = 2),
        )

        val next = WorkoutSchedule.nextDate(data, now)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 20), next)
        assertEquals(1, WorkoutSchedule.restDaysAfterLast(data, next))
    }

    @Test
    fun `every other day schedule suggests today when a day was missed`() {
        val monday = at(2026, Calendar.DECEMBER, 14, 10)
        val thursday = at(2026, Calendar.DECEMBER, 17, 10)
        val data = AppData(
            history = listOf(session(monday)),
            schedule = WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = 2),
        )

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 17), WorkoutSchedule.nextDate(data, thursday))
    }

    @Test
    fun `custom weekdays allow four sessions including consecutive days`() {
        val monday = at(2026, Calendar.DECEMBER, 14, 10)
        val schedule = WorkoutScheduleSettings(
            mode = ScheduleMode.WEEKDAYS,
            weekdays = setOf(
                WorkoutScheduleSettings.MONDAY,
                WorkoutScheduleSettings.TUESDAY,
                WorkoutScheduleSettings.THURSDAY,
                WorkoutScheduleSettings.FRIDAY,
            ),
        )
        val data = AppData(history = listOf(session(monday)), schedule = schedule)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 15), WorkoutSchedule.nextDate(data, monday))
    }

    @Test
    fun `tuesday thursday saturday schedule skips unscheduled days after a missed workout`() {
        val thursday = at(2026, Calendar.DECEMBER, 17, 10)
        val sunday = at(2026, Calendar.DECEMBER, 20, 10)
        val schedule = WorkoutScheduleSettings(
            mode = ScheduleMode.WEEKDAYS,
            weekdays = setOf(
                WorkoutScheduleSettings.TUESDAY,
                WorkoutScheduleSettings.THURSDAY,
                WorkoutScheduleSettings.SATURDAY,
            ),
        )
        val data = AppData(history = listOf(session(thursday)), schedule = schedule)

        val next = WorkoutSchedule.nextDate(data, sunday)

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 22), next)
    }

    @Test
    fun `next planned day after a day skips unscheduled days`() {
        val saturday = at(2026, Calendar.DECEMBER, 19, 10)
        val data = AppData(schedule = WorkoutScheduleSettings(weekdays = setOf(1, 3, 5)))

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 21), WorkoutSchedule.nextDateAfterDay(data, saturday))
        assertEquals(workoutDay(2026, Calendar.DECEMBER, 18), WorkoutSchedule.nextDateAfterDay(data, at(2026, Calendar.DECEMBER, 16, 10)))
    }

    @Test
    fun `next planned day after a day for interval schedule`() {
        val monday = at(2026, Calendar.DECEMBER, 14, 10)
        val tuesday = at(2026, Calendar.DECEMBER, 15, 10)
        val data = AppData(
            schedule = WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = 2),
            history = listOf(session(monday)),
        )

        assertEquals(workoutDay(2026, Calendar.DECEMBER, 16), WorkoutSchedule.nextDateAfterDay(data, tuesday))
        assertEquals(workoutDay(2026, Calendar.DECEMBER, 17), WorkoutSchedule.nextDateAfterDay(data, workoutDay(2026, Calendar.DECEMBER, 16)))
    }

    @Test
    fun `days until counts calendar days between dates`() {
        val saturday = at(2026, Calendar.DECEMBER, 19, 10)
        val monday = at(2026, Calendar.DECEMBER, 21, 10)

        assertEquals(2, WorkoutSchedule.daysUntil(saturday, monday))
        assertEquals(0, WorkoutSchedule.daysUntil(monday, saturday))
    }

    @Test
    fun `schedule weekly target follows weekdays and interval`() {
        assertEquals(3, WorkoutScheduleSettings().weeklyTarget())
        assertEquals(
            4,
            WorkoutScheduleSettings(
                weekdays = setOf(1, 2, 4, 5),
            ).weeklyTarget(),
        )
        assertEquals(
            4,
            WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = 2).weeklyTarget(),
        )
        assertEquals(
            2,
            WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = 3).weeklyTarget(),
        )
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
