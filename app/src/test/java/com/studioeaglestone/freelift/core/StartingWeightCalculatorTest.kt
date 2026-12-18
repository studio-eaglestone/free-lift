package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartingWeightCalculatorTest {

    private fun profile(
        age: Int,
        sex: Sex,
        bodyWeightKg: Double,
        experience: Experience,
        recentLiftsKg: Map<String, Double> = emptyMap(),
    ) = UserProfile(
        age = age,
        sex = sex,
        bodyWeightKg = bodyWeightKg,
        experience = experience,
        recentLiftsKg = recentLiftsKg,
    )

    @Test
    fun `new male at 80 kg uses conservative beginner weights`() {
        val result = StartingWeightCalculator.recommend(
            profile(30, Sex.MALE, 80.0, Experience.NEW),
            WeightUnit.KG,
        )

        assertEquals(22.5, result.getValue("squat").weightKg, 0.001)
        assertEquals(20.0, result.getValue("bench").weightKg, 0.001)
        assertEquals(30.0, result.getValue("row").weightKg, 0.001)
        assertEquals(20.0, result.getValue("ohp").weightKg, 0.001)
        assertEquals(40.0, result.getValue("deadlift").weightKg, 0.001)
        assertTrue(result.values.all { !it.fromRecent10Rm })
    }

    @Test
    fun `new female at 60 kg stays at the beginner minimums`() {
        val result = StartingWeightCalculator.recommend(
            profile(30, Sex.FEMALE, 60.0, Experience.NEW),
            WeightUnit.KG,
        )

        assertEquals(20.0, result.getValue("squat").weightKg, 0.001)
        assertEquals(20.0, result.getValue("bench").weightKg, 0.001)
        assertEquals(30.0, result.getValue("row").weightKg, 0.001)
        assertEquals(20.0, result.getValue("ohp").weightKg, 0.001)
        assertEquals(40.0, result.getValue("deadlift").weightKg, 0.001)
    }

    @Test
    fun `some experience and age reduce weights and round down`() {
        val result = StartingWeightCalculator.recommend(
            profile(40, Sex.MALE, 90.0, Experience.SOME),
            WeightUnit.KG,
        )

        assertEquals(45.0, result.getValue("squat").weightKg, 0.001)
        assertEquals(37.5, result.getValue("bench").weightKg, 0.001)
        assertEquals(42.5, result.getValue("row").weightKg, 0.001)
        assertEquals(27.5, result.getValue("ohp").weightKg, 0.001)
        assertEquals(62.5, result.getValue("deadlift").weightKg, 0.001)
    }

    @Test
    fun `older female with some experience stays at minimums`() {
        val result = StartingWeightCalculator.recommend(
            profile(55, Sex.FEMALE, 65.0, Experience.SOME),
            WeightUnit.KG,
        )

        assertEquals(20.0, result.getValue("squat").weightKg, 0.001)
        assertEquals(20.0, result.getValue("bench").weightKg, 0.001)
        assertEquals(30.0, result.getValue("row").weightKg, 0.001)
        assertEquals(20.0, result.getValue("ohp").weightKg, 0.001)
        assertEquals(40.0, result.getValue("deadlift").weightKg, 0.001)
    }

    @Test
    fun `regular lifter without recent lifts is capped at maximum ranges`() {
        val result = StartingWeightCalculator.recommend(
            profile(25, Sex.MALE, 100.0, Experience.REGULAR),
            WeightUnit.KG,
        )

        assertEquals(60.0, result.getValue("squat").weightKg, 0.001)
        assertEquals(60.0, result.getValue("bench").weightKg, 0.001)
        assertEquals(60.0, result.getValue("row").weightKg, 0.001)
        assertEquals(40.0, result.getValue("ohp").weightKg, 0.001)
        assertEquals(80.0, result.getValue("deadlift").weightKg, 0.001)
    }

    @Test
    fun `recent ten rep weight replaces the formula for that lift`() {
        val result = StartingWeightCalculator.recommend(
            profile(25, Sex.MALE, 100.0, Experience.REGULAR, mapOf("bench" to 70.0)),
            WeightUnit.KG,
        )

        val bench = result.getValue("bench")
        assertEquals(70.0, bench.weightKg, 0.001)
        assertTrue(bench.fromRecent10Rm)
        assertFalse(result.getValue("squat").fromRecent10Rm)
    }

    @Test
    fun `pound mode uses pound ranges and rounds down to five pounds`() {
        val result = StartingWeightCalculator.recommend(
            profile(30, Sex.MALE, 80.0, Experience.NEW),
            WeightUnit.LB,
        )

        // 80 kg * 0.55 * 0.55 = 24.2 kg = 53.3 lb -> rounds down to 50 lb
        assertEquals(50.0, WeightMath.displayWeight(result.getValue("squat").weightKg, WeightUnit.LB), 0.001)
        // Bench calculation is below 45 lb, so it clamps to the 45 lb bar.
        assertEquals(45.0, WeightMath.displayWeight(result.getValue("bench").weightKg, WeightUnit.LB), 0.001)
        assertEquals(65.0, WeightMath.displayWeight(result.getValue("row").weightKg, WeightUnit.LB), 0.001)
        assertEquals(45.0, WeightMath.displayWeight(result.getValue("ohp").weightKg, WeightUnit.LB), 0.001)
        assertEquals(95.0, WeightMath.displayWeight(result.getValue("deadlift").weightKg, WeightUnit.LB), 0.001)
    }

    @Test
    fun `unspecified sex uses a middle factor between male and female`() {
        val male = StartingWeightCalculator.recommend(
            profile(30, Sex.MALE, 100.0, Experience.SOME),
            WeightUnit.KG,
        ).getValue("squat").weightKg
        val unspecified = StartingWeightCalculator.recommend(
            profile(30, Sex.UNSPECIFIED, 100.0, Experience.SOME),
            WeightUnit.KG,
        ).getValue("squat").weightKg
        val female = StartingWeightCalculator.recommend(
            profile(30, Sex.FEMALE, 100.0, Experience.SOME),
            WeightUnit.KG,
        ).getValue("squat").weightKg

        assertTrue(male > unspecified)
        assertTrue(unspecified > female)
        assertEquals(55.0, male, 0.001)
        assertEquals(42.5, unspecified, 0.001)
        assertEquals(35.0, female, 0.001)
    }
}
