package com.studioeaglestone.freelift.core

import kotlin.math.min

/** Where a stored 1RM value came from. Saved as the exact code in the database. */
enum class OneRepMaxSource(val code: String) {
    /** Calculated from the last workout record. */
    ESTIMATE("estimate"),
    /** Entered by the user. */
    USER_INPUT("user_input");

    companion object {
        fun fromCode(code: String?): OneRepMaxSource =
            entries.firstOrNull { it.code == code } ?: ESTIMATE
    }
}

data class OneRepMaxRecord(
    val exerciseId: String,
    val weightKg: Double,
    val source: OneRepMaxSource,
    val updatedAt: Long = 0L,
)

/**
 * One-rep max records for the four main lifts.
 *
 * The automatic value is estimated from the best successful working set of the last workout:
 * Epley, weight x (1 + reps / 30), with reps capped at 10. The user can turn automatic saving off
 * and enter a current 1RM directly; those records carry [OneRepMaxSource.USER_INPUT].
 */
object OneRepMaxCalculator {
    const val MAX_REPS = 10
    val LIFTS = listOf("squat", "bench", "deadlift", "ohp")

    fun estimateKg(weightKg: Double, reps: Int): Double =
        HistoryStats.estimateOneRepMax(weightKg, min(reps, MAX_REPS))

    /**
     * Returns records from the best successful weighted entry of [session] for each lift in it.
     * Exercises missing from the session, or without a successful weighted entry, keep their old
     * record. Failed entries are not used.
     */
    fun recordsFromSession(
        session: WorkoutSession,
        previous: Map<String, OneRepMaxRecord>,
        now: Long,
    ): Map<String, OneRepMaxRecord> {
        val result = previous.toMutableMap()
        val best = mutableMapOf<String, Pair<Double, Double>>()
        for (entry in session.entries) {
            if (entry.exerciseType != ExerciseType.WEIGHT_REPS) continue
            if (entry.weightKg <= 0.0 || !HistoryStats.isSuccess(entry)) continue
            val reps = HistoryStats.bestReps(entry)
            if (reps <= 0) continue
            val estimate = estimateKg(entry.weightKg, reps)
            val current = best[entry.exerciseId]
            if (current == null || estimate > current.second) {
                best[entry.exerciseId] = entry.weightKg to estimate
            }
        }
        for ((exerciseId, pair) in best) {
            result[exerciseId] = OneRepMaxRecord(
                exerciseId = exerciseId,
                weightKg = pair.second,
                source = OneRepMaxSource.ESTIMATE,
                updatedAt = now,
            )
        }
        return result
    }

    /** Adds automatic estimate records from the newest history session. */
    fun withAutoRecords(data: AppData, session: WorkoutSession, now: Long): AppData {
        val records = recordsFromSession(session, data.oneRepMaxes, now)
        return if (records == data.oneRepMaxes) data else data.copy(oneRepMaxes = records)
    }

    /** Saves user-entered 1RM values (kg) for the main lifts. Non-positive values are ignored. */
    fun withManualRecords(
        data: AppData,
        valuesKg: Map<String, Double>,
        now: Long,
    ): AppData {
        val records = data.oneRepMaxes.toMutableMap()
        for ((exerciseId, value) in valuesKg) {
            if (exerciseId !in LIFTS) continue
            if (!value.isFinite() || value <= 0.0) continue
            records[exerciseId] = OneRepMaxRecord(
                exerciseId = exerciseId,
                weightKg = value,
                source = OneRepMaxSource.USER_INPUT,
                updatedAt = now,
            )
        }
        return data.copy(oneRepMaxes = records)
    }
}
