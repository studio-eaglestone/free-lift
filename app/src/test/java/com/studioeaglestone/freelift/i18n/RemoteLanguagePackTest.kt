package com.studioeaglestone.freelift.i18n

import com.studioeaglestone.freelift.core.BUILT_IN_TEMPLATE_IDS
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.TestLanguagePacks
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteLanguagePackTest {

    private val bundled: Map<String, LanguagePack> = TestLanguagePacks.bundledPacks
    private val bundledTemplates: Map<String, Map<String, String>> = TestLanguagePacks.bundledTemplates
    private val englishTemplates: Map<String, String> = TestLanguagePacks.templates.getValue("en")

    private fun remoteJson(
        locale: String = "es",
        name: String = "Español",
        strings: String = """"exercise.squat":"Sentadilla"""",
        aliases: String = "",
    ): String {
        val parts = mutableListOf(
            """"locale":"$locale"""",
            """"name":"$name"""",
            """"strings":{$strings}""",
        )
        if (aliases.isNotEmpty()) parts += """"exerciseAliases":{$aliases}"""
        return parts.joinToString(prefix = "{", postfix = "}")
    }

    private fun bytes(json: String = remoteJson()): ByteArray = json.toByteArray(Charsets.UTF_8)

    private fun templateFiles(
        overrides: Map<String, String> = emptyMap(),
    ): Map<String, ByteArray> =
        BUILT_IN_TEMPLATE_IDS.associateWith { id ->
            (overrides[id] ?: englishTemplates.getValue(id)).toByteArray(Charsets.UTF_8)
        }

    private fun templateListingsFor(files: Map<String, ByteArray>): List<RemoteTemplateEntry> =
        files.map { (id, bytes) ->
            RemoteTemplateEntry(id, "$id.txt", gitBlobSha1(bytes), bytes.size.toLong())
        }.sortedBy { it.templateId }

    private fun validate(
        fileName: String = "es.json",
        bytes: ByteArray = bytes(),
        size: Long? = bytes.size.toLong(),
        sha: String? = gitBlobSha1(bytes),
        templates: Map<String, ByteArray> = templateFiles(),
        listings: List<RemoteTemplateEntry> = templateListingsFor(templates),
    ): LanguagePack = validateRemotePack(
        fileName = fileName,
        bytes = bytes,
        listedSize = size,
        listedSha = sha,
        bundledPacks = bundled,
        bundledTemplates = bundledTemplates,
        templateListings = listings,
        templateFiles = templates,
    )

    private fun blob(
        path: String,
        sha: String = "a".repeat(40),
        size: Long = 10,
        type: String = "blob",
    ): JSONObject = JSONObject()
        .put("path", path)
        .put("type", type)
        .put("sha", sha)
        .put("size", size)

    private fun treeJson(vararg entries: JSONObject, truncated: Boolean = false): String =
        JSONObject()
            .put("truncated", truncated)
            .put("tree", JSONArray(entries.toList()))
            .toString()

    private fun completeEntries(
        locale: String,
        packSha: String = "a".repeat(40),
        packSize: Long = 100,
        templateSha: String = "b".repeat(40),
        templateSize: Long = 10,
    ): List<JSONObject> =
        listOf(blob("language-pack/$locale/$locale.json", packSha, packSize)) +
            BUILT_IN_TEMPLATE_IDS.map { id ->
                blob("language-pack/$locale/workout-template/$id.txt", templateSha, templateSize)
            }

    @Test
    fun `git blob sha matches git hash object`() {
        assertEquals("ce013625030ba8dba906f756967f9e9ca394464a", gitBlobSha1("hello\n".toByteArray()))
    }

    @Test
    fun `locale validation accepts normalized bcp 47 file names only`() {
        assertTrue(isValidRemoteLocaleTag("ja"))
        assertTrue(isValidRemoteLocaleTag("pt-BR"))
        assertTrue(isValidRemoteLocaleTag("zh-Hant-TW"))
        assertFalse(isValidRemoteLocaleTag("ko_KR"))
        assertFalse(isValidRemoteLocaleTag("KO"))
        assertFalse(isValidRemoteLocaleTag("x-private"))
        assertFalse(isValidRemoteLocaleTag("../es"))
        assertFalse(isValidRemoteLocaleTag("es.json"))
        assertEquals("pt-BR.json", remoteFileNameFor("pt-BR"))
        assertEquals("base-5x5.txt", remoteTemplateFileNameFor("base-5x5"))
    }

    @Test
    fun `tree catalogue keeps complete locale folders and ignores unrelated paths`() {
        val entries = parseRemoteCatalogue(
            treeJson(
                *(completeEntries("ja") +
                    completeEntries(
                        "pt-BR",
                        packSha = "C".repeat(40),
                        packSize = 2048,
                        templateSha = "d".repeat(40),
                        templateSize = 20,
                    ) +
                    listOf(
                        blob("language-pack/en.json"),
                        blob("README.md"),
                        blob("language-pack/ja/workout-template/notes.txt"),
                        blob("language-pack/ja/README.md"),
                        blob("language-pack/ja", type = "tree", size = 0),
                    )).toTypedArray(),
            ),
        )
        assertEquals(listOf("ja", "pt-BR"), entries.map { it.locale })
        val ja = entries[0]
        assertEquals("ja.json", ja.fileName)
        assertEquals(100L, ja.sizeBytes)
        assertEquals(100L + 10L * BUILT_IN_TEMPLATE_IDS.size, ja.totalSizeBytes)
        assertEquals(BUILT_IN_TEMPLATE_IDS.sorted(), ja.templates.map { it.templateId })
        assertTrue(ja.templates.all { it.fileName.endsWith(".txt") && it.sha == "b".repeat(40) && it.sizeBytes == 10L })
        val pt = entries[1]
        assertEquals("c".repeat(40), pt.sha)
        assertEquals("d".repeat(40), pt.templates.first().sha)
        assertEquals(2048L + 20L * BUILT_IN_TEMPLATE_IDS.size, pt.totalSizeBytes)
    }

    @Test
    fun `tree catalogue ignores old layout incomplete and duplicate groups`() {
        val entries = parseRemoteCatalogue(
            treeJson(
                *((completeEntries("de").dropLast(1)) +
                    completeEntries("ja") +
                    blob("language-pack/ja/ja.json", "e".repeat(40), 20) +
                    completeEntries("fr") +
                    blob("language-pack/fr/workout-template/notes.txt")).toTypedArray(),
            ),
        )
        assertEquals(listOf("fr"), entries.map { it.locale })
    }

    @Test
    fun `old root layout returns an empty remote list`() {
        val entries = parseRemoteCatalogue(
            treeJson(blob("language-pack/en.json"), blob("language-pack/ko.json")),
        )
        assertTrue(entries.isEmpty())
    }

    @Test
    fun `tree catalogue rejects truncated malformed and oversized responses`() {
        assertThrows(Exception::class.java) {
            parseRemoteCatalogue(treeJson(*completeEntries("ja").toTypedArray(), truncated = true))
        }
        assertThrows(Exception::class.java) {
            parseRemoteCatalogue(treeJson(blob("language-pack/ja/ja.json", sha = "xyz")))
        }
        assertThrows(Exception::class.java) {
            parseRemoteCatalogue(treeJson(blob("language-pack/ja/workout-template/base-5x5.txt", size = 0)))
        }
        assertThrows(Exception::class.java) {
            parseRemoteCatalogue(treeJson(blob("language-pack/KO/KO.json")))
        }
        assertThrows(Exception::class.java) { parseRemoteCatalogue("{}") }
        val tooMany = JSONArray()
        repeat(MAX_CATALOGUE_ENTRIES) { tooMany.put(JSONObject()) }
        val oversized = JSONObject().put("truncated", false).put("tree", tooMany).toString()
        assertThrows(Exception::class.java) { parseRemoteCatalogue(oversized) }
    }

    @Test
    fun `valid remote pack and localized templates are accepted`() {
        val json = remoteJson(
            strings = """"exercise.squat":"Sentadilla","workout.sets_format":"{sets} × {reps}"""",
            aliases = """"ohp":["Press militar"]""",
        )
        val spanishBase = englishTemplates.getValue("base-5x5")
            .replace("name: Base 5×5", "name: 5×5 básico")
            .replace(
                "description: Three workouts a week, alternating workout A and B.",
                "description: Tres entrenamientos por semana, alternando A y B.",
            )
            .replace("## Workout A", "## Día A")
            .replace("## Workout B", "## Día B")
        val templates = templateFiles(mapOf("base-5x5" to spanishBase))
        val pack = validate(bytes = bytes(json), templates = templates)
        assertEquals("es", pack.locale)
        assertEquals("Español", pack.name)
        assertEquals("Sentadilla", pack.strings["exercise.squat"])
        assertEquals(listOf("Press militar"), pack.exerciseAliases["ohp"])
    }

    @Test
    fun `remote pack validation rejects pack size and integrity failures`() {
        val data = bytes()
        assertThrows(Exception::class.java) {
            validate(bytes = ByteArray(MAX_REMOTE_PACK_BYTES + 1), size = null, sha = null)
        }
        assertThrows(Exception::class.java) { validate(size = data.size.toLong() + 1) }
        assertThrows(Exception::class.java) { validate(sha = "0".repeat(40)) }
        assertThrows(Exception::class.java) {
            validate(bytes = byteArrayOf(0xC3.toByte(), 0x28), size = 2, sha = null)
        }
    }

    @Test
    fun `remote pack validation requires every template file and listing`() {
        val files = templateFiles()
        val listings = templateListingsFor(files)
        assertThrows(Exception::class.java) {
            validate(templates = files - "base-5x5", listings = listings)
        }
        assertThrows(Exception::class.java) {
            validate(templates = files, listings = listings.dropLast(1))
        }
        assertThrows(Exception::class.java) {
            validate(
                templates = files,
                listings = listings.map { if (it.templateId == "base-5x5") it.copy(fileName = "other.txt") else it },
            )
        }
        assertThrows(Exception::class.java) {
            validate(templates = files, listings = listings + listings.first())
        }
    }

    @Test
    fun `remote pack validation rejects template size encoding and integrity failures`() {
        val files = templateFiles()
        val listings = templateListingsFor(files)
        val oversized = ByteArray(MAX_REMOTE_TEMPLATE_BYTES + 1) { 'a'.code.toByte() }
        assertThrows(Exception::class.java) {
            val modified = files + ("base-5x5" to oversized)
            validate(templates = modified, listings = templateListingsFor(modified))
        }
        assertThrows(Exception::class.java) {
            val modified = files + ("base-5x5" to byteArrayOf(0xC3.toByte(), 0x28))
            validate(templates = modified, listings = templateListingsFor(modified))
        }
        assertThrows(Exception::class.java) {
            val tampered = files + (
                "base-5x5" to files.getValue("base-5x5").copyOf().also {
                    it[it.lastIndex] = ' '.code.toByte()
                }
                )
            validate(templates = tampered, listings = listings)
        }
        assertThrows(Exception::class.java) {
            validate(
                templates = files,
                listings = listings.map {
                    if (it.templateId == "base-5x5") it.copy(sha = "0".repeat(40)) else it
                },
            )
        }
        assertThrows(Exception::class.java) {
            validate(
                templates = files,
                listings = listings.map {
                    if (it.templateId == "base-5x5") it.copy(sizeBytes = it.sizeBytes + 1) else it
                },
            )
        }
    }

    @Test
    fun `remote pack validation rejects mixed language templates`() {
        val base = englishTemplates.getValue("base-5x5")
        val korean = templateFiles(mapOf("base-5x5" to base.replace("name: Base 5×5", "name: 기본 5×5")))
        assertThrows(Exception::class.java) { validate(templates = korean) }
        val tagged = templateFiles(
            mapOf("base-5x5" to base.replace("name: Base 5×5", "name: [en] Base 5×5 | [es] Base 5×5")),
        )
        assertThrows(Exception::class.java) { validate(templates = tagged) }
    }

    @Test
    fun `remote pack validation rejects template structure drift`() {
        fun rejects(templateId: String, transform: (String) -> String) {
            val modified = templateFiles(
                mapOf(templateId to transform(englishTemplates.getValue(templateId))),
            )
            assertThrows(Exception::class.java) { validate(templates = modified) }
        }
        rejects("base-5x5") { it.replaceFirst("squat / 5x5 / 20kg", "squat / 5x5 / 25kg") }
        rejects("base-5x5") { it.replaceFirst("squat / 5x5 / 20kg", "squat / 3x5 / 20kg") }
        rejects("base-5x5") { it.replaceFirst("deadlift / 1x5 / 40kg", "deadlift / 1x5 / 45kg") }
        rejects("base-5x5") { it.replaceFirst("schedule: mon,wed,fri", "schedule: mon,tue") }
        rejects("base-5x5") {
            it.replace("\r\n", "\n")
                .replaceFirst("bench / 5x5 / 20kg\nrow / 5x5 / 30kg", "row / 5x5 / 30kg\nbench / 5x5 / 20kg")
        }
        rejects("base-5x5") { it.replaceFirst("squat / 5x5 / 20kg", "deadlift / 5x5 / 20kg") }
        rejects("base-5x5") { it.replaceFirst("squat / 5x5 / 20kg", "Plank / 5x5 / 20kg") }
        rejects("base-5x5") { it.replace("\r\n", "\n").replaceFirst("row / 5x5 / 30kg\n", "") }
    }

    @Test
    fun `remote pack validation rejects wrong identity and bundled locales`() {
        assertThrows(Exception::class.java) { validate(fileName = "pt.json") }
        assertThrows(Exception::class.java) {
            validate(
                fileName = "ko.json",
                bytes = bytes(remoteJson(locale = "ko", name = "한국어", strings = """"exercise.squat":"스쿼트"""")),
            )
        }
        assertThrows(Exception::class.java) { validate(bytes = bytes("not json")) }
    }

    @Test
    fun `remote pack validation rejects exercise name conflicts`() {
        assertThrows(Exception::class.java) {
            validate(bytes = bytes(remoteJson(aliases = """"row":["Squat"]""")))
        }
        assertThrows(Exception::class.java) {
            validate(bytes = bytes(remoteJson(aliases = """"bench":["Sentadilla"]""")))
        }
        assertThrows(Exception::class.java) {
            validate(bytes = bytes(remoteJson(aliases = """"unknown":["Algo"]""")))
        }
        assertThrows(Exception::class.java) {
            validate(bytes = bytes(remoteJson(strings = """"exercise.squat":"Bench Press"""")))
        }
        assertThrows(Exception::class.java) {
            validate(
                bytes = bytes(
                    remoteJson(
                        strings = """"exercise.squat":"Sentadilla","exercise.ohp":"Press"""",
                        aliases = """"bench":["Press"]""",
                    ),
                ),
            )
        }
        assertNotNull(validate(bytes = bytes(remoteJson(strings = """"exercise.squat":"Squat""""))))
    }

    @Test
    fun `remote pack validation rejects conflicts with existing downloaded packs`() {
        val existing = listOf(
            LanguagePack("es", "Español", mapOf("exercise.squat" to "Sentadilla"), "Spanish"),
        )
        val conflict = remoteJson(
            locale = "fr",
            name = "Français",
            strings = """"exercise.bench":"Développé couché"""",
            aliases = """"row":["Sentadilla"]""",
        )
        assertThrows(Exception::class.java) {
            validateRemotePack(
                "fr.json",
                bytes(conflict),
                null,
                null,
                bundled,
                existing,
                bundledTemplates,
                templateListingsFor(templateFiles()),
                templateFiles(),
            )
        }
        val sameExercise = remoteJson(
            locale = "fr",
            name = "Français",
            strings = """"exercise.squat":"Sentadilla"""",
        )
        assertNotNull(
            validateRemotePack(
                "fr.json",
                bytes(sameExercise),
                null,
                null,
                bundled,
                existing,
                bundledTemplates,
                templateListingsFor(templateFiles()),
                templateFiles(),
            ),
        )
    }

    @Test
    fun `remote pack validation rejects placeholder mismatches`() {
        assertThrows(Exception::class.java) {
            validate(bytes = bytes(remoteJson(strings = """"workout.sets_format":"{sets} series"""")))
        }
        assertThrows(Exception::class.java) {
            validate(bytes = bytes(remoteJson(strings = """"workout.sets_format":"{sets} × {reps} {extra}"""")))
        }
        assertNotNull(validate(bytes = bytes(remoteJson(strings = """"workout.sets_format":"{reps} × {sets}""""))))
    }

    @Test
    fun `language options show statuses sizes and template updates`() {
        fun listedTemplates(templateSha: String = "1".repeat(40)): List<RemoteTemplateEntry> =
            BUILT_IN_TEMPLATE_IDS.sorted().map { RemoteTemplateEntry(it, "$it.txt", templateSha, 100) }

        fun downloadedTemplates(templateSha: String = "1".repeat(40)): Map<String, DownloadedTemplateInfo> =
            BUILT_IN_TEMPLATE_IDS.associateWith { DownloadedTemplateInfo(it, "$it.txt", templateSha, 100) }

        val downloadSha = "a".repeat(40)
        val updateSha = "b".repeat(40)
        val listed = listOf(
            RemotePackEntry("en", "en.json", "c".repeat(40), 100, listedTemplates()),
            RemotePackEntry("ja", "ja.json", downloadSha, 2000, listedTemplates()),
            RemotePackEntry("fr", "fr.json", updateSha, 3000, listedTemplates()),
            RemotePackEntry("it", "it.json", "f".repeat(40), 2500, listedTemplates()),
            RemotePackEntry("es", "es.json", "d".repeat(40), 4000, listedTemplates()),
        )
        val downloads = mapOf(
            "ja" to DownloadedPackInfo("ja", "ja.json", downloadSha, 2000, 111L, downloadedTemplates()),
            "fr" to DownloadedPackInfo("fr", "fr.json", "a".repeat(40), 1500, 222L, downloadedTemplates()),
            "it" to DownloadedPackInfo(
                "it",
                "it.json",
                "f".repeat(40),
                2500,
                333L,
                downloadedTemplates(templateSha = "2".repeat(40)),
            ),
            "de" to DownloadedPackInfo("de", "de.json", "e".repeat(40), 1200, 333L, downloadedTemplates()),
        )
        val packs = bundled + mapOf(
            "ja" to LanguagePack("ja", "日本語", emptyMap(), "Japanese"),
            "fr" to LanguagePack("fr", "Français", emptyMap(), "French"),
            "it" to LanguagePack("it", "Italiano", emptyMap(), "Italian"),
            "de" to LanguagePack("de", "Deutsch", emptyMap(), "German"),
        )
        val state = LanguagePackState(
            packs = packs,
            exerciseCatalog = buildExerciseCatalog(bundled.values),
            catalogue = listed,
            downloads = downloads,
            lastCheckedAt = 456L,
            bundledLocales = bundled.keys,
        )
        val options = buildLanguageOptions(state)
        val byLocale = options.associateBy { it.locale }
        assertEquals(options.size, options.map { it.locale }.distinct().size)
        assertEquals(LanguageOptionStatus.BUILT_IN, byLocale.getValue("en").status)
        assertEquals(LanguageOptionStatus.BUILT_IN, byLocale.getValue("ko").status)
        assertEquals(LanguageOptionStatus.DOWNLOADED, byLocale.getValue("ja").status)
        assertEquals(2000L + 100L * BUILT_IN_TEMPLATE_IDS.size, byLocale.getValue("ja").sizeBytes)
        assertEquals(111L, byLocale.getValue("ja").updatedAt)
        assertEquals(LanguageOptionStatus.UPDATE_AVAILABLE, byLocale.getValue("fr").status)
        assertEquals(3000L + 100L * BUILT_IN_TEMPLATE_IDS.size, byLocale.getValue("fr").sizeBytes)
        assertEquals(LanguageOptionStatus.UPDATE_AVAILABLE, byLocale.getValue("it").status)
        assertEquals(LanguageOptionStatus.NO_LONGER_LISTED, byLocale.getValue("de").status)
        assertEquals(1200L + 100L * BUILT_IN_TEMPLATE_IDS.size, byLocale.getValue("de").sizeBytes)
        assertEquals(LanguageOptionStatus.NOT_DOWNLOADED, byLocale.getValue("es").status)
        assertNull(byLocale["pt"])
        val es = byLocale.getValue("es")
        assertTrue(es.name.isNotBlank())
        assertTrue(es.englishName.isNotBlank())
        assertEquals(4000L + 100L * BUILT_IN_TEMPLATE_IDS.size, es.sizeBytes)
    }

    @Test
    fun `normalize key matches exercise catalog rules`() {
        assertEquals("squat", ExerciseCatalog.normalizeKey("  Squat  "))
        assertTrue(Exercises.all.isNotEmpty())
    }
}
