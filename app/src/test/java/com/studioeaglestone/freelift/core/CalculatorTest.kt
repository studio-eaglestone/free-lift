package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun `warmup starts at the equipment bar weight`() {
        val warmups = WarmupCalculator.calculate(67.5, WeightUnit.KG, "squat", barWeightKg = 15.0)
        assertEquals(listOf(15.0 to 5, 32.5 to 3, 50.0 to 1), warmups.map { it.weightKg to it.reps })
        assertTrue(WarmupCalculator.calculate(15.0, WeightUnit.KG, "squat", barWeightKg = 15.0).isEmpty())
    }

    @Test
    fun `plate calculator default 67 point 5 kg is exact with 20 2 point 5 and 1 point 25 per side`() {
        val result = PlateCalculator.calculate(67.5, WeightUnit.KG)

        assertEquals(PlateStatus.EXACT, result.status)
        assertEquals(20.0, result.bar, 0.001)
        assertEquals(listOf(20.0, 2.5, 1.25), result.selected!!.perSide)
        assertEquals(67.5, result.selected!!.total, 0.001)
        assertEquals(67.5, result.target, 0.001)
    }

    @Test
    fun `plate calculator finds bounded exact combination that greedy misses`() {
        val profile = EquipmentProfile(
            unit = WeightUnit.KG,
            barWeight = 20.0,
            plates = listOf(PlateStock(25.0, 1), PlateStock(20.0, 2)),
        )

        val result = PlateCalculator.calculate(100.0, WeightUnit.KG, profile)

        assertEquals(PlateStatus.EXACT, result.status)
        assertEquals(listOf(20.0, 20.0), result.selected!!.perSide)
        assertEquals(100.0, result.selected!!.total, 0.001)
    }

    @Test
    fun `plate calculator reports closest below and next above from owned plates`() {
        val profile = EquipmentProfile(
            unit = WeightUnit.KG,
            barWeight = 20.0,
            plates = listOf(PlateStock(20.0, 1), PlateStock(5.0, 1)),
        )

        val result = PlateCalculator.calculate(67.5, WeightUnit.KG, profile)

        assertEquals(PlateStatus.CLOSEST, result.status)
        assertEquals(60.0, result.lower!!.total, 0.001)
        assertEquals(listOf(20.0), result.lower!!.perSide)
        assertEquals(70.0, result.upper!!.total, 0.001)
        assertEquals(listOf(20.0, 5.0), result.upper!!.perSide)
        assertEquals(60.0, result.selected!!.total, 0.001)
    }

    @Test
    fun `plate calculator keeps 1 point 25 kg exact instead of rounding to 2 point 5`() {
        val result = PlateCalculator.calculate(47.5, WeightUnit.KG)

        assertEquals(PlateStatus.EXACT, result.status)
        assertEquals(listOf(10.0, 2.5, 1.25), result.selected!!.perSide)
        assertEquals("1.25 kg", WeightMath.formatDisplay(result.selected!!.perSide.last(), WeightUnit.KG))
        assertEquals("47.5 kg", WeightMath.formatPrecise(47.5, WeightUnit.KG))
    }

    @Test
    fun `plate calculator tie prefers fewer plates then heavier plates first`() {
        val profile = EquipmentProfile(
            unit = WeightUnit.KG,
            barWeight = 20.0,
            plates = listOf(
                PlateStock(25.0, 1),
                PlateStock(20.0, 2),
                PlateStock(15.0, 1),
            ),
        )

        val result = PlateCalculator.calculate(100.0, WeightUnit.KG, profile)

        assertEquals(PlateStatus.EXACT, result.status)
        // Per side 40 kg: 25 + 15 and 20 + 20 both use 2 plates; heavier first wins.
        assertEquals(listOf(25.0, 15.0), result.selected!!.perSide)
    }

    @Test
    fun `plate calculator handles bar only below bar and above max`() {
        val barOnly = PlateCalculator.calculate(20.0, WeightUnit.KG)
        assertEquals(PlateStatus.BAR_ONLY, barOnly.status)
        assertTrue(barOnly.selected!!.perSide.isEmpty())
        assertEquals(20.0, barOnly.selected!!.total, 0.001)

        val belowBar = PlateCalculator.calculate(15.0, WeightUnit.KG)
        assertEquals(PlateStatus.BELOW_BAR, belowBar.status)
        assertEquals(20.0, belowBar.bar, 0.001)
        assertNull(belowBar.selected)

        val aboveMax = PlateCalculator.calculate(400.0, WeightUnit.KG)
        assertEquals(PlateStatus.ABOVE_MAX, aboveMax.status)
        assertEquals(287.5, aboveMax.maxLoadable!!, 0.001)
        assertEquals(287.5, aboveMax.selected!!.total, 0.001)
        assertNull(aboveMax.upper)
    }

    @Test
    fun `plate calculator reports no plates when all counts are zero`() {
        val profile = EquipmentProfile.typical(WeightUnit.KG).copy(
            plates = listOf(PlateStock(20.0, 0), PlateStock(5.0, 0)),
        )

        val result = PlateCalculator.calculate(100.0, WeightUnit.KG, profile)

        assertEquals(PlateStatus.NO_PLATES, result.status)
        assertNull(result.selected)
    }

    @Test
    fun `plate calculator uses pound profile without converting pounds`() {
        val barOnly = PlateCalculator.calculate(45.0, WeightUnit.LB)
        assertEquals(PlateStatus.BAR_ONLY, barOnly.status)
        assertEquals(45.0, barOnly.bar, 0.001)

        val exact = PlateCalculator.calculate(95.0, WeightUnit.LB)
        assertEquals(PlateStatus.EXACT, exact.status)
        assertEquals(listOf(25.0), exact.selected!!.perSide)
        assertEquals(95.0, exact.selected!!.total, 0.001)

        val typical = EquipmentProfile.typical(WeightUnit.LB)
        assertEquals(45.0, typical.barWeight, 0.001)
        assertEquals(450.0, 45.0 + 2.0 * typical.plates.sumOf { it.weight * it.pairsPerSide }, 0.001)
    }

    @Test
    fun `plate calculator lb default 225 is exact using owned pairs`() {
        val result = PlateCalculator.calculate(225.0, WeightUnit.LB)
        assertEquals(PlateStatus.EXACT, result.status)
        assertEquals(225.0, result.selected!!.total, 0.001)
        assertTrue(result.selected!!.perSide.all { it in setOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5) })
    }

    @Test
    fun `weight formatting rounds to plate steps`() {
        assertEquals("20 kg", WeightMath.format(20.0, WeightUnit.KG))
        assertEquals("22.5 kg", WeightMath.format(22.6, WeightUnit.KG))
        assertEquals("45 lb", WeightMath.format(20.0, WeightUnit.LB))
        assertEquals("50 lb", WeightMath.format(22.5, WeightUnit.LB))
    }

    @Test
    fun `precise formatting keeps two decimals without plate-step snapping`() {
        assertEquals("67.5", WeightMath.formatPreciseValue(67.5, WeightUnit.KG))
        assertEquals("1.25 kg", WeightMath.formatPrecise(1.25, WeightUnit.KG))
        assertEquals("2.25 kg", WeightMath.formatDisplay(2.25, WeightUnit.KG))
    }

    @Test
    fun `pounds conversion round trips within rounding tolerance`() {
        val kg = WeightMath.toKg(225.0, WeightUnit.LB)
        assertEquals(225.0, WeightMath.toDisplay(kg, WeightUnit.LB), 0.001)
    }
}
