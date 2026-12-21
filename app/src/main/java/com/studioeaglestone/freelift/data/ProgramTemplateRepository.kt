package com.studioeaglestone.freelift.data

import com.studioeaglestone.freelift.content.ContentProgram
import com.studioeaglestone.freelift.core.BUILT_IN_TEMPLATE_IDS
import com.studioeaglestone.freelift.core.DEFAULT_PROGRAM_ID
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.ProgramSummary
import com.studioeaglestone.freelift.core.ProgramTemplateParser
import com.studioeaglestone.freelift.core.TemplateParseResult

/** Parses built-in and custom program templates. Built-in text comes from the active language pack. */
class ProgramTemplateRepository {

    fun summaries(
        customPrograms: Map<String, String>,
        locale: String,
        catalog: ExerciseCatalog,
        builtInTemplates: Map<String, String>,
        englishTemplates: Map<String, String> = builtInTemplates,
        contentPrograms: List<ContentProgram> = emptyList(),
    ): List<ProgramSummary> {
        val builtIns = BUILT_IN_TEMPLATE_IDS.mapNotNull { id ->
            val text = builtInTemplates[id] ?: englishTemplates[id] ?: return@mapNotNull null
            val result = parseBuiltIn(id, text, locale, catalog, englishTemplates[id])
            ProgramSummary(id = id, program = result.program, builtIn = true, errors = result.errors)
        }.sortedWith(
            compareBy<ProgramSummary> { if (it.id == DEFAULT_PROGRAM_ID) 0 else 1 }
                .thenBy { it.id },
        )

        val content = contentPrograms.mapNotNull { contentProgram ->
            val template = contentProgram.template(locale, catalog) ?: return@mapNotNull null
            val result = parseBuiltIn(
                id = contentProgram.id,
                text = template.text,
                locale = locale,
                catalog = catalog,
                canonicalEnglishText = template.canonicalEnglishText,
            )
            if (!result.isValid || result.program == null) return@mapNotNull null
            ProgramSummary(
                id = contentProgram.id,
                program = result.program,
                builtIn = true,
                errors = result.errors,
                content = true,
                fit = contentProgram.fit(locale),
                recommendedWeeks = contentProgram.recommendedWeeks,
            )
        }

        val custom = customPrograms.map { (id, text) ->
            val result = ProgramTemplateParser.parse(id, text, locale, catalog)
            ProgramSummary(id = id, program = result.program, builtIn = false, errors = result.errors)
        }.sortedBy { it.program?.name ?: it.id }

        return builtIns + content + custom
    }

    fun parseBuiltIn(
        id: String,
        text: String,
        locale: String,
        catalog: ExerciseCatalog,
        canonicalEnglishText: String?,
    ): TemplateParseResult {
        val canonical = canonicalEnglishText?.let {
            ProgramTemplateParser.parse(id, it, "en", catalog).program
        }
        return ProgramTemplateParser.parseBuiltIn(id, text, locale, catalog, canonical)
    }
}
