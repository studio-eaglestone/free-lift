package com.studioeaglestone.freelift.i18n

import org.json.JSONObject

data class LanguagePack(
    val locale: String,
    val name: String,
    val version: Int,
    val strings: Map<String, String>,
)

fun parseLanguagePack(json: String): LanguagePack {
    val root = JSONObject(json)
    val strings = mutableMapOf<String, String>()

    fun flatten(obj: JSONObject, prefix: String) {
        for (key in obj.keys()) {
            val path = if (prefix.isEmpty()) key else "$prefix.$key"
            when (val value = obj.get(key)) {
                is JSONObject -> flatten(value, path)
                is String -> strings[path] = value
            }
        }
    }

    root.optJSONObject("strings")?.let { flatten(it, "") }

    return LanguagePack(
        locale = root.optString("locale"),
        name = root.optString("name"),
        version = root.optInt("version", 1),
        strings = strings,
    )
}

/** Resolves strings for the current language, falling back to Korean. */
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
        const val FALLBACK_LOCALE = "kr"
    }
}
