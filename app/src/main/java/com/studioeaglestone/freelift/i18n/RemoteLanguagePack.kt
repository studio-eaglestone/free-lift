package com.studioeaglestone.freelift.i18n

import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.LocaleTags
import org.json.JSONArray
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

const val MAX_REMOTE_PACK_BYTES = 256 * 1024
const val MAX_CATALOGUE_RESPONSE_BYTES = 1024 * 1024
const val MAX_CATALOGUE_ENTRIES = 1000

private val REMOTE_FILE_NAME = Regex("^[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*\\.json$")
private val REMOTE_SHA = Regex("^[0-9a-fA-F]{40,64}$")
private val BCP47_TAG = Regex("^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$")
private val PLACEHOLDER = Regex("\\{([A-Za-z0-9_]+)\\}")

data class RemotePackEntry(
    val locale: String,
    val fileName: String,
    val sha: String,
    val sizeBytes: Long,
)

data class DownloadedPackInfo(
    val locale: String,
    val fileName: String,
    val sha: String,
    val sizeBytes: Long,
    val downloadedAt: Long,
)

data class LanguagePackState(
    val packs: Map<String, LanguagePack>,
    val exerciseCatalog: ExerciseCatalog,
    val catalogue: List<RemotePackEntry>,
    val downloads: Map<String, DownloadedPackInfo>,
    val lastCheckedAt: Long?,
    val bundledLocales: Set<String>,
)

enum class LanguageOptionStatus {
    BUILT_IN,
    DOWNLOADED,
    UPDATE_AVAILABLE,
    NOT_DOWNLOADED,
    NO_LONGER_LISTED,
}

data class LanguageOption(
    val locale: String,
    val name: String,
    val englishName: String,
    val status: LanguageOptionStatus,
    val sizeBytes: Long? = null,
    val updatedAt: Long? = null,
)

data class StoredCatalogue(
    val entries: List<RemotePackEntry>,
    val lastCheckedAt: Long?,
)

data class StoredDownload(
    val locale: String,
    val fileName: String,
    val sha: String,
    val sizeBytes: Long,
    val json: String,
    val downloadedAt: Long,
)

fun isValidRemoteLocaleTag(tag: String): Boolean =
    BCP47_TAG.matches(tag) &&
        LocaleTags.normalize(tag) == tag &&
        LocaleTags.language(tag).length in 2..3

fun remoteFileNameFor(locale: String): String = "$locale.json"

/** Parses the GitHub Contents API response for the language-pack folder. */
fun parseRemoteCatalogue(json: String): List<RemotePackEntry> {
    val array = JSONArray(json)
    require(array.length() < MAX_CATALOGUE_ENTRIES) { "catalogue has too many entries" }
    val entries = linkedMapOf<String, RemotePackEntry>()
    for (index in 0 until array.length()) {
        val obj = array.optJSONObject(index) ?: continue
        if (obj.optString("type") != "file") continue
        val name = obj.optString("name")
        if (!name.endsWith(".json")) continue
        require(REMOTE_FILE_NAME.matches(name)) { "invalid file name: $name" }
        val locale = name.removeSuffix(".json")
        require(isValidRemoteLocaleTag(locale)) { "invalid locale tag: $locale" }
        val sha = obj.optString("sha")
        require(REMOTE_SHA.matches(sha)) { "invalid sha for $name" }
        val size = obj.optLong("size", -1L)
        require(size > 0L) { "invalid size for $name" }
        require(!entries.containsKey(locale)) { "duplicate locale in catalogue: $locale" }
        entries[locale] = RemotePackEntry(
            locale = locale,
            fileName = name,
            sha = sha.lowercase(Locale.ROOT),
            sizeBytes = size,
        )
    }
    return entries.values.sortedBy { it.locale }
}

fun gitBlobSha1(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-1")
    digest.update("blob ${bytes.size}\u0000".toByteArray(StandardCharsets.US_ASCII))
    digest.update(bytes)
    return digest.digest().joinToString("") { byte ->
        (byte.toInt() and 0xff).toString(16).padStart(2, '0')
    }
}

/**
 * Validates a remote pack before it is stored or activated.
 * Throws [IllegalArgumentException] when any check fails.
 */
