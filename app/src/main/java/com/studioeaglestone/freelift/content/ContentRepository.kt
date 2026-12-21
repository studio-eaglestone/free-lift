package com.studioeaglestone.freelift.content

import android.content.Context
import android.util.Log
import com.studioeaglestone.freelift.BuildConfig
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.i18n.AndroidNetworkMonitor
import com.studioeaglestone.freelift.i18n.HttpTransport
import com.studioeaglestone.freelift.i18n.HttpURLConnectionTransport
import com.studioeaglestone.freelift.i18n.LanguageRepository
import com.studioeaglestone.freelift.i18n.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class PendingContentUpdate(
    val catalog: ContentCatalog,
    val rawJson: String,
    val sizeBytes: Long,
)

sealed class ContentCheckResult {
    data object UpToDate : ContentCheckResult()
    data object Skipped : ContentCheckResult()
    data class Available(val pending: PendingContentUpdate) : ContentCheckResult()
    data object Failed : ContentCheckResult()
}

/**
 * Owns the bundled and downloaded content catalogue (achievements and extra 5×5 programs).
 * The catalogue is a single data-only JSON file fetched from GitHub. Downloads need consent
 * and replace the stored catalogue atomically.
 */
class ContentRepository private constructor(
    context: Context,
    private val transport: HttpTransport = HttpURLConnectionTransport(),
    private val networkMonitor: NetworkMonitor = AndroidNetworkMonitor(context),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val exerciseCatalog: ExerciseCatalog
        get() = LanguageRepository.getInstance(appContext).state.value.exerciseCatalog

    private val bundledJson: String = loadBundledJson(appContext)
    private val bundledCatalog: ContentCatalog = runCatching {
        parseContentCatalog(bundledJson, exerciseCatalog)
    }.getOrElse { error ->
        Log.w(TAG, "Invalid bundled content catalogue: ${error.message}")
        emptyCatalog()
    }

    private val _state = MutableStateFlow(loadInitialCatalog())
    val state: StateFlow<ContentCatalog> = _state.asStateFlow()

    val lastCheckedAt: Long?
        get() = prefs.getLong(KEY_LAST_CHECKED_AT, 0L).takeIf { it > 0L }

    private fun loadInitialCatalog(): ContentCatalog {
        val installedJson = prefs.getString(KEY_INSTALLED_JSON, null) ?: return bundledCatalog
        val installed = runCatching {
            parseContentCatalog(installedJson, exerciseCatalog)
        }.getOrNull()
        if (installed == null || installed.version <= bundledCatalog.version) {
            clearInstalled()
            return bundledCatalog
        }
        return installed
    }

    /** Checks GitHub at most once per throttle window, and only on validated unmetered networks. */
    suspend fun checkForUpdate(force: Boolean = false): ContentCheckResult {
        val status = networkMonitor.status()
        if (!status.validated || status.metered) return ContentCheckResult.Skipped
        val now = clock()
        val checkedAt = prefs.getLong(KEY_LAST_CHECKED_AT, 0L)
        if (!force && checkedAt > 0L && now - checkedAt < CHECK_INTERVAL_MILLIS) {
            return ContentCheckResult.Skipped
        }
        val response = withContext(Dispatchers.IO) {
            try {
                transport.get(
                    url = REMOTE_URL,
                    headers = mapOf(
                        "Accept" to "application/json",
                        "User-Agent" to "FreeLift/${BuildConfig.VERSION_NAME}",
                    ),
                    maxBytes = MAX_CONTENT_CATALOG_BYTES,
                )
            } catch (error: Exception) {
                Log.w(TAG, "Content check failed: ${error.message}")
                null
            }
        } ?: return ContentCheckResult.Failed
        if (response.statusCode != 200) {
            Log.w(TAG, "Content check returned HTTP ${response.statusCode}")
            return ContentCheckResult.Failed
        }
        val rawJson = String(response.body, Charsets.UTF_8)
        val remote = try {
            parseContentCatalog(rawJson, exerciseCatalog)
        } catch (error: Exception) {
            Log.w(TAG, "Rejected remote content catalogue: ${error.message}")
            return ContentCheckResult.Failed
        }
        prefs.edit().putLong(KEY_LAST_CHECKED_AT, now).apply()
        val current = _state.value
        if (remote.version <= current.version) return ContentCheckResult.UpToDate
        if (prefs.getInt(KEY_DECLINED_VERSION, 0) == remote.version) return ContentCheckResult.UpToDate
        return ContentCheckResult.Available(
            PendingContentUpdate(
                catalog = remote,
                rawJson = rawJson,
                sizeBytes = response.body.size.toLong(),
            ),
        )
    }

    /** Saves the already validated update and exposes it to the app immediately. */
    suspend fun installUpdate(pending: PendingContentUpdate): Boolean {
        val validated = withContext(Dispatchers.Default) {
            runCatching { parseContentCatalog(pending.rawJson, exerciseCatalog) }.getOrNull()
        } ?: return false
        if (validated.version != pending.catalog.version) return false
        prefs.edit()
            .putString(KEY_INSTALLED_JSON, pending.rawJson)
            .putInt(KEY_INSTALLED_VERSION, validated.version)
            .remove(KEY_DECLINED_VERSION)
            .apply()
        _state.value = validated
        return true
    }

    fun declineUpdate(pending: PendingContentUpdate) {
        prefs.edit().putInt(KEY_DECLINED_VERSION, pending.catalog.version).apply()
    }

    /** Clears downloaded content and returns to the bundled catalogue. */
    fun resetAll() {
        prefs.edit().clear().apply()
        _state.value = bundledCatalog
    }

    private fun clearInstalled() {
        prefs.edit().remove(KEY_INSTALLED_JSON).remove(KEY_INSTALLED_VERSION).apply()
    }

    companion object {
        private const val TAG = "ContentRepository"
        private const val PREFS_NAME = "content_prefs"
        private const val KEY_INSTALLED_JSON = "installed_json"
        private const val KEY_INSTALLED_VERSION = "installed_version"
        private const val KEY_LAST_CHECKED_AT = "last_checked_at"
        private const val KEY_DECLINED_VERSION = "declined_version"
        private const val CHECK_INTERVAL_MILLIS = 6 * 60 * 60 * 1000L
        const val REPO_OWNER = "studio-eaglestone"
        const val REPO_NAME = "free-lift"
        const val CONTENT_BRANCH = "main"
        const val REMOTE_URL =
            "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/$CONTENT_BRANCH/content/catalog.json"

        @Volatile
        private var instance: ContentRepository? = null

        fun getInstance(context: Context): ContentRepository {
            return instance ?: synchronized(this) {
                instance ?: ContentRepository(context.applicationContext).also { instance = it }
            }
        }

        private fun loadBundledJson(context: Context): String = runCatching {
            context.assets.open("content/catalog.json")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        }.getOrElse { error ->
            Log.w(TAG, "Could not read bundled content catalogue: ${error.message}")
            ""
        }

        private fun emptyCatalog(): ContentCatalog =
            ContentCatalog(schema = CONTENT_SCHEMA, version = 0, achievements = emptyList(), programs = emptyList())
    }
}
