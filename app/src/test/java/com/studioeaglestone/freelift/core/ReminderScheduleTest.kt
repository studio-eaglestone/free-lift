package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class ReminderScheduleTest {

    private val schedule = WorkoutScheduleSettings(weekdays = setOf(1, 3, 5))

    @Test
    fun `scheduled day before reminder time fires today`() {
        val now = at(2026, Calendar.DECEMBER, 16, 12)
        val trigger = ReminderSchedule.nextTriggerMillis(AppData(schedule = schedule), now, 18 * 60)

        assertEquals(at(2026, Calendar.DECEMBER, 16, 18), trigger)
    }

    @Test
    fun `scheduled day after reminder time moves to next scheduled day`() {
        val now = at(2026, Calendar.DECEMBER, 16, 19)
        val trigger = ReminderSchedule.nextTriggerMillis(AppData(schedule = schedule), now, 18 * 60)

        assertEquals(at(2026, Calendar.DECEMBER, 18, 18), trigger)
    }

    @Test
    fun `scheduled day with a workout today moves to next scheduled day`() {
        val now = at(2026, Calendar.DECEMBER, 16, 12)
        val data = AppData(
            schedule = schedule,
            history = listOf(session(at(2026, Calendar.DECEMBER, 16, 10))),
        )

        val trigger = ReminderSchedule.nextTriggerMillis(data, now, 18 * 60)

        assertEquals(at(2026, Calendar.DECEMBER, 18, 18), trigger)
    }

    @Test
    fun `scheduled day with an active workout moves to next scheduled day`() {
        val now = at(2026, Calendar.DECEMBER, 16, 12)
        val data = AppData(
            schedule = schedule,
            activeWorkout = ActiveWorkout(dayIndex = 0, startedAt = at(2026, Calendar.DECEMBER, 16, 9)),
        )

        val trigger = ReminderSchedule.nextTriggerMillis(data, now, 18 * 60)

        assertEquals(at(2026, Calendar.DECEMBER, 18, 18), trigger)
    }

    @Test
    fun `non scheduled weekend waits for monday`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        val trigger = ReminderSchedule.nextTriggerMillis(AppData(schedule = schedule), now, 18 * 60)

        assertEquals(at(2026, Calendar.DECEMBER, 21, 18), trigger)
    }

    @Test
    fun `interval schedule waits for the due day`() {
        val now = at(2026, Calendar.DECEMBER, 15, 12)
        val data = AppData(
            schedule = WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = 2),
            history = listOf(session(at(2026, Calendar.DECEMBER, 14, 10))),
        )

        val trigger = ReminderSchedule.nextTriggerMillis(data, now, 9 * 60)

        assertEquals(at(2026, Calendar.DECEMBER, 16, 9), trigger)
    }

    @Test
    fun `interval schedule after missed reminder time moves to the next interval day`() {
        val now = at(2026, Calendar.DECEMBER, 16, 19)
        val data = AppData(
            schedule = WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = 2),
            history = listOf(session(at(2026, Calendar.DECEMBER, 14, 10))),
        )

        val trigger = ReminderSchedule.nextTriggerMillis(data, now, 9 * 60)

        assertEquals(at(2026, Calendar.DECEMBER, 17, 9), trigger)
    }

    private fun session(finishedAt: Long): WorkoutSession = WorkoutSession(
        id = finishedAt,
        dayIndex = 0,
        dayTitle = "운동 A",
        startedAt = finishedAt - 3_600_000L,
        finishedAt = finishedAt,
        entries = emptyList(),
    )

    private fun at(year: Int, month: Int, day: Int, hour: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
