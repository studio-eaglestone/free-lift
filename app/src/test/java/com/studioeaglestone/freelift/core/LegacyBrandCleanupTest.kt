package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyBrandCleanupTest {

    private val legacyTemplate = """
        name: 5x5 Strength
        description: Liftosaur 스크립트에서 가져온 프로그램입니다.
        # Week 1
        ## Workout A
        Squat / 5x5 / 67.5kg / +2.5kg
        Bench Press / 5x5 / 62.5kg / +2.5kg
    """.trimIndent()

    @Test
    fun `cleans legacy brand from saved template and makes description bilingual`() {
        val cleaned = LegacyBrandCleanup.cleanTemplate(legacyTemplate)

        assertFalse(LegacyBrandCleanup.containsBrand(cleaned))
        val en = ProgramTemplateParser.parse("custom-1", cleaned, "en", TestExercises.catalog).program!!
        val ko = ProgramTemplateParser.parse("custom-1", cleaned, "ko", TestExercises.catalog).program!!
        assertTrue(en.description.contains("script"))
        assertTrue(ko.description.contains("스크립트"))
        assertFalse(en.description.contains("Liftosaur"))
        assertEquals("Workout A", en.days.first().title)
        assertEquals("Workout A", ko.days.first().title)
    }

    @Test
    fun `cleans decoded old backup without changing custom exercise names`() {
        val template = """
            name: Liftosaur 5x5
            description: Liftosaur 스크립트에서 가져온 프로그램입니다.
            ## Liftosaur Day A
            Squat / 5x5 / 20kg
            Liftosaur Row / 3x5 / 20kg
        """.trimIndent()
        val data = AppData(
            onboardingDone = true,
            customPrograms = mapOf("custom-1" to template),
            history = listOf(
                WorkoutSession(
                    id = 1L,
                    dayIndex = 0,
                    dayTitle = "Liftosaur Day A",
                    startedAt = 10L,
                    finishedAt = 20L,
                    entries = listOf(
                        SessionEntry(
                            exerciseId = "imported-liftosaur-row",
                            weightKg = 20.0,
                            completedSets = 3,
                            targetSets = 3,
                            targetReps = 5,
                            failed = false,
                            nextWeightKg = 20.0,
                            exerciseName = "Liftosaur Row",
                        ),
                    ),
                ),
            ),
        )

        val backup = AppDataCodec.encode(data)
        assertTrue(WorkoutImport.classify(backup, TestExercises.catalog) is WorkoutImportResult.FreeLiftBackup)
        val decoded = AppDataCodec.decode(backup)

        val cleanedTemplate = decoded.customPrograms.getValue("custom-1")
        assertFalse(cleanedTemplate.contains("Liftosaur 스크립트"))
        assertTrue(cleanedTemplate.contains("Liftosaur Row / 3x5 / 20kg"))
        assertEquals("5x5", ProgramTemplateParser.parse("custom-1", cleanedTemplate, "en", TestExercises.catalog).program!!.name)
        assertEquals("Day A", decoded.history.single().dayTitle)
        assertEquals("Liftosaur Row", decoded.history.single().entries.single().exerciseName)
    }

    @Test
    fun `keeps user written description text when it only mentions the legacy name`() {
        val template = "name: Mine\ndescription: My Liftosaur style notes\n## Day 1\nSquat / 5x5 / 20kg"
        val cleaned = LegacyBrandCleanup.cleanTemplate(template)
        assertFalse(cleaned.contains("Liftosaur"))
        assertTrue(cleaned.contains("description: My style notes"))
    }

    @Test
    fun `cleanup is idempotent and leaves normal templates unchanged`() {
        val plain = "name: Mine\n## Day 1\nSquat / 5x5 / 20kg"
        assertEquals(plain, LegacyBrandCleanup.cleanTemplate(plain))

        val once = LegacyBrandCleanup.cleanTemplate(legacyTemplate)
        assertEquals(once, LegacyBrandCleanup.cleanTemplate(once))

        val data = AppData(onboardingDone = true, customPrograms = mapOf("custom-1" to plain))
        assertEquals(data, LegacyBrandCleanup.cleanData(data))
    }
}
