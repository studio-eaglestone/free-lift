package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrengthLevelTest {
    private fun profile(
        age: Int = 30,
        sex: Sex = Sex.MALE,
        bodyWeightKg: Double = 80.0,
    ) = UserProfile(
        age = age,
        sex = sex,
        bodyWeightKg = bodyWeightKg,
        experience = Experience.NEW,
    )

    private fun evidence(
        squat: Double = 85.0,
        bench: Double = 65.0,
        deadlift: Double = 120.0,
        ohp: Double = 42.0,
    ) = mapOf(
        "squat" to LiftEvidence(squat, 5),
        "bench" to LiftEvidence(bench, 5),
        "deadlift" to LiftEvidence(deadlift, 5),
        "ohp" to LiftEvidence(ohp, 5),
    )

    @Test
    fun `beginner progress averages the four lifts against intermediate thresholds`() {
        val level = LevelCalculator.evaluate(
            profile = profile(),
            currentWeightsKg = emptyMap(),
            evidence = evidence(),
        )
        assertEquals(LevelRank.BEGINNER, level.rank)
        assertEquals(0.89f, level.progress, 0.01f)
        assertEquals(LevelRank.INTERMEDIATE, level.nextRank)
        assertFalse(level.provisional)
        assertFalse(level.insufficient)
        assertEquals(4, level.lifts.size)
        val squat = level.lifts.first { it.exerciseId == "squat" }
        assertEquals(20.8, squat.kgToNext!!, 0.6)
        val deadlift = level.lifts.first { it.exerciseId == "deadlift" }
        assertEquals(0.0, deadlift.kgToNext!!, 0.6)
    }

    @Test
    fun `intermediate and advanced thresholds use estimated one rep max`() {
        // Male 80 kg: intermediate = 120/88/140/56. A set of 5 at threshold weight
        // estimates higher, so pick weights near the estimated 1RM values.
        val intermediate = LevelCalculator.evaluate(
            profile = profile(),
            currentWeightsKg = emptyMap(),
            evidence = evidence(squat = 123.0, bench = 90.0, deadlift = 143.0, ohp = 58.0),
        )
        assertEquals(LevelRank.INTERMEDIATE, intermediate.rank)
        assertEquals(LevelRank.ADVANCED, intermediate.nextRank)
        val advanced = LevelCalculator.evaluate(
            profile = profile(),
            currentWeightsKg = emptyMap(),
            evidence = evidence(squat = 165.0, bench = 115.0, deadlift = 198.0, ohp = 74.0),
        )
        assertEquals(LevelRank.ADVANCED, advanced.rank)
        assertNull(advanced.nextRank)
        assertEquals(1f, advanced.progress, 0.001f)
    }

    @Test
    fun `sex and age adjust the comparison standard`() {
        val male = LevelCalculator.evaluate(profile(), emptyMap(), evidence())
        val female = LevelCalculator.evaluate(profile(sex = Sex.FEMALE), emptyMap(), evidence())
        assertTrue(female.rank.order > male.rank.order)
        val older = LevelCalculator.evaluate(profile(age = 55), emptyMap(), evidence())
        assertTrue(older.rank.order > male.rank.order)
        val minor = LevelCalculator.evaluate(profile(age = 16), emptyMap(), evidence())
        assertTrue(minor.minor)
        assertFalse(male.minor)
    }

    @Test
    fun `missing lifts are excluded and fewer than two lifts is insufficient`() {
        val two = LevelCalculator.evaluate(
            profile = profile(),
            currentWeightsKg = emptyMap(),
            evidence = mapOf("squat" to LiftEvidence(123.0, 5), "bench" to LiftEvidence(90.0, 5)),
        )
        assertEquals(2, two.lifts.size)
        assertFalse(two.insufficient)
        val one = LevelCalculator.evaluate(
            profile = profile(),
            currentWeightsKg = emptyMap(),
            evidence = mapOf("squat" to LiftEvidence(123.0, 5)),
        )
        assertTrue(one.insufficient)
    }

    @Test
    fun `starting weights give a provisional level until records exist`() {
        val provisional = LevelCalculator.evaluate(
            profile = profile(),
            currentWeightsKg = mapOf("squat" to 40.0, "bench" to 35.0, "deadlift" to 55.0, "ohp" to 25.0),
            evidence = emptyMap(),
        )
        assertTrue(provisional.provisional)
        assertFalse(provisional.insufficient)
        assertEquals(LevelRank.BEGINNER, provisional.rank)
        val mixed = LevelCalculator.evaluate(
            profile = profile(),
            currentWeightsKg = mapOf("squat" to 40.0, "bench" to 35.0, "deadlift" to 55.0, "ohp" to 25.0),
            evidence = mapOf("squat" to LiftEvidence(100.0, 5)),
        )
        assertFalse(mixed.provisional)
        assertEquals(1, mixed.recordedLifts)
    }

    @Test
    fun `history evidence uses best successful set and ignores failures`() {
        val history = listOf(
            WorkoutSession(
                id = 1,
                dayIndex = 0,
                dayTitle = "A",
                startedAt = 1_000L,
                finishedAt = 2_000L,
                entries = listOf(
                    SessionEntry("squat", 80.0, 5, 5, 5, failed = false, nextWeightKg = 82.5, repsPerSet = listOf(5, 5, 5, 5, 6)),
                    SessionEntry("bench", 60.0, 5, 5, 5, failed = false, nextWeightKg = 62.5),
                    SessionEntry("deadlift", 100.0, 1, 1, 5, failed = false, nextWeightKg = 105.0),
                ),
            ),
            WorkoutSession(
                id = 2,
                dayIndex = 1,
                dayTitle = "B",
                startedAt = 3_000L,
                finishedAt = 4_000L,
                entries = listOf(
                    SessionEntry("squat", 150.0, 2, 5, 5, failed = true, nextWeightKg = 150.0),
                    SessionEntry("ohp", 45.0, 5, 5, 5, failed = false, nextWeightKg = 47.5),
                ),
            ),
        )
        val data = AppData(history = history)
        val evidence = HistoryStats.liftEvidence(data)
        assertEquals(LiftEvidence(80.0, 6), evidence["squat"])
        assertEquals(LiftEvidence(60.0, 5), evidence["bench"])
        assertEquals(LiftEvidence(45.0, 5), evidence["ohp"])
        assertNotNull(evidence["deadlift"])
        assertNull(evidence["row"])
    }

    @Test
    fun `roadmap recommends the next stage from level, stall or finished block`() {
        val weights = listOf(Exercise("squat", null, 5, 5, 100.0) to 100.0)
        val progress = RoadmapProgress(RoadmapStage.BEGINNER, done = 12, target = 36, weights = weights)
        val byLevel = RoadmapAdvisor.recommend(RoadmapStage.BEGINNER, LevelRank.INTERMEDIATE, false, progress)
        assertEquals(RoadmapStage.INTERMEDIATE, byLevel?.stage)
        assertEquals(RoadmapReason.LEVEL_READY, byLevel?.reason)
        assertEquals(LevelRank.INTERMEDIATE, byLevel?.rank)

        val done = RoadmapProgress(RoadmapStage.BEGINNER, done = 36, target = 36, weights = weights)
        assertEquals(RoadmapReason.BLOCK_COMPLETE, RoadmapAdvisor.recommend(RoadmapStage.BEGINNER, LevelRank.BEGINNER, false, done)?.reason)
        assertEquals(RoadmapReason.STALLED, RoadmapAdvisor.recommend(RoadmapStage.BEGINNER, LevelRank.BEGINNER, true, progress)?.reason)
        assertNull(RoadmapAdvisor.recommend(RoadmapStage.BEGINNER, LevelRank.BEGINNER, false, progress))
        assertNull(RoadmapAdvisor.recommend(RoadmapStage.ADVANCED, LevelRank.ADVANCED, true, null))
    }

    @Test
    fun `highest rank never decreases and bodyweight changes the comparison only`() {
        val low = LevelCalculator.evaluate(
            profile = profile(bodyWeightKg = 80.0),
            currentWeightsKg = emptyMap(),
            evidence = evidence(),
            highestRank = LevelRank.INTERMEDIATE,
        )
        assertEquals(LevelRank.BEGINNER, low.rank)
        assertEquals(LevelRank.INTERMEDIATE, low.highestRank)
        assertEquals(LevelRank.ADVANCED, LevelRank.highest(LevelRank.ADVANCED, LevelRank.BEGINNER))
        assertEquals(LevelRank.INTERMEDIATE, LevelRank.highest(LevelRank.INTERMEDIATE, null))
    }
}
