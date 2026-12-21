package com.studioeaglestone.freelift.i18n

import com.studioeaglestone.freelift.core.BUILT_IN_TEMPLATE_IDS
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.LocaleTags
import com.studioeaglestone.freelift.core.ProgramTemplateParser
import com.studioeaglestone.freelift.core.alignBuiltInProgram
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

const val MAX_REMOTE_PACK_BYTES = 256 * 1024
const val MAX_REMOTE_TEMPLATE_BYTES = 32 * 1024
const val MAX_CATALOGUE_RESPONSE_BYTES = 2 * 1024 * 1024
const val MAX_CATALOGUE_ENTRIES = 10_000

private val REMOTE_FILE_NAME = Regex("^[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*\\.json$")
private val REMOTE_TEMPLATE_FILE_NAME = Regex("^[a-z0-9]+(?:-[a-z0-9]+)*\\.txt$")
private val REMOTE_SHA = Regex("^[0-9a-fA-F]{40,64}$")
private val BCP47_TAG = Regex("^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$")
private val PLACEHOLDER = Regex("\\{([A-Za-z0-9_]+)\\}")
private val HANGUL = Regex("[\\uAC00-\\uD7A3]")
private val LOCALE_TAG_MARKER = Regex("\\[[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})?]")

data class RemoteTemplateEntry(
    val templateId: String,
    val fileName: String,
    val sha: String,
    val sizeBytes: Long,
)

data class RemotePackEntry(
    val locale: String,
    val fileName: String,
    val sha: String,
    val sizeBytes: Long,
    val templates: List<RemoteTemplateEntry> = emptyList(),
) {
    val totalSizeBytes: Long get() = sizeBytes + templates.sumOf { it.sizeBytes }
}

data class DownloadedTemplateInfo(
    val templateId: String,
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
    val templates: Map<String, DownloadedTemplateInfo> = emptyMap(),
) {
    val totalSizeBytes: Long get() = sizeBytes + templates.values.sumOf { it.sizeBytes }
}

