package com.studioeaglestone.freelift.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.json.JSONObject

sealed interface WorkoutImportResult {
    data class Sessions(val source: String, val sessions: List<WorkoutSession>) : WorkoutImportResult
    data object FreeLiftBackup : WorkoutImportResult
    data object Invalid : WorkoutImportResult
}

/** Detects and converts workout history exported by other apps (CSV and JSON logs). */
object WorkoutImport {

    fun classify(text: String, catalog: ExerciseCatalog): WorkoutImportResult {
        val trimmed = text.trim().removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) return WorkoutImportResult.Invalid
        if (trimmed.startsWith("{")) return classifyJson(trimmed, catalog)

        val rows = parseCsv(trimmed)
        val header = rows.firstOrNull()?.map { it.trim().removePrefix("\uFEFF").lowercase() }.orEmpty()
        if (header.isEmpty()) return WorkoutImportResult.Invalid

        if ("date (yyyy/mm/dd)" in header && "workout name" in header) {
            val sessions = parseWorkoutLogCsv(rows, catalog)
            return if (sessions.isEmpty()) WorkoutImportResult.Invalid
            else WorkoutImportResult.Sessions("Workout CSV", sessions)
        }
        if ("workout datetime" in header && "exercise" in header &&
            ("completed reps" in header || "completed weight value" in header)
        ) {
            val sessions = parseScriptCsv(rows, catalog)
            return if (sessions.isEmpty()) WorkoutImportResult.Invalid
            else WorkoutImportResult.Sessions("Script CSV", sessions)
        }
        if ("date" in header && "workout_type" in header && "exercise" in header && "weight_kg" in header) {
            val sessions = parseLoggerCsv(rows, catalog)
            return if (sessions.isEmpty()) WorkoutImportResult.Invalid
            else WorkoutImportResult.Sessions("5x5 CSV", sessions)
        }
        return WorkoutImportResult.Invalid
    }

    private fun classifyJson(text: String, catalog: ExerciseCatalog): WorkoutImportResult {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return WorkoutImportResult.Invalid
        val history = root.optJSONArray("history")
        val firstHistory = history?.optJSONObject(0)
        val scriptMarker = (root.has("programs") && root.has("currentProgramId")) ||
            firstHistory?.optString("vtype") == "history_record"
        if (scriptMarker) {
            val sessions = parseScriptJson(root, catalog)
            return if (sessions.isEmpty()) WorkoutImportResult.Invalid
            else WorkoutImportResult.Sessions("Script JSON", sessions)
        }
        if (root.has("sessions") && root.optJSONArray("sessions") != null && !root.has("history")) {
            val sessions = parseLoggerJson(root, catalog)
            return if (sessions.isEmpty()) WorkoutImportResult.Invalid
            else WorkoutImportResult.Sessions("5x5 JSON", sessions)
        }
        val freeLiftKeys = listOf(
            "history", "progress", "nextDayIndex", "onboardingDone", "activeWorkout",
            "cycle", "customPrograms", "schedule", "profile", "goalWeightsKg",
        )
        if (freeLiftKeys.any { root.has(it) }) return WorkoutImportResult.FreeLiftBackup
        return WorkoutImportResult.Invalid
    }

    private fun parseWorkoutLogCsv(rows: List<List<String>>, catalog: ExerciseCatalog): List<WorkoutSession> {
        if (rows.size < 2) return emptyList()
        val header = rows.first().map { it.trim().removePrefix("\uFEFF").lowercase() }
        fun col(name: String): Int = header.indexOf(name)
        val dateIdx = col("date (yyyy/mm/dd)")
        val numberIdx = col("workout")
        val nameIdx = col("workout name")
        val exerciseIdx = col("exercise")
        val setsRepsIdx = col("setsxreps")
        val startIdx = col("start time (h:mm)")
        val endIdx = col("end time (h:mm)")
        if (dateIdx < 0 || exerciseIdx < 0) return emptyList()

        val setColumns = (1..10).mapNotNull { n ->
            val repsIdx = col("set $n (reps)")
            val kgIdx = col("set $n (kg)")
            if (repsIdx >= 0 || kgIdx >= 0) repsIdx to kgIdx else null
        }
        if (setColumns.isEmpty()) return emptyList()

        val groups = LinkedHashMap<String, MutableList<List<String>>>()
        for (row in rows.drop(1)) {
            val exercise = row.getOrNull(exerciseIdx)?.trim().orEmpty()
            val date = row.getOrNull(dateIdx)?.trim().orEmpty()
            if (exercise.isEmpty() || date.isEmpty()) continue
            val number = row.getOrNull(numberIdx)?.trim().orEmpty()
            val start = row.getOrNull(startIdx)?.trim().orEmpty()
            groups.getOrPut("$date|$number|$start") { mutableListOf() } += row
        }

        return groups.values.mapNotNull { group ->
            val first = group.first()
            val date = first.getOrNull(dateIdx)?.trim().orEmpty()
            val started = parseDateTime(date, first.getOrNull(startIdx).orEmpty()) ?: return@mapNotNull null
            val finished = parseDateTime(date, first.getOrNull(endIdx).orEmpty())
                ?.takeIf { it >= started } ?: started
            val dayName = first.getOrNull(nameIdx)?.trim().orEmpty()
            val dayIndex = if (dayName.lowercase().endsWith("b")) 1 else 0
            val entries = group.mapNotNull { row ->
                val rawName = row.getOrNull(exerciseIdx)?.trim().orEmpty()
                if (rawName.isEmpty()) return@mapNotNull null
                val sets = setColumns.map { (repsIdx, kgIdx) ->
                    val reps = row.getOrNull(repsIdx)?.trim()?.toIntOrNull() ?: 0
                    val kg = row.getOrNull(kgIdx)?.trim()?.replace(',', '.')?.toDoubleOrNull()
                    reps to kg
                }.filter { (reps, kg) -> reps > 0 || (kg ?: 0.0) > 0.0 }
                if (sets.isEmpty()) return@mapNotNull null
                val weightKg = sets.firstNotNullOfOrNull { it.second } ?: 0.0
                val (targetSets, targetReps) = parseSetsReps(
                    row.getOrNull(setsRepsIdx).orEmpty(),
                    sets.size,
                )
                val completed = sets.count { it.first > 0 }
                val failed = completed < targetSets || sets.any { it.first in 1 until targetReps }
                sessionEntry(rawName, weightKg, completed, targetSets, targetReps, failed, catalog)
            }
            if (entries.isEmpty()) return@mapNotNull null
            WorkoutSession(
                id = finished,
                dayIndex = dayIndex,
                dayTitle = dayName.ifBlank { if (dayIndex == 0) "Workout A" else "Workout B" },
                startedAt = started,
                finishedAt = finished,
                entries = entries,
            )
        }
    }

    private fun parseLoggerCsv(rows: List<List<String>>, catalog: ExerciseCatalog): List<WorkoutSession> {
        if (rows.size < 2) return emptyList()
        val header = rows.first().map { it.trim().removePrefix("\uFEFF").lowercase() }
        fun col(name: String): Int = header.indexOf(name)
        val dateIdx = col("date")
        val typeIdx = col("workout_type")
        val exerciseIdx = col("exercise")
        val weightIdx = col("weight_kg")
        val setsIdx = col("sets")
        val repsIdx = col("reps")
        val performedIdx = col("performed_sets_reps")
        val stateIdx = col("state")
        if (dateIdx < 0 || exerciseIdx < 0) return emptyList()

        val groups = LinkedHashMap<String, MutableList<List<String>>>()
        for (row in rows.drop(1)) {
            val date = row.getOrNull(dateIdx)?.trim().orEmpty()
            if (date.isEmpty()) continue
            val type = row.getOrNull(typeIdx)?.trim().orEmpty()
            groups.getOrPut("$date|$type") { mutableListOf() } += row
        }

        return groups.values.mapNotNull { group ->
            val first = group.first()
            val started = parseDateTime(first.getOrNull(dateIdx).orEmpty(), "") ?: return@mapNotNull null
            val type = first.getOrNull(typeIdx)?.trim().orEmpty()
            val dayIndex = if (type.equals("B", ignoreCase = true)) 1 else 0
            val entries = group.mapNotNull { row ->
                val state = row.getOrNull(stateIdx)?.trim().orEmpty()
                if (state.isNotBlank() && !state.equals("COMPLETED", ignoreCase = true)) return@mapNotNull null
                val rawName = row.getOrNull(exerciseIdx)?.trim().orEmpty()
                if (rawName.isEmpty()) return@mapNotNull null
                val weightKg = row.getOrNull(weightIdx)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                val targetSets = row.getOrNull(setsIdx)?.trim()?.toIntOrNull()?.coerceIn(1, 20) ?: 1
                val targetReps = row.getOrNull(repsIdx)?.trim()?.toIntOrNull()?.coerceIn(1, 100) ?: 5
                val performed = row.getOrNull(performedIdx)?.trim().orEmpty()
                    .split(';').mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }
                val completed = performed.size
                val failed = completed < targetSets || performed.any { it < targetReps }
                sessionEntry(rawName, weightKg, completed, targetSets, targetReps, failed, catalog)
            }
            if (entries.isEmpty()) return@mapNotNull null
            simpleDaySession(started, dayIndex, entries)
        }
    }

    private fun parseLoggerJson(root: JSONObject, catalog: ExerciseCatalog): List<WorkoutSession> {
        val sessions = root.optJSONArray("sessions") ?: return emptyList()
        return (0 until sessions.length()).mapNotNull { index ->
            val obj = sessions.optJSONObject(index) ?: return@mapNotNull null
            val started = parseDateTime(obj.optString("date"), "") ?: return@mapNotNull null
            val type = obj.optString("workout_type").trim()
            val dayIndex = if (type.equals("B", ignoreCase = true)) 1 else 0
            val exercises = obj.optJSONArray("exercises")
            val entries = (0 until (exercises?.length() ?: 0)).mapNotNull { i ->
                val ex = exercises?.optJSONObject(i) ?: return@mapNotNull null
                val state = ex.optString("state").trim()
                if (state.isNotBlank() && !state.equals("COMPLETED", ignoreCase = true)) return@mapNotNull null
                val rawName = ex.optString("name").trim()
                if (rawName.isEmpty()) return@mapNotNull null
                val weightKg = ex.optDouble("weight_kg", 0.0).takeIf { it.isFinite() } ?: 0.0
                val targetSets = ex.optInt("sets", 1).coerceIn(1, 20)
                val targetReps = ex.optInt("reps", 5).coerceIn(1, 100)
                val performed = ex.optString("performed_sets_reps")
                    .split(';').mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }
                val completed = performed.size
                val failed = completed < targetSets || performed.any { it < targetReps }
                sessionEntry(rawName, weightKg, completed, targetSets, targetReps, failed, catalog)
            }
            if (entries.isEmpty()) return@mapNotNull null
            simpleDaySession(started, dayIndex, entries)
        }
    }

    private fun parseScriptCsv(rows: List<List<String>>, catalog: ExerciseCatalog): List<WorkoutSession> {
        if (rows.size < 2) return emptyList()
        val header = rows.first().map { it.trim().removePrefix("\uFEFF").lowercase() }
        fun col(name: String): Int = header.indexOf(name)
        val dateTimeIdx = col("workout datetime")
        val dayIdx = col("day name")
        val exerciseIdx = col("exercise")
        val warmupIdx = col("is warmup set?")
        val reqRepsIdx = col("required reps")
        val doneRepsIdx = col("completed reps")
        val reqWeightIdx = col("required weight value")
        val reqUnitIdx = col("required weight unit")
        val doneWeightIdx = col("completed weight value")
        val doneUnitIdx = col("completed weight unit")
        val doneTimeIdx = col("completed reps time")
        if (dateTimeIdx < 0 || exerciseIdx < 0) return emptyList()

        val groups = LinkedHashMap<String, MutableList<List<String>>>()
        for (row in rows.drop(1)) {
            val dateTime = row.getOrNull(dateTimeIdx)?.trim().orEmpty()
            val exercise = row.getOrNull(exerciseIdx)?.trim().orEmpty()
            if (dateTime.isEmpty() || exercise.isEmpty()) continue
            val dayName = row.getOrNull(dayIdx)?.trim().orEmpty()
            groups.getOrPut("$dateTime|$dayName") { mutableListOf() } += row
        }

        return groups.values.mapNotNull { group ->
            val first = group.first()
            val rawStart = first.getOrNull(dateTimeIdx)?.trim().orEmpty()
            val started = parseIsoMillis(rawStart) ?: parseDateTime(rawStart.take(10), "") ?: return@mapNotNull null
            val dayName = first.getOrNull(dayIdx)?.trim().orEmpty()
            val dayIndex = if (dayName.lowercase().endsWith("b")) 1 else 0
            val exerciseOrder = LinkedHashMap<String, MutableList<ScriptSet>>()
            var finished = started
            for (row in group) {
                if (warmupIdx >= 0) {
                    val warmup = row.getOrNull(warmupIdx)?.trim().orEmpty()
                    if (warmup == "1" || warmup.equals("true", ignoreCase = true)) continue
                }
                val rawName = row.getOrNull(exerciseIdx)?.trim().orEmpty()
                if (rawName.isEmpty()) continue
                val reqReps = row.getOrNull(reqRepsIdx)?.trim()?.toIntOrNull()?.coerceIn(1, 100) ?: 5
                val doneReps = row.getOrNull(doneRepsIdx)?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                val doneWeight = row.getOrNull(doneWeightIdx)?.trim()?.replace(',', '.')?.toDoubleOrNull()
                val reqWeight = row.getOrNull(reqWeightIdx)?.trim()?.replace(',', '.')?.toDoubleOrNull()
                val unit = row.getOrNull(doneUnitIdx)?.trim().orEmpty()
                    .ifEmpty { row.getOrNull(reqUnitIdx)?.trim().orEmpty() }
                val weightKg = weightToKg(doneWeight ?: reqWeight ?: 0.0, unit)
                val doneAt = parseIsoMillis(row.getOrNull(doneTimeIdx)?.trim().orEmpty())
                if (doneAt != null && doneAt > finished) finished = doneAt
                exerciseOrder.getOrPut(rawName) { mutableListOf() } += ScriptSet(reqReps, doneReps, weightKg)
            }
            val entries = exerciseOrder.mapNotNull { (rawName, sets) ->
                if (sets.isEmpty()) return@mapNotNull null
                val targetSets = sets.size
                val targetReps = sets.maxOf { it.reqReps }.coerceIn(1, 100)
                val completed = sets.count { it.doneReps > 0 }
                val failed = completed < targetSets || sets.any { it.doneReps in 1 until it.reqReps }
                val weightKg = sets.lastOrNull { it.doneReps > 0 }?.weightKg ?: sets.last().weightKg
                if (completed == 0 && weightKg <= 0.0) return@mapNotNull null
                sessionEntry(rawName, weightKg, completed, targetSets, targetReps, failed, catalog)
            }
            if (entries.isEmpty()) return@mapNotNull null
            WorkoutSession(
                id = started / 1000L * 1000L,
                dayIndex = dayIndex,
                dayTitle = dayName.ifBlank { if (dayIndex == 0) "Workout A" else "Workout B" },
                startedAt = started,
                finishedAt = finished,
                entries = entries,
            )
        }
    }

    private fun parseScriptJson(root: JSONObject, catalog: ExerciseCatalog): List<WorkoutSession> {
        val history = root.optJSONArray("history") ?: return emptyList()
        return (0 until history.length()).mapNotNull { index ->
            val record = history.optJSONObject(index) ?: return@mapNotNull null
            val started = record.optLong("startTime", 0L).takeIf { it > 0L }
                ?: parseIsoMillis(record.optString("date")) ?: return@mapNotNull null
            val entriesArr = record.optJSONArray("entries") ?: return@mapNotNull null
            var finished = record.optLong("endTime", 0L).takeIf { it >= started }
                ?: record.optLong("updatedAt", 0L).takeIf { it >= started }
                ?: started
            val entries = mutableListOf<SessionEntry>()
            for (i in 0 until entriesArr.length()) {
                val entryObj = entriesArr.optJSONObject(i) ?: continue
                val exerciseObj = entryObj.optJSONObject("exercise")
                val rawName = exerciseObj?.optString("name")?.trim().orEmpty().ifEmpty {
                    entryObj.optString("id").substringBefore('_').trim()
                }
                if (rawName.isEmpty()) continue
                val setsArr = entryObj.optJSONArray("sets") ?: continue
                val sets = (0 until setsArr.length()).mapNotNull { setsArr.optJSONObject(it) }
                if (sets.isEmpty()) continue
                val targetSets = sets.size
                val targetReps = sets.maxOf { it.optInt("reps", 5).coerceIn(1, 100) }
                val completedSets = sets.filter { setObj ->
                    setObj.optBoolean("isCompleted", false) && setObj.optInt("completedReps", 0) > 0
                }
                if (completedSets.isEmpty()) continue
                for (setObj in sets) {
                    val timestamp = setObj.optLong("timestamp", 0L)
                    if (timestamp > finished) finished = timestamp
                }
                val failed = completedSets.size < targetSets || completedSets.any {
                    it.optInt("completedReps", 0) < it.optInt("reps", targetReps).coerceAtLeast(1)
                }
                val weightKg = completedSets.last().let { setObj ->
                    val weightObj = setObj.optJSONObject("completedWeight") ?: setObj.optJSONObject("weight")
                    val value = weightObj?.optDouble("value", 0.0)?.takeIf { it.isFinite() } ?: 0.0
                    weightToKg(value, weightObj?.optString("unit").orEmpty())
                }
                entries += sessionEntry(rawName, weightKg, completedSets.size, targetSets, targetReps, failed, catalog)
            }
            if (entries.isEmpty()) return@mapNotNull null
            val dayName = record.optString("dayName").trim()
            val dayIndex = if (dayName.lowercase().endsWith("b")) 1 else 0
            WorkoutSession(
                id = started / 1000L * 1000L,
                dayIndex = dayIndex,
                dayTitle = dayName.ifBlank { if (dayIndex == 0) "Workout A" else "Workout B" },
                startedAt = started,
                finishedAt = finished,
                entries = entries,
            )
        }
    }

    private fun weightToKg(value: Double, unit: String): Double =
        if (unit.trim().lowercase() in setOf("lb", "lbs")) value * 0.45359237 else value

    private fun parseIsoMillis(raw: String): Long? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(text)
            }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }

    private fun simpleDaySession(
        startedAt: Long,
        dayIndex: Int,
        entries: List<SessionEntry>,
    ): WorkoutSession = WorkoutSession(
        id = startedAt,
        dayIndex = dayIndex,
        dayTitle = if (dayIndex == 0) "Workout A" else "Workout B",
        startedAt = startedAt,
        finishedAt = startedAt,
        entries = entries,
    )

    private fun sessionEntry(
        rawName: String,
        weightKg: Double,
        completedSets: Int,
        targetSets: Int,
        targetReps: Int,
        failed: Boolean,
        catalog: ExerciseCatalog,
    ): SessionEntry {
        val known = catalog.find(rawName)
        return SessionEntry(
            exerciseId = known?.id ?: "imported-${slug(rawName)}",
            weightKg = weightKg,
            completedSets = completedSets,
            targetSets = targetSets,
            targetReps = targetReps,
            failed = failed,
            nextWeightKg = weightKg,
            exerciseNameKey = known?.nameKey,
            exerciseName = if (known != null) "" else rawName,
            exerciseType = ExerciseType.WEIGHT_REPS,
        )
    }

    private fun slug(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9가-힣]+"), "-").trim('-').ifEmpty { "exercise" }

    /** Parses "5×5" or "5/5/4/5/5" into target sets and target reps. */
    private fun parseSetsReps(raw: String, fallbackSets: Int): Pair<Int, Int> {
        val text = raw.trim().lowercase().replace('×', 'x')
        val parts = text.split('x').map { it.trim() }
        if (parts.size >= 2) {
            val sets = parts[0].toIntOrNull()?.takeIf { it > 0 }
            val reps = parts[1].toIntOrNull()?.takeIf { it > 0 }
            if (sets != null) return sets.coerceIn(1, 20) to (reps ?: 5)
        }
        val repsList = text.split('/').mapNotNull { it.trim().toIntOrNull() }.filter { it >= 0 }
        if (repsList.isNotEmpty()) {
            val sets = if (repsList.size > 1) repsList.size else fallbackSets.coerceAtLeast(1)
            val reps = repsList.maxOrNull()?.takeIf { it > 0 } ?: 5
            return sets.coerceIn(1, 20) to reps.coerceIn(1, 100)
        }
        return fallbackSets.coerceIn(1, 20) to 5
    }

    private fun parseDateTime(date: String, time: String): Long? {
        val dateParts = date.trim().split('/', '-', '.').mapNotNull { it.trim().toIntOrNull() }
        if (dateParts.size != 3) return null
        val year = dateParts[0]
        val month = dateParts[1]
        val day = dateParts[2]
        if (year < 1900 || month !in 1..12 || day !in 1..31) return null
        val calendar = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
        val trimmedTime = time.trim()
        if (trimmedTime.isNotEmpty()) {
            val parsed = parseTime(trimmedTime)
            if (parsed != null) {
                calendar.set(Calendar.HOUR_OF_DAY, parsed.first)
                calendar.set(Calendar.MINUTE, parsed.second)
                calendar.set(Calendar.SECOND, 0)
            }
        }
        return calendar.timeInMillis
    }

    private fun parseTime(time: String): Pair<Int, Int>? {
        val formats = listOf("h:mm a", "h:mm:ss a", "H:mm", "H:mm:ss")
        for (pattern in formats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(time)
            }.getOrNull()
            if (parsed != null) {
                val cal = Calendar.getInstance().apply { timeInMillis = parsed.time }
                return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
            }
        }
        return null
    }

    private data class ScriptSet(val reqReps: Int, val doneReps: Int, val weightKg: Double)

    private fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var index = 0
        while (index < text.length) {
            val c = text[index]
            if (inQuotes) {
                if (c == '"') {
                    if (index + 1 < text.length && text[index + 1] == '"') {
                        field.append('"')
                        index += 1
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        row.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> Unit
                    '\n' -> {
                        row.add(field.toString())
                        field.setLength(0)
                        if (row.any { it.isNotEmpty() }) rows.add(row)
                        row = mutableListOf()
                    }
                    else -> field.append(c)
                }
            }
            index += 1
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            if (row.any { it.isNotEmpty() }) rows.add(row)
        }
        return rows
    }
}
