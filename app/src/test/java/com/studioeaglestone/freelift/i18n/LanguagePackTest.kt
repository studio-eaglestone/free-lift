package com.studioeaglestone.freelift.i18n

import com.studioeaglestone.freelift.core.BUILT_IN_TEMPLATE_IDS
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.LocaleTags
import com.studioeaglestone.freelift.core.ProgramTemplateParser
import com.studioeaglestone.freelift.core.TestLanguagePacks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LanguagePackTest {

    private fun loadPacks(): Map<String, LanguagePack> = TestLanguagePacks.packs

    @Test
    fun `language packs exist and include the english fallback`() {
        val packs = loadPacks()
        assertTrue(packs.isNotEmpty())
        assertTrue(packs.containsKey(LocaleTags.FALLBACK))
        for ((locale, pack) in packs) {
            assertTrue("$locale name is blank", pack.name.isNotBlank())
            assertTrue("$locale englishName is blank", pack.englishName.isNotBlank())
        }
    }

    @Test
    fun `all language packs have the same keys`() {
        val packs = loadPacks()
        val expected = packs.getValue(LocaleTags.FALLBACK).strings.keys
        for ((locale, pack) in packs) {
            assertEquals("$locale keys differ", expected, pack.strings.keys)
        }
    }

    @Test
    fun `all string values are not empty`() {
        val packs = loadPacks()
        for ((locale, pack) in packs) {
            for ((key, value) in pack.strings) {
                assertFalse("empty value: $locale/$key", value.isBlank())
            }
        }
    }

    @Test
    fun `non korean packs contain no korean text`() {
        val packs = loadPacks()
        val hangul = Regex("[\\uAC00-\\uD7A3]")
        for (locale in TestLanguagePacks.nonKoreanLocales) {
            val pack = packs.getValue(locale)
            val offenders = pack.strings
                .filterValues { hangul.containsMatchIn(it) }
                .keys
            assertTrue("$locale pack has Korean text: $offenders", offenders.isEmpty())
            val aliasOffenders = pack.exerciseAliases.values.flatten()
                .filter { hangul.containsMatchIn(it) }
            assertTrue("$locale pack has Korean aliases: $aliasOffenders", aliasOffenders.isEmpty())
        }
    }

    @Test
    fun `every language folder has a matching pack and complete template set`() {
        val dirs = TestLanguagePacks.rootDir.listFiles { file -> file.isDirectory }
            .orEmpty()
            .sortedBy { it.name }
        assertTrue(dirs.isNotEmpty())
        for (dir in dirs) {
            val locale = dir.name
            assertTrue("invalid locale folder: $locale", isValidRemoteLocaleTag(locale))
            assertTrue("$locale pack file is missing", File(dir, "$locale.json").isFile)
            val templateDir = File(dir, "workout-template")
            val templateIds = templateDir.listFiles { file -> file.isFile && file.extension == "txt" }
                .orEmpty()
                .map { it.nameWithoutExtension }
                .toSet()
            assertEquals("$locale template set", BUILT_IN_TEMPLATE_IDS, templateIds)
            assertFalse("legacy root pack file: $locale", File(TestLanguagePacks.rootDir, "$locale.json").exists())
        }
        assertFalse(
            "legacy root workout-template folder",
            File(TestLanguagePacks.rootDir.parentFile, "workout-template").exists(),
        )
    }

    @Test
    fun `built in exercise names and aliases resolve in every language`() {
        val packs = loadPacks()
        val catalog = buildExerciseCatalog(packs.values)
        for (exercise in Exercises.library) {
            assertEquals(exercise.id, catalog.find(exercise.id)?.id)
            assertEquals(exercise.id, catalog.find(exercise.id.uppercase())?.id)
            for ((locale, pack) in packs) {
                val displayName = pack.strings.getValue("exercise.${exercise.id}")
                assertEquals("$locale display name: $displayName", exercise.id, catalog.find(displayName)?.id)
                pack.exerciseAliases[exercise.id].orEmpty().forEach { alias ->
                    assertEquals("$locale alias: $alias", exercise.id, catalog.find(alias)?.id)
                }
            }
        }
    }

    @Test
    fun `every library exercise has metadata and localized labels`() {
        val packs = loadPacks()
        for (exercise in Exercises.library) {
            assertTrue("${exercise.id} has no equipment", exercise.equipment != null)
            assertTrue("${exercise.id} has no primary muscle", exercise.primaryMuscle != null)
        }
        val equipmentCodes = com.studioeaglestone.freelift.core.ExerciseEquipment.entries.map { it.code }
        val muscleCodes = com.studioeaglestone.freelift.core.ExerciseMuscle.entries.map { it.code }
        for ((locale, pack) in packs) {
            for (code in equipmentCodes) {
                assertFalse("$locale missing equipment label $code", pack.strings["exercise.equipment.$code"].isNullOrBlank())
            }
            for (code in muscleCodes) {
                assertFalse("$locale missing muscle label $code", pack.strings["exercise.muscle.$code"].isNullOrBlank())
            }
        }
    }

    @Test
    fun `exercise aliases reference known exercises and have no blank values`() {
        val knownIds = Exercises.library.map { it.id }.toSet()
        for ((locale, pack) in loadPacks()) {
            for ((id, aliases) in pack.exerciseAliases) {
                assertTrue("$locale unknown exercise id: $id", id in knownIds)
                for (alias in aliases) {
                    assertFalse("$locale/$id blank alias", alias.isBlank())
                }
            }
        }
    }

    @Test
    fun `exercise names and aliases do not conflict across exercises`() {
        val owners = Exercises.library.associate { ExerciseCatalog.normalizeKey(it.id) to it.id }.toMutableMap()
        for (pack in loadPacks().values.sortedBy { it.locale }) {
            for (exercise in Exercises.library) {
                val names = listOfNotNull(pack.strings["exercise.${exercise.id}"]) +
                    pack.exerciseAliases[exercise.id].orEmpty()
                for (name in names) {
                    val key = ExerciseCatalog.normalizeKey(name)
                    if (key.isEmpty()) continue
                    val previous = owners.put(key, exercise.id)
                    assertTrue(
                        "key '$key' maps to both $previous and ${exercise.id}",
                        previous == null || previous == exercise.id,
                    )
                }
            }
        }
    }

    @Test
    fun `editor samples are valid programs in their own language`() {
        val packs = loadPacks()
        val catalog = buildExerciseCatalog(packs.values)
        for ((locale, pack) in packs) {
            val sample = pack.strings.getValue("editor.sample")
            val parsed = ProgramTemplateParser.parse("custom-sample", sample, locale, catalog)
            assertTrue("$locale sample errors: ${parsed.errors}", parsed.isValid)
            assertTrue(parsed.program!!.name.isNotBlank())
        }
    }

    @Test
    fun `template syntax help and built-in templates do not describe other languages`() {
        val localeTag = Regex("\\[[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})?]")
        for ((locale, pack) in loadPacks()) {
            val help = pack.strings.getValue("editor.help")
            assertFalse("$locale help has locale tags", localeTag.containsMatchIn(help))
            assertFalse("$locale help mentions [locale]", help.contains("[locale]"))
            assertFalse("$locale help has language tag hint", help.contains("[언어코드]"))
        }
        for ((locale, templates) in TestLanguagePacks.templates) {
            for ((id, text) in templates) {
                assertFalse("$locale/$id has locale tags", localeTag.containsMatchIn(text))
                assertFalse("$locale/$id mentions [locale]", text.contains("[locale]"))
            }
        }
    }

    @Test
    fun `every term marker has glossary entries in its pack`() {
        val marker = Regex("\\{term_([a-z0-9_]+)\\}")
        val packs = loadPacks()
        for ((locale, pack) in packs) {
            for ((key, value) in pack.strings) {
                for (match in marker.findAll(value)) {
                    val id = match.groupValues[1]
                    for (field in listOf("term", "short", "body")) {
                        val glossaryKey = "glossary.$id.$field"
                        assertTrue(
                            "$locale/$key references missing $glossaryKey",
                            !pack.strings[glossaryKey].isNullOrBlank(),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `term markers match across language packs`() {
        val marker = Regex("\\{term_([a-z0-9_]+)\\}")
        val packs = loadPacks()
        val english = packs.getValue(LocaleTags.FALLBACK)
        fun markersByKey(pack: LanguagePack): Map<String, List<String>> = pack.strings.mapValues { (_, value) ->
            marker.findAll(value).map { it.groupValues[1] }.toList()
        }.filterValues { it.isNotEmpty() }
        val expected = markersByKey(english)
        for ((locale, pack) in packs) {
            assertEquals("$locale term markers differ", expected, markersByKey(pack))
        }
    }

    @Test
    fun `every glossary term has short and body text`() {
        val packs = loadPacks()
        for ((locale, pack) in packs) {
            val ids = pack.strings.keys
                .filter { it.startsWith("glossary.") && it.endsWith(".term") }
                .map { it.removePrefix("glossary.").removeSuffix(".term") }
            assertTrue("$locale has no glossary terms", ids.isNotEmpty())
            for (id in ids) {
                for (field in listOf("short", "body")) {
                    val key = "glossary.$id.$field"
                    assertTrue("$locale missing $key", !pack.strings[key].isNullOrBlank())
                }
            }
        }
    }

    @Test
    fun `pack parser rejects malformed packs and normalizes locale tags`() {
        val ok = parseLanguagePack("""{"locale":"pt_br","name":"Português","strings":{"a":"Olá"}}""")
        assertEquals("pt-BR", ok.locale)
        assertTrue(runCatching { parseLanguagePack("{") }.isFailure)
        assertTrue(runCatching { parseLanguagePack("""{"name":"X","strings":{"a":"x"}}""") }.isFailure)
        assertTrue(runCatching { parseLanguagePack("""{"locale":"en","name":"X","strings":{"a":" "}}""") }.isFailure)
        assertTrue(
            runCatching {
                parseLanguagePack("""{"locale":"en","name":"X","strings":{"a":"x"},"exerciseAliases":{"squat":[]}}""")
            }.isFailure,
        )
        assertTrue(
            runCatching {
                parseLanguagePack("""{"locale":"en","name":"X","strings":{"a":"x"},"exerciseAliases":{"squat":[" "]}}""")
            }.isFailure,
        )
    }

    @Test
    fun `pack parser ignores the legacy inline templates field`() {
        val pack = parseLanguagePack(
            """{"locale":"ja","name":"日本語","strings":{"a":"x"},"templates":{"base-5x5":{"name":"5×5 ベース","days":["A","B"]}}}""",
        )
        assertEquals("ja", pack.locale)
        assertEquals("日本語", pack.name)
        assertEquals("x", pack.strings.getValue("a"))
    }

    @Test
    fun `missing key falls back to english`() {
        val english = LanguagePack(
            locale = "en",
            name = "English",
            strings = mapOf("only_in_english" to "Fallback", "app_name" to "FreeLift"),
        )
        val korean = LanguagePack(
            locale = "ko",
            name = "한국어",
            strings = mapOf("app_name" to "FreeLift"),
        )
        val packs = mapOf("en" to english, "ko" to korean)
        val fromKorean = AppStrings(packs, korean)
        assertEquals("Fallback", fromKorean["only_in_english"])
        assertEquals("FreeLift", fromKorean["app_name"])
        assertEquals("비어있는키", fromKorean["비어있는키"])
        val fromEnglish = AppStrings(packs, english)
        assertEquals("Fallback", fromEnglish["only_in_english"])
        assertEquals("missing.key", fromEnglish["missing.key"])
    }

    @Test
    fun `format replaces placeholders`() {
        val packs = loadPacks()
        val strings = AppStrings(packs, packs.getValue("ko"))
        val text = strings.format("workout.sets_format", "sets" to "5", "reps" to "5")
        assertTrue(text.contains("5"))
        assertFalse(text.contains("{sets}"))
        assertFalse(text.contains("{reps}"))
    }
}
