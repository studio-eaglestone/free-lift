package com.studioeaglestone.freelift.i18n

import android.content.Context
import android.os.LocaleList
import android.util.Log
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.LocaleTags

class LanguageRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val packs: Map<String, LanguagePack> by lazy { loadPacks() }

    val exerciseCatalog: ExerciseCatalog by lazy { buildExerciseCatalog(packs.values) }

    fun initialLocale(): String {
        val rawSaved = prefs.getString(KEY_LOCALE, null)
        val saved = rawSaved?.let(::normalizeLocale)
        if (rawSaved != null && saved != null && rawSaved != saved) saveLocale(saved)
        val savedPack = saved?.let { LocaleTags.matchLocale(it, packs.keys) }
        if (savedPack != null) return savedPack
        return systemLocale()
    }

    fun systemLocale(): String {
        val deviceTags = LocaleList.getDefault().let { list ->
            (0 until list.size()).map { index -> list[index].toLanguageTag() }
        }
        return LocaleTags.resolveLocale(deviceTags, packs.keys, AppStrings.FALLBACK_LOCALE).orEmpty()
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
        val resolved = LocaleTags.resolveLocale(listOf(normalized), packs.keys, AppStrings.FALLBACK_LOCALE)
        val current = resolved?.let { packs[it] }
            ?: LanguagePack(normalized, normalized, emptyMap())
        return AppStrings(packs, current)
    }

    private fun normalizeLocale(locale: String): String =
        if (locale == LEGACY_KOREAN_LOCALE) KOREAN_LOCALE else locale

    private fun loadPacks(): Map<String, LanguagePack> {
        val result = linkedMapOf<String, LanguagePack>()
        val fileNames = appContext.assets.list("").orEmpty()
            .filter { it.endsWith(".json") }
            .sorted()
        for (fileName in fileNames) {
            val pack = runCatching {
                val json = appContext.assets.open(fileName)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                parseLanguagePack(json)
            }.getOrElse { error ->
                Log.w(TAG, "Skipping language pack $fileName: ${error.message}")
                null
            } ?: continue
            if (result.containsKey(pack.locale)) {
                Log.w(TAG, "Skipping language pack $fileName: duplicate locale ${pack.locale}")
                continue
            }
            result[pack.locale] = pack
        }
        return result
    }

    private companion object {
        const val TAG = "LanguageRepository"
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
