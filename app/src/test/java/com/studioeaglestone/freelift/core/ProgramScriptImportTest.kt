package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramScriptImportTest {

    private val script = """
        # Week 1
        ## Workout A
        Squat / 5x5 / 67.5kg / warmup: 1x5 20kg, 1x3 50%, 1x1 75% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)
        Bench Press / 5x5 / 62.5kg / warmup: 1x5 20kg, 1x3 70% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)
        Bent Over Row / 5x5 / 52.5kg / warmup: 1x5 20kg, 1x3 70% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)

        ## Workout B
        Squat / 5x5 / 70kg / warmup: 1x5 20kg, 1x3 50%, 1x1 75%
        Overhead Press / 5x5 / 45kg / warmup: 1x5 20kg, 1x3 70% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)
        Deadlift / 1x5 / 77.5kg / warmup: 1x5 40kg, 1x2 70% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)
    """.trimIndent()

    @Test
    fun `parses program script and makes a valid template`() {
        val days = ProgramScriptImport.parse(script)
        assertNotNull(days)
        assertEquals(2, days!!.size)
        assertEquals("Workout A", days[0].title)
        assertEquals(3, days[0].exercises.size)
        val squat = days[0].exercises.first()
        assertEquals("Squat", squat.name)
        assertEquals(5, squat.sets)
        assertEquals(5, squat.reps)
        assertEquals(67.5, squat.weightValue!!, 0.0)
        assertEquals(2.5, squat.incrementValue!!, 0.0)
        assertEquals("squat", TestExercises.catalog.find(squat.name)?.id)
        assertEquals(2, ProgramScriptImport.parse("$script\n⁰")?.size)

        val template = ProgramScriptImport.toFreeLiftTemplate(days, "스크립트 프로그램", "설명")
        val parsed = ProgramTemplateParser.parse("custom-test", template, "ko", TestExercises.catalog)
        assertTrue(parsed.errors.toString(), parsed.isValid)
        assertEquals(2, parsed.program!!.days.size)
        assertEquals(listOf("squat", "bench", "row"), parsed.program!!.days[0].exercises.map { it.id })
        assertEquals(listOf("squat", "ohp", "deadlift"), parsed.program!!.days[1].exercises.map { it.id })
        assertEquals(1, parsed.program!!.days[1].exercises.last().sets)
        assertEquals(77.5, parsed.program!!.days[1].exercises.last().defaultWeightKg, 0.0)
    }

    @Test
    fun `rejects non script text`() {
        assertNull(ProgramScriptImport.parse("hello world"))
        assertNull(
            ProgramScriptImport.parse(
                "name: 내 프로그램\n## Workout A\nSquat / 5x5 / 20kg",
            ),
        )
    }
}
