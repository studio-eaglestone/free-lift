package com.studioeaglestone.freelift.core

import kotlin.math.abs

data class WarmupSet(
    val weightKg: Double,
    val reps: Int,
)

object WarmupCalculator {
    private val DEFAULT_RATIOS = listOf(0.5 to 3, 0.75 to 1)
    private val DEADLIFT_RATIOS = listOf(0.7 to 2)
    private const val EPSILON = 1e-9

    /** Default warm-ups: bar x5, then 50% x3 and 75% x1 (deadlift 70% x2). */
    fun calculate(
        workingWeightKg: Double,
        unit: WeightUnit,
        exerciseId: String? = null,
        barWeightKg: Double = WeightMath.barKg(unit),
    ): List<WarmupSet> {
        val bar = barWeightKg.takeIf { it.isFinite() && it > 0.0 } ?: WeightMath.barKg(unit)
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

enum class PlateStatus {
    EXACT,
    CLOSEST,
    BAR_ONLY,
    BELOW_BAR,
    NO_PLATES,
    ABOVE_MAX,
}

/** One loadable result, expressed in the profile's display unit. */
data class PlateLoad(
    val total: Double,
    /** Plates for one side, heaviest nearest the bar. */
    val perSide: List<Double>,
)

data class PlateResult(
    val status: PlateStatus,
    val unit: WeightUnit,
    /** Target weight in the display unit. */
    val target: Double,
    /** Selected bar weight in the display unit. */
    val bar: Double,
    val selected: PlateLoad? = null,
    val lower: PlateLoad? = null,
    val upper: PlateLoad? = null,
    val maxLoadable: Double? = null,
)

/**
 * Bounded plate solver. All inputs and outputs are in the display unit of the profile.
 * Values are converted to thousandths of the display unit so 45 lb stays 45 lb.
 */
object PlateCalculator {
    private const val EPSILON = 1e-9

    fun calculate(
        targetWeight: Double,
        unit: WeightUnit,
        profile: EquipmentProfile = EquipmentProfile.typical(unit),
    ): PlateResult {
        val safeProfile = EquipmentProfile.sanitize(profile, unit)
        val barDisplay = safeProfile.barWeight
        val barMilli = EquipmentProfile.toMilli(barDisplay)
        val targetMilli = if (targetWeight.isFinite()) EquipmentProfile.toMilli(targetWeight) else 0L

        if (targetMilli < barMilli) {
            return PlateResult(
                status = PlateStatus.BELOW_BAR,
                unit = unit,
                target = targetWeight,
                bar = barDisplay,
            )
        }
        if (targetMilli == barMilli) {
            return PlateResult(
                status = PlateStatus.BAR_ONLY,
                unit = unit,
                target = targetWeight,
                bar = barDisplay,
                selected = PlateLoad(total = barDisplay, perSide = emptyList()),
            )
        }

        val stockedPlates = safeProfile.plates
            .filter { stock -> stock.pairsPerSide > 0 && stock.weight > 0.0 }
            .sortedByDescending { stock -> stock.weight }
        if (stockedPlates.isEmpty()) {
            return PlateResult(
                status = PlateStatus.NO_PLATES,
                unit = unit,
                target = targetWeight,
                bar = barDisplay,
            )
        }

        // For every reachable per-side total keep the simplest loading:
        // fewer plates first, then heavier plates first.
        var reachable: Map<Long, List<Long>> = mapOf(0L to emptyList())
        for (stock in stockedPlates) {
            val weightMilli = EquipmentProfile.toMilli(stock.weight)
            val maxCount = stock.pairsPerSide.coerceIn(1, EquipmentProfile.MAX_PAIRS_PER_SIDE)
            val next = HashMap<Long, List<Long>>(reachable)
            for ((sum, plates) in reachable) {
                for (count in 1..maxCount) {
                    val candidateSum = sum + weightMilli * count
                    var candidate = plates
                    repeat(count) { candidate = candidate + weightMilli }
                    val existing = next[candidateSum]
                    if (existing == null || isBetterLoading(candidate, existing)) {
                        next[candidateSum] = candidate
                    }
                }
            }
            reachable = next
        }

        fun toLoad(perSideMilli: Long, plates: List<Long>): PlateLoad = PlateLoad(
            total = EquipmentProfile.fromMilli(barMilli + 2L * perSideMilli),
            perSide = plates.map { EquipmentProfile.fromMilli(it) },
        )

        val difference = targetMilli - barMilli
        if (difference >= 0L && difference % 2L == 0L) {
            val requiredPerSide = difference / 2L
            reachable[requiredPerSide]?.let { plates ->
                val exact = toLoad(requiredPerSide, plates)
                if (abs(exact.total - targetWeight) <= 1e-6 || targetMilli == barMilli + 2L * requiredPerSide) {
                    return PlateResult(
                        status = PlateStatus.EXACT,
                        unit = unit,
                        target = targetWeight,
                        bar = barDisplay,
                        selected = exact,
                    )
                }
            }
        }

        var lower: PlateLoad? = null
        var upper: PlateLoad? = null
        var lowerMilli = Long.MIN_VALUE
        var upperMilli = Long.MAX_VALUE
        var maxSideMilli = 0L
        for ((perSideMilli, plates) in reachable) {
            maxSideMilli = maxOf(maxSideMilli, perSideMilli)
            val totalMilli = barMilli + 2L * perSideMilli
            if (totalMilli < targetMilli && totalMilli > lowerMilli) {
                lowerMilli = totalMilli
                lower = toLoad(perSideMilli, plates)
            }
            if (totalMilli > targetMilli && totalMilli < upperMilli) {
                upperMilli = totalMilli
                upper = toLoad(perSideMilli, plates)
            }
        }

        val maxTotalMilli = barMilli + 2L * maxSideMilli
        if (targetMilli > maxTotalMilli) {
            val maxLoad = lower ?: toLoad(maxSideMilli, emptyList())
            return PlateResult(
                status = PlateStatus.ABOVE_MAX,
                unit = unit,
                target = targetWeight,
                bar = barDisplay,
                selected = maxLoad,
                lower = maxLoad,
                upper = null,
                maxLoadable = maxLoad.total,
            )
        }

        // Never overshoot by default: show the closest loadable weight below the target.
        // The upper candidate stays available as a selectable chip in the calculator.
        val selected = lower ?: upper
        return PlateResult(
            status = PlateStatus.CLOSEST,
            unit = unit,
            target = targetWeight,
            bar = barDisplay,
            selected = selected,
            lower = lower,
            upper = upper,
            maxLoadable = if (lower != null && upper == null) lower.total else null,
        )
    }

    /** True when [candidate] is simpler: fewer plates, then heavier plates first. */
    private fun isBetterLoading(candidate: List<Long>, current: List<Long>): Boolean {
        if (candidate.size != current.size) return candidate.size < current.size
        for (index in candidate.indices) {
            if (candidate[index] != current[index]) return candidate[index] > current[index]
        }
        return false
    }
}