fun validateRemotePack(
    fileName: String,
    bytes: ByteArray,
    listedSize: Long?,
    listedSha: String?,
    bundledPacks: Map<String, LanguagePack>,
    existingPacks: Collection<LanguagePack> = emptyList(),
): LanguagePack {
    require(REMOTE_FILE_NAME.matches(fileName)) { "invalid file name" }
    val locale = fileName.removeSuffix(".json")
    require(isValidRemoteLocaleTag(locale)) { "invalid locale tag" }
    require(bytes.size <= MAX_REMOTE_PACK_BYTES) { "pack is too large" }
    if (listedSize != null) {
        require(bytes.size.toLong() == listedSize) { "pack size does not match listing" }
    }
    val json = decodeUtf8Strict(bytes)
    if (listedSha != null) {
        require(gitBlobSha1(bytes).equals(listedSha, ignoreCase = true)) { "pack sha does not match listing" }
    }
    val pack = parseLanguagePack(json)
    require(pack.locale == locale) { "pack locale does not match file name" }
    require(locale !in bundledPacks) { "bundled locale cannot be replaced" }
    validateExerciseConflicts(pack, bundledPacks, existingPacks)
    validatePlaceholders(pack, bundledPacks[LocaleTags.FALLBACK])
    return pack
}

private fun decodeUtf8Strict(bytes: ByteArray): String {
    val decoder = StandardCharsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    return decoder.decode(ByteBuffer.wrap(bytes)).toString()
}

private fun validateExerciseConflicts(
    pack: LanguagePack,
    bundledPacks: Map<String, LanguagePack>,
    existingPacks: Collection<LanguagePack>,
) {
    val owners = mutableMapOf<String, String>()
    for (exercise in Exercises.all) {
        owners[ExerciseCatalog.normalizeKey(exercise.id)] = exercise.id
    }
    val knownIds = Exercises.all.map { it.id }.toSet()
    fun addPack(source: LanguagePack, label: String) {
        for (id in source.exerciseAliases.keys) {
            require(id in knownIds) { "unknown exercise id in aliases: $id" }
        }
        for (exercise in Exercises.all) {
            val names = listOfNotNull(source.strings["exercise.${exercise.id}"]) +
                source.exerciseAliases[exercise.id].orEmpty()
            for (name in names) {
                val key = ExerciseCatalog.normalizeKey(name)
                if (key.isEmpty()) continue
                val previous = owners[key]
                require(previous == null || previous == exercise.id) {
                    "$label '$name' conflicts with exercise $previous"
                }
                owners[key] = exercise.id
            }
        }
    }
    for (bundled in bundledPacks.values.sortedBy { it.locale }) {
        addPack(bundled, "bundled exercise name")
    }
    for (existing in existingPacks.sortedBy { it.locale }) {
        addPack(existing, "installed exercise name")
    }
    addPack(pack, "exercise name")
}

private fun validatePlaceholders(pack: LanguagePack, english: LanguagePack?) {
    if (english == null) return
    for ((key, value) in pack.strings) {
        val englishValue = english.strings[key] ?: continue
        require(placeholders(englishValue) == placeholders(value)) {
            "placeholder mismatch for $key"
        }
    }
}

private fun placeholders(value: String): Set<String> =
    PLACEHOLDER.findAll(value).map { it.groupValues[1] }.toSet()

fun buildLanguageOptions(state: LanguagePackState): List<LanguageOption> {
    val result = mutableListOf<LanguageOption>()
    val catalogueByLocale = state.catalogue.associateBy { it.locale }
    for (locale in state.bundledLocales) {
        val pack = state.packs[locale] ?: continue
        result += LanguageOption(
            locale = locale,
            name = pack.name,
            englishName = pack.englishName,
            status = LanguageOptionStatus.BUILT_IN,
        )
    }
    for ((locale, download) in state.downloads) {
        if (locale in state.bundledLocales) continue
        val pack = state.packs[locale] ?: continue
        val entry = catalogueByLocale[locale]
        val status = when {
            entry == null -> LanguageOptionStatus.NO_LONGER_LISTED
            entry.sha != download.sha -> LanguageOptionStatus.UPDATE_AVAILABLE
            else -> LanguageOptionStatus.DOWNLOADED
        }
        result += LanguageOption(
            locale = locale,
            name = pack.name,
            englishName = pack.englishName,
            status = status,
            sizeBytes = entry?.sizeBytes ?: download.sizeBytes,
            updatedAt = download.downloadedAt,
        )
    }
    for (entry in state.catalogue) {
        if (entry.locale in state.bundledLocales || entry.locale in state.downloads) continue
        val (nativeName, englishName) = provisionalNames(entry.locale)
        result += LanguageOption(
            locale = entry.locale,
            name = nativeName,
            englishName = englishName,
            status = LanguageOptionStatus.NOT_DOWNLOADED,
            sizeBytes = entry.sizeBytes,
        )
    }
    return result.sortedBy { it.name.lowercase(Locale.ROOT) }
}

private fun provisionalNames(locale: String): Pair<String, String> {
    val tag = Locale.forLanguageTag(locale)
    val nativeName = tag.getDisplayName(tag).takeIf { it.isNotBlank() } ?: locale
    val englishName = tag.getDisplayName(Locale.ENGLISH).takeIf { it.isNotBlank() } ?: locale
    return nativeName to englishName
}
