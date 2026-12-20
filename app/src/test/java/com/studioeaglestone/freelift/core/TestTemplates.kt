package com.studioeaglestone.freelift.core

object TestTemplates {
    fun text(id: String = DEFAULT_PROGRAM_ID, locale: String = "ko"): String =
        TestLanguagePacks.templates.getValue(locale).getValue(id)

    fun load(id: String = DEFAULT_PROGRAM_ID, locale: String = "ko"): WorkoutProgram {
        val canonicalText = TestLanguagePacks.templates.getValue("en").getValue(id)
        val canonical = ProgramTemplateParser.parse(id, canonicalText, "en", TestExercises.catalog).program
            ?: error("English template $id failed to parse")
        val text = text(id, locale)
        val result = ProgramTemplateParser.parseBuiltIn(id, text, locale, TestExercises.catalog, canonical)
        return result.program ?: error("Template $id ($locale) failed: ${result.errors}")
    }
}
