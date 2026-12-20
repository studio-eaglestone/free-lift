package com.studioeaglestone.freelift.i18n

import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.TestLanguagePacks
import com.studioeaglestone.freelift.core.Exercises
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

    private val bundled: Map<String, LanguagePack> = TestLanguagePacks.packs

    private fun remoteJson(
        locale: String = "es",
        name: String = "Español",
        strings: String = """"exercise.squat":"Sentadilla"""",
        aliases: String = "",
        templates: String = "",
    ): String {
        val parts = mutableListOf(
            """"locale":"$locale"""",
            """"name":"$name"""",
            """"strings":{$strings}""",
        )
        if (aliases.isNotEmpty()) parts += """"exerciseAliases":{$aliases}"""
        if (templates.isNotEmpty()) parts += """"templates":{$templates}"""
        return parts.joinToString(prefix = "{", postfix = "}")
    }

    private fun bytes(json: String = remoteJson()): ByteArray = json.toByteArray(Charsets.UTF_8)

    private fun validate(
        fileName: String = "es.json",
        bytes: ByteArray = bytes(),
        size: Long? = bytes.size.toLong(),
        sha: String? = gitBlobSha1(bytes),
    ): LanguagePack = validateRemotePack(fileName, bytes, size, sha, bundled)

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
    }

    @Test
    fun `catalogue parser filters files and normalizes entries`() {
        val shaA = "a".repeat(40)
        val shaB = "B".repeat(40)
        val json = JSONArray()
            .put(JSONObject().put("name", "ja.json").put("type", "file").put("sha", shaA).put("size", 1234))
            .put(JSONObject().put("name", "README.md").put("type", "file").put("sha", shaA).put("size", 10))
            .put(JSONObject().put("name", "nested").put("type", "dir").put("sha", shaA).put("size", 0))
            .put(JSONObject().put("name", "pt-BR.json").put("type", "file").put("sha", shaB).put("size", 2048))
            .toString()
        val entries = parseRemoteCatalogue(json)
        assertEquals(listOf("ja", "pt-BR"), entries.map { it.locale })
        assertEquals("ja.json", entries[0].fileName)
        assertEquals(1234L, entries[0].sizeBytes)
        assertEquals(shaB.lowercase(), entries[1].sha)
    }

    @Test
    fun `catalogue parser rejects malformed entries`() {
        fun catalogue(vararg entries: JSONObject): String = JSONArray(entries.toList()).toString()
        fun entry(name: String, sha: String = "a".repeat(40), size: Long = 10): JSONObject =
            JSONObject().put("name", name).put("type", "file").put("sha", sha).put("size", size)

        assertThrows(Exception::class.java) { parseRemoteCatalogue(catalogue(entry("bad name.json"))) }
        assertThrows(Exception::class.java) { parseRemoteCatalogue(catalogue(entry("ko_KR.json"))) }
        assertThrows(Exception::class.java) { parseRemoteCatalogue(catalogue(entry("ja.json", sha = "xyz"))) }
        assertThrows(Exception::class.java) { parseRemoteCatalogue(catalogue(entry("ja.json", size = 0))) }
        assertThrows(Exception::class.java) {
            parseRemoteCatalogue(catalogue(entry("ja.json"), entry("ja.json")))
        }
        assertThrows(Exception::class.java) { parseRemoteCatalogue("{}") }
        val tooMany = JSONArray()
        repeat(MAX_CATALOGUE_ENTRIES) { tooMany.put(JSONObject()) }
        assertThrows(Exception::class.java) { parseRemoteCatalogue(tooMany.toString()) }
    }

    @Test
    fun `valid remote pack is accepted and parsed`() {
        val json = remoteJson(
            strings = """"exercise.squat":"Sentadilla","workout.sets_format":"{sets} × {reps}"""",
            aliases = """"ohp":["Press militar"]""",
            templates = """"base-5x5":{"name":"5×5 básico","description":"Fuerza","days":["Día A","Día B"]}""",
        )
        val pack = validate(bytes = bytes(json))
        assertEquals("es", pack.locale)
        assertEquals("Español", pack.name)
        assertEquals("Sentadilla", pack.strings["exercise.squat"])
        assertEquals(listOf("Press militar"), pack.exerciseAliases["ohp"])
        assertEquals("5×5 básico", pack.templates.getValue("base-5x5").name)
        assertEquals(listOf("Día A", "Día B"), pack.templates.getValue("base-5x5").days)
    }

    @Test
    fun `remote pack validation rejects size and integrity failures`() {
        val data = bytes()
        assertThrows(Exception::class.java) { validate(bytes = ByteArray(MAX_REMOTE_PACK_BYTES + 1), size = null, sha = null) }
        assertThrows(Exception::class.java) { validate(size = data.size.toLong() + 1) }
        assertThrows(Exception::class.java) { validate(sha = "0".repeat(40)) }
        assertThrows(Exception::class.java) { validate(bytes = byteArrayOf(0xC3.toByte(), 0x28), size = 2, sha = null) }
    }

    @Test
    fun `remote pack validation rejects wrong identity and bundled locales`() {
        assertThrows(Exception::class.java) { validate(fileName = "pt.json") }
        assertThrows(Exception::class.java) { validate(fileName = "ko.json", bytes = bytes(remoteJson(locale = "ko", strings = """"exercise.squat":"스쿼트""""))) }
        assertThrows(Exception::class.java) { validate(fileName = "es.json", bytes = bytes("not json")) }
        assertThrows(Exception::class.java) {
            validate(bytes = bytes(remoteJson(templates = """"unknown-template":{"name":"X"}""")))
        }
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
            validate(bytes = bytes(remoteJson(strings = """"exercise.squat":"Sentadilla","exercise.ohp":"Press"""", aliases = """"bench":["Press"]""")))
        }
        // Stable IDs are allowed for the same exercise.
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
            validateRemotePack("fr.json", bytes(conflict), null, null, bundled, existing)
        }
        val sameExercise = remoteJson(
            locale = "fr",
            name = "Français",
            strings = """"exercise.squat":"Sentadilla"""",
        )
        assertNotNull(validateRemotePack("fr.json", bytes(sameExercise), null, null, bundled, existing))
    }

    @Test
    fun `remote pack validation rejects placeholder mismatches`() {
        assertThrows(Exception::class.java) {
            validate(bytes = bytes(remoteJson(strings = """"workout.sets_format":"{sets} series"""")))
        }
        assertThrows(Exception::class.java) {
            validate(bytes = bytes(remoteJson(strings = """"workout.sets_format":"{sets} × {reps} {extra}""")))
        }
        assertNotNull(validate(bytes = bytes(remoteJson(strings = """"workout.sets_format":"{reps} × {sets}""""))))
    }

    @Test
    fun `language options show statuses and skip bundled duplicates`() {
        val downloadSha = "a".repeat(40)
        val updateSha = "b".repeat(40)
        val listed = listOf(
            RemotePackEntry("en", "en.json", "c".repeat(40), 100),
            RemotePackEntry("ja", "ja.json", downloadSha, 2000),
            RemotePackEntry("fr", "fr.json", updateSha, 3000),
            RemotePackEntry("es", "es.json", "d".repeat(40), 4000),
        )
        val downloads = mapOf(
            "ja" to DownloadedPackInfo("ja", "ja.json", downloadSha, 2000, 111L),
            "fr" to DownloadedPackInfo("fr", "fr.json", "a".repeat(40), 1500, 222L),
            "de" to DownloadedPackInfo("de", "de.json", "e".repeat(40), 1200, 333L),
        )
        val packs = bundled + mapOf(
            "ja" to LanguagePack("ja", "日本語", emptyMap(), "Japanese"),
            "fr" to LanguagePack("fr", "Français", emptyMap(), "French"),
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
        assertEquals(2000L, byLocale.getValue("ja").sizeBytes)
        assertEquals(111L, byLocale.getValue("ja").updatedAt)
        assertEquals(LanguageOptionStatus.UPDATE_AVAILABLE, byLocale.getValue("fr").status)
        assertEquals(3000L, byLocale.getValue("fr").sizeBytes)
        assertEquals(LanguageOptionStatus.NO_LONGER_LISTED, byLocale.getValue("de").status)
        assertEquals(LanguageOptionStatus.NOT_DOWNLOADED, byLocale.getValue("es").status)
        assertNull(byLocale["pt"])
        val es = byLocale.getValue("es")
        assertTrue(es.name.isNotBlank())
        assertTrue(es.englishName.isNotBlank())
        assertEquals(4000L, es.sizeBytes)
    }

    @Test
    fun `normalize key matches exercise catalog rules`() {
        assertEquals("squat", ExerciseCatalog.normalizeKey("  Squat  "))
        assertTrue(Exercises.all.isNotEmpty())
    }
}
