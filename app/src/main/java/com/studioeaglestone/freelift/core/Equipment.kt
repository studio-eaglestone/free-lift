package com.studioeaglestone.freelift.core

import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

/** One selectable bar. The weight is stored in the profile's display unit. */
data class BarOption(
    val id: String,
    val name: String,
    val weight: Double,
)

/** Owned plates of one size. [pairsPerSide] is the limit used per side. */
data class PlateStock(
    val weight: Double,
    val pairsPerSide: Int,
)

/** Equipment available for one weight unit. Values are in that unit, never converted. */
data class EquipmentProfile(
    val unit: WeightUnit,
    val defaultBarId: String,
    val bars: List<BarOption>,
    val plates: List<PlateStock>,
    /** False while the profile still matches the typical gym setup. */
    val customized: Boolean = false,
) {
    val defaultBar: BarOption
        get() = bars.firstOrNull { it.id == defaultBarId } ?: bars.first()

    /** Plate sizes that can actually be loaded (at least one pair). */
    val availableSizeCount: Int
        get() = plates.count { it.pairsPerSide > 0 }

    val availablePairCount: Int
        get() = plates.sumOf { it.pairsPerSide }

    companion object {
        const val MAX_PAIRS_PER_SIDE = 10
        const val OLYMPIC_BAR_ID = "olympic"
        const val BAR_15_KG_ID = "bar-15"
        const val BAR_35_LB_ID = "bar-35"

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

        fun standardPlateWeights(unit: WeightUnit): List<Double> =
            if (unit == WeightUnit.KG) KG_PLATE_COUNTS.map { it.first } else LB_PLATE_COUNTS.map { it.first }

        fun standardBars(unit: WeightUnit): List<BarOption> =
            if (unit == WeightUnit.KG) {
                listOf(
                    BarOption(OLYMPIC_BAR_ID, "", 20.0),
                    BarOption(BAR_15_KG_ID, "", 15.0),
                )
            } else {
                listOf(
                    BarOption(OLYMPIC_BAR_ID, "", 45.0),
                    BarOption(BAR_35_LB_ID, "", 35.0),
                )
            }

        fun isStandardBar(id: String): Boolean =
            id == OLYMPIC_BAR_ID || id == BAR_15_KG_ID || id == BAR_35_LB_ID

        /** The default "typical gym" profile for [unit]. Counts are pairs per side. */
        fun typical(unit: WeightUnit, customized: Boolean = false): EquipmentProfile {
            val counts = if (unit == WeightUnit.KG) KG_PLATE_COUNTS else LB_PLATE_COUNTS
            return EquipmentProfile(
                unit = unit,
                defaultBarId = OLYMPIC_BAR_ID,
                bars = standardBars(unit),
                plates = counts.map { (weight, pairs) -> PlateStock(weight, pairs) },
                customized = customized,
            )
        }

        /**
         * Clamps pair counts, drops non-positive or non-finite weights, merges duplicate plate
         * sizes (keeping the larger count), guarantees at least one bar, and falls back to the
         * typical lists when nothing usable remains.
         */
        fun sanitize(profile: EquipmentProfile, unit: WeightUnit): EquipmentProfile {
            val barsSeen = mutableSetOf<String>()
            val cleanBars = mutableListOf<BarOption>()
            profile.bars.forEachIndexed { index, bar ->
                val weight = roundMilli(bar.weight)
                if (!weight.isFinite() || weight <= 0.0) return@forEachIndexed
                val id = bar.id.trim().ifBlank { "custom-bar-${toMilli(weight)}-$index" }
                if (!barsSeen.add(id)) return@forEachIndexed
                cleanBars += BarOption(
                    id = id,
                    name = bar.name.trim(),
                    weight = weight,
                )
            }
            val bars = cleanBars.ifEmpty { standardBars(unit) }
            val requestedDefault = profile.defaultBarId.trim()
            val defaultBarId = if (bars.any { it.id == requestedDefault }) requestedDefault else bars.first().id

            val plateCounts = linkedMapOf<Long, Int>()
            profile.plates.forEach { stock ->
                val weight = roundMilli(stock.weight)
                if (!weight.isFinite() || weight <= 0.0) return@forEach
                val key = toMilli(weight)
                val pairs = stock.pairsPerSide.coerceIn(0, MAX_PAIRS_PER_SIDE)
                val current = plateCounts[key]
                plateCounts[key] = if (current == null) pairs else maxOf(current, pairs)
            }
            val plates = if (plateCounts.isEmpty()) {
                typical(unit).plates
            } else {
                standardPlateWeights(unit).forEach { standard ->
                    val key = toMilli(standard)
                    if (key !in plateCounts) plateCounts[key] = 0
                }
                plateCounts.entries
                    .sortedByDescending { it.key }
                    .map { (weightMilli, pairs) ->
                        PlateStock(fromMilli(weightMilli), pairs.coerceIn(0, MAX_PAIRS_PER_SIDE))
                    }
            }

            return EquipmentProfile(
                unit = unit,
                defaultBarId = defaultBarId,
                bars = bars,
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
        put("defaultBarId", profile.defaultBarId)
        put("customized", profile.customized)
        put(
            "bars",
            JSONArray().apply {
                profile.bars.forEach { bar ->
                    put(
                        JSONObject().apply {
                            put("id", bar.id)
                            put("name", bar.name)
                            put("weight", bar.weight)
                        },
                    )
                }
            },
        )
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
        val bars = mutableListOf<BarOption>()
        obj.optJSONArray("bars")?.let { array ->
            for (index in 0 until array.length()) {
                val bar = array.optJSONObject(index) ?: continue
                val weight = bar.optDouble("weight", Double.NaN)
                if (!weight.isFinite()) continue
                bars += BarOption(
                    id = bar.optString("id", ""),
                    name = bar.optString("name", ""),
                    weight = weight,
                )
            }
        }
        val plates = mutableListOf<PlateStock>()
        obj.optJSONArray("plates")?.let { array ->
            for (index in 0 until array.length()) {
                val plate = array.optJSONObject(index) ?: continue
                val weight = plate.optDouble("weight", Double.NaN)
                if (!weight.isFinite()) continue
                plates += PlateStock(
                    weight = weight,
                    pairsPerSide = plate.optInt("pairsPerSide", 0),
                )
            }
        }
        return EquipmentProfile.sanitize(
            EquipmentProfile(
                unit = unit,
                defaultBarId = obj.optString("defaultBarId", ""),
                bars = bars,
                plates = plates,
                customized = obj.optBoolean("customized", false),
            ),
            unit,
        )
    }
}
