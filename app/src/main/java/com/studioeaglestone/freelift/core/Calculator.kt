package com.studioeaglestone.freelift.core

data class WarmupSet(
    val weightKg: Double,
    val reps: Int,
)

object WarmupCalculator {
    private val WARMUP_RATIOS = listOf(0.4 to 5, 0.6 to 3, 0.8 to 2)

    fun calculate(workingWeightKg: Double, unit: WeightUnit): List<WarmupSet> {
        val bar = WeightMath.barKg(unit)
        if (workingWeightKg <= bar) return emptyList()

        val result = mutableListOf(WarmupSet(bar, 5), WarmupSet(bar, 5))
        val seen = mutableSetOf(bar)
        for ((ratio, reps) in WARMUP_RATIOS) {
            val weight = WeightMath.roundToIncrement(workingWeightKg * ratio, unit)
            if (weight <= bar || weight >= workingWeightKg) continue
            if (seen.add(weight)) result += WarmupSet(weight, reps)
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
    private const val EPSILON = 1e-9

    fun calculate(totalWeightKg: Double, unit: WeightUnit): PlateResult {
        val barKg = WeightMath.barKg(unit)
        val totalDisplay = WeightMath.toDisplay(totalWeightKg, unit)
        val barDisplay = WeightMath.toDisplay(barKg, unit)

        if (totalDisplay < barDisplay - EPSILON) {
            return PlateResult(barKg, emptyList(), totalWeightKg)
        }

        var perSide = (totalDisplay - barDisplay) / 2.0
        val used = mutableListOf<Double>()
        val plates = if (unit == WeightUnit.KG) KG_PLATES else LB_PLATES
        for (plate in plates) {
            while (perSide + EPSILON >= plate) {
                used += plate
                perSide -= plate
            }
        }

        return PlateResult(
            barKg = barKg,
            perSideKg = used.map { WeightMath.toKg(it, unit) },
            leftoverKg = WeightMath.toKg(perSide * 2.0, unit),
        )
    }
}
