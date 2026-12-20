package com.studioeaglestone.freelift.i18n

import com.studioeaglestone.freelift.core.LocaleTags
import org.json.JSONObject

data class LanguagePack(
    val locale: String,
    val name: String,
    val strings: Map<String, String>,
    val englishName: String = name,
    val exerciseAliases: Map<String, List<String>> = emptyMap(),
)

fun parseLanguagePack(json: String): LanguagePack {
    val root = JSONObject(json)
    val locale = LocaleTags.normalize(root.optString("locale"))
    require(locale.isNotEmpty()) { "locale is required" }
    val name = root.optString("name").trim()
    require(name.isNotEmpty()) { "name is required" }

    val strings = mutableMapOf<String, String>()

    fun flatten(obj: JSONObject, prefix: String) {
        for (key in obj.keys()) {
            val path = if (prefix.isEmpty()) key else "$prefix.$key"
            when (val value = obj.get(key)) {
                is JSONObject -> flatten(value, path)
                is String -> {
                    require(value.isNotBlank()) { "strings.$path must not be blank" }
                    strings[path] = value
                }
                else -> throw IllegalArgumentException("strings.$path must be a string or object")
            }
        }
    }

    val rootStrings = root.optJSONObject("strings")
        ?: throw IllegalArgumentException("strings object is required")
    flatten(rootStrings, "")

    val aliases = mutableMapOf<String, List<String>>()
    root.optJSONObject("exerciseAliases")?.let { group ->
        for (id in group.keys()) {
            val values = group.optJSONArray(id)
                ?: throw IllegalArgumentException("exerciseAliases.$id must be an array")
            if (values.length() == 0) {
                throw IllegalArgumentException("exerciseAliases.$id must not be empty")
            }
            val names = (0 until values.length()).map { index ->
                val value = values.opt(index)
                if (value !is String) {
                    throw IllegalArgumentException("exerciseAliases.$id must contain strings")
                }
                val trimmed = value.trim()
                require(trimmed.isNotEmpty()) { "exerciseAliases.$id must contain non-empty strings" }
                trimmed
            }
            aliases[id] = names
        }
    }

    return LanguagePack(
        locale = locale,
        name = name,
        strings = strings,
        englishName = root.optString("englishName").trim().ifBlank { name },
        exerciseAliases = aliases,
    )
}

/** Resolves strings for the current language, falling back to English. */
class AppStrings(
    private val packs: Map<String, LanguagePack>,
    val current: LanguagePack,
) {
    operator fun get(key: String): String =
        current.strings[key]
            ?: packs[FALLBACK_LOCALE]?.strings?.get(key)
            ?: key

    fun format(key: String, vararg args: Pair<String, String>): String {
        var text = get(key)
        for ((name, value) in args) text = text.replace("{$name}", value)
        return text
    }

    companion object {
        const val FALLBACK_LOCALE = LocaleTags.FALLBACK
    }
}
