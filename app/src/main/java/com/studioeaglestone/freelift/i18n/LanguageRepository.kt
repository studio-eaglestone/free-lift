package com.studioeaglestone.freelift.i18n

import android.content.Context
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.Exercises
import java.util.Locale

class LanguageRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val packs: Map<String, LanguagePack> by lazy { loadPacks() }

    val exerciseCatalog: ExerciseCatalog by lazy { buildExerciseCatalog(packs.values) }

    fun initialLocale(): String {
        val rawSaved = prefs.getString(KEY_LOCALE, null)
        val saved = rawSaved?.let(::normalizeLocale)
        if (rawSaved != null && saved != null && rawSaved != saved) saveLocale(saved)
        if (saved != null && packs.containsKey(saved)) return saved
        return systemLocale()
    }

    fun systemLocale(): String {
        val deviceLanguage = Locale.getDefault().language
        return when {
            packs.containsKey(deviceLanguage) -> deviceLanguage
            packs.containsKey(AppStrings.FALLBACK_LOCALE) -> AppStrings.FALLBACK_LOCALE
            else -> packs.keys.firstOrNull().orEmpty()
        }
    }

    fun isFollowingSystem(): Boolean = prefs.getString(KEY_LOCALE, null) == null

    fun saveLocale(locale: String) {
        prefs.edit().putString(KEY_LOCALE, normalizeLocale(locale)).apply()
    }

    fun clearLocale() {
        prefs.edit().remove(KEY_LOCALE).apply()
    }

    fun stringsFor(locale: String): AppStrings {
        val normalized = normalizeLocale(locale)
        val current = packs[normalized]
            ?: packs[AppStrings.FALLBACK_LOCALE]
            ?: packs.values.firstOrNull()
            ?: LanguagePack(normalized, normalized, emptyMap())
        return AppStrings(packs, current)
    }

    private fun normalizeLocale(locale: String): String =
        if (locale == LEGACY_KOREAN_LOCALE) KOREAN_LOCALE else locale

    private fun loadPacks(): Map<String, LanguagePack> =
        appContext.assets.list("")
            .orEmpty()
            .filter { it.endsWith(".json") }
            .mapNotNull { fileName ->
                runCatching {
                    val json = appContext.assets.open(fileName)
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                    parseLanguagePack(json)
                }.getOrNull()
            }
            .filter { it.locale.isNotBlank() }
            .associateBy { it.locale }

    private companion object {
        const val PREFS_NAME = "language_prefs"
        const val KEY_LOCALE = "locale"
        const val KOREAN_LOCALE = "ko"
        const val LEGACY_KOREAN_LOCALE = "kr"
    }
}

/** Merges display names and aliases from every language pack into one exercise lookup. */
fun buildExerciseCatalog(packs: Collection<LanguagePack>): ExerciseCatalog {
    val names = mutableMapOf<String, MutableSet<String>>()
    fun add(id: String, rawName: String) {
        val name = rawName.trim()
        if (name.isNotEmpty()) names.getOrPut(id) { linkedSetOf() } += name
    }
    for (pack in packs.sortedBy { it.locale }) {
        for (exercise in Exercises.all) {
            pack.strings["exercise.${exercise.id}"]?.let { add(exercise.id, it) }
            pack.exerciseAliases[exercise.id].orEmpty().forEach { alias -> add(exercise.id, alias) }
        }
    }
    return ExerciseCatalog(names)
}
