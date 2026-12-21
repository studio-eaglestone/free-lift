package com.studioeaglestone.freelift.content

import com.studioeaglestone.freelift.core.AchievementDefinition
import com.studioeaglestone.freelift.core.AchievementMetric
import com.studioeaglestone.freelift.core.BUILT_IN_TEMPLATE_IDS
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.ProgramTemplateParser
import com.studioeaglestone.freelift.core.alignBuiltInProgram
import com.studioeaglestone.freelift.core.localizedContentText
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

const val CONTENT_SCHEMA = 1
const val MAX_CONTENT_CATALOG_BYTES = 512 * 1024
const val MAX_ACHIEVEMENTS = 100
const val MAX_PROGRAMS = 50
private const val MAX_TEMPLATE_BYTES = 32 * 1024

private val CONTENT_ID = Regex("^[a-z0-9][a-z0-9_-]*$")
private val LOCALE_KEY = Regex("^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$")
private val HANGUL = Regex("[\\uAC00-\\uD7A3]")
private val LOCALE_TAG_MARKER = Regex("\\[[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})?]")
private val PROGRAM_LEVELS = setOf("beginner", "intermediate", "advanced")
private val PROGRAM_PROGRESSION = setOf("session", "weekly")

enum class ProgramLevel(val code: String) {
    BEGINNER("beginner"),
    INTERMEDIATE("intermediate"),
    ADVANCED("advanced");

    companion object {
        fun fromCode(code: String): ProgramLevel? = entries.firstOrNull { it.code == code }
    }
}

enum class ContentProgression(val code: String) {
    SESSION("session"),
    WEEKLY("weekly");

    companion object {
        fun fromCode(code: String): ContentProgression? = entries.firstOrNull { it.code == code }
    }
}

/** A downloadable 5×5 program with one single-language template per locale. */
data class ContentProgram(
    val id: String,
    val level: ProgramLevel,
    val progression: ContentProgression,
    val recommendedWeeks: Int,
    val fit: Map<String, String>,
    val templates: Map<String, String>,
) {
    fun fit(locale: String): String = localizedContentText(fit, locale)

    fun template(locale: String, exerciseCatalog: ExerciseCatalog): TemplateText? {
        val key = com.studioeaglestone.freelift.core.LocaleTags.matchLocale(locale, templates.keys)
            ?: com.studioeaglestone.freelift.core.LocaleTags.FALLBACK
        val text = templates[key] ?: templates[com.studioeaglestone.freelift.core.LocaleTags.FALLBACK]
            ?: return null
        val canonical = templates[com.studioeaglestone.freelift.core.LocaleTags.FALLBACK] ?: return null
        return TemplateText(text = text, canonicalEnglishText = canonical)
    }
}

data class TemplateText(
    val text: String,
    val canonicalEnglishText: String,
)

data class ContentCatalog(
    val schema: Int,
    val version: Int,
    val achievements: List<AchievementDefinition>,
    val programs: List<ContentProgram>,
)

/** Parses and validates the content catalogue without trusting remote input. */
fun parseContentCatalog(json: String, exerciseCatalog: ExerciseCatalog): ContentCatalog {
    require(json.toByteArray(Charsets.UTF_8).size <= MAX_CONTENT_CATALOG_BYTES) { "catalog is too large" }
    val root = JSONObject(json)
    val schema = root.optInt("schema", -1)
    require(schema == CONTENT_SCHEMA) { "unsupported content schema: $schema" }
    val version = root.optInt("version", -1)
    require(version >= 1) { "content version is invalid" }

    val achievementArray = root.optJSONArray("achievements")
        ?: throw IllegalArgumentException("achievements array is required")
    require(achievementArray.length() in 1..MAX_ACHIEVEMENTS) { "achievement count is invalid" }
    val achievements = mutableListOf<AchievementDefinition>()
    val achievementIds = mutableSetOf<String>()
    for (index in 0 until achievementArray.length()) {
        val obj = achievementArray.optJSONObject(index)
            ?: throw IllegalArgumentException("achievement $index is not an object")
        val id = obj.optString("id")
        require(CONTENT_ID.matches(id)) { "invalid achievement id: $id" }
        require(achievementIds.add(id)) { "duplicate achievement id: $id" }
        val metric = AchievementMetric.fromCode(obj.optString("metric"))
            ?: throw IllegalArgumentException("invalid achievement metric for $id")
        val target = obj.optInt("target", -1)
        require(target in 1..1_000_000) { "invalid achievement target for $id" }
        achievements += AchievementDefinition(
            id = id,
            metric = metric,
            target = target,
            title = parseLocalizedText(obj.optJSONObject("title"), "achievement $id title", maxLength = 80),
            description = parseLocalizedText(obj.optJSONObject("description"), "achievement $id description", maxLength = 200),
        )
    }

    val programArray = root.optJSONArray("programs")
        ?: throw IllegalArgumentException("programs array is required")
    require(programArray.length() in 1..MAX_PROGRAMS) { "program count is invalid" }
    val programs = mutableListOf<ContentProgram>()
    val programIds = mutableSetOf<String>()
    for (index in 0 until programArray.length()) {
        val obj = programArray.optJSONObject(index)
            ?: throw IllegalArgumentException("program $index is not an object")
        val id = obj.optString("id")
        require(CONTENT_ID.matches(id)) { "invalid program id: $id" }
        require(id !in BUILT_IN_TEMPLATE_IDS) { "program id conflicts with a built-in program: $id" }
        require(programIds.add(id)) { "duplicate program id: $id" }
        val level = ProgramLevel.fromCode(obj.optString("level"))
            ?: throw IllegalArgumentException("invalid program level for $id")
        val progression = ContentProgression.fromCode(obj.optString("progression"))
            ?: throw IllegalArgumentException("invalid program progression for $id")
        val recommendedWeeks = obj.optInt("recommendedWeeks", -1)
        require(recommendedWeeks in 1..52) { "invalid recommendedWeeks for $id" }
        val fit = parseLocalizedText(obj.optJSONObject("fit"), "program $id fit", maxLength = 120)
        val templates = parseTemplates(id, obj.optJSONObject("template"), exerciseCatalog)
        programs += ContentProgram(
            id = id,
            level = level,
            progression = progression,
            recommendedWeeks = recommendedWeeks,
            fit = fit,
            templates = templates,
        )
    }
    return ContentCatalog(schema = schema, version = version, achievements = achievements, programs = programs)
}

