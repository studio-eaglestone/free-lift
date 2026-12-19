package com.studioeaglestone.freelift.core

import java.util.Locale

/**
 * BCP 47 language tag helpers shared by language packs, template text, and date formatting.
 *
 * Lookup order: exact tag, language-script, language-region, language-only pack, then the
 * closest pack with the same base language (preferring the requested or likely script, then
 * region). Returns null when nothing shares the language.
 */
object LocaleTags {
    const val FALLBACK = "en"

    // Small CLDR likely-subtag subset for languages whose script depends on the region.
    private val LIKELY_SCRIPTS = mapOf(
        "zh" to mapOf(
            "CN" to "Hans",
            "SG" to "Hans",
            "MY" to "Hans",
            "TW" to "Hant",
            "HK" to "Hant",
            "MO" to "Hant",
        ),
    )
    private val DEFAULT_SCRIPTS = mapOf("zh" to "Hans")

    fun normalize(tag: String): String {
        val parts = tag.trim().replace('_', '-').split('-').filter { it.isNotEmpty() }
        if (parts.isEmpty()) return ""
        return parts.mapIndexed { index, raw ->
            when {
                index == 0 -> raw.lowercase(Locale.ROOT)
                raw.length == 4 && raw.all { it.isLetter() } ->
                    raw.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
                raw.length == 2 && raw.all { it.isLetter() } -> raw.uppercase(Locale.ROOT)
                else -> raw.lowercase(Locale.ROOT)
            }
        }.joinToString("-")
    }

    fun language(tag: String): String = parse(tag).language

    fun script(tag: String): String? = parse(tag).script

    fun region(tag: String): String? = parse(tag).region

    fun lookupKeys(tag: String): List<String> {
        val parts = parse(tag)
        if (parts.normalized.isEmpty()) return emptyList()
        val keys = linkedSetOf(parts.normalized)
        parts.script?.let { keys += "${parts.language}-$it" }
        parts.region?.let { keys += "${parts.language}-$it" }
        keys += parts.language
        return keys.toList()
    }

    fun matchLocale(requestedTag: String, availableLocales: Collection<String>): String? {
        val requested = parse(requestedTag)
        if (requested.normalized.isEmpty() || availableLocales.isEmpty()) return null
        val candidates = availableLocales
            .map { it to parse(it) }
            .filter { it.second.normalized.isNotEmpty() }
        if (candidates.isEmpty()) return null
        val byTag = linkedMapOf<String, String>()
        for ((original, parts) in candidates) {
            if (!byTag.containsKey(parts.normalized)) byTag[parts.normalized] = original
        }
        for (key in lookupKeys(requested.normalized)) {
            byTag[key]?.let { return it }
        }
        val sameLanguage = candidates.filter { it.second.language == requested.language }
        if (sameLanguage.isEmpty()) return null
        val wantedScript = requested.script ?: likelyScript(requested.language, requested.region)
        val wantedRegion = requested.region
        return sameLanguage.minWithOrNull(
            compareBy<Pair<String, TagParts>>(
                { (_, parts) -> if (wantedScript == null || parts.script == wantedScript) 0 else 1 },
                { (_, parts) -> if (wantedRegion == null || parts.region == wantedRegion) 0 else 1 },
                { (_, parts) -> parts.normalized },
            ),
        )?.first
    }

    /** Picks the first matching requested tag, then the fallback pack, then the first sorted pack. */
    fun resolveLocale(
        requestedTags: List<String>,
        availableLocales: Collection<String>,
        fallbackTag: String = FALLBACK,
    ): String? {
        for (tag in requestedTags) {
            matchLocale(tag, availableLocales)?.let { return it }
        }
        return matchLocale(fallbackTag, availableLocales)
            ?: availableLocales.minWithOrNull(compareBy { normalize(it) })
    }

    private fun likelyScript(language: String, region: String?): String? =
        region?.let { LIKELY_SCRIPTS[language]?.get(it) } ?: DEFAULT_SCRIPTS[language]

    private data class TagParts(
        val normalized: String,
        val language: String,
        val script: String?,
        val region: String?,
    )

    private fun parse(tag: String): TagParts {
        val normalized = normalize(tag)
        if (normalized.isEmpty()) return TagParts("", "", null, null)
        val subtags = normalized.split('-')
        val extras = subtags.drop(1)
        return TagParts(
            normalized = normalized,
            language = subtags.first(),
            script = extras.firstOrNull { subtag ->
                subtag.length == 4 && subtag.all { it.isLetter() }
            },
            region = extras.firstOrNull { subtag ->
                (subtag.length == 2 && subtag.all { it.isLetter() }) ||
                    (subtag.length == 3 && subtag.all { it.isDigit() })
            },
        )
    }
}
