package com.studioeaglestone.freelift.i18n

import android.content.Context
import android.os.LocaleList
import android.util.Log
import com.studioeaglestone.freelift.BuildConfig
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.LocaleTags
import kotlinx.coroutines.flow.StateFlow

/**
 * Application-wide owner of language packs and the cached remote catalogue.
 * MainActivity, FreeLiftViewModel, and WorkoutReminderReceiver share one instance.
 */
class LanguageRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val bundledPacks: Map<String, LanguagePack> = loadBundledPacks()
    private val bundledTemplates: Map<String, Map<String, String>> =
        loadBundledTemplates(bundledPacks.keys)
    private val networkMonitor: NetworkMonitor = AndroidNetworkMonitor(appContext)
    private val manager = LanguagePackManager(
        bundledPacks = bundledPacks,
        store = SqliteLanguagePackStore(appContext),
        remote = GitHubLanguagePackRemote(
            transport = HttpURLConnectionTransport(),
            userAgent = "FreeLift/${BuildConfig.VERSION_NAME}",
        ),
        onWarning = { message -> Log.w(TAG, message) },
        bundledTemplates = bundledTemplates,
    )

    val state: StateFlow<LanguagePackState> = manager.state

    fun networkStatus(): NetworkStatus = networkMonitor.status()

    fun initialLocale(): String {
        val rawSaved = prefs.getString(KEY_LOCALE, null)
        if (rawSaved != null) {
            val saved = normalizeLocale(rawSaved)
            if (rawSaved != saved) saveLocale(saved)
            val savedPack = LocaleTags.matchLocale(saved, state.value.packs.keys)
            if (savedPack != null) return savedPack
            // The saved pack is gone (for example, its stored row failed validation).
            // Fall back to following the system language instead of leaving no row selected.
            clearLocale()
        }
        return systemLocale()
    }

    fun systemLocale(): String {
        val deviceTags = LocaleList.getDefault().let { list ->
            (0 until list.size()).map { index -> list[index].toLanguageTag() }
        }
        return LocaleTags.resolveLocale(
            deviceTags,
            state.value.packs.keys,
            AppStrings.FALLBACK_LOCALE,
        ).orEmpty()
    }

    fun isFollowingSystem(): Boolean = prefs.getString(KEY_LOCALE, null) == null

    fun savedLocale(): String? = prefs.getString(KEY_LOCALE, null)?.let(::normalizeLocale)

    /** Restores a saved language choice when its pack is available; otherwise follows the system. */
    fun restoreLocale(followSystem: Boolean, locale: String?): String {
        if (followSystem || locale.isNullOrBlank()) {
            clearLocale()
            return systemLocale()
        }
        val normalized = normalizeLocale(locale)
        val available = LocaleTags.matchLocale(normalized, state.value.packs.keys)
        if (available != null) {
            saveLocale(available)
            return available
        }
        clearLocale()
        return systemLocale()
    }

    fun saveLocale(locale: String) {
        prefs.edit().putString(KEY_LOCALE, normalizeLocale(locale)).apply()
    }

    fun clearLocale() {
        prefs.edit().remove(KEY_LOCALE).apply()
    }

    /** Clears the selected language and all downloaded language cache, returning to bundled packs. */
    fun resetAll(): Boolean {
        prefs.edit().clear().apply()
        return manager.clearAll()
    }

    fun stringsFor(locale: String): AppStrings {
        val packs = state.value.packs
        val normalized = normalizeLocale(locale)
        val resolved = LocaleTags.resolveLocale(listOf(normalized), packs.keys, AppStrings.FALLBACK_LOCALE)
        val current = resolved?.let { packs[it] }
            ?: LanguagePack(normalized, normalized, emptyMap())
        return AppStrings(packs, current)
    }

    /**
     * Returns clean built-in template text for [locale]. Missing templates fall back to bundled
     * English, per template ID.
     */
    fun builtInTemplatesFor(locale: String): Map<String, String> {
        val snapshot = state.value
        val normalized = normalizeLocale(locale)
        val resolved = LocaleTags.resolveLocale(
            listOf(normalized),
            snapshot.packs.keys,
            AppStrings.FALLBACK_LOCALE,
        )
        val fallback = snapshot.templates[AppStrings.FALLBACK_LOCALE].orEmpty()
        val localized = resolved?.let { snapshot.templates[it] }.orEmpty()
        return fallback + localized
    }

    suspend fun refreshCatalogue(): CatalogueOutcome = manager.refreshCatalogue()

    suspend fun downloadPack(locale: String): DownloadOutcome = manager.downloadPack(locale)

    fun removeDownloaded(locale: String): Boolean = manager.removeDownloaded(locale)

    private fun normalizeLocale(locale: String): String =
        if (locale == LEGACY_KOREAN_LOCALE) KOREAN_LOCALE else locale

    private fun loadBundledPacks(): Map<String, LanguagePack> {
        val result = linkedMapOf<String, LanguagePack>()
        val folders = appContext.assets.list("language-pack").orEmpty().sorted()
        for (folder in folders) {
            val fileName = "language-pack/$folder/$folder.json"
            val pack = runCatching {
                val json = appContext.assets.open(fileName)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                val parsed = parseLanguagePack(json)
                require(parsed.locale == folder) { "locale does not match folder $folder" }
                parsed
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

    private fun loadBundledTemplates(locales: Set<String>): Map<String, Map<String, String>> {
        val result = linkedMapOf<String, Map<String, String>>()
        for (locale in locales) {
            val folder = "language-pack/$locale/workout-template"
            val templates = linkedMapOf<String, String>()
            val files = appContext.assets.list(folder).orEmpty()
                .filter { it.endsWith(".txt") }
                .sorted()
            for (file in files) {
                val id = file.removeSuffix(".txt")
                val text = runCatching {
                    appContext.assets.open("$folder/$file")
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                }.getOrElse { error ->
                    Log.w(TAG, "Skipping template $folder/$file: ${error.message}")
                    null
                } ?: continue
                templates[id] = text
            }
            result[locale] = templates
        }
        return result
    }

    companion object {
        private const val TAG = "LanguageRepository"
        private const val PREFS_NAME = "language_prefs"
        private const val KEY_LOCALE = "locale"
        private const val KOREAN_LOCALE = "ko"
        private const val LEGACY_KOREAN_LOCALE = "kr"

        @Volatile
        private var instance: LanguageRepository? = null

        fun getInstance(context: Context): LanguageRepository {
            return instance ?: synchronized(this) {
                instance ?: LanguageRepository(context.applicationContext).also { instance = it }
            }
        }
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
        for (exercise in Exercises.library) {
            pack.strings["exercise.${exercise.id}"]?.let { add(exercise.id, it) }
            pack.exerciseAliases[exercise.id].orEmpty().forEach { alias -> add(exercise.id, alias) }
        }
    }
    return ExerciseCatalog(names)
}
