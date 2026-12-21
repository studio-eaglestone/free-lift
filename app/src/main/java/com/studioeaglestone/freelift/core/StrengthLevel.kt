package com.studioeaglestone.freelift.core

import kotlin.math.roundToInt

/** Strength level shown to the user. Separate from the roadmap training stage. */
enum class LevelRank(val order: Int) {
    BEGINNER(1),
    INTERMEDIATE(2),
    ADVANCED(3),
    ;

    fun next(): LevelRank? = entries.firstOrNull { it.order == order + 1 }

    companion object {
        fun fromCode(code: String?): LevelRank? =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) }

        fun highest(first: LevelRank?, second: LevelRank?): LevelRank? = when {
            first == null -> second
            second == null -> first
            first.order >= second.order -> first
            else -> second
        }
    }
}

/** Best successful set for one lift. */
data class LiftEvidence(
    val weightKg: Double,
    val reps: Int,
)

data class LiftLevel(
    val exerciseId: String,
    val e1rmKg: Double,
    val bestWeightKg: Double,
    val bestReps: Int,
    /** Current working weight as a percent of the estimated 1RM, or null when unknown. */
    val intensityPercent: Int?,
    /** Progress (0..1) toward the next rank for this lift. */
    val progress: Float,
    val kgToNext: Double?,
    val recorded: Boolean,
)

data class StrengthLevel(
    val rank: LevelRank,
    /** Progress (0..1) toward [nextRank], or 1 when at the top rank. */
    val progress: Float,
    val nextRank: LevelRank?,
    val lifts: List<LiftLevel>,
    val recordedLifts: Int,
    val provisional: Boolean,
    val highestRank: LevelRank,
    val insufficient: Boolean,
    val minor: Boolean,
)

/**
 * Bodyweight-relative strength level. The comparison standard is based on public
 * strength tables (ExRx 18-39 values rounded) and is adjusted only for sex and age.
 * It is an estimate, not a medical or coaching verdict.
 */
object LevelCalculator {
    val LIFTS = listOf("squat", "bench", "deadlift", "ohp")

    /** Intermediate threshold as a multiple of bodyweight (male, age 18-39). */
    private val MID = mapOf(
        "squat" to 1.50,
        "bench" to 1.10,
        "deadlift" to 1.75,
        "ohp" to 0.70,
    )

    /** Advanced threshold as a multiple of bodyweight (male, age 18-39). */
    private val ADV = mapOf(
        "squat" to 2.00,
        "bench" to 1.40,
        "deadlift" to 2.40,
        "ohp" to 0.90,
    )

    const val MAX_REPS_FOR_ESTIMATE = 10

    fun sexFactor(sex: Sex): Double = when (sex) {
        Sex.MALE -> 1.00
        Sex.FEMALE -> 0.60
        Sex.UNSPECIFIED -> 0.80
    }

    fun ageFactor(age: Int): Double = when {
        age <= 17 -> 0.80
        age <= 39 -> 1.00
        age <= 49 -> 0.90
        age <= 59 -> 0.80
        age <= 69 -> 0.70
        else -> 0.60
    }

