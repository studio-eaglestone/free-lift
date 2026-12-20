package com.studioeaglestone.freelift.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class WeightUnit(val code: String) {
    KG("kg"),
    LB("lb");

    companion object {
        fun fromCode(code: String?): WeightUnit =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: KG
    }
}

/** Weight conversion and rounding. Weights are stored in kilograms. */
object WeightMath {
    private const val KG_PER_LB = 0.45359237
    private const val KG_STEP = 2.5
    private const val KG_BAR = 20.0
    private const val LB_STEP = 5.0
    private const val LB_BAR = 45.0

    fun barKg(unit: WeightUnit): Double =
        if (unit == WeightUnit.KG) KG_BAR else LB_BAR * KG_PER_LB

    fun incrementKg(unit: WeightUnit): Double =
        if (unit == WeightUnit.KG) KG_STEP else LB_STEP * KG_PER_LB

    fun toDisplay(kg: Double, unit: WeightUnit): Double =
        if (unit == WeightUnit.KG) kg else kg / KG_PER_LB

    fun toKg(display: Double, unit: WeightUnit): Double =
        if (unit == WeightUnit.KG) display else display * KG_PER_LB

    /** Rounds a weight in kg to the nearest plate step for the given unit. */
    fun roundToIncrement(kg: Double, unit: WeightUnit): Double {
        val stepKg = incrementKg(unit)
        return (kg / stepKg).roundToInt() * stepKg
    }

    /** Rounds a weight in kg down to the plate step for the given unit. */
    fun floorToIncrement(kg: Double, unit: WeightUnit): Double {
        val stepDisplay = if (unit == WeightUnit.KG) KG_STEP else LB_STEP
        val display = toDisplay(kg, unit)
        val floored = kotlin.math.floor(display / stepDisplay + 1e-9) * stepDisplay
        return toKg(floored, unit)
    }

    fun displayWeight(kg: Double, unit: WeightUnit): Double =
        toDisplay(roundToIncrement(kg, unit), unit)

    fun formatValue(kg: Double, unit: WeightUnit): String {
        val value = displayWeight(kg, unit)
        return if (abs(value - value.roundToInt()) < 1e-6) {
            value.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    fun format(kg: Double, unit: WeightUnit): String = "${formatValue(kg, unit)} ${unit.code}"

    /** Formats a raw weight value without rounding it to a plate step. */
    fun formatExactValue(kg: Double, unit: WeightUnit): String {
        val value = (toDisplay(kg, unit) * 10).roundToInt() / 10.0
        return if (abs(value - value.roundToInt()) < 1e-6) {
            value.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }

    fun formatExact(kg: Double, unit: WeightUnit): String = "${formatExactValue(kg, unit)} ${unit.code}"
}
