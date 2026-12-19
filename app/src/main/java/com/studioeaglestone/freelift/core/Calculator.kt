package com.studioeaglestone.freelift.core

data class WarmupSet(
    val weightKg: Double,
    val reps: Int,
)

object WarmupCalculator {
    private val DEFAULT_RATIOS = listOf(0.5 to 3, 0.75 to 1)
    private val DEADLIFT_RATIOS = listOf(0.7 to 2)
    private const val EPSILON = 1e-9

    /** Default warm-ups follow Liftosaur: bar x5, then 50% x3 and 75% x1 (deadlift 70% x2). */
    fun calculate(
        workingWeightKg: Double,
        unit: WeightUnit,
        exerciseId: String? = null,
    ): List<WarmupSet> {
        val bar = WeightMath.barKg(unit)
        if (workingWeightKg <= bar + EPSILON) return emptyList()

        val ratios = if (exerciseId == Exercises.Deadlift.id) DEADLIFT_RATIOS else DEFAULT_RATIOS
        val result = mutableListOf(WarmupSet(bar, 5))
        val seen = mutableSetOf(WeightMath.roundToIncrement(bar, unit))
        for ((ratio, reps) in ratios) {
            val weight = WeightMath.floorToIncrement(workingWeightKg * ratio, unit)
            if (weight <= bar + EPSILON || weight >= workingWeightKg - EPSILON) continue
            if (seen.add(WeightMath.roundToIncrement(weight, unit))) result += WarmupSet(weight, reps)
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
