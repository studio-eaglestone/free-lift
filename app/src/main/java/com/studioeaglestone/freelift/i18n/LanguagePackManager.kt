package com.studioeaglestone.freelift.i18n

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

enum class PackOperationError {
    RATE_LIMITED,
    NETWORK,
    INVALID_PACK,
    STORAGE,
}

sealed class CatalogueOutcome {
    data class Updated(val newCount: Int) : CatalogueOutcome()
    data class Failed(
        val error: PackOperationError,
        val retryAtMillis: Long? = null,
    ) : CatalogueOutcome()
}

sealed class DownloadOutcome {
    data object Success : DownloadOutcome()
    data class Failed(
        val error: PackOperationError,
        val retryAtMillis: Long? = null,
    ) : DownloadOutcome()
}

/**
 * Owns bundled and downloaded packs, the cached remote catalogue, and the exercise catalog.
 * One instance is shared by the app; every pack change rebuilds the full snapshot.
 */
class LanguagePackManager(
    bundledPacks: Map<String, LanguagePack>,
    private val store: LanguagePackStore,
    private val remote: LanguagePackRemote,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onWarning: (String) -> Unit = {},
) {
    private data class InstalledDownload(
        val stored: StoredDownload,
        val pack: LanguagePack,
    )

    private val bundledPacks: Map<String, LanguagePack> = bundledPacks.toMap()
    private val bundledLocales: Set<String> = this.bundledPacks.keys
    private var catalogue: List<RemotePackEntry> = emptyList()
    private var lastCheckedAt: Long? = null
    private val installed = linkedMapOf<String, InstalledDownload>()

    private val _state: MutableStateFlow<LanguagePackState>
    val state: StateFlow<LanguagePackState>

    init {
        val storedCatalogue = runCatching { store.loadCatalogue() }
            .onFailure { onWarning("Could not read remote language catalogue: ${it.message}") }
            .getOrNull()
        if (storedCatalogue != null) {
            catalogue = storedCatalogue.entries
            lastCheckedAt = storedCatalogue.lastCheckedAt
        }

        val storedDownloads = runCatching { store.loadDownloads() }
            .onFailure { onWarning("Could not read downloaded language packs: ${it.message}") }
            .getOrDefault(emptyList())
        for (stored in storedDownloads) {
            if (stored.locale in bundledLocales) {
                runCatching { store.deleteDownload(stored.locale) }
                continue
            }
            val pack = runCatching {
                validateStored(stored, installed.values.map { it.pack })
            }.getOrElse { error ->
                onWarning("Skipping downloaded language pack ${stored.locale}: ${error.message}")
                null
            }
            if (pack == null) {
                runCatching { store.deleteDownload(stored.locale) }
                continue
            }
            installed[stored.locale] = InstalledDownload(stored, pack)
        }

        _state = MutableStateFlow(buildState())
        state = _state.asStateFlow()
    }

    suspend fun refreshCatalogue(): CatalogueOutcome {
        val previousRemoteLocales = catalogue.asSequence()
            .map { it.locale }
            .filter { it !in bundledLocales }
            .toSet()
        val result = withContext(Dispatchers.IO) { remote.fetchCatalogue() }
        return when (result) {
            is RemoteResult.Success -> {
                val now = clock()
                val entries = result.value
                try {
                    store.replaceCatalogue(entries, now)
                } catch (error: Exception) {
                    onWarning("Could not save remote language catalogue: ${error.message}")
                    return CatalogueOutcome.Failed(PackOperationError.STORAGE)
                }
                catalogue = entries
                lastCheckedAt = now
                publish()
                val newCount = entries.count {
                    it.locale !in bundledLocales && it.locale !in previousRemoteLocales
                }
                CatalogueOutcome.Updated(newCount)
            }
            is RemoteResult.RateLimited ->
                CatalogueOutcome.Failed(PackOperationError.RATE_LIMITED, result.retryAtMillis)
            is RemoteResult.InvalidResponse ->
                CatalogueOutcome.Failed(PackOperationError.NETWORK)
            RemoteResult.NetworkError ->
                CatalogueOutcome.Failed(PackOperationError.NETWORK)
        }
    }

    suspend fun downloadPack(locale: String): DownloadOutcome {
        if (locale in bundledLocales) return DownloadOutcome.Failed(PackOperationError.INVALID_PACK)
        val entry = catalogue.firstOrNull { it.locale == locale }
            ?: return DownloadOutcome.Failed(PackOperationError.INVALID_PACK)
        val bytes = when (val result = withContext(Dispatchers.IO) { remote.downloadPack(entry) }) {
            is RemoteResult.Success -> result.value
            is RemoteResult.RateLimited -> return DownloadOutcome.Failed(
                PackOperationError.RATE_LIMITED,
                result.retryAtMillis,
            )
            is RemoteResult.InvalidResponse ->
                return DownloadOutcome.Failed(PackOperationError.INVALID_PACK)
            RemoteResult.NetworkError ->
                return DownloadOutcome.Failed(PackOperationError.NETWORK)
        }
        val existingPacks = otherInstalledPacks(entry.locale)
        val pack = try {
            validateRemotePack(
                fileName = entry.fileName,
                bytes = bytes,
                listedSize = entry.sizeBytes,
                listedSha = entry.sha,
                bundledPacks = bundledPacks,
                existingPacks = existingPacks,
            )
        } catch (error: Exception) {
            onWarning("Rejected remote language pack ${entry.locale}: ${error.message}")
            return DownloadOutcome.Failed(PackOperationError.INVALID_PACK)
        }
        val now = clock()
        val stored = StoredDownload(
            locale = entry.locale,
            fileName = entry.fileName,
            sha = entry.sha,
            sizeBytes = bytes.size.toLong(),
            json = String(bytes, Charsets.UTF_8),
            downloadedAt = now,
        )
        val previous = installed[entry.locale]?.stored
        try {
            store.saveDownload(stored)
        } catch (error: Exception) {
            onWarning("Could not save downloaded language pack ${entry.locale}: ${error.message}")
            return DownloadOutcome.Failed(PackOperationError.STORAGE)
        }
        val savedPack = try {
            validateStored(stored, existingPacks)
        } catch (error: Exception) {
            runCatching {
                if (previous != null) store.saveDownload(previous) else store.deleteDownload(stored.locale)
            }
            onWarning("Rejected stored language pack ${entry.locale}: ${error.message}")
            return DownloadOutcome.Failed(PackOperationError.INVALID_PACK)
        }
        installed[entry.locale] = InstalledDownload(stored, savedPack)
        publish()
        return DownloadOutcome.Success
    }

    fun removeDownloaded(locale: String): Boolean {
        if (locale in bundledLocales || locale !in installed) return false
        return try {
            store.deleteDownload(locale)
            installed.remove(locale)
            publish()
            true
        } catch (error: Exception) {
            onWarning("Could not remove downloaded language pack $locale: ${error.message}")
            false
        }
    }

    private fun validateStored(
        stored: StoredDownload,
        existingPacks: Collection<LanguagePack>,
    ): LanguagePack {
        require(stored.locale == stored.fileName.removeSuffix(".json")) {
            "stored locale does not match file name"
        }
        return validateRemotePack(
            fileName = stored.fileName,
            bytes = stored.json.toByteArray(Charsets.UTF_8),
            listedSize = stored.sizeBytes,
            listedSha = stored.sha,
            bundledPacks = bundledPacks,
            existingPacks = existingPacks,
        )
    }

    private fun otherInstalledPacks(locale: String): List<LanguagePack> =
        installed.entries.filter { it.key != locale }.map { it.value.pack }

    private fun publish() {
        _state.value = buildState()
    }

    private fun buildState(): LanguagePackState {
        val merged = linkedMapOf<String, LanguagePack>()
        merged.putAll(bundledPacks)
        for ((locale, download) in installed) {
            if (locale !in bundledLocales) merged[locale] = download.pack
        }
        return LanguagePackState(
            packs = merged,
            exerciseCatalog = buildExerciseCatalog(merged.values),
            catalogue = catalogue.sortedBy { it.locale },
            downloads = installed.mapValues { (_, download) ->
                val stored = download.stored
                DownloadedPackInfo(
                    locale = stored.locale,
                    fileName = stored.fileName,
                    sha = stored.sha,
                    sizeBytes = stored.sizeBytes,
                    downloadedAt = stored.downloadedAt,
                )
            },
            lastCheckedAt = lastCheckedAt,
            bundledLocales = bundledLocales,
        )
    }
}
