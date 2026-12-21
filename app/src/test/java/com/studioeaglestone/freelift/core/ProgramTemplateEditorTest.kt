package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramTemplateEditorTest {

    @Test
    fun `replaces the selected exercise and keeps its settings`() {
        val text = listOf(
            "// My program",
            "name: My Program",
            "description: Test",
            "## Workout A",
            "squat / 5x5 / 20kg / +2.5kg / 180s",
            "bench / 5x5 / 20kg",
            "## Workout B",
            "deadlift / 1x5 / 40kg",
        ).joinToString("\n")

        val edited = ProgramTemplateEditor.replaceExerciseName(text, 0, 1, "ohp")!!

        assertTrue(edited.contains("squat / 5x5 / 20kg / +2.5kg / 180s"))
        assertTrue(edited.contains("ohp / 5x5 / 20kg"))
        assertTrue(edited.contains("deadlift / 1x5 / 40kg"))
        assertTrue(edited.contains("// My program"))
        val parsed = ProgramTemplateParser.parse("test", edited, "en", TestExercises.catalog)
        assertTrue(parsed.errors.toString(), parsed.isValid)
        assertEquals(listOf("squat", "ohp"), parsed.program!!.days[0].exercises.map { it.id })
    }

    @Test
    fun `keeps indentation and spacing around the replaced name`() {
        val text = "name: P\n## Day A\n  bench   / 5x5 / 20kg\n# note\nrow / 5x5 / 30kg"
        val edited = ProgramTemplateEditor.replaceExerciseName(text, 0, 0, "  덤벨 벤치프레스  ")!!
        assertTrue(edited.contains("  덤벨 벤치프레스   / 5x5 / 20kg"))
        assertTrue(edited.contains("# note"))
        assertTrue(edited.contains("row / 5x5 / 30kg"))
    }

    @Test
    fun `rejects invalid positions and names`() {
        val text = "name: P\n## Day A\nsquat / 5x5 / 20kg"
        assertNull(ProgramTemplateEditor.replaceExerciseName(text, 0, 1, "ohp"))
        assertNull(ProgramTemplateEditor.replaceExerciseName(text, 1, 0, "ohp"))
        assertNull(ProgramTemplateEditor.replaceExerciseName(text, 0, 0, " "))
        assertNull(ProgramTemplateEditor.replaceExerciseName(text, 0, 0, "bench / 5x5"))
        assertNull(ProgramTemplateEditor.replaceExerciseName(text, 0, 0, "bench\nrow"))
        assertNull(ProgramTemplateEditor.replaceExerciseName(text, -1, 0, "ohp"))
    }
}