data class LanguagePackState(
    val packs: Map<String, LanguagePack>,
    val exerciseCatalog: ExerciseCatalog,
    val catalogue: List<RemotePackEntry>,
    val downloads: Map<String, DownloadedPackInfo>,
    val lastCheckedAt: Long?,
    val bundledLocales: Set<String>,
    val templates: Map<String, Map<String, String>> = emptyMap(),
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

data class StoredTemplate(
    val templateId: String,
    val fileName: String,
    val sha: String,
    val sizeBytes: Long,
    val text: String,
)

data class StoredDownload(
    val locale: String,
    val fileName: String,
    val sha: String,
    val sizeBytes: Long,
    val json: String,
    val downloadedAt: Long,
    val templates: Map<String, StoredTemplate> = emptyMap(),
)

data class RemotePackFiles(
    val packBytes: ByteArray,
    val templates: Map<String, ByteArray>,
)

fun isValidRemoteLocaleTag(tag: String): Boolean =
    BCP47_TAG.matches(tag) &&
        LocaleTags.normalize(tag) == tag &&
        LocaleTags.language(tag).length in 2..3

fun remoteFileNameFor(locale: String): String = "$locale.json"

fun remoteTemplateFileNameFor(templateId: String): String = "$templateId.txt"

private data class TreeBlob(
    val sha: String,
    val sizeBytes: Long,
)

/**
 * Parses the GitHub Git Trees API response for the repository and keeps only complete
 * language-pack/<locale>/ folders. Old v1 root files and unrelated paths are ignored.
 */
fun parseRemoteCatalogue(json: String): List<RemotePackEntry> {
    val root = JSONObject(json)
    require(!root.optBoolean("truncated", false)) { "catalogue tree is truncated" }
    val tree = root.optJSONArray("tree") ?: throw IllegalArgumentException("tree array is required")
    require(tree.length() < MAX_CATALOGUE_ENTRIES) { "catalogue has too many entries" }

    val packs = linkedMapOf<String, TreeBlob>()
    val templates = linkedMapOf<String, MutableMap<String, TreeBlob>>()
    val invalidLocales = mutableSetOf<String>()

    fun readBlob(path: String, obj: JSONObject): TreeBlob {
        val sha = obj.optString("sha")
        require(REMOTE_SHA.matches(sha)) { "invalid sha for $path" }
        val size = obj.optLong("size", -1L)
        require(size > 0L) { "invalid size for $path" }
        return TreeBlob(sha.lowercase(Locale.ROOT), size)
    }

    for (index in 0 until tree.length()) {
        val obj = tree.optJSONObject(index) ?: continue
        if (obj.optString("type") != "blob") continue
        val path = obj.optString("path")
        if (!path.startsWith("language-pack/")) continue
        val parts = path.split('/')
        if (parts.size == 3 && parts[2] == "${parts[1]}.json") {
            val locale = parts[1]
            require(isValidRemoteLocaleTag(locale)) { "invalid locale tag: $locale" }
            val blob = readBlob(path, obj)
            if (packs.containsKey(locale)) {
                invalidLocales += locale
            } else {
                packs[locale] = blob
            }
        } else if (
            parts.size == 4 &&
            parts[2] == "workout-template" &&
            parts[3].endsWith(".txt")
        ) {
            val locale = parts[1]
            val templateId = parts[3].removeSuffix(".txt")
            if (templateId !in BUILT_IN_TEMPLATE_IDS) continue
            require(isValidRemoteLocaleTag(locale)) { "invalid locale tag: $locale" }
            val fileName = parts[3]
            require(REMOTE_TEMPLATE_FILE_NAME.matches(fileName)) { "invalid template file name: $fileName" }
            val blob = readBlob(path, obj)
            val group = templates.getOrPut(locale) { linkedMapOf() }
            if (group.containsKey(templateId)) {
                invalidLocales += locale
            } else {
                group[templateId] = blob
            }
        }
    }

    val entries = mutableListOf<RemotePackEntry>()
    for ((locale, packBlob) in packs) {
        if (locale in invalidLocales) continue
        val group = templates[locale].orEmpty()
        if (group.keys != BUILT_IN_TEMPLATE_IDS) continue
        val templateEntries = BUILT_IN_TEMPLATE_IDS.sorted().map { templateId ->
            val blob = group.getValue(templateId)
            RemoteTemplateEntry(
                templateId = templateId,
                fileName = remoteTemplateFileNameFor(templateId),
                sha = blob.sha,
                sizeBytes = blob.sizeBytes,
            )
        }
        entries += RemotePackEntry(
            locale = locale,
            fileName = remoteFileNameFor(locale),
            sha = packBlob.sha,
            sizeBytes = packBlob.sizeBytes,
            templates = templateEntries,
        )
    }
    return entries.sortedBy { it.locale }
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
 * Validates a remote pack JSON and all five localized templates before storage or activation.
 * Throws [IllegalArgumentException] when any check fails.
 */
fun validateRemotePack(
    fileName: String,
    bytes: ByteArray,
    listedSize: Long?,
    listedSha: String?,
    bundledPacks: Map<String, LanguagePack>,
    existingPacks: Collection<LanguagePack> = emptyList(),
    bundledTemplates: Map<String, Map<String, String>> = emptyMap(),
    templateListings: Collection<RemoteTemplateEntry> = emptyList(),
    templateFiles: Map<String, ByteArray> = emptyMap(),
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

    validateTemplates(
        pack = pack,
        bundledPacks = bundledPacks,
        existingPacks = existingPacks,
        bundledTemplates = bundledTemplates,
        templateListings = templateListings,
        templateFiles = templateFiles,
    )
    return pack
}

private fun validateTemplates(
    pack: LanguagePack,
    bundledPacks: Map<String, LanguagePack>,
    existingPacks: Collection<LanguagePack>,
    bundledTemplates: Map<String, Map<String, String>>,
    templateListings: Collection<RemoteTemplateEntry>,
    templateFiles: Map<String, ByteArray>,
) {
    val listings = templateListings.associateBy { it.templateId }
    require(listings.size == templateListings.size) { "duplicate template in listing" }
    require(listings.keys == BUILT_IN_TEMPLATE_IDS) { "template listing is incomplete" }
    require(templateFiles.keys == BUILT_IN_TEMPLATE_IDS) { "template file set is incomplete" }

    val englishTemplates = bundledTemplates[LocaleTags.FALLBACK].orEmpty()
    val englishCatalog = buildExerciseCatalog(bundledPacks.values)
    val catalog = buildExerciseCatalog(bundledPacks.values + existingPacks + pack)
    val allowHangul = LocaleTags.language(pack.locale) == "ko"

    for (templateId in BUILT_IN_TEMPLATE_IDS.sorted()) {
        val listing = listings.getValue(templateId)
        val fileBytes = templateFiles.getValue(templateId)
        require(listing.fileName == remoteTemplateFileNameFor(templateId)) {
            "invalid template file name for $templateId"
        }
        require(REMOTE_SHA.matches(listing.sha)) { "invalid template sha for $templateId" }
        require(listing.sizeBytes in 1..MAX_REMOTE_TEMPLATE_BYTES.toLong()) {
            "invalid template size for $templateId"
        }
        require(fileBytes.size <= MAX_REMOTE_TEMPLATE_BYTES) { "template $templateId is too large" }
        require(fileBytes.size.toLong() == listing.sizeBytes) {
            "template $templateId size does not match listing"
        }
        val text = decodeUtf8Strict(fileBytes)
        require(gitBlobSha1(fileBytes).equals(listing.sha, ignoreCase = true)) {
            "template $templateId sha does not match listing"
        }
        if (!allowHangul) {
            require(!HANGUL.containsMatchIn(text)) { "template $templateId contains Korean text" }
        }
        require(!LOCALE_TAG_MARKER.containsMatchIn(text)) {
            "template $templateId must use a single language"
        }

        val englishText = englishTemplates[templateId]
            ?: throw IllegalArgumentException("bundled English template $templateId is missing")
        val canonical = ProgramTemplateParser.parse(templateId, englishText, "en", englishCatalog).program
            ?: throw IllegalArgumentException("bundled English template $templateId is invalid")
        val parsed = ProgramTemplateParser.parse(templateId, text, pack.locale, catalog)
        require(parsed.isValid && parsed.program != null) {
            "template $templateId is invalid: ${parsed.errors.firstOrNull()?.messageKey.orEmpty()}"
        }
        alignBuiltInProgram(parsed.program, canonical)
    }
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
    for (exercise in Exercises.library) {
        owners[ExerciseCatalog.normalizeKey(exercise.id)] = exercise.id
    }
    val knownIds = Exercises.library.map { it.id }.toSet()
    fun addPack(source: LanguagePack, label: String) {
        for (id in source.exerciseAliases.keys) {
            require(id in knownIds) { "unknown exercise id in aliases: $id" }
        }
        for (exercise in Exercises.library) {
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
            entry.sha != download.sha ||
                entry.templates.associate { it.templateId to it.sha } !=
                download.templates.mapValues { it.value.sha } -> LanguageOptionStatus.UPDATE_AVAILABLE
            else -> LanguageOptionStatus.DOWNLOADED
        }
        result += LanguageOption(
            locale = locale,
            name = pack.name,
            englishName = pack.englishName,
            status = status,
            sizeBytes = entry?.totalSizeBytes ?: download.totalSizeBytes,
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
            sizeBytes = entry.totalSizeBytes,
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
