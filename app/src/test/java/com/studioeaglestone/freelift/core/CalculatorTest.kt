package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorTest {

    @Test
    fun `warmup uses bar once then fifty and seventy-five percent`() {
        val warmups = WarmupCalculator.calculate(70.0, WeightUnit.KG, "squat")

        assertEquals(listOf(20.0 to 5, 35.0 to 3, 52.5 to 1), warmups.map { it.weightKg to it.reps })
    }

    @Test
    fun `warmup rounds percentages down to plate step`() {
        val ohp = WarmupCalculator.calculate(45.0, WeightUnit.KG, "ohp")
        assertEquals(listOf(20.0 to 5, 22.5 to 3, 32.5 to 1), ohp.map { it.weightKg to it.reps })

        val deadlift = WarmupCalculator.calculate(77.5, WeightUnit.KG, "deadlift")
        assertEquals(listOf(20.0 to 5, 52.5 to 2), deadlift.map { it.weightKg to it.reps })
    }

    @Test
    fun `warmup returns empty when working weight is the bar`() {
        assertTrue(WarmupCalculator.calculate(20.0, WeightUnit.KG).isEmpty())
        assertTrue(WarmupCalculator.calculate(10.0, WeightUnit.KG).isEmpty())
    }

    @Test
    fun `plate calculator splits 100 kg into 25 and 15 per side`() {
        val result = PlateCalculator.calculate(100.0, WeightUnit.KG)

        assertEquals(20.0, result.barKg, 0.001)
        assertEquals(listOf(25.0, 15.0), result.perSideKg)
        assertEquals(0.0, result.leftoverKg, 0.001)
    }

    @Test
    fun `plate calculator reports leftover when weight cannot be loaded`() {
        val result = PlateCalculator.calculate(60.5, WeightUnit.KG)

        assertEquals(0.5, result.leftoverKg, 0.001)
    }

    @Test
    fun `plate calculator uses 45 lb bar in pound mode`() {
        val result = PlateCalculator.calculate(WeightMath.toKg(225.0, WeightUnit.LB), WeightUnit.LB)

        assertEquals(45.0, WeightMath.toDisplay(result.barKg, WeightUnit.LB), 0.001)
        assertEquals(2, result.perSideKg.size)
        assertEquals(0.0, result.leftoverKg, 0.001)
        assertEquals(
            225.0,
            WeightMath.toDisplay(
                result.barKg + result.perSideKg.sum() * 2 + result.leftoverKg,
                WeightUnit.LB,
            ),
            0.01,
        )
    }

    @Test
    fun `weight formatting rounds to plate steps`() {
        assertEquals("20 kg", WeightMath.format(20.0, WeightUnit.KG))
        assertEquals("22.5 kg", WeightMath.format(22.6, WeightUnit.KG))
        assertEquals("45 lb", WeightMath.format(20.0, WeightUnit.LB))
        assertEquals("50 lb", WeightMath.format(22.5, WeightUnit.LB))
    }

    @Test
    fun `pounds conversion round trips within rounding tolerance`() {
        val kg = WeightMath.toKg(225.0, WeightUnit.LB)
        assertEquals(225.0, WeightMath.toDisplay(kg, WeightUnit.LB), 0.001)
    }
}
