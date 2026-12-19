package com.studioeaglestone.freelift.core

/**
 * Removes text from an old third-party app from saved data and imported backups.
 * User-written custom exercise names are left unchanged.
 */
object LegacyBrandCleanup {
    private const val LEGACY_BRAND = "Liftosaur"
    private const val GENERIC_DESCRIPTION =
        "스크립트에서 가져온 프로그램입니다. | Program imported from a script."
    private val BRAND_PATTERN = Regex(LEGACY_BRAND, RegexOption.IGNORE_CASE)
    private val MULTI_SPACE = Regex("[ \\t]{2,}")
    private val PIPE_SPACING = Regex("\\s*\\|\\s*")

    fun containsBrand(text: String): Boolean =
        text.contains(LEGACY_BRAND, ignoreCase = true)

    fun cleanText(text: String): String {
        if (!containsBrand(text)) return text
        return text.replace(BRAND_PATTERN, "")
            .replace(MULTI_SPACE, " ")
            .replace(PIPE_SPACING, " | ")
            .trim()
            .trim('|', '-', ':', ' ')
    }

    fun cleanTemplate(text: String): String {
        if (!containsBrand(text)) return text
        return text.lines().joinToString("\n") { line ->
            if (!containsBrand(line)) {
                line
            } else {
                val trimmed = line.trimStart()
                val indent = line.substring(0, line.length - trimmed.length)
                when {
                    trimmed.startsWith("description:", ignoreCase = true) ->
                        "$indent" + "description: " + cleanDescription(trimmed.substringAfter(':'))

                    trimmed.startsWith("name:", ignoreCase = true) -> {
                        val value = cleanText(trimmed.substringAfter(':'))
                        "$indent" + "name: " + value.ifBlank { "FreeLift" }
                    }

                    trimmed.startsWith("##") -> {
                        val value = cleanText(trimmed.removePrefix("##"))
                        "$indent" + "## " + value.ifBlank { "Workout" }
                    }

                    else -> line
                }
            }
        }
    }

    private fun cleanDescription(value: String): String {
        if (!containsBrand(value)) return value.trim()
        val lower = value.lowercase()
        val isLegacyGenerated = lower.contains("스크립트에서 가져온 프로그램") ||
            lower.contains("imported from a script")
        if (isLegacyGenerated) return GENERIC_DESCRIPTION
        return value.split('|').joinToString(" | ") { part -> cleanText(part) }
            .trim('|', ' ')
    }

    fun cleanSessions(sessions: List<WorkoutSession>): List<WorkoutSession> {
        if (sessions.none { containsBrand(it.dayTitle) }) return sessions
        return sessions.map { session ->
            if (!containsBrand(session.dayTitle)) {
                session
            } else {
                session.copy(dayTitle = cleanText(session.dayTitle))
            }
        }
    }

    fun cleanData(data: AppData): AppData {
        val programs = if (data.customPrograms.values.any(::containsBrand)) {
            data.customPrograms.mapValues { (_, text) -> cleanTemplate(text) }
        } else {
            data.customPrograms
        }
        val history = cleanSessions(data.history)
        if (programs == data.customPrograms && history == data.history) return data
        return data.copy(customPrograms = programs, history = history)
    }
}
