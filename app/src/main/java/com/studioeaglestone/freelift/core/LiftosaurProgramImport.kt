package com.studioeaglestone.freelift.core

data class LiftosaurProgramExercise(
    val name: String,
    val sets: Int,
    val reps: Int,
    val weightValue: Double?,
    val weightUnit: String,
    val incrementValue: Double?,
    val incrementUnit: String,
)

data class LiftosaurProgramDay(
    val title: String,
    val exercises: List<LiftosaurProgramExercise>,
)

/**
 * Converts a Liftosaur planner script (copied from the Liftosaur app) into a FreeLift program template.
 * Example line: "Squat / 5x5 / 67.5kg / warmup: 1x5 20kg / progress: lp(2.5kg, ...)"
 */
object LiftosaurProgramImport {
    private val SETS_REPS = Regex("^(\\d+)\\s*[xX×]\\s*(\\d+)(?:\\s*[-–~]\\s*\\d+)?$")
    private val WEIGHT = Regex("^(\\d+(?:[.,]\\d+)?)\\s*(kg|lb)?$", RegexOption.IGNORE_CASE)
    private val INCREMENT_LP = Regex("lp\\s*\\(\\s*(\\d+(?:[.,]\\d+)?)\\s*(kg|lb)", RegexOption.IGNORE_CASE)
    private val INCREMENT_CUSTOM = Regex("increment\\s*:\\s*(\\d+(?:[.,]\\d+)?)\\s*(kg|lb)", RegexOption.IGNORE_CASE)

    fun parse(text: String): List<LiftosaurProgramDay>? {
        val trimmed = text.trim().removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) return null
        val days = mutableListOf<LiftosaurProgramDay>()
        var currentTitle: String? = null
        var currentExercises = mutableListOf<LiftosaurProgramExercise>()
        var sawDayHeading = false

        fun flush() {
            val title = currentTitle
            if (title != null && currentExercises.isNotEmpty()) {
                days += LiftosaurProgramDay(title, currentExercises.toList())
            }
            currentExercises = mutableListOf()
        }

        for (rawLine in trimmed.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("##")) {
                flush()
                val title = line.removePrefix("##").trim().substringBefore('|').trim()
                if (title.isEmpty()) return null
                currentTitle = title
                sawDayHeading = true
                continue
            }
            if (line.startsWith("#")) continue
            if (currentTitle == null) {
                if (line.contains(':')) return null
                continue
            }
            val exercise = parseExercise(line) ?: continue
            currentExercises += exercise
        }
        flush()
        if (!sawDayHeading || days.isEmpty()) return null
        return days
    }

    fun toFreeLiftTemplate(
        days: List<LiftosaurProgramDay>,
        name: String,
        description: String,
    ): String {
        val builder = StringBuilder()
        builder.append("name: ").append(name).append('\n')
        if (description.isNotBlank()) builder.append("description: ").append(description).append('\n')
        builder.append("# Week 1\n")
        days.forEach { day ->
            builder.append("## ").append(day.title).append('\n')
            day.exercises.forEach { exercise ->
                val parts = mutableListOf(
                    exercise.name,
                    "${exercise.sets}x${exercise.reps}",
                )
                val weight = exercise.weightValue
                if (weight != null) {
                    parts += "${formatNumber(weight)}${exercise.weightUnit.ifBlank { "kg" }}"
                } else {
                    parts += "20kg"
                }
                exercise.incrementValue?.let { value ->
                    parts += "+${formatNumber(value)}${exercise.incrementUnit.ifBlank { "kg" }}"
                }
                builder.append(parts.joinToString(" / ")).append('\n')
            }
            builder.append('\n')
        }
        return builder.toString().trim()
    }

    private fun parseExercise(line: String): LiftosaurProgramExercise? {
        val parts = line.split('/').map { it.trim() }
        if (parts.size < 2) return null
        val name = parts[0]
        if (name.isEmpty() || name.contains(':')) return null
        val setsReps = SETS_REPS.matchEntire(parts[1]) ?: return null
        val sets = setsReps.groupValues[1].toIntOrNull()?.takeIf { it in 1..50 } ?: return null
        val reps = setsReps.groupValues[2].toIntOrNull()?.takeIf { it in 1..200 } ?: return null

        var weightValue: Double? = null
        var weightUnit = "kg"
        val weightField = parts.getOrNull(2).orEmpty()
        WEIGHT.matchEntire(weightField)?.let { match ->
            weightValue = match.groupValues[1].replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
            weightUnit = match.groupValues[2].ifBlank { "kg" }.lowercase()
        }
        val incrementMatch = INCREMENT_LP.find(line) ?: INCREMENT_CUSTOM.find(line)
        val incrementValue = incrementMatch?.groupValues?.get(1)
            ?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it > 0.0 }
        val incrementUnit = incrementMatch?.groupValues?.get(2)?.ifBlank { "kg" }?.lowercase() ?: "kg"
        return LiftosaurProgramExercise(
            name = name,
            sets = sets,
            reps = reps,
            weightValue = weightValue,
            weightUnit = weightUnit,
            incrementValue = incrementValue,
            incrementUnit = incrementUnit,
        )
    }

    private fun formatNumber(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
}
