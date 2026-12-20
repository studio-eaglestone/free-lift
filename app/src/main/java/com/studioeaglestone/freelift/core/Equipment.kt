package com.studioeaglestone.freelift.core

import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

/** Owned plates of one size. [pairsPerSide] is the limit used per side. */
data class PlateStock(
    val weight: Double,
    val pairsPerSide: Int,
)

/** Equipment available for one weight unit. Values are in that unit, never converted. */
data class EquipmentProfile(
    val unit: WeightUnit,
    val barWeight: Double,
    val plates: List<PlateStock>,
    /** False while the profile still matches the typical gym setup. */
    val customized: Boolean = false,
) {
    /** Plate sizes that can actually be loaded (at least one pair). */
    val availableSizeCount: Int
        get() = plates.count { it.pairsPerSide > 0 }

    val availablePairCount: Int
        get() = plates.sumOf { it.pairsPerSide }

    companion object {
        const val MAX_PAIRS_PER_SIDE = 10

        private val KG_PLATE_COUNTS = listOf(
            25.0 to 2,
            20.0 to 2,
            15.0 to 1,
            10.0 to 2,
            5.0 to 1,
            2.5 to 1,
            1.25 to 1,
        )
        private val LB_PLATE_COUNTS = listOf(
            45.0 to 2,
            35.0 to 1,
            25.0 to 2,
            10.0 to 2,
            5.0 to 1,
            2.5 to 1,
        )

        fun typicalBarWeight(unit: WeightUnit): Double =
            if (unit == WeightUnit.KG) 20.0 else 45.0

        fun standardPlateWeights(unit: WeightUnit): List<Double> =
            if (unit == WeightUnit.KG) KG_PLATE_COUNTS.map { it.first } else LB_PLATE_COUNTS.map { it.first }

        /** The default "typical gym" profile for [unit]. Counts are pairs per side. */
        fun typical(unit: WeightUnit, customized: Boolean = false): EquipmentProfile {
            val counts = if (unit == WeightUnit.KG) KG_PLATE_COUNTS else LB_PLATE_COUNTS
            return EquipmentProfile(
                unit = unit,
                barWeight = typicalBarWeight(unit),
                plates = counts.map { (weight, pairs) -> PlateStock(weight, pairs) },
                customized = customized,
            )
        }

        /**
         * Clamps pair counts, drops non-positive or non-finite weights, and merges duplicate
         * plate sizes (keeping the larger count). An empty plate list stays empty so the user
         * can delete every size; a non-positive bar weight falls back to the typical bar.
         */
        fun sanitize(profile: EquipmentProfile, unit: WeightUnit): EquipmentProfile {
            val rawBar = roundMilli(profile.barWeight)
            val barWeight = if (rawBar.isFinite() && rawBar > 0.0) rawBar else typicalBarWeight(unit)

            val plateCounts = linkedMapOf<Long, Int>()
            profile.plates.forEach { stock ->
                val weight = roundMilli(stock.weight)
                if (!weight.isFinite() || weight <= 0.0) return@forEach
                val key = toMilli(weight)
                val pairs = stock.pairsPerSide.coerceIn(0, MAX_PAIRS_PER_SIDE)
                val current = plateCounts[key]
                plateCounts[key] = if (current == null) pairs else maxOf(current, pairs)
            }
            val plates = plateCounts.entries
                .sortedByDescending { it.key }
                .map { (weightMilli, pairs) ->
                    PlateStock(fromMilli(weightMilli), pairs.coerceIn(0, MAX_PAIRS_PER_SIDE))
                }

            return EquipmentProfile(
                unit = unit,
                barWeight = barWeight,
                plates = plates,
                customized = profile.customized,
            )
        }

        internal fun toMilli(displayWeight: Double): Long = (displayWeight * 1000.0).roundToLong()

        internal fun fromMilli(milli: Long): Double = milli / 1000.0

        internal fun roundMilli(displayWeight: Double): Double =
            if (displayWeight.isFinite()) fromMilli(toMilli(displayWeight)) else displayWeight
    }
}

/** JSON storage for equipment profiles, shared by settings and backups. */
object EquipmentCodec {

    fun encode(profile: EquipmentProfile, unit: WeightUnit = profile.unit): String =
        toJson(profile).toString()

    fun toJson(profile: EquipmentProfile): JSONObject = JSONObject().apply {
        put("barWeight", profile.barWeight)
        put("customized", profile.customized)
        put(
            "plates",
            JSONArray().apply {
                profile.plates.forEach { stock ->
                    put(
                        JSONObject().apply {
                            put("weight", stock.weight)
                            put("pairsPerSide", stock.pairsPerSide)
                        },
                    )
                }
            },
        )
    }

    fun decode(text: String?, unit: WeightUnit): EquipmentProfile =
        runCatching { fromJson(JSONObject(text ?: ""), unit) }.getOrNull()
            ?: EquipmentProfile.typical(unit)

    fun fromJson(obj: JSONObject, unit: WeightUnit): EquipmentProfile {
        val hasBarWeight = obj.has("barWeight")
        val legacyBarWeight = if (hasBarWeight) null else legacyBarWeight(obj)
        val rawBarWeight = when {
            hasBarWeight -> obj.optDouble("barWeight", Double.NaN)
            legacyBarWeight != null -> legacyBarWeight
            else -> Double.NaN
        }

        val platesArray = obj.optJSONArray("plates")
        val plates = mutableListOf<PlateStock>()
        if (platesArray != null) {
            for (index in 0 until platesArray.length()) {
                val plate = platesArray.optJSONObject(index) ?: continue
                val weight = plate.optDouble("weight", Double.NaN)
                if (!weight.isFinite()) continue
                plates += PlateStock(
                    weight = weight,
                    pairsPerSide = plate.optInt("pairsPerSide", 0),
                )
            }
        }

        // Legacy backups used bars/defaultBarId and always seeded the standard plate sizes.
        // Import a usable legacy profile, but fall back to typical defaults when it has no
        // usable bar or plate data. New-format profiles may intentionally have no plates.
        if (!hasBarWeight && (legacyBarWeight == null || platesArray == null || platesArray.length() == 0)) {
            return EquipmentProfile.typical(unit)
        }

        return EquipmentProfile.sanitize(
            EquipmentProfile(
                unit = unit,
                barWeight = rawBarWeight,
                plates = plates,
                customized = obj.optBoolean("customized", false),
            ),
            unit,
        )
    }

    private fun legacyBarWeight(obj: JSONObject): Double? {
        val bars = obj.optJSONArray("bars") ?: return null
        val defaultBarId = obj.optString("defaultBarId", "")
        var firstValid: Double? = null
        var defaultWeight: Double? = null
        for (index in 0 until bars.length()) {
            val bar = bars.optJSONObject(index) ?: continue
            val weight = bar.optDouble("weight", Double.NaN)
            if (!weight.isFinite() || weight <= 0.0) continue
            if (firstValid == null) firstValid = weight
            if (bar.optString("id", "") == defaultBarId) defaultWeight = weight
        }
        return defaultWeight ?: firstValid
    }
}
