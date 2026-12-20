package com.studioeaglestone.freelift.data

import android.content.Context
import com.studioeaglestone.freelift.core.DEFAULT_PROGRAM_ID
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.ProgramSummary
import com.studioeaglestone.freelift.core.ProgramTemplateParser
import com.studioeaglestone.freelift.core.ProgramTemplateText

/** Loads built-in workout templates from the workout-template/ asset folder. */
class ProgramTemplateRepository(context: Context) {
    private val appContext = context.applicationContext

    val builtInTexts: Map<String, String> by lazy {
        appContext.assets.list("")
            .orEmpty()
            .filter { it.endsWith(".txt") }
            .sorted()
            .mapNotNull { fileName ->
                val id = fileName.removeSuffix(".txt")
                val text = runCatching {
                    appContext.assets.open(fileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
                }.getOrNull()
                if (text != null) id to text else null
            }
            .toMap()
    }

    fun summaries(
        customPrograms: Map<String, String>,
        locale: String,
        catalog: ExerciseCatalog,
        templateTexts: Map<String, ProgramTemplateText> = emptyMap(),
    ): List<ProgramSummary> {
        val builtIns = builtInTexts.map { (id, text) ->
            val result = ProgramTemplateParser.parse(id, text, locale, catalog, templateTexts[id])
            ProgramSummary(id = id, program = result.program, builtIn = true, errors = result.errors)
        }.sortedBy { if (it.id == DEFAULT_PROGRAM_ID) 0 else 1 }

        val custom = customPrograms.map { (id, text) ->
            val result = ProgramTemplateParser.parse(id, text, locale, catalog)
            ProgramSummary(id = id, program = result.program, builtIn = false, errors = result.errors)
        }.sortedBy { it.program?.name ?: it.id }

        return builtIns + custom
    }
}
