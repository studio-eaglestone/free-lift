package com.studioeaglestone.freelift.content

import com.studioeaglestone.freelift.core.AchievementMetric
import com.studioeaglestone.freelift.core.BUILT_IN_TEMPLATE_IDS
import com.studioeaglestone.freelift.core.ProgramTemplateParser
import com.studioeaglestone.freelift.core.TestContentCatalog
import com.studioeaglestone.freelift.core.TestExercises
import com.studioeaglestone.freelift.core.alignBuiltInProgram
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ContentCatalogTest {

    private val catalog = TestContentCatalog.catalog
    private val raw: String get() = TestContentCatalog.file.readText(Charsets.UTF_8)

    @Test
    fun `repository content has 20 achievements and five extra programs`() {
        assertEquals(1, catalog.schema)
        assertEquals(20, catalog.achievements.size)
        assertEquals(20, catalog.achievements.map { it.id }.toSet().size)
        assertEquals(5, catalog.programs.size)
        assertEquals(5, catalog.programs.map { it.id }.toSet().size)
        val levels = catalog.programs.groupingBy { it.level }.eachCount()
        assertEquals(2, levels[ProgramLevel.BEGINNER])
        assertEquals(2, levels[ProgramLevel.INTERMEDIATE])
        assertEquals(1, levels[ProgramLevel.ADVANCED])
        assertTrue(catalog.programs.none { it.id in BUILT_IN_TEMPLATE_IDS })
        val metrics = catalog.achievements.map { it.metric }.toSet()
        assertTrue(AchievementMetric.BIG3_TOTAL_KG in metrics)
        assertEquals(4, catalog.achievements.count { it.metric == AchievementMetric.BIG3_TOTAL_KG })
    }

    @Test
    fun `every extra program parses in every language and matches english structure`() {
        val hangul = Regex("[\\uAC00-\\uD7A3]")
        for (program in catalog.programs) {
            val english = program.templates.getValue("en")
            val canonical = ProgramTemplateParser.parse(program.id, english, "en", TestExercises.catalog)
            assertTrue("${program.id} English template is invalid", canonical.isValid)
            for ((locale, text) in program.templates) {
                val parsed = ProgramTemplateParser.parse(program.id, text, locale, TestExercises.catalog)
                assertTrue("${program.id}/$locale is invalid: ${parsed.errors}", parsed.isValid)
                assertNotNull(parsed.program)
                if (locale != "en") {
                    alignBuiltInProgram(parsed.program!!, canonical.program!!)
                }
                val language = Locale.forLanguageTag(locale).language
                if (language != "ko") {
                    assertFalse("${program.id}/$locale has Korean text", hangul.containsMatchIn(text))
                }
                assertFalse("${program.id}/$locale has locale tags", Regex("\\[[a-z]{2}(?:-[A-Za-z0-9]+)?]").containsMatchIn(text))
            }
            assertTrue("${program.id} fit is missing Korean", program.fit("ko").isNotBlank())
            assertTrue("${program.id} fit is missing English", program.fit("en").isNotBlank())
            assertTrue("${program.id} fit is missing Vietnamese", program.fit("vi").isNotBlank())
        }
    }

    @Test
    fun `achievement text is localized with english fallback`() {
        val big3 = catalog.achievements.first { it.id == "big3_300" }
        assertEquals("3대 300kg", big3.title("ko"))
        assertEquals("Big 3 300 kg", big3.title("en"))
        assertEquals("Big 3 300 kg", big3.title("vi"))
        assertEquals("Big 3 300 kg", big3.title("pt-BR"))
        assertTrue(big3.description("ko").contains("300kg"))
    }

    @Test
    fun `invalid catalogues are rejected`() {
        fun mutated(transform: (JSONObject) -> Unit): JSONObject =
            JSONObject(raw).also(transform)

        fun assertRejected(name: String, transform: (JSONObject) -> Unit) {
            val error = runCatching { parseContentCatalog(mutated(transform).toString(), TestExercises.catalog) }.exceptionOrNull()
            assertTrue("$name should be rejected", error is IllegalArgumentException)
        }

        assertRejected("unsupported schema") { it.put("schema", 2) }
        assertRejected("duplicate achievement id") { root ->
            val achievements = root.getJSONArray("achievements")
            val first = achievements.getJSONObject(0)
            achievements.getJSONObject(1).put("id", first.getString("id"))
        }
        assertRejected("unknown achievement metric") { root ->
            root.getJSONArray("achievements").getJSONObject(0).put("metric", "run_script")
        }
        assertRejected("empty programmes") { root ->
            root.put("programs", org.json.JSONArray())
        }
        assertRejected("programme id conflicts with built-in") { root ->
            root.getJSONArray("programs").getJSONObject(0).put("id", "base-5x5")
        }
        assertRejected("translated structure differs") { root ->
            val program = root.getJSONArray("programs").getJSONObject(0)
            val lines = program.getJSONObject("template").getJSONArray("ko")
            for (index in 0 until lines.length()) {
                val line = lines.getString(index)
                if (line.startsWith("squat / 5x5")) lines.put(index, "squat / 3x5 / 20kg")
            }
        }
        assertRejected("Korean text in English template") { root ->
            val program = root.getJSONArray("programs").getJSONObject(0)
            val lines = program.getJSONObject("template").getJSONArray("en")
            for (index in 0 until lines.length()) {
                val line = lines.getString(index)
                if (line.startsWith("description:")) lines.put(index, "description: 한국어 설명")
            }
        }
    }
}
