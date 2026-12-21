package com.studioeaglestone.freelift.core

data class TemplateError(
    val line: Int,
    val messageKey: String,
    val args: Map<String, String> = emptyMap(),
)

data class TemplateParseResult(
    val program: WorkoutProgram?,
    val errors: List<TemplateError>,
) {
    val isValid: Boolean get() = errors.isEmpty() && program != null
}

data class ProgramSummary(
    val id: String,
    val program: WorkoutProgram?,
    val builtIn: Boolean,
    val errors: List<TemplateError>,
    /** True for extra programs loaded from the content catalogue. */
    val content: Boolean = false,
    /** Localized one-line fit note for extra programs. */
    val fit: String? = null,
    /** Recommended cycle length for extra programs. */
    val recommendedWeeks: Int? = null,
) {
    val name: String get() = program?.name ?: id
    val description: String get() = program?.description.orEmpty()
}

/** Built-in template file IDs. Each language owns one clean template file per ID. */
val BUILT_IN_TEMPLATE_IDS: Set<String> = setOf(
    "base-5x5",
    "madcow-5x5",
    "advanced-531",
)

/**
 * Parses a workout template text file.
 *
 * Format:
 *   name: Program name
 *   description: Program description
 *   # Week 1
 *   ## Workout A
 *   Exercise name / 5x5 / 20kg / +2.5kg / 180s
 *
 * Built-in template files are single-language. Older custom programs and imports that
 * still contain language tags or untagged "Korean | English | Vietnamese" text stay
 * readable, but the editor help and template comments show one language only.
 */
object ProgramTemplateParser {
    private val SETS_REPS = Regex("^(\\d+)\\s*[xX×]\\s*(\\d+)$")
    private val SETS_TIME = Regex("^(\\d+)\\s*[xX×]\\s*(\\d+)\\s*(sec|s|초)$", RegexOption.IGNORE_CASE)
    private val WEIGHT = Regex("^(\\d+(?:[.,]\\d+)?)\\s*(kg|lb)?$", RegexOption.IGNORE_CASE)
    private val INCREMENT = Regex("^\\+\\s*(\\d+(?:[.,]\\d+)?)\\s*(kg|lb)?$", RegexOption.IGNORE_CASE)
    private val REST = Regex("^(\\d+)\\s*(s|sec|m|초)?$", RegexOption.IGNORE_CASE)
    private val LOAD_PERCENT = Regex("^(\\d+(?:[.,]\\d+)?)%$")
    private val LOCALE_TAG = Regex("^\\[([A-Za-z0-9_-]+)]\\s*")

    private data class DayBuilder(
        val line: Int,
        val title: String,
        val exercises: MutableList<Exercise> = mutableListOf(),
    )

    fun parse(
        id: String,
        text: String,
        locale: String,
        catalog: ExerciseCatalog,
    ): TemplateParseResult {
        val errors = mutableListOf<TemplateError>()
        var name: String? = null
        var description = ""
        var schedule: WorkoutScheduleSettings? = null
        val days = mutableListOf<DayBuilder>()
        var currentDay: DayBuilder? = null

        text.removePrefix("\uFEFF").lines().forEachIndexed { index, rawLine ->
            val lineNo = index + 1
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("//")) return@forEachIndexed

            if (line.startsWith("##")) {
                val rawTitle = line.removePrefix("##").trim()
                val title = if (rawTitle.isEmpty()) "" else localized(rawTitle, locale)
                if (title.isBlank()) {
                    errors += TemplateError(lineNo, "template.error.day_title")
                } else {
                    val builder = DayBuilder(lineNo, title)
                    days += builder
                    currentDay = builder
                }
                return@forEachIndexed
            }
            if (line.startsWith("#")) return@forEachIndexed

            if (currentDay == null) {
                val colon = line.indexOf(':')
                if (colon <= 0) {
                    errors += TemplateError(lineNo, "template.error.unknown_line", mapOf("text" to line))
                    return@forEachIndexed
                }
                val key = line.substring(0, colon).trim().lowercase()
                val value = line.substring(colon + 1).trim()
                when (key) {
                    "name" -> {
                        val localizedValue = localized(value, locale)
                        if (localizedValue.isBlank()) {
                            errors += TemplateError(lineNo, "template.error.missing_name")
                        } else {
                            name = localizedValue
                        }
                    }
                    "description" -> {
                        description = localized(value, locale)
                    }
                    "schedule" -> {
                        val parsed = parseSchedule(value)
                        if (parsed == null) {
                            errors += TemplateError(lineNo, "template.error.schedule", mapOf("text" to value))
                        } else {
                            schedule = parsed
                        }
                    }
                    else -> errors += TemplateError(lineNo, "template.error.unknown_line", mapOf("text" to line))
                }
                return@forEachIndexed
            }

            val exercise = parseExercise(line, lineNo, locale, catalog, errors) ?: return@forEachIndexed
            val day = currentDay
            if (day.exercises.any { it.id == exercise.id }) {
                errors += TemplateError(
                    lineNo,
                    "template.error.duplicate_exercise",
                    mapOf("name" to localized(line.split('/').first().trim(), locale)),
                )
            } else {
                day.exercises += exercise
            }
        }

