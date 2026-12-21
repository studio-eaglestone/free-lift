package com.studioeaglestone.freelift.core

import java.text.Normalizer

/**
 * Resolves built-in exercises (all entries in [Exercises.library]) by stable ID or by a
 * display name/alias from any language pack.
 * Comparison keys use NFC normalization, lowercase, and single spaces. Stored and displayed
 * text is never rewritten. IDs take priority over names. For duplicate names, the first
 * exercise/name added wins; buildExerciseCatalog adds packs in sorted locale order.
 */
class ExerciseCatalog(namesById: Map<String, Collection<String>>) {
    private val lookup: Map<String, Exercise> = buildMap {
        for (exercise in Exercises.library) {
            put(normalizeKey(exercise.id), exercise)
        }
        for (exercise in Exercises.library) {
            namesById[exercise.id].orEmpty().forEach { name ->
                val key = normalizeKey(name)
                if (key.isNotEmpty()) putIfAbsent(key, exercise)
            }
        }
    }

    fun find(raw: String): Exercise? = lookup[normalizeKey(raw)]

    companion object {
        private val WHITESPACE = Regex("\\s+")

        fun normalizeKey(raw: String): String =
            Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
                .lowercase()
                .replace(WHITESPACE, " ")
    }
}
