package com.studioeaglestone.freelift.core

data class WarmupSet(
    val weightKg: Double,
    val reps: Int,
)

object WarmupCalculator {
    fun calculate(workingWeightKg: Double, unit: WeightUnit): List<WarmupSet> {
        val bar = WeightMath.barKg(unit)
        if (workingWeightKg <= bar) return emptyList()

        val candidates = listOf(
            bar to 5,
            bar to 5,
            workingWeightKg * 0.4 to 5,
            workingWeightKg * 0.6 to 3,
            workingWeightKg * 0.8 to 2,
        )

        val result = mutableListOf<WarmupSet>()
        var barCount = 0
        val seenAboveBar = mutableSetOf<Double>()

        for ((rawKg, reps) in candidates) {
            val rounded = WeightMath.roundToIncrement(rawKg, unit)
            if (rounded < bar - 1e-6 || rounded >= workingWeightKg - 1e-6) continue
            if (rounded == bar) {
                if (barCount < 2) {
                    result += WarmupSet(rounded, reps)
                    barCount++
                }
            } else if (seenAboveBar.add(rounded)) {
                result += WarmupSet(rounded, reps)
            }
        }
        return result
    }
}

data class PlateResult(
    val barKg: Double,
    val perSideKg: List<Double>,
    val leftoverKg: Double,
)

object PlateCalculator {
    private val KG_PLATES = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    private val LB_PLATES = listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)
    private const val EPSILON = 1e-6

    fun calculate(totalWeightKg: Double, unit: WeightUnit): PlateResult {
        val barKg = WeightMath.barKg(unit)
        val totalDisplay = WeightMath.toDisplay(totalWeightKg, unit)
        val barDisplay = WeightMath.toDisplay(barKg, unit)

        if (totalDisplay < barDisplay - EPSILON) {
            return PlateResult(barKg, emptyList(), totalWeightKg)
        }

        var perSide = (totalDisplay - barDisplay) / 2.0
        val plates = if (unit == WeightUnit.KG) KG_PLATES else LB_PLATES
        val used = mutableListOf<Double>()

        for (plate in plates) {
            while (perSide + 1e-9 >= plate) {
                used += plate
                perSide -= plate
            }
        }

        val leftoverDisplay = perSide * 2.0
        return PlateResult(
            barKg = barKg,
            perSideKg = used.map { WeightMath.toKg(it, unit) },
            leftoverKg = WeightMath.toKg(leftoverDisplay, unit),
        )
    }
}