private fun parseLocalizedText(obj: JSONObject?, label: String, maxLength: Int): Map<String, String> {
    require(obj != null) { "$label is required" }
    val result = linkedMapOf<String, String>()
    val keys = obj.keys()
    while (keys.hasNext()) {
        val locale = keys.next()
        require(LOCALE_KEY.matches(locale)) { "$label has an invalid locale: $locale" }
        val raw = obj.opt(locale)
        require(raw is String) { "$label.$locale must be a string" }
        val value = raw.trim()
        require(value.isNotEmpty() && value.length <= maxLength) { "$label.$locale has an invalid length" }
        if (Locale.forLanguageTag(locale).language != "ko") {
            require(!HANGUL.containsMatchIn(value)) { "$label.$locale must not contain Korean text" }
        }
        result[locale] = value
    }
    require("en" in result) { "$label must include English text" }
    return result
}

private fun parseTemplates(
    programId: String,
    obj: JSONObject?,
    exerciseCatalog: ExerciseCatalog,
): Map<String, String> {
    require(obj != null) { "program $programId template is required" }
    val templates = linkedMapOf<String, String>()
    val keys = obj.keys()
    while (keys.hasNext()) {
        val locale = keys.next()
        require(LOCALE_KEY.matches(locale)) { "program $programId template has an invalid locale: $locale" }
        val raw = obj.opt(locale)
        val text = when (raw) {
            is String -> raw
            is JSONArray -> (0 until raw.length()).joinToString("\n") { index ->
                val line = raw.opt(index)
                require(line is String) { "program $programId template.$locale lines must be strings" }
                line
            }
            else -> throw IllegalArgumentException("program $programId template.$locale is invalid")
        }.trim()
        require(text.isNotEmpty()) { "program $programId template.$locale is empty" }
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_TEMPLATE_BYTES) {
            "program $programId template.$locale is too large"
        }
        require(!LOCALE_TAG_MARKER.containsMatchIn(text)) {
            "program $programId template.$locale must use a single language"
        }
        if (Locale.forLanguageTag(locale).language != "ko") {
            require(!HANGUL.containsMatchIn(text)) { "program $programId template.$locale contains Korean text" }
        }
        templates[locale] = text
    }
    val english = templates["en"] ?: throw IllegalArgumentException("program $programId needs an English template")
    val canonical = ProgramTemplateParser.parse(programId, english, "en", exerciseCatalog)
    require(canonical.isValid && canonical.program != null) {
        "program $programId English template is invalid: ${canonical.errors.firstOrNull()?.messageKey.orEmpty()}"
    }
    for ((locale, text) in templates) {
        val parsed = ProgramTemplateParser.parse(programId, text, locale, exerciseCatalog)
        require(parsed.isValid && parsed.program != null) {
            "program $programId template.$locale is invalid: ${parsed.errors.firstOrNull()?.messageKey.orEmpty()}"
        }
        if (locale != "en") {
            try {
                alignBuiltInProgram(parsed.program, canonical.program!!)
            } catch (error: IllegalArgumentException) {
                throw IllegalArgumentException("program $programId template.$locale does not match English: ${error.message}")
            }
        }
    }
    return templates
}
