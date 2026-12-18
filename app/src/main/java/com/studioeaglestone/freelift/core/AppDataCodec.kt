package com.studioeaglestone.freelift.core

import org.json.JSONArray
import org.json.JSONObject

/** Encodes and decodes workout data for storage and JSON backups. */
object AppDataCodec {

    fun encode(data: AppData): String {
        val root = JSONObject()
        root.put("nextDay", data.nextDay.code)

        val progressObj = JSONObject()
        for ((id, progress) in data.progress) {
            progressObj.put(
                id,
                JSONObject()
                    .put("weightKg", progress.weightKg)
                    .put("consecutiveFailures", progress.consecutiveFailures),
            )
        }
        root.put("progress", progressObj)

        data.activeWorkout?.let { active ->
            val completed = JSONObject()
            for ((id, sets) in active.completedSets) completed.put(id, sets)
            root.put(
                "activeWorkout",
                JSONObject()
                    .put("programDay", active.programDay.code)
                    .put("startedAt", active.startedAt)
                    .put("completedSets", completed)
                    .put("failedExercises", JSONArray(active.failedExercises.toList())),
            )
        }

        val historyArray = JSONArray()
        for (session in data.history) {
            val entriesArray = JSONArray()
            for (entry in session.entries) {
                entriesArray.put(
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
            historyArray.put(
                JSONObject()
                    .put("id", session.id)
                    .put("programDay", session.programDay.code)
                    .put("startedAt", session.startedAt)
                    .put("finishedAt", session.finishedAt)
                    .put("entries", entriesArray),
            )
        }
        root.put("history", historyArray)

        return root.toString()
    }

    fun decode(json: String): AppData {
        val root = JSONObject(json)

        val progress = mutableMapOf<String, ExerciseProgress>()
        root.optJSONObject("progress")?.let { progressObj ->
            for (id in progressObj.keys()) {
                val obj = progressObj.optJSONObject(id) ?: continue
                progress[id] = ExerciseProgress(
                    weightKg = obj.optDouble("weightKg", 0.0),
                    consecutiveFailures = obj.optInt("consecutiveFailures", 0),
                )
            }
        }

        val nextDay = ProgramDay.fromCode(root.optString("nextDay"))
        val base = AppData(
            nextDay = nextDay,
            progress = progress.ifEmpty { AppData.defaultProgress() },
        )

        val active = root.optJSONObject("activeWorkout")?.let { obj ->
            val completed = mutableMapOf<String, Int>()
            obj.optJSONObject("completedSets")?.let { setsObj ->
                for (key in setsObj.keys()) completed[key] = setsObj.optInt(key, 0)
            }
            val failed = mutableSetOf<String>()
            obj.optJSONArray("failedExercises")?.let { array ->
                for (index in 0 until array.length()) failed += array.optString(index)
            }
            ActiveWorkout(
                programDay = ProgramDay.fromCode(obj.optString("programDay")),
                startedAt = obj.optLong("startedAt", 0L),
                completedSets = completed,
                failedExercises = failed,
            )
        }

        val history = mutableListOf<WorkoutSession>()
        root.optJSONArray("history")?.let { array ->
            for (index in 0 until array.length()) {
                val sessionObj = array.optJSONObject(index) ?: continue
                val entries = mutableListOf<SessionEntry>()
                sessionObj.optJSONArray("entries")?.let { entriesArray ->
                    for (entryIndex in 0 until entriesArray.length()) {
                        val entry = entriesArray.optJSONObject(entryIndex) ?: continue
                        entries += SessionEntry(
                            exerciseId = entry.optString("exerciseId"),
                            weightKg = entry.optDouble("weightKg", 0.0),
                            completedSets = entry.optInt("completedSets", 0),
                            targetSets = entry.optInt("targetSets", 0),
                            targetReps = entry.optInt("targetReps", 0),
                            failed = entry.optBoolean("failed", false),
                            nextWeightKg = entry.optDouble("nextWeightKg", 0.0),
                            deloaded = entry.optBoolean("deloaded", false),
                        )
                    }
                }
                history += WorkoutSession(
                    id = sessionObj.optLong("id", 0L),
                    programDay = ProgramDay.fromCode(sessionObj.optString("programDay")),
                    startedAt = sessionObj.optLong("startedAt", 0L),
                    finishedAt = sessionObj.optLong("finishedAt", 0L),
                    entries = entries,
                )
            }
        }

        return base.copy(activeWorkout = active, history = history)
    }
}
