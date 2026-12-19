package com.studioeaglestone.freelift.core

import java.io.File

object TestTemplates {
    fun load(id: String = DEFAULT_PROGRAM_ID): WorkoutProgram {
        val dir = System.getProperty("workoutTemplateDir") ?: "workout-template"
        val text = File(dir, "$id.txt").readText(Charsets.UTF_8)
        return ProgramTemplateParser.parse(id, text, "ko", TestExercises.catalog).program
            ?: error("Template $id failed to parse")
    }
}
