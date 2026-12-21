package com.studioeaglestone.freelift.core

/**
 * Recommended training cycle length for each built-in program and helper for the smallest
 * plate pair.
 *
 * Basis: planned deloads are commonly placed every 4-8 weeks for about 5-7 days (NSCA practical
 * guide, 2025; Deloading Delphi consensus, 2023; athlete survey, 2024). The classic 5/3/1
 * template uses a 4-week cycle with a light fourth week. Base 5x5 is a 12-week linear beginner
 * block, and Madcow 5x5 is a weekly-progression block commonly run for 8-12 weeks.
 */
object ProgramCycleDefaults {
    const val BASE_WEEKS = 12
    const val MADCOW_WEEKS = 8
    const val ADVANCED_WEEKS = 4

    fun recommendedWeeks(programId: String): Int? = when (programId) {
        DEFAULT_PROGRAM_ID -> BASE_WEEKS
        MADCOW_PROGRAM_ID -> MADCOW_WEEKS
        ADVANCED_PROGRAM_ID -> ADVANCED_WEEKS
        else -> null
    }

    /**
     * Default increase for the "higher than cycle start" option: twice the smallest owned plate
     * size, in kilograms. Falls back to two unit increments when no plate is available.
     */
    fun defaultIncreaseKg(profile: EquipmentProfile, unit: WeightUnit): Double {
        val smallest = profile.plates
            .filter { it.pairsPerSide > 0 && it.weight > 0.0 }
            .minOfOrNull { it.weight }
        val display = smallest?.times(2.0) ?: WeightMath.incrementKg(unit).times(2.0)
        return WeightMath.toKg(display, unit)
    }
}
