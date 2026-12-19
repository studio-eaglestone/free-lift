package com.studioeaglestone.freelift.i18n

import com.studioeaglestone.freelift.core.ProgramTemplateParser
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagePackTest {

    private fun loadPacks(): Map<String, LanguagePack> {
        val dir = File(System.getProperty("languagePackDir") ?: "../language-pack")
        return dir.listFiles { file -> file.isFile && file.extension == "json" }
            .orEmpty()
            .associate { file ->
                val pack = parseLanguagePack(file.readText(Charsets.UTF_8))
                pack.locale to pack
            }
    }

    @Test
    fun `korean and english packs have the same keys`() {
        val packs = loadPacks()
        assertTrue(packs.containsKey("ko"))
        assertTrue(packs.containsKey("en"))
        assertEquals(packs.getValue("ko").strings.keys, packs.getValue("en").strings.keys)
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
    fun `english pack contains no korean text`() {
        val packs = loadPacks()
        val hangul = Regex("[\\uAC00-\\uD7A3]")
        val offenders = packs.getValue("en").strings
            .filterValues { hangul.containsMatchIn(it) }
            .keys
        assertTrue("English pack has Korean text: $offenders", offenders.isEmpty())
    }

    @Test
    fun `editor samples are valid programs in their own language`() {
        val packs = loadPacks()
        for ((locale, pack) in packs) {
            val sample = pack.strings.getValue("editor.sample")
            val parsed = ProgramTemplateParser.parse("custom-sample", sample, locale)
            assertTrue("$locale sample errors: ${parsed.errors}", parsed.isValid)
            assertTrue(parsed.program!!.name.isNotBlank())
        }
    }

    @Test
    fun `missing key falls back to korean`() {
        val packs = loadPacks()
        val strings = AppStrings(packs, packs.getValue("en"))
        assertEquals(packs.getValue("ko").strings["app_name"], strings["app_name"])
        assertEquals("비어있는키", strings["비어있는키"])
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
