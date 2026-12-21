package com.studioeaglestone.freelift.core

import org.json.JSONArray
import org.json.JSONObject

/** Encodes and decodes workout data for storage and JSON backups. */
object AppDataCodec {

    fun encode(data: AppData): String = JSONObject().apply {
        put("nextDayIndex", data.nextDayIndex)
        put("activeProgramId", data.activeProgramId)
        put("onboardingDone", data.onboardingDone)
        put("roadmapStage", data.roadmapStage.name)
        put("highestStage", data.highestStage.name)
        data.highestLevel?.let { put("highestLevel", it.name) }

        put("customPrograms", JSONObject().apply {
            for ((id, text) in data.customPrograms) put(id, text)
        })
        put("customProgramOrigins", JSONObject().apply {
            for ((id, origin) in data.customProgramOrigins) put(id, origin)
        })
        put("seenAchievements", JSONArray(data.seenAchievements.toList()))
        put("goalWeightsKg", JSONObject().apply {
            for ((id, weightKg) in data.goalWeightsKg) put(id, weightKg)
        })
        put("incrementOverridesKg", JSONObject().apply {
            for ((id, incrementKg) in data.incrementOverridesKg) put(id, incrementKg)
        })
        put("oneRepMaxes", JSONObject().apply {
            for ((id, record) in data.oneRepMaxes) {
                put(
                    id,
                    JSONObject()
                        .put("weightKg", record.weightKg)
                        .put("source", record.source.code)
                        .put("updatedAt", record.updatedAt),
                )
            }
        })

        put(
            "schedule",
            JSONObject()
                .put("mode", data.schedule.mode.code)
                .put("weekdays", JSONArray(data.schedule.normalizedWeekdays.sorted()))
                .put("intervalDays", data.schedule.normalizedIntervalDays),
        )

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
                        .put("consecutiveFailures", progress.consecutiveFailures)
                        .apply { progress.targetValue?.let { put("targetValue", it) } },
                )
            }
        })

        data.activeWorkout?.let { active ->
            put(
                "activeWorkout",
                JSONObject()
                    .put("dayIndex", active.dayIndex)
                    .put("startedAt", active.startedAt)
                    .put("completedSets", JSONObject().apply {
                        for ((id, sets) in active.completedSets) put(id, sets)
                    })
                    .put("failedExercises", JSONArray(active.failedExercises.toList()))
                    .put("completedWarmupSets", JSONObject().apply {
                        for ((id, sets) in active.completedWarmupSets) put(id, sets)
                    })
                    .put("completedReps", JSONObject().apply {
                        for ((id, reps) in active.completedReps) put(id, JSONArray(reps))
                    })
                    .put("extraSets", JSONObject().apply {
                        for ((id, count) in active.extraSets) put(id, count)
                    }),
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

        data.deloadBlock?.let { block ->
            put(
                "deloadBlock",
                JSONObject()
                    .put("blockNumber", block.blockNumber)
                    .put("phase", block.phase.code)
                    .put("startedAt", block.startedAt)
                    .put("completedTrainingSessions", block.completedTrainingSessions)
                    .put("completedDeloadSessions", block.completedDeloadSessions)
                    .put("early", block.early)
                    .put("baseWeightsKg", JSONObject().apply {
                        for ((id, weightKg) in block.baseWeightsKg) put(id, weightKg)
                    })
                    .put("startWeightsKg", JSONObject().apply {
                        for ((id, weightKg) in block.startWeightsKg) put(id, weightKg)
                    }),
            )
        }

        put("history", JSONArray().apply {
            for (session in data.history) {
                put(
                    JSONObject()
                        .put("id", session.id)
                        .put("dayIndex", session.dayIndex)
                        .put("dayTitle", session.dayTitle)
                        .put("startedAt", session.startedAt)
                        .put("finishedAt", session.finishedAt)
                        .put("recoveryWeek", session.recoveryWeek)
                        .put("entries", JSONArray().apply {
                            for (entry in session.entries) {
                                val json = JSONObject()
                                    .put("exerciseId", entry.exerciseId)
                                    .put("weightKg", entry.weightKg)
                                    .put("completedSets", entry.completedSets)
                                    .put("targetSets", entry.targetSets)
                                    .put("targetReps", entry.targetReps)
                                    .put("failed", entry.failed)
                                    .put("nextWeightKg", entry.nextWeightKg)
                                    .put("deloaded", entry.deloaded)
                                    .put("exerciseName", entry.exerciseName)
                                    .put("exerciseType", entry.exerciseType.code)
                                entry.exerciseNameKey?.let { json.put("exerciseNameKey", it) }
                                entry.nextTargetValue?.let { json.put("nextTargetValue", it) }
                                if (entry.extraSets > 0) json.put("extraSets", entry.extraSets)
                                if (entry.repsPerSet.isNotEmpty()) json.put("repsPerSet", JSONArray(entry.repsPerSet))
                                put(json)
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
                targetValue = if (item.has("targetValue")) item.optInt("targetValue", 0).takeIf { it > 0 } else null,
            )
        }

        val active = root.optJSONObject("activeWorkout")?.let { obj ->
            val dayIndex = if (obj.has("dayIndex")) {
                obj.optInt("dayIndex", 0)
            } else {
                legacyDayIndex(obj.optString("programDay"))
            }
            ActiveWorkout(
                dayIndex = dayIndex,
                startedAt = obj.optLong("startedAt", 0L),
                completedSets = obj.optJSONObject("completedSets").parseIntMap(),
                failedExercises = obj.optJSONArray("failedExercises").toStringSet(),
                completedWarmupSets = obj.optJSONObject("completedWarmupSets").parseIntMap(),
                completedReps = obj.optJSONObject("completedReps").parseIntListMap(),
                extraSets = obj.optJSONObject("extraSets").parseIntMap().filterValues { it > 0 },
            )
        }

        val history = root.optJSONArray("history").orEmptyObjects().map { session ->
            WorkoutSession(
                id = session.optLong("id", 0L),
                dayIndex = if (session.has("dayIndex")) {
                    session.optInt("dayIndex", 0)
                } else {
                    legacyDayIndex(session.optString("programDay"))
                },
                dayTitle = session.optString("dayTitle", ""),
                startedAt = session.optLong("startedAt", 0L),
                finishedAt = session.optLong("finishedAt", 0L),
                recoveryWeek = session.optBoolean("recoveryWeek", false),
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
                        exerciseNameKey = entry.optString("exerciseNameKey").takeIf { it.isNotEmpty() },
                        exerciseName = entry.optString("exerciseName", ""),
                        exerciseType = ExerciseType.fromCode(entry.optString("exerciseType")),
                        nextTargetValue = if (entry.has("nextTargetValue")) {
                            entry.optInt("nextTargetValue", 0).takeIf { it > 0 }
                        } else {
                            null
                        },
                        repsPerSet = entry.optJSONArray("repsPerSet")?.let { array ->
                            (0 until array.length()).map { index -> array.optInt(index) }
                                .filter { it > 0 }
                        }.orEmpty(),
                        extraSets = entry.optInt("extraSets", 0).coerceAtLeast(0),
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

        val deloadBlock = root.optJSONObject("deloadBlock")?.let { obj ->
            DeloadBlock(
                blockNumber = obj.optInt("blockNumber", 1).coerceAtLeast(1),
                phase = DeloadPhase.fromCode(obj.optString("phase")),
                startedAt = obj.optLong("startedAt", 0L),
                completedTrainingSessions = obj.optInt("completedTrainingSessions", 0).coerceAtLeast(0),
                completedDeloadSessions = obj.optInt("completedDeloadSessions", 0).coerceAtLeast(0),
                baseWeightsKg = obj.optJSONObject("baseWeightsKg").parseDoubleMap(),
                early = obj.optBoolean("early", false),
                startWeightsKg = obj.optJSONObject("startWeightsKg").parseDoubleMap(),
            )
        }

        val nextDayIndex = if (root.has("nextDayIndex")) {
            root.optInt("nextDayIndex", 0)
        } else {
            legacyDayIndex(root.optString("nextDay"))
        }
        val activeProgramId = root.optString("activeProgramId", DEFAULT_PROGRAM_ID)
            .ifBlank { DEFAULT_PROGRAM_ID }
        val schedule = root.optJSONObject("schedule")?.let { obj ->
            val weekdays = obj.optJSONArray("weekdays")
                ?.let { array -> (0 until array.length()).map { array.optInt(it) }.filter { it in 1..7 }.toSet() }
                .orEmpty()
            WorkoutScheduleSettings(
                mode = ScheduleMode.fromCode(obj.optString("mode")),
                weekdays = weekdays.ifEmpty { WorkoutScheduleSettings.DEFAULT_WEEKDAYS },
                intervalDays = obj.optInt("intervalDays", 2).coerceIn(1, 7),
            )
        } ?: WorkoutScheduleSettings()

        val decoded = AppData(
            nextDayIndex = nextDayIndex.coerceAtLeast(0),
            progress = progress.ifEmpty { AppData.defaultProgress() },
            activeWorkout = active,
            history = history,
            profile = profile,
            onboardingDone = root.optBoolean("onboardingDone", false),
            cycle = cycle,
            activeProgramId = activeProgramId,
            customPrograms = root.optJSONObject("customPrograms").parseStringMap(),
            schedule = schedule,
            seenAchievements = root.optJSONArray("seenAchievements").toStringSet(),
            goalWeightsKg = root.optJSONObject("goalWeightsKg").parseDoubleMap(),
            incrementOverridesKg = root.optJSONObject("incrementOverridesKg")
                .parseDoubleMap()
                .filterValues { it >= 0.0 },
            deloadBlock = deloadBlock,
            roadmapStage = RoadmapStage.fromCode(root.optString("roadmapStage")),
            highestStage = RoadmapStage.fromCode(root.optString("highestStage")),
            highestLevel = LevelRank.fromCode(root.optString("highestLevel")),
            customProgramOrigins = root.optJSONObject("customProgramOrigins").parseStringMap(),
            oneRepMaxes = root.optJSONObject("oneRepMaxes").parseObjectMap { id, item ->
                OneRepMaxRecord(
                    exerciseId = id,
                    weightKg = item.optDouble("weightKg", 0.0),
                    source = OneRepMaxSource.fromCode(item.optString("source")),
                    updatedAt = item.optLong("updatedAt", 0L),
                )
            }.filterValues { it.weightKg > 0.0 },
        )
        return LegacyExerciseIdMigration.migrate(LegacyBrandCleanup.cleanData(decoded))
    }

    private fun legacyDayIndex(code: String?): Int =
        if (ProgramDay.fromCode(code) == ProgramDay.B) 1 else 0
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

private fun JSONObject?.parseIntListMap(): Map<String, List<Int>> {
    if (this == null) return emptyMap()
    return keys().asSequence().mapNotNull { key ->
        val array = optJSONArray(key) ?: return@mapNotNull null
        key to (0 until array.length()).map { index -> array.optInt(index) }.filter { it > 0 }
    }.toMap()
}

private fun JSONObject?.parseDoubleMap(): Map<String, Double> {
    if (this == null) return emptyMap()
    return keys().asSequence().associateWith { key -> optDouble(key, 0.0) }
}

private fun JSONObject?.parseStringMap(): Map<String, String> {
    if (this == null) return emptyMap()
    return keys().asSequence().associateWith { key -> optString(key, "") }
        .filterValues { it.isNotEmpty() }
}

private fun JSONArray?.orEmptyObjects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONArray?.toStringSet(): Set<String> {
    if (this == null) return emptySet()
    return (0 until length()).map { optString(it) }.filterTo(mutableSetOf()) { it.isNotEmpty() }
}
