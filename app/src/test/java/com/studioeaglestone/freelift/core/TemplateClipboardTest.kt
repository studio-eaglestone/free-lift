package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateClipboardTest {
    private val catalog = ExerciseCatalog(
        mapOf(
            "squat" to listOf("Squat", "스쿼트"),
            "bench" to listOf("Bench Press", "벤치프레스"),
        ),
    )

    @Test
    fun `normalize removes a leading BOM and converts CRLF`() {
        assertEquals("name: A\nsquat / 5x5 / 20kg", TemplateClipboard.normalize("\uFEFFname: A\r\nsquat / 5x5 / 20kg"))
    }

    @Test
    fun `limits accept 400 lines and reject 401`() {
        assertTrue(TemplateClipboard.fitsLimits((1..400).joinToString("\n") { "// x" }))
        assertFalse(TemplateClipboard.fitsLimits((1..401).joinToString("\n") { "// x" }))
        assertFalse(TemplateClipboard.fitsLimits("a".repeat(33_000)))
    }

    @Test
    fun `portable copy rewrites built-in names and keeps custom names`() {
        val text = "name: A\n## Day 1\n스쿼트 / 5x5 / 20kg / +2.5kg / 180s\n벤치프레스 / 5x5 / 20kg\nMy Lift / 3x8 / bw / 90s"
        val portable = TemplateClipboard.toPortable(text, "ko", catalog)
        assertEquals(
            "name: A\n## Day 1\nsquat / 5x5 / 20kg / +2.5kg / 180s\nbench / 5x5 / 20kg\nMy Lift / 3x8 / bw / 90s",
            portable,
        )
    }
}