    fun evaluate(
        profile: UserProfile?,
        currentWeightsKg: Map<String, Double>,
        evidence: Map<String, LiftEvidence>,
        highestRank: LevelRank? = null,
    ): StrengthLevel {
        if (profile == null || profile.bodyWeightKg <= 0.0 || profile.age <= 0) {
            return StrengthLevel(
                rank = LevelRank.BEGINNER,
                progress = 0f,
                nextRank = LevelRank.INTERMEDIATE,
                lifts = emptyList(),
                recordedLifts = 0,
                provisional = true,
                highestRank = highestRank ?: LevelRank.BEGINNER,
                insufficient = true,
                minor = false,
            )
        }
        val bodyWeight = profile.bodyWeightKg
        val modifier = sexFactor(profile.sex) * ageFactor(profile.age)
        val rows = mutableListOf<Pair<String, Double>>()
        var recordedLifts = 0
        for (id in LIFTS) {
            val mid = (MID.getValue(id) * modifier * bodyWeight).coerceAtLeast(0.0)
            val adv = (ADV.getValue(id) * modifier * bodyWeight).coerceAtLeast(0.0)
            val recorded = evidence[id]?.takeIf { it.weightKg > 0.0 && it.reps > 0 }
            val current = currentWeightsKg[id]?.takeIf { it > 0.0 }
            val e1rm: Double
            if (recorded != null) {
                e1rm = HistoryStats.estimateOneRepMax(
                    recorded.weightKg,
                    recorded.reps.coerceAtMost(MAX_REPS_FOR_ESTIMATE),
                )
                recordedLifts += 1
            } else if (current != null) {
                e1rm = current
            } else {
                continue
            }
            if (mid > 0.0) rows += id to (e1rm / mid)
            if (adv > 0.0) rows += id to (e1rm / adv)
        }
        // rows has two entries per evaluated lift: index order is id/mid, id/adv.
        val evaluated = mutableListOf<String>()
        var sumMid = 0.0
        var sumAdv = 0.0
        for ((index, pair) in rows.withIndex()) {
            if (index % 2 == 0) {
                evaluated += pair.first
                sumMid += pair.second
            } else {
                sumAdv += pair.second
            }
        }
        if (evaluated.size < 2) {
            return StrengthLevel(
                rank = LevelRank.BEGINNER,
                progress = 0f,
                nextRank = LevelRank.INTERMEDIATE,
                lifts = emptyList(),
                recordedLifts = recordedLifts,
                provisional = recordedLifts == 0,
                highestRank = highestRank ?: LevelRank.BEGINNER,
                insufficient = true,
                minor = profile.age < 18,
            )
        }
        val meanMid = sumMid / evaluated.size
        val meanAdv = sumAdv / evaluated.size
        val rank = when {
            meanMid < 1.0 -> LevelRank.BEGINNER
            meanAdv < 1.0 -> LevelRank.INTERMEDIATE
            else -> LevelRank.ADVANCED
        }
        val next = rank.next()
        val progress = when (rank) {
            LevelRank.BEGINNER -> meanMid
            LevelRank.INTERMEDIATE -> meanAdv
            LevelRank.ADVANCED -> 1.0
        }.coerceIn(0.0, 1.0).toFloat()
        val liftRows = evaluated.map { id ->
            val midKg = MID.getValue(id) * modifier * bodyWeight
            val advKg = ADV.getValue(id) * modifier * bodyWeight
            val recorded = evidence[id]?.takeIf { it.weightKg > 0.0 && it.reps > 0 }
            val current = currentWeightsKg[id]?.takeIf { it > 0.0 }
            val e1rm = if (recorded != null) {
                HistoryStats.estimateOneRepMax(
                    recorded.weightKg,
                    recorded.reps.coerceAtMost(MAX_REPS_FOR_ESTIMATE),
                )
            } else {
                current ?: 0.0
            }
            val targetKg = when (rank) {
                LevelRank.BEGINNER -> midKg
                LevelRank.INTERMEDIATE -> advKg
                LevelRank.ADVANCED -> advKg
            }
            val rowProgress = when (rank) {
                LevelRank.BEGINNER -> e1rm / midKg
                LevelRank.INTERMEDIATE -> e1rm / advKg
                LevelRank.ADVANCED -> 1.0
            }.coerceIn(0.0, 1.0).toFloat()
            LiftLevel(
                exerciseId = id,
                e1rmKg = e1rm,
                bestWeightKg = recorded?.weightKg ?: 0.0,
                bestReps = recorded?.reps ?: 0,
                intensityPercent = if (current != null && e1rm > 0.0) {
                    (current / e1rm * 100.0).roundToInt()
                } else {
                    null
                },
                progress = rowProgress,
                kgToNext = if (next != null) (targetKg - e1rm).coerceAtLeast(0.0) else null,
                recorded = recorded != null,
            )
        }
        return StrengthLevel(
            rank = rank,
            progress = progress,
            nextRank = next,
            lifts = liftRows,
            recordedLifts = recordedLifts,
            provisional = recordedLifts == 0,
            highestRank = LevelRank.highest(highestRank, rank) ?: rank,
            insufficient = false,
            minor = profile.age < 18,
        )
    }
}