        if (name.isNullOrBlank()) {
            errors += TemplateError(1, "template.error.missing_name")
        }
        if (days.isEmpty()) {
            errors += TemplateError(1, "template.error.no_days")
        }
        days.forEach { day ->
            if (day.exercises.isEmpty()) {
                errors += TemplateError(day.line, "template.error.empty_day", mapOf("day" to day.title))
            }
        }

        if (errors.isNotEmpty() || name == null) {
            return TemplateParseResult(program = null, errors = errors)
        }

        val program = WorkoutProgram(
            id = id,
            name = name.trim(),
            description = description.trim(),
            days = days.map { day -> WorkoutDay(title = day.title, exercises = day.exercises.toList()) },
            schedule = schedule,
        )
        return TemplateParseResult(program = program, errors = emptyList())
    }

    /**
     * Parses a localized built-in template and aligns its custom exercise IDs to the
     * canonical English template. Returns a structure error when shapes differ.
     */
    fun parseBuiltIn(
        id: String,
        text: String,
        locale: String,
        catalog: ExerciseCatalog,
        canonical: WorkoutProgram?,
    ): TemplateParseResult {
        val result = parse(id, text, locale, catalog)
        val program = result.program
        if (!result.isValid || program == null) return result
        if (canonical == null) {
            return TemplateParseResult(
                program = null,
                errors = listOf(TemplateError(1, "template.error.structure")),
            )
        }
        return runCatching {
            result.copy(program = alignBuiltInProgram(program, canonical))
        }.getOrElse {
            TemplateParseResult(
                program = null,
                errors = listOf(TemplateError(1, "template.error.structure")),
            )
        }
    }

    private fun parseExercise(
        line: String,
        lineNo: Int,
        locale: String,
        catalog: ExerciseCatalog,
        errors: MutableList<TemplateError>,
    ): Exercise? {
        val parts = line.split('/').map { it.trim() }
        if (parts.isEmpty() || parts[0].isEmpty() || parts.size < 2) {
            errors += TemplateError(lineNo, "template.error.exercise_format", mapOf("text" to line))
            return null
        }
        if (parts.size > 6) {
            errors += TemplateError(lineNo, "template.error.too_many_fields", mapOf("text" to line))
            return null
        }

        val rawName = parts[0]
        val localizedName = localized(rawName, locale)
        if (localizedName.isBlank()) {
            errors += TemplateError(lineNo, "template.error.exercise_format", mapOf("text" to line))
            return null
        }

        val rawSetsField = parts[1]
        val timeMatch = SETS_TIME.matchEntire(rawSetsField)
        val type: ExerciseType
        val sets: Int
        val targetValue: Int
        var weightKg = 0.0
        var incrementKg: Double? = null
        var restSeconds: Int? = null
        var loadPercent = 100.0

        if (timeMatch != null) {
            type = ExerciseType.TIME
            val parsedSets = timeMatch.groupValues[1].toIntOrNull()
            val parsedSeconds = timeMatch.groupValues[2].toIntOrNull()
            if (parsedSets == null || parsedSeconds == null || parsedSets < 1 || parsedSeconds < 1 || parsedSeconds > 3600) {
                errors += TemplateError(lineNo, "template.error.sets_reps", mapOf("text" to parts[1]))
                return null
            }
            if (parts.size > 3) {
                errors += TemplateError(lineNo, "template.error.too_many_fields", mapOf("text" to line))
                return null
            }
            sets = parsedSets
            targetValue = parsedSeconds
            incrementKg = 0.0
            val restField = parts.getOrNull(2)?.trim().orEmpty()
            if (restField.isNotEmpty()) {
                restSeconds = parseRest(restField) ?: run {
                    errors += TemplateError(lineNo, "template.error.rest", mapOf("text" to restField))
                    return null
                }
            }
        } else {
            val setsReps = SETS_REPS.matchEntire(rawSetsField)
            if (setsReps == null) {
                errors += TemplateError(lineNo, "template.error.sets_reps", mapOf("text" to parts[1]))
                return null
            }
            val parsedSets = setsReps.groupValues[1].toIntOrNull()
            val parsedReps = setsReps.groupValues[2].toIntOrNull()
            if (parsedSets == null || parsedReps == null || parsedSets < 1 || parsedReps < 1) {
                errors += TemplateError(lineNo, "template.error.sets_reps", mapOf("text" to parts[1]))
                return null
            }
            sets = parsedSets
            targetValue = parsedReps

            val weightField = parts.getOrNull(2)?.trim().orEmpty()
            if (isBodyweightField(weightField)) {
                type = ExerciseType.REPS
                weightKg = 0.0
                incrementKg = 0.0
                if (parts.size > 4) {
                    errors += TemplateError(lineNo, "template.error.too_many_fields", mapOf("text" to line))
                    return null
                }
                val restField = parts.getOrNull(3)?.trim().orEmpty()
                if (restField.isNotEmpty()) {
                    restSeconds = parseRest(restField) ?: run {
                        errors += TemplateError(lineNo, "template.error.rest", mapOf("text" to restField))
                        return null
                    }
                }
            } else {
                type = ExerciseType.WEIGHT_REPS
                weightKg = if (weightField.isNotEmpty()) {
                    parseWeight(weightField) ?: run {
                        errors += TemplateError(lineNo, "template.error.weight", mapOf("text" to parts[2]))
                        return null
                    }
                } else {
                    20.0
                }

                if (parts.size >= 4 && parts[3].isNotEmpty() && !parts[3].equals("auto", ignoreCase = true)) {
                    val match = INCREMENT.matchEntire(parts[3])
                    if (match == null) {
                        errors += TemplateError(lineNo, "template.error.increment", mapOf("text" to parts[3]))
                        return null
                    }
                    val value = match.groupValues[1].replace(',', '.').toDoubleOrNull()
                    if (value == null || value < 0.0) {
                        errors += TemplateError(lineNo, "template.error.increment", mapOf("text" to parts[3]))
                        return null
                    }
                    val unit = WeightUnit.fromCode(match.groupValues[2].ifEmpty { WeightUnit.KG.code })
                    incrementKg = WeightMath.toKg(value, unit)
                }

                if (parts.size >= 5 && parts[4].isNotEmpty()) {
                    restSeconds = parseRest(parts[4]) ?: run {
                        errors += TemplateError(lineNo, "template.error.rest", mapOf("text" to parts[4]))
                        return null
                    }
                }

                if (parts.size >= 6 && parts[5].isNotEmpty()) {
                    val match = LOAD_PERCENT.matchEntire(parts[5])
                    val value = match?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
                    if (value == null || value < 20.0 || value > 110.0) {
                        errors += TemplateError(lineNo, "template.error.load_percent", mapOf("text" to parts[5]))
                        return null
                    }
                    loadPercent = value
                }
            }
        }

        val stableName = stableExerciseName(rawName)
        val builtIn = catalog.find(localizedName) ?: if (rawName != localizedName) catalog.find(rawName) else null
        return if (builtIn != null) {
            builtIn.copy(
                sets = sets,
                reps = targetValue,
                defaultWeightKg = weightKg,
                incrementKg = incrementKg,
                restSeconds = restSeconds,
                type = type,
                loadPercent = loadPercent,
            )
        } else {
            Exercise(
                id = customId(stableName),
                nameKey = null,
                sets = sets,
                reps = targetValue,
                defaultWeightKg = weightKg,
                name = localizedName,
                incrementKg = incrementKg,
                restSeconds = restSeconds,
                type = type,
                loadPercent = loadPercent,
            )
        }
    }

    private fun isBodyweightField(raw: String): Boolean {
        val value = raw.trim().lowercase()
        return value == "bw" || value == "bodyweight" || value == "맨몸"
    }

    private fun parseRest(raw: String): Int? {
        val match = REST.matchEntire(raw.trim()) ?: return null
        val number = match.groupValues[1].toIntOrNull() ?: return null
        val unit = match.groupValues[2].lowercase()
        val seconds = if (unit == "m") number * 60 else number
        return seconds.takeIf { it in 1..1800 }
    }

    private fun parseSchedule(raw: String): WorkoutScheduleSettings? {
        val value = raw.trim().lowercase()
        if (value.startsWith("interval")) {
            val days = value.removePrefix("interval").trim().removeSuffix("days").removeSuffix("day").trim().toIntOrNull()
                ?: return null
            if (days !in 1..7) return null
            return WorkoutScheduleSettings(mode = ScheduleMode.INTERVAL, intervalDays = days)
        }
        val tokens = value.split(',', ' ', '/', '·').map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        val weekdays = tokens.map { token ->
            when (token) {
                "mon", "monday" -> 1
                "tue", "tues", "tuesday" -> 2
                "wed", "wednesday" -> 3
                "thu", "thur", "thurs", "thursday" -> 4
                "fri", "friday" -> 5
                "sat", "saturday" -> 6
                "sun", "sunday" -> 7
                else -> return null
            }
        }.toSet()
        return WorkoutScheduleSettings(mode = ScheduleMode.WEEKDAYS, weekdays = weekdays)
    }

    private fun parseWeight(raw: String): Double? {
        val match = WEIGHT.matchEntire(raw) ?: return null
        val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        if (value < 0.0) return null
        val unit = WeightUnit.fromCode(match.groupValues[2].ifEmpty { WeightUnit.KG.code })
        return WeightMath.toKg(value, unit)
    }

    private fun customId(name: String): String = "custom-" + ExerciseIds.slug(name)

    private fun stableExerciseName(rawName: String): String {
        val parts = rawName.split('|').map { it.trim() }
        val tagged = taggedParts(parts)
        if (tagged.isNotEmpty()) {
            tagged.firstOrNull { it.first == LocaleTags.FALLBACK }?.let { return it.second }
            tagged.firstOrNull { LocaleTags.language(it.first) == LocaleTags.FALLBACK }?.let { return it.second }
            return tagged.first().second
        }
        if (parts.size == 1) return parts.first()
        return parts.getOrNull(1)?.takeUnless { it.isEmpty() } ?: parts.first()
    }

    private fun taggedParts(parts: List<String>): List<Pair<String, String>> = parts.mapNotNull { part ->
        val match = LOCALE_TAG.find(part) ?: return@mapNotNull null
        val tag = LocaleTags.normalize(match.groupValues[1])
        val text = part.substring(match.range.last + 1).trim()
        if (tag.isEmpty() || text.isEmpty()) null else tag to text
    }

    private fun localized(raw: String, locale: String): String {
        val parts = raw.split('|').map { it.trim() }
        if (parts.any { LOCALE_TAG.containsMatchIn(it) }) {
            val tagged = taggedParts(parts)
            if (tagged.isEmpty()) return ""
            val byLocale = linkedMapOf<String, String>()
            for ((tag, text) in tagged) {
                if (!byLocale.containsKey(tag)) byLocale[tag] = text
            }
            LocaleTags.matchLocale(locale, byLocale.keys)?.let { return byLocale.getValue(it) }
            LocaleTags.matchLocale(LocaleTags.FALLBACK, byLocale.keys)?.let { return byLocale.getValue(it) }
            return byLocale.values.first()
        }
        if (parts.size == 1) return parts.first()
        return legacyLocalized(parts, locale)
    }

    /**
     * Legacy untagged "Korean | English | Vietnamese" order for older custom programs.
     * Do not add new languages here: new template text must use [locale] tags.
     */
    private fun legacyLocalized(parts: List<String>, locale: String): String {
        val order = when (LocaleTags.language(locale)) {
            "ko" -> listOf(0, 1, 2)
            "vi" -> listOf(2, 1, 0)
            else -> listOf(1, 0, 2)
        }
        for (index in order) {
            val value = parts.getOrNull(index)
            if (!value.isNullOrEmpty()) return value
        }
        return parts.firstOrNull().orEmpty()
    }
}

