package com.studioeaglestone.freelift.core

/** Rule types supported by the content-driven achievement list. */
enum class AchievementMetric(val code: String) {
    SESSIONS("sessions"),
    STREAK_WEEKS("streak_weeks"),
    VOLUME_KG("volume_kg"),
    BIG3_TOTAL_KG("big3_total_kg"),
    GOAL_REACHED("goal_reached"),
    REACTIVE_DELOAD("reactive_deload"),
    PLANNED_DELOAD("planned_deload"),
    STAGE_RANK("stage_rank"),
    ;

    companion object {
        fun fromCode(code: String): AchievementMetric? =
            entries.firstOrNull { it.code == code }
    }
}

/** One achievement definition from the content catalogue. Text is localized by locale tag. */
data class AchievementDefinition(
    val id: String,
    val metric: AchievementMetric,
    val target: Int,
    val title: Map<String, String>,
    val description: Map<String, String>,
) {
    fun title(locale: String): String = localizedContentText(this.title, locale)
    fun description(locale: String): String = localizedContentText(this.description, locale)
}

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progress: Int,
    val target: Int,
)

fun localizedContentText(texts: Map<String, String>, locale: String): String {
    val key = LocaleTags.matchLocale(locale, texts.keys) ?: LocaleTags.FALLBACK
    return texts[key] ?: texts[LocaleTags.FALLBACK] ?: texts.values.firstOrNull().orEmpty()
}

object AchievementRules {
    fun evaluate(
        data: AppData,
        now: Long,
        definitions: List<AchievementDefinition>,
        locale: String,
    ): List<Achievement> {
        val metrics = Metrics(data)
        return definitions.map { definition ->
            val value = when (definition.metric) {
                AchievementMetric.SESSIONS -> data.history.size
                AchievementMetric.STREAK_WEEKS -> HistoryStats.weeklyStreak(data, now)
                AchievementMetric.VOLUME_KG ->
                    data.history.sumOf { session -> session.entries.sumOf { HistoryStats.entryVolumeKg(it) } }
                        .toLong().coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                AchievementMetric.BIG3_TOTAL_KG -> metrics.bestBig3Kg
                AchievementMetric.GOAL_REACHED -> if (metrics.goalReached) 1 else 0
                AchievementMetric.REACTIVE_DELOAD -> if (metrics.reactiveDeload) 1 else 0
                AchievementMetric.PLANNED_DELOAD -> if (metrics.plannedDeload) 1 else 0
                AchievementMetric.STAGE_RANK -> data.highestStage.rank
            }
            Achievement(
                id = definition.id,
                title = definition.title(locale),
                description = definition.description(locale),
                unlocked = value >= definition.target,
                progress = value.coerceAtMost(definition.target),
                target = definition.target,
            )
        }
    }

    fun unlockedIds(
        data: AppData,
        now: Long,
        definitions: List<AchievementDefinition>,
    ): Set<String> = evaluate(data, now, definitions, LocaleTags.FALLBACK)
        .filter { it.unlocked }
        .map { it.id }
        .toSet()

    private class Metrics(data: AppData) {
        val goalReached: Boolean = data.goalWeightsKg.any { (id, target) ->
            target > 0.0 && HistoryStats.currentWeightKg(data, id) >= target
        }
        val reactiveDeload: Boolean = data.history.any { session -> session.entries.any { it.deloaded } }
        val plannedDeload: Boolean = data.history.any { it.recoveryWeek }
        val bestBig3Kg: Int = bestBig3WeightKg(data).toInt()
    }

    private fun bestBig3WeightKg(data: AppData): Double {
        val best = mutableMapOf<String, Double>()
        for (session in data.history) {
            for (entry in session.entries) {
                if (entry.exerciseId !in BIG3_IDS) continue
                if (entry.exerciseType != ExerciseType.WEIGHT_REPS) continue
                if (!HistoryStats.isSuccess(entry) || entry.weightKg <= 0.0) continue
                val current = best[entry.exerciseId] ?: 0.0
                if (entry.weightKg > current) best[entry.exerciseId] = entry.weightKg
            }
        }
        return best.values.sum()
    }

    private val BIG3_IDS = listOf("squat", "bench", "deadlift")
}
