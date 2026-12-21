package com.studioeaglestone.freelift.core

import com.studioeaglestone.freelift.content.ContentCatalog
import com.studioeaglestone.freelift.content.parseContentCatalog
import java.io.File

/** Loads the repository content catalogue used by JVM tests. */
object TestContentCatalog {
    val rootDir: File = File(System.getProperty("contentDir") ?: "../content")
    val file: File get() = File(rootDir, "catalog.json")

    val catalog: ContentCatalog by lazy {
        parseContentCatalog(file.readText(Charsets.UTF_8), TestExercises.catalog)
    }

    val definitions: List<AchievementDefinition>
        get() = catalog.achievements
}