/**
 * Checks a localized built-in program against the canonical English program and keeps
 * custom exercise IDs from the canonical template. Display text is never changed.
 * Throws [IllegalArgumentException] when the workout structure differs.
 */
fun alignBuiltInProgram(program: WorkoutProgram, canonical: WorkoutProgram): WorkoutProgram {
    require(program.schedule == canonical.schedule) { "schedule does not match the built-in template" }
    require(program.days.size == canonical.days.size) { "day count does not match the built-in template" }
    val days = program.days.mapIndexed { dayIndex, day ->
        val expectedDay = canonical.days[dayIndex]
        require(day.exercises.size == expectedDay.exercises.size) {
            "exercise count does not match the built-in template on day ${dayIndex + 1}"
        }
        val exercises = day.exercises.mapIndexed { exerciseIndex, exercise ->
            val expected = expectedDay.exercises[exerciseIndex]
            val where = "day ${dayIndex + 1}, exercise ${exerciseIndex + 1}"
            require((exercise.nameKey != null) == (expected.nameKey != null)) {
                "built-in or custom exercise type differs at $where"
            }
            if (expected.nameKey != null) {
                require(exercise.id == expected.id) { "built-in exercise differs at $where" }
            }
            require(exercise.type == expected.type) { "exercise type differs at $where" }
            require(exercise.sets == expected.sets) { "sets differ at $where" }
            require(exercise.reps == expected.reps) { "reps or time differ at $where" }
            require(sameWeight(exercise.defaultWeightKg, expected.defaultWeightKg)) {
                "starting weight differs at $where"
            }
            require(sameOptionalWeight(exercise.incrementKg, expected.incrementKg)) {
                "increment differs at $where"
            }
            require(exercise.restSeconds == expected.restSeconds) { "rest differs at $where" }
            require(sameWeight(exercise.loadPercent, expected.loadPercent)) {
                "load percent differs at $where"
            }
            if (expected.nameKey == null) exercise.copy(id = expected.id) else exercise
        }
        day.copy(exercises = exercises)
    }
    return program.copy(days = days)
}

