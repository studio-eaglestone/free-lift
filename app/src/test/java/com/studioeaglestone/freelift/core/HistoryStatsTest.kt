package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class HistoryStatsTest {

    @Test
    fun `summary counts sessions, volume, days and streak including current week`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        val data = AppData(
            history = listOf(
                session(at(2026, Calendar.DECEMBER, 9, 10), 25.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 16, 10), 27.5, 5, 5),
            ),
            schedule = WorkoutScheduleSettings(weekdays = setOf(1, 3, 5)),
        )

        val summary = HistoryStats.summary(data, now)

        assertEquals(2, summary.totalSessions)
        assertEquals(2, summary.weeklyStreak)
        assertTrue(summary.currentWeekHasWorkout)
        assertEquals(1, summary.thisWeekSessions)
        assertEquals(3, summary.thisWeekTarget)
        assertEquals(11, summary.daysSinceStart)
        assertEquals(25.0 * 25 + 27.5 * 25, summary.totalVolumeKg, 0.001)
    }

    @Test
    fun `streak stays alive before the current week has a workout`() {
        val now = at(2026, Calendar.DECEMBER, 16, 12)
        val data = AppData(
            history = listOf(
                session(at(2026, Calendar.DECEMBER, 2, 10), 20.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 9, 10), 20.0, 5, 5),
            ),
        )

        assertEquals(2, HistoryStats.weeklyStreak(data, now))
    }

    @Test
    fun `streak breaks on a missed week`() {
        val now = at(2026, Calendar.DECEMBER, 16, 12)
        val data = AppData(
            history = listOf(
                session(at(2026, Calendar.NOVEMBER, 25, 10), 20.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 16, 10), 20.0, 5, 5),
            ),
        )

        assertEquals(1, HistoryStats.weeklyStreak(data, now))
    }

    @Test
    fun `streak crosses year boundary`() {
        val now = at(2027, Calendar.JANUARY, 4, 12)
        val data = AppData(
            history = listOf(
                session(at(2026, Calendar.DECEMBER, 23, 10), 20.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 30, 10), 20.0, 5, 5),
            ),
        )

        assertEquals(2, HistoryStats.weeklyStreak(data, now))
    }

    @Test
    fun `streak is zero without history`() {
        assertEquals(0, HistoryStats.weeklyStreak(AppData(), at(2026, Calendar.DECEMBER, 19, 12)))
    }

    @Test
    fun `month days align to monday and mark sessions today and schedule`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        val data = AppData(
            history = listOf(session(at(2026, Calendar.DECEMBER, 16, 10), 20.0, 5, 5)),
            schedule = WorkoutScheduleSettings(weekdays = setOf(1, 3, 5)),
            activeWorkout = ActiveWorkout(dayIndex = 0, startedAt = at(2026, Calendar.DECEMBER, 18, 9)),
        )

        val days = HistoryStats.monthDays(data, 2026, Calendar.DECEMBER, now)

        assertEquals(0, days.size % 7)
        assertFalse(days.first().inMonth)
        val first = days.first { it.inMonth }
        assertEquals(1, first.dayOfMonth)
        val day16 = days.first { it.inMonth && it.dayOfMonth == 16 }
        assertEquals(1, day16.sessionCount)
        assertTrue(day16.scheduled)
        val day18 = days.first { it.inMonth && it.dayOfMonth == 18 }
        assertTrue(day18.inProgress)
        val day19 = days.first { it.inMonth && it.dayOfMonth == 19 }
        assertTrue(day19.isToday)
        assertFalse(day19.scheduled)
        val day21 = days.first { it.inMonth && it.dayOfMonth == 21 }
        assertTrue(day21.scheduled)
        assertEquals(0, day21.sessionCount)
    }

    @Test
    fun `points merge same day, track pr, e1rm, volume and failures`() {
        val data = AppData(
            history = listOf(
                session(at(2026, Calendar.DECEMBER, 1, 10), 20.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 1, 18), 22.5, 5, 5),
                session(at(2026, Calendar.DECEMBER, 8, 10), 22.5, 5, 5),
                session(at(2026, Calendar.DECEMBER, 15, 10), 25.0, 5, 5, failed = true),
            ).reversed(),
        )

        val points = HistoryStats.points(data, "squat", ChartRange.ALL, at(2026, Calendar.DECEMBER, 19, 12))

        assertEquals(3, points.size)
        assertTrue(points[0].isPr)
        assertEquals(22.5, points[0].weightKg, 0.001)
        assertEquals(22.5 * (1 + 5.0 / 30.0), points[0].e1rmKg!!, 0.001)
        assertEquals((20.0 + 22.5) * 25, points[0].volumeKg, 0.001)
        assertFalse(points[1].isPr)
        assertEquals(22.5, points[1].weightKg, 0.001)
        assertTrue(points[1].success)
        assertFalse(points[2].isPr)
        assertFalse(points[2].success)
        assertNull(points[2].e1rmKg)
        val failedDay = HistoryStats.points(
            AppData(
                history = listOf(session(at(2026, Calendar.DECEMBER, 15, 10), 25.0, 5, 5, failed = true)),
            ),
            "squat",
            ChartRange.ALL,
            at(2026, Calendar.DECEMBER, 19, 12),
        ).single()
        assertFalse(failedDay.success)
        assertNull(failedDay.e1rmKg)
        assertFalse(failedDay.isPr)
    }

    @Test
    fun `points filter by weeks and all range`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        val data = AppData(
            history = listOf(
                session(at(2026, Calendar.OCTOBER, 1, 10), 20.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 10, 10), 22.5, 5, 5),
                session(at(2026, Calendar.DECEMBER, 18, 10), 25.0, 5, 5),
            ),
        )

        assertEquals(2, HistoryStats.points(data, "squat", ChartRange.FOUR_WEEKS, now).size)
        assertEquals(3, HistoryStats.points(data, "squat", ChartRange.ALL, now).size)
    }

    @Test
    fun `record status distinguishes first record pr same weight and failure`() {
        val first = entry(20.0, 5, 5, failed = false)
        val next = entry(22.5, 5, 5, failed = false)
        val same = entry(22.5, 5, 5, failed = false)
        val failed = entry(25.0, 5, 5, failed = true)

        assertEquals(RecordStatus.FIRST_RECORD, HistoryStats.recordStatus(first, null))
        assertEquals(RecordStatus.NEW_PR, HistoryStats.recordStatus(next, 20.0))
        assertEquals(RecordStatus.NONE, HistoryStats.recordStatus(same, 22.5))
        assertEquals(RecordStatus.NONE, HistoryStats.recordStatus(failed, 20.0))
    }

    @Test
    fun `entry record status only compares earlier sessions`() {
        val earlier = session(at(2026, Calendar.DECEMBER, 1, 10), 20.0, 5, 5)
        val current = session(at(2026, Calendar.DECEMBER, 8, 10), 22.5, 5, 5)
        val later = session(at(2026, Calendar.DECEMBER, 15, 10), 30.0, 5, 5)
        val history = listOf(later, current, earlier)

        val currentEntry = current.entries.first()
        assertEquals(
            RecordStatus.NEW_PR,
            HistoryStats.entryRecordStatus(currentEntry, current, history),
        )
        assertEquals(
            RecordStatus.FIRST_RECORD,
            HistoryStats.entryRecordStatus(earlier.entries.first(), earlier, history),
        )
        assertEquals(
            RecordStatus.NEW_PR,
            HistoryStats.entryRecordStatus(later.entries.first(), later, history),
        )
    }

    @Test
    fun `exercise history returns latest first with status`() {
        val data = AppData(
            history = listOf(
                session(at(2026, Calendar.DECEMBER, 15, 10), 25.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 1, 10), 20.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 8, 10), 22.5, 5, 5),
            ),
        )

        val items = HistoryStats.exerciseHistory(data, "squat")

        assertEquals(3, items.size)
        assertEquals(25.0, items[0].entry.weightKg, 0.001)
        assertEquals(RecordStatus.NEW_PR, items[0].status)
        assertEquals(RecordStatus.NEW_PR, items[1].status)
        assertEquals(RecordStatus.FIRST_RECORD, items[2].status)
    }

    @Test
    fun `weekly report compares this week and last week with pr counts`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        val data = AppData(
            history = listOf(
                session(at(2026, Calendar.DECEMBER, 2, 10), 20.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 9, 10), 22.5, 5, 5),
                session(at(2026, Calendar.DECEMBER, 10, 10), 22.5, 5, 5),
                session(at(2026, Calendar.DECEMBER, 16, 10), 25.0, 5, 5),
            ),
        )

        val report = HistoryStats.weeklyReport(data, now)

        assertTrue(report.hasLastWeek)
        assertEquals(1, report.thisWeekSessions)
        assertEquals(2, report.lastWeekSessions)
        assertEquals(1, report.thisWeekPrCount)
        assertEquals(1, report.lastWeekPrCount)
        assertEquals(25.0 * 25, report.thisWeekVolumeKg, 0.001)
        assertEquals(22.5 * 25 * 2, report.lastWeekVolumeKg, 0.001)
    }

    @Test
    fun `achievements unlock from sessions, prs, volume and goals`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        val data = AppData(
            history = listOf(
                session(at(2026, Calendar.DECEMBER, 1, 10), 20.0, 5, 5),
                session(at(2026, Calendar.DECEMBER, 8, 10), 25.0, 5, 5),
            ),
            progress = mapOf("squat" to ExerciseProgress(25.0)),
            goalWeightsKg = mapOf("squat" to 25.0),
        )

        val achievements = HistoryStats.achievements(data, now).associateBy { it.id }

        assertTrue(achievements.getValue("first_workout").unlocked)
        assertTrue(achievements.getValue("pr_first").unlocked)
        assertFalse(achievements.getValue("pr_10").unlocked)
        assertEquals(2, achievements.getValue("sessions_10").progress)
        assertTrue(achievements.getValue("goal_reached").unlocked)
        assertTrue(HistoryStats.unlockedAchievementIds(data, now).containsAll(setOf("first_workout", "pr_first", "goal_reached")))
    }

    @Test
    fun `goal weight uses progress weight then latest history`() {
        val data = AppData(
            progress = mapOf("squat" to ExerciseProgress(30.0)),
            history = listOf(session(at(2026, Calendar.DECEMBER, 1, 10), 20.0, 5, 5)),
        )

        assertEquals(30.0, HistoryStats.currentWeightKg(data, "squat"), 0.001)
        assertEquals(0.0, HistoryStats.currentWeightKg(data, "bench"), 0.001)
        assertEquals(0.0, HistoryStats.currentWeightKg(data, "unknown"), 0.001)
        val historyOnly = AppData(progress = emptyMap(), history = data.history)
        assertEquals(20.0, HistoryStats.currentWeightKg(historyOnly, "squat"), 0.001)
    }

    @Test
    fun `one rep max uses epley formula`() {
        assertEquals(100.0 * (1 + 5 / 30.0), HistoryStats.estimateOneRepMax(100.0, 5), 0.001)
        assertEquals(0.0, HistoryStats.estimateOneRepMax(0.0, 5), 0.001)
    }

    private fun session(
        finishedAt: Long,
        weightKg: Double,
        completedSets: Int,
        targetSets: Int,
        failed: Boolean = false,
    ): WorkoutSession = WorkoutSession(
        id = finishedAt,
        dayIndex = 0,
        dayTitle = "운동 A",
        startedAt = finishedAt - 30 * 60_000L,
        finishedAt = finishedAt,
        entries = listOf(
            SessionEntry(
                exerciseId = "squat",
                weightKg = weightKg,
                completedSets = completedSets,
                targetSets = targetSets,
                targetReps = 5,
                failed = failed,
                nextWeightKg = weightKg,
                exerciseNameKey = "exercise.squat",
            ),
        ),
    )

    private fun entry(
        weightKg: Double,
        completedSets: Int,
        targetSets: Int,
        failed: Boolean,
    ): SessionEntry = SessionEntry(
        exerciseId = "squat",
        weightKg = weightKg,
        completedSets = completedSets,
        targetSets = targetSets,
        targetReps = 5,
        failed = failed,
        nextWeightKg = weightKg,
    )

    private fun at(year: Int, month: Int, day: Int, hour: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
