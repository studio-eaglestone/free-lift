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
    fun `month days mark rest days after first workout and recovery sessions`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        val normal = session(at(2026, Calendar.DECEMBER, 15, 10), 20.0, 5, 5)
        val recovery = session(at(2026, Calendar.DECEMBER, 17, 10), 18.0, 3, 3).copy(recoveryWeek = true)
        val data = AppData(history = listOf(normal, recovery))

        val days = HistoryStats.monthDays(data, 2026, Calendar.DECEMBER, now)

        val day14 = days.first { it.inMonth && it.dayOfMonth == 14 }
        assertFalse(day14.rest)
        val day15 = days.first { it.inMonth && it.dayOfMonth == 15 }
        assertFalse(day15.rest)
        val day16 = days.first { it.inMonth && it.dayOfMonth == 16 }
        assertTrue(day16.rest)
        assertFalse(day16.recovery)
        val day17 = days.first { it.inMonth && it.dayOfMonth == 17 }
        assertTrue(day17.recovery)
        assertFalse(day17.rest)
        val day19 = days.first { it.inMonth && it.dayOfMonth == 19 }
        assertFalse(day19.rest)
        val day21 = days.first { it.inMonth && it.dayOfMonth == 21 }
        assertFalse(day21.rest)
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
        assertEquals(22.5, points[0].weightKg, 0.001)
        assertEquals(22.5 * (1 + 5.0 / 30.0), points[0].e1rmKg!!, 0.001)
        assertEquals((20.0 + 22.5) * 25, points[0].volumeKg, 0.001)
        assertEquals(22.5, points[1].weightKg, 0.001)
        assertTrue(points[1].success)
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
    fun `exercise history returns latest first`() {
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
        assertEquals(22.5, items[1].entry.weightKg, 0.001)
        assertEquals(20.0, items[2].entry.weightKg, 0.001)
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

        val achievements = HistoryStats.achievements(data, now, TestContentCatalog.definitions, "en").associateBy { it.id }

        assertTrue(achievements.getValue("first_workout").unlocked)
        assertFalse(achievements.containsKey("pr_first"))
        assertFalse(achievements.containsKey("pr_10"))
        assertEquals(2, achievements.getValue("sessions_10").progress)
        assertTrue(achievements.getValue("goal_reached").unlocked)
        assertTrue(HistoryStats.unlockedAchievementIds(data, now, TestContentCatalog.definitions).containsAll(setOf("first_workout", "goal_reached")))
    }

    @Test
    fun `deload and stage badges unlock from history and highest stage`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        val reactive = session(at(2026, Calendar.DECEMBER, 1, 10), 20.0, 5, 5).let { workout ->
            workout.copy(entries = workout.entries.map { it.copy(deloaded = true) })
        }
        val recovery = session(at(2026, Calendar.DECEMBER, 8, 10), 18.0, 3, 3).copy(recoveryWeek = true)
        val data = AppData(
            history = listOf(recovery, reactive),
            highestStage = RoadmapStage.ADVANCED,
        )

        val achievements = HistoryStats.achievements(data, now, TestContentCatalog.definitions, "en").associateBy { it.id }

        assertTrue(achievements.getValue("first_reactive_deload").unlocked)
        assertTrue(achievements.getValue("first_planned_deload").unlocked)
        assertTrue(achievements.getValue("stage_intermediate").unlocked)
        assertTrue(achievements.getValue("stage_advanced").unlocked)
        val beginner = HistoryStats.achievements(AppData(history = data.history), now, TestContentCatalog.definitions, "en").associateBy { it.id }
        assertFalse(beginner.getValue("stage_intermediate").unlocked)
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

    @Test
    fun `points track reps and seconds for bodyweight and timed exercises`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        fun typedSession(
            time: Long,
            id: String,
            type: ExerciseType,
            sets: Int,
            target: Int,
        ): WorkoutSession = WorkoutSession(
            id = time,
            dayIndex = 0,
            dayTitle = "Day",
            startedAt = time - 1_000L,
            finishedAt = time,
            entries = listOf(
                SessionEntry(
                    exerciseId = id,
                    weightKg = 0.0,
                    completedSets = sets,
                    targetSets = sets,
                    targetReps = target,
                    failed = false,
                    nextWeightKg = 0.0,
                    exerciseType = type,
                ),
            ),
        )
        val data = AppData(
            history = listOf(
                typedSession(at(2026, Calendar.DECEMBER, 15, 10), "custom-pull-up", ExerciseType.REPS, 3, 8),
                typedSession(at(2026, Calendar.DECEMBER, 17, 10), "custom-pull-up", ExerciseType.REPS, 3, 9),
                typedSession(at(2026, Calendar.DECEMBER, 15, 10), "custom-plank", ExerciseType.TIME, 3, 30),
            ),
        )

        val reps = HistoryStats.points(data, "custom-pull-up", ChartRange.ALL, now)
        assertEquals(2, reps.size)
        assertEquals(24, reps[0].totalReps)
        assertEquals(27, reps[1].totalReps)
        assertEquals(24.0, reps[0].valueFor(ChartMetric.REPS)!!, 0.001)
        assertNull(reps[0].valueFor(ChartMetric.E1RM))
        assertEquals(0.0, reps[0].volumeKg, 0.001)

        val time = HistoryStats.points(data, "custom-plank", ChartRange.ALL, now)
        assertEquals(1, time.size)
        assertEquals(90, time[0].totalSeconds)
        assertEquals(90.0, time[0].valueFor(ChartMetric.TIME)!!, 0.001)
        assertEquals(ExerciseType.TIME, HistoryStats.exerciseType(data, "custom-plank", null))
    }

    @Test
    fun `big3 best returns highest total with the day it was first reached`() {
        fun big3Session(time: Long, squat: Double, bench: Double, deadlift: Double): WorkoutSession =
            WorkoutSession(
                id = time,
                dayIndex = 0,
                dayTitle = "Big 3",
                startedAt = time - 30 * 60_000L,
                finishedAt = time,
                entries = listOf(
                    big3Entry("squat", squat),
                    big3Entry("bench", bench),
                    big3Entry("deadlift", deadlift),
                ),
            )
        val bestDay = at(2026, Calendar.DECEMBER, 10, 10)
        val data = AppData(
            history = listOf(
                big3Session(at(2026, Calendar.DECEMBER, 3, 10), 80.0, 60.0, 100.0),
                big3Session(bestDay, 90.0, 65.0, 110.0),
                big3Session(at(2026, Calendar.DECEMBER, 12, 10), 90.0, 65.0, 110.0),
                big3Session(at(2026, Calendar.DECEMBER, 15, 10), 85.0, 65.0, 105.0),
            ),
        )

        val best = HistoryStats.big3Best(data)!!

        assertEquals(265.0, best.totalKg, 0.001)
        assertEquals(at(2026, Calendar.DECEMBER, 10, 0), best.time)
        assertNull(HistoryStats.big3Best(AppData()))
    }

    private fun big3Entry(id: String, weightKg: Double): SessionEntry = SessionEntry(
        exerciseId = id,
        weightKg = weightKg,
        completedSets = 5,
        targetSets = 5,
        targetReps = 5,
        failed = false,
        nextWeightKg = weightKg,
        exerciseNameKey = "exercise.$id",
    )

    @Test
    fun `big three total achievements use best successful working sets`() {
        val now = at(2026, Calendar.DECEMBER, 19, 12)
        fun big3Session(time: Long, squat: Double, bench: Double, deadlift: Double): WorkoutSession =
            WorkoutSession(
                id = time,
                dayIndex = 0,
                dayTitle = "Big 3",
                startedAt = time - 30 * 60_000L,
                finishedAt = time,
                entries = listOf(
                    SessionEntry(
                        exerciseId = "squat", weightKg = squat, completedSets = 5, targetSets = 5,
                        targetReps = 5, failed = false, nextWeightKg = squat, exerciseNameKey = "exercise.squat",
                    ),
                    SessionEntry(
                        exerciseId = "bench", weightKg = bench, completedSets = 5, targetSets = 5,
                        targetReps = 5, failed = false, nextWeightKg = bench, exerciseNameKey = "exercise.bench",
                    ),
                    SessionEntry(
                        exerciseId = "deadlift", weightKg = deadlift, completedSets = 1, targetSets = 1,
                        targetReps = 5, failed = false, nextWeightKg = deadlift, exerciseNameKey = "exercise.deadlift",
                    ),
                ),
            )
        val data = AppData(
            history = listOf(
                big3Session(at(2026, Calendar.DECEMBER, 1, 10), 100.0, 80.0, 120.0),
                big3Session(at(2026, Calendar.DECEMBER, 8, 10), 120.0, 90.0, 140.0).let { session ->
                    session.copy(entries = session.entries.map { it.copy(failed = true) })
                },
            ),
        )

        val achievements = HistoryStats.achievements(data, now, TestContentCatalog.definitions, "en").associateBy { it.id }

        assertEquals(20, achievements.size)
        assertTrue(achievements.getValue("big3_200").unlocked)
        assertTrue(achievements.getValue("big3_300").unlocked)
        assertFalse(achievements.getValue("big3_400").unlocked)
        assertEquals(300, achievements.getValue("big3_400").progress)
        assertFalse(achievements.getValue("big3_500").unlocked)
        assertEquals("3대 300kg", HistoryStats.achievements(data, now, TestContentCatalog.definitions, "ko")
            .first { it.id == "big3_300" }.title)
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

    private fun at(year: Int, month: Int, day: Int, hour: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
