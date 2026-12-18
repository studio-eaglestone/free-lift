package com.studioeaglestone.freelift.core

import org.json.JSONArray
import org.json.JSONObject

/** Encodes and decodes workout data for storage and JSON backups. */
object AppDataCodec {

    fun encode(data: AppData): String = JSONObject().apply {
        put("nextDay", data.nextDay.code)
        put("onboardingDone", data.onboardingDone)

        data.profile?.let { profile ->
            put(
                "profile",
                JSONObject()
                    .put("age", profile.age)
                    .put("sex", profile.sex.code)
                    .put("bodyWeightKg", profile.bodyWeightKg)
                    .put("heightCm", profile.heightCm)
                    .put("experience", profile.experience.code)
                    .put("recentLiftsKg", JSONObject().apply {
                        for ((id, weightKg) in profile.recentLiftsKg) put(id, weightKg)
                    }),
            )
        }

        put("progress", JSONObject().apply {
            for ((id, progress) in data.progress) {
                put(
                    id,
                    JSONObject()
                        .put("weightKg", progress.weightKg)
                        .put("consecutiveFailures", progress.consecutiveFailures),
                )
            }
        })

        data.activeWorkout?.let { active ->
            put(
                "activeWorkout",
                JSONObject()
                    .put("programDay", active.programDay.code)
                    .put("startedAt", active.startedAt)
                    .put("completedSets", JSONObject().apply {
                        for ((id, sets) in active.completedSets) put(id, sets)
                    })
                    .put("failedExercises", JSONArray(active.failedExercises.toList())),
            )
        }

        data.cycle?.let { cycle ->
            put(
                "cycle",
                JSONObject()
                    .put("startedAt", cycle.startedAt)
                    .put("startDay", cycle.startDay.code)
                    .put("targetSessions", cycle.targetSessions)
                    .put("startWeightsKg", JSONObject().apply {
                        for ((id, weightKg) in cycle.startWeightsKg) put(id, weightKg)
                    }),
            )
        }

        put("history", JSONArray().apply {
            for (session in data.history) {
                put(
                    JSONObject()
                        .put("id", session.id)
                        .put("programDay", session.programDay.code)
                        .put("startedAt", session.startedAt)
                        .put("finishedAt", session.finishedAt)
                        .put("entries", JSONArray().apply {
                            for (entry in session.entries) {
                                put(
                                    JSONObject()
                                        .put("exerciseId", entry.exerciseId)
                                        .put("weightKg", entry.weightKg)
                                        .put("completedSets", entry.completedSets)
                                        .put("targetSets", entry.targetSets)
                                        .put("targetReps", entry.targetReps)
                                        .put("failed", entry.failed)
                                        .put("nextWeightKg", entry.nextWeightKg)
                                        .put("deloaded", entry.deloaded),
                                )
                            }
                        }),
                )
            }
        })
    }.toString()

    fun decode(json: String): AppData {
        val root = JSONObject(json)

        val progress = root.optJSONObject("progress").parseObjectMap { _, item ->
            ExerciseProgress(
                weightKg = item.optDouble("weightKg", 0.0),
                consecutiveFailures = item.optInt("consecutiveFailures", 0),
            )
        }

        val active = root.optJSONObject("activeWorkout")?.let { obj ->
            ActiveWorkout(
                programDay = ProgramDay.fromCode(obj.optString("programDay")),
                startedAt = obj.optLong("startedAt", 0L),
                completedSets = obj.optJSONObject("completedSets").parseIntMap(),
                failedExercises = obj.optJSONArray("failedExercises").toStringSet(),
            )
        }

        val history = root.optJSONArray("history").orEmptyObjects().map { session ->
            WorkoutSession(
                id = session.optLong("id", 0L),
                programDay = ProgramDay.fromCode(session.optString("programDay")),
                startedAt = session.optLong("startedAt", 0L),
                finishedAt = session.optLong("finishedAt", 0L),
                entries = session.optJSONArray("entries").orEmptyObjects().map { entry ->
                    SessionEntry(
                        exerciseId = entry.optString("exerciseId"),
                        weightKg = entry.optDouble("weightKg", 0.0),
                        completedSets = entry.optInt("completedSets", 0),
                        targetSets = entry.optInt("targetSets", 0),
                        targetReps = entry.optInt("targetReps", 0),
                        failed = entry.optBoolean("failed", false),
                        nextWeightKg = entry.optDouble("nextWeightKg", 0.0),
                        deloaded = entry.optBoolean("deloaded", false),
                    )
                },
            )
        }

        val profile = root.optJSONObject("profile")?.let { obj ->
            UserProfile(
                age = obj.optInt("age", 0),
                sex = Sex.fromCode(obj.optString("sex")),
                bodyWeightKg = obj.optDouble("bodyWeightKg", 0.0),
                heightCm = obj.optDouble("heightCm", 0.0),
                experience = Experience.fromCode(obj.optString("experience")),
                recentLiftsKg = obj.optJSONObject("recentLiftsKg").parseDoubleMap(),
            )
        }

        val cycle = root.optJSONObject("cycle")?.let { obj ->
            ProgramCycle(
                startedAt = obj.optLong("startedAt", 0L),
                startDay = ProgramDay.fromCode(obj.optString("startDay")),
                startWeightsKg = obj.optJSONObject("startWeightsKg").parseDoubleMap(),
                targetSessions = obj.optInt("targetSessions", CycleMath.TARGET_SESSIONS),
            )
        }

        return AppData(
            nextDay = ProgramDay.fromCode(root.optString("nextDay")),
            progress = progress.ifEmpty { AppData.defaultProgress() },
            activeWorkout = active,
            history = history,
            profile = profile,
            onboardingDone = root.optBoolean("onboardingDone", false),
            cycle = cycle,
        )
    }
}

private fun <T> JSONObject?.parseObjectMap(transform: (String, JSONObject) -> T): Map<String, T> {
    if (this == null) return emptyMap()
    return keys().asSequence().mapNotNull { key ->
        optJSONObject(key)?.let { key to transform(key, it) }
    }.toMap()
}

private fun JSONObject?.parseIntMap(): Map<String, Int> {
    if (this == null) return emptyMap()
    return keys().asSequence().associateWith { key -> optInt(key, 0) }
}

private fun JSONObject?.parseDoubleMap(): Map<String, Double> {
    if (this == null) return emptyMap()
    return keys().asSequence().associateWith { key -> optDouble(key, 0.0) }
}

private fun JSONArray?.orEmptyObjects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONArray?.toStringSet(): Set<String> {
    if (this == null) return emptySet()
    return (0 until length()).map { optString(it) }.filterTo(mutableSetOf()) { it.isNotEmpty() }
}
