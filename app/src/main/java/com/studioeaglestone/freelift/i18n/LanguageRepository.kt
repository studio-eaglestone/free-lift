package com.studioeaglestone.freelift.i18n

import android.content.Context
import java.util.Locale

class LanguageRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val packs: Map<String, LanguagePack> by lazy { loadPacks() }

    fun initialLocale(): String {
        val saved = prefs.getString(KEY_LOCALE, null)
        if (saved != null && packs.containsKey(saved)) return saved

        val deviceLanguage = Locale.getDefault().language
        val deviceLocale = if (deviceLanguage == "ko") "kr" else deviceLanguage
        return when {
            packs.containsKey(deviceLocale) -> deviceLocale
            packs.containsKey(AppStrings.FALLBACK_LOCALE) -> AppStrings.FALLBACK_LOCALE
            else -> packs.keys.firstOrNull().orEmpty()
        }
    }

    fun saveLocale(locale: String) {
        prefs.edit().putString(KEY_LOCALE, locale).apply()
    }

    fun stringsFor(locale: String): AppStrings {
        val current = packs[locale]
            ?: packs[AppStrings.FALLBACK_LOCALE]
            ?: packs.values.firstOrNull()
            ?: LanguagePack(locale, locale, 1, emptyMap())
        return AppStrings(packs, current)
    }

    private fun loadPacks(): Map<String, LanguagePack> {
        val assets = appContext.assets
        val files = assets.list("")
            ?.filter { it.endsWith(".json") }
            ?.sorted()
            .orEmpty()

        return files.mapNotNull { fileName ->
            runCatching {
                val json = assets.open(fileName)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                parseLanguagePack(json)
            }.getOrNull()
        }
            .filter { it.locale.isNotBlank() }
            .associateBy { it.locale }
    }

    private companion object {
        const val PREFS_NAME = "language_prefs"
        const val KEY_LOCALE = "locale"
    }
}