private fun sameWeight(a: Double, b: Double): Boolean = kotlin.math.abs(a - b) < 1e-6

private fun sameOptionalWeight(a: Double?, b: Double?): Boolean =
    if (a == null || b == null) a == b else sameWeight(a, b)

/** Small text edits for a stored template, used by the quick actions in Programs. */
object ProgramTemplateEditor {
    /**
     * Replaces the exercise name in the selected day and exercise position.
     * Keeps the rest of the line (sets, reps, weight, increment, rest) and all comments.
     * Returns null for a blank name, a name with a slash, or an invalid position.
     */
    fun replaceExerciseName(
        text: String,
        dayIndex: Int,
        exerciseIndex: Int,
        newName: String,
    ): String? {
        val name = newName.trim()
        if (name.isEmpty() || name.contains('/') || name.contains('\n') || name.contains('\r')) return null
        if (dayIndex < 0 || exerciseIndex < 0) return null
        val lines = text.lines().toMutableList()
        var day = -1
        var exercise = 0
        for (index in lines.indices) {
            val raw = lines[index]
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("//")) continue
            if (trimmed.startsWith("##")) {
                day += 1
                exercise = 0
                continue
            }
            if (trimmed.startsWith("#") || day < 0) continue
            if (day == dayIndex && exercise == exerciseIndex) {
                val slash = raw.indexOf('/')
                if (slash < 0) return null
                val indent = raw.takeWhile { it.isWhitespace() }
                val beforeSlash = raw.substring(indent.length, slash)
                val gap = beforeSlash.takeLastWhile { it == ' ' || it == '\t' }.ifEmpty { " " }
                lines[index] = indent + name + gap + raw.substring(slash)
                return lines.joinToString("\n")
            }
            exercise += 1
        }
        return null
    }
}
