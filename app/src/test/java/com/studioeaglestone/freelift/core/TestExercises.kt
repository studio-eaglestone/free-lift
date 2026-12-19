package com.studioeaglestone.freelift.core

import com.studioeaglestone.freelift.i18n.buildExerciseCatalog
import com.studioeaglestone.freelift.i18n.parseLanguagePack
import java.io.File

object TestExercises {
    val catalog: ExerciseCatalog by lazy {
        val dir = File(System.getProperty("languagePackDir") ?: "language-pack")
        val packs = dir.listFiles { file -> file.isFile && file.extension == "json" }
            .orEmpty()
            .map { file -> parseLanguagePack(file.readText(Charsets.UTF_8)) }
        buildExerciseCatalog(packs)
    }
}
