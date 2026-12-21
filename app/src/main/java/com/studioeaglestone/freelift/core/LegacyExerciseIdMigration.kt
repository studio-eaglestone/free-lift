package com.studioeaglestone.freelift.core

/**
 * Moves saved data from the old custom-slug IDs of accessory exercises to their new
 * built-in library IDs. Older custom programs and templates stored names such as
 * "Dumbbell Bench Press" as `custom-dumbbell-bench-press`; those exercises are now
 * built-in with IDs like `db-bench`. Running this once on decoded data keeps weights,
 * goals, increments, cycle weights, active sets, and history attached to the exercise.
 */
object LegacyExerciseIdMigration {
    private val LEGACY_IDS: Map<String, String> = mapOf(
        "custom-sit-up" to "sit-up",
        "custom-dip" to "dip",
        "custom-plank" to "plank",
        "custom-incline-bench-press" to "incline-bench",
        "custom-pull-up" to "pull-up",
        "custom-dumbbell-bench-press" to "db-bench",
        "custom-dumbbell-row" to "db-row",
        "custom-skullcrusher" to "skullcrusher",
        "custom-barbell-curl" to "barbell-curl",
        "custom-calf-raise" to "calf-raise",
        "custom-pallof-press" to "pallof-press",
        "custom-power-clean" to "power-clean",
        "custom-dumbbell-shoulder-press" to "db-shoulder-press",
        "custom-incline-dumbbell-press" to "incline-db-press",
        "custom-lateral-raise" to "lateral-raise",
        "custom-triceps-pushdown" to "triceps-pushdown",
        "custom-lat-pulldown" to "lat-pulldown",
        "custom-face-pull" to "face-pull",
        "custom-dumbbell-curl" to "db-curl",
        "custom-romanian-deadlift" to "romanian-deadlift",
        "custom-leg-press" to "leg-press",
        "custom-leg-curl" to "leg-curl",
        "custom-leg-extension" to "leg-extension",
    )

    fun migrate(data: AppData): AppData {
        if (!hasLegacyIds(data)) return data
        val active = data.activeWorkout?.let { workout ->
            workout.copy(
                completedSets = renameKeys(workout.completedSets),
                failedExercises = workout.failedExercises.map { rename(it) }.toSet(),
                completedWarmupSets = renameKeys(workout.completedWarmupSets),
                completedReps = renameKeys(workout.completedReps),
                extraSets = renameKeys(workout.extraSets),
            )
        }
        return data.copy(
            progress = renameKeys(data.progress),
            activeWorkout = active,
            history = data.history.map { session ->
                session.copy(
                    entries = session.entries.map { entry ->
                        val newId = LEGACY_IDS[entry.exerciseId] ?: return@map entry
                        entry.copy(
                            exerciseId = newId,
                            exerciseNameKey = entry.exerciseNameKey ?: "exercise.$newId",
                        )
                    },
                )
            },
            cycle = data.cycle?.let { cycle ->
                cycle.copy(startWeightsKg = renameKeys(cycle.startWeightsKg))
            },
            goalWeightsKg = renameKeys(data.goalWeightsKg),
            incrementOverridesKg = renameKeys(data.incrementOverridesKg),
            deloadBlock = data.deloadBlock?.let { block ->
                block.copy(
                    baseWeightsKg = renameKeys(block.baseWeightsKg),
                    startWeightsKg = renameKeys(block.startWeightsKg),
                )
            },
        )
    }

    private fun rename(key: String): String = LEGACY_IDS[key] ?: key

    private fun <V> renameKeys(source: Map<String, V>): Map<String, V> {
        if (source.keys.none { it in LEGACY_IDS }) return source
        val result = linkedMapOf<String, V>()
        for ((key, value) in source) {
            if (key !in LEGACY_IDS) result[key] = value
        }
        for ((key, value) in source) {
            val newKey = LEGACY_IDS[key] ?: continue
            if (newKey !in source) result[newKey] = value
        }
        return result
    }

    private fun hasLegacyIds(data: AppData): Boolean {
        fun anyKeys(map: Map<String, *>) = map.keys.any { it in LEGACY_IDS }
        if (anyKeys(data.progress)) return true
        if (anyKeys(data.goalWeightsKg)) return true
        if (anyKeys(data.incrementOverridesKg)) return true
        if (data.cycle?.startWeightsKg?.let(::anyKeys) == true) return true
        if (data.deloadBlock?.baseWeightsKg?.let(::anyKeys) == true) return true
        if (data.deloadBlock?.startWeightsKg?.let(::anyKeys) == true) return true
        val active = data.activeWorkout
        if (active != null) {
            if (anyKeys(active.completedSets) || anyKeys(active.completedWarmupSets) ||
                anyKeys(active.completedReps) || anyKeys(active.extraSets) ||
                active.failedExercises.any { it in LEGACY_IDS }
            ) {
                return true
            }
        }
        return data.history.any { session -> session.entries.any { it.exerciseId in LEGACY_IDS } }
    }
}
