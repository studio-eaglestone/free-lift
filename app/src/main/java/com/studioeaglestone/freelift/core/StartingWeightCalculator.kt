package com.studioeaglestone.freelift.core

import kotlin.math.floor

/**
 * Conservative starting-weight heuristic based on profile data and StrongLifts
 * beginner ranges. It is a suggestion, not a medical or exact strength estimate.
 */
object StartingWeightCalculator {
    data class Suggestion(
        val weightKg: Double,
        val factor: Double,
        val fromRecent10Rm: Boolean,
    )

    private data class LiftRule(
        val id: String,
        val ratio: Double,
        val minKg: Double,
        val maxKgNew: Double,
        val maxKg: Double,
        val minLb: Double,
        val maxLbNew: Double,
        val maxLb: Double,
    )

    private val RULES = listOf(
        LiftRule("squat", ratio = 0.55, minKg = 20.0, maxKgNew = 40.0, maxKg = 60.0, minLb = 45.0, maxLbNew = 95.0, maxLb = 135.0),
        LiftRule("bench", ratio = 0.45, minKg = 20.0, maxKgNew = 40.0, maxKg = 60.0, minLb = 45.0, maxLbNew = 95.0, maxLb = 135.0),
        LiftRule("row", ratio = 0.50, minKg = 30.0, maxKgNew = 40.0, maxKg = 60.0, minLb = 65.0, maxLbNew = 95.0, maxLb = 135.0),
        LiftRule("ohp", ratio = 0.35, minKg = 20.0, maxKgNew = 30.0, maxKg = 40.0, minLb = 45.0, maxLbNew = 65.0, maxLb = 95.0),
        LiftRule("deadlift", ratio = 0.75, minKg = 40.0, maxKgNew = 60.0, maxKg = 80.0, minLb = 95.0, maxLbNew = 135.0, maxLb = 185.0),
    )

    fun recommend(profile: UserProfile, unit: WeightUnit): Map<String, Suggestion> {
        val ageFactor = ageFactor(profile.age.coerceIn(14, 80))
        val sexFactor = when (profile.sex) {
            Sex.MALE -> 1.00
            Sex.FEMALE -> 0.65
            Sex.UNSPECIFIED -> 0.80
        }
        val experienceFactor = when (profile.experience) {
            Experience.NEW -> 0.55
            Experience.SOME -> 1.00
            Experience.REGULAR -> 1.35
        }
        val step = stepDisplay(unit)
        val barDisplay = WeightMath.toDisplay(WeightMath.barKg(unit), unit)

        return RULES.associate { rule ->
            val recentKg = profile.recentLiftsKg[rule.id]
            if (profile.experience == Experience.REGULAR && recentKg != null && recentKg > 0.0) {
                val rounded = roundDown(WeightMath.toDisplay(recentKg, unit), step).coerceAtLeast(barDisplay)
                rule.id to Suggestion(WeightMath.toKg(rounded, unit), factor = 0.0, fromRecent10Rm = true)
            } else {
                val factor = rule.ratio * experienceFactor * sexFactor * ageFactor
                val rawDisplay = WeightMath.toDisplay(profile.bodyWeightKg * factor, unit)
                val min = if (unit == WeightUnit.KG) rule.minKg else rule.minLb
                val max = if (profile.experience == Experience.NEW) {
                    if (unit == WeightUnit.KG) rule.maxKgNew else rule.maxLbNew
                } else {
                    if (unit == WeightUnit.KG) rule.maxKg else rule.maxLb
                }
                val rounded = roundDown(rawDisplay, step).coerceIn(min, max)
                rule.id to Suggestion(WeightMath.toKg(rounded, unit), factor = factor, fromRecent10Rm = false)
            }
        }
    }

    private fun ageFactor(age: Int): Double = when {
        age <= 17 -> 0.90
        age <= 35 -> 1.00
        age <= 49 -> 0.95
        age <= 64 -> 0.85
        else -> 0.70
    }

    private fun stepDisplay(unit: WeightUnit): Double = if (unit == WeightUnit.KG) 2.5 else 5.0

    private fun roundDown(value: Double, step: Double): Double = floor(value / step + 1e-9) * step
}
