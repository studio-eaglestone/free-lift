package com.studioeaglestone.freelift.core

import com.studioeaglestone.freelift.i18n.LanguagePack
import com.studioeaglestone.freelift.i18n.parseLanguagePack
import java.io.File

/** Strict loader for repository language packs and their localized templates used by tests. */
object TestLanguagePacks {
    val rootDir: File = File(System.getProperty("languagePackDir") ?: "../language-pack")

    val packs: Map<String, LanguagePack> by lazy {
        val folders = rootDir.listFiles { file -> file.isDirectory && File(file, "${file.name}.json").isFile }
            .orEmpty()
            .sortedBy { it.name }
        check(folders.isNotEmpty()) { "No language packs found in ${rootDir.absolutePath}" }
        val result = linkedMapOf<String, LanguagePack>()
        for (folder in folders) {
            val file = File(folder, "${folder.name}.json")
            val pack = parseLanguagePack(file.readText(Charsets.UTF_8))
            check(pack.locale == folder.name) {
                "${file.name}: locale '${pack.locale}' must match the folder name"
            }
            check(result.put(pack.locale, pack) == null) {
                "Duplicate language pack locale: ${pack.locale}"
            }
        }
        result
    }

    val templates: Map<String, Map<String, String>> by lazy {
        packs.keys.associateWith { locale -> loadTemplates(locale) }
    }

    fun loadTemplates(locale: String): Map<String, String> {
        val dir = File(rootDir, "$locale/workout-template")
        val files = dir.listFiles { file -> file.isFile && file.extension == "txt" }
            .orEmpty()
            .sortedBy { it.name }
        check(files.isNotEmpty()) { "No workout templates found in ${dir.absolutePath}" }
        return files.associate { file ->
            val id = file.nameWithoutExtension
            check(id in BUILT_IN_TEMPLATE_IDS) { "Unknown built-in template file: ${file.name}" }
            id to file.readText(Charsets.UTF_8)
        }
    }

    val locales: List<String> get() = packs.keys.sorted()

    val nonKoreanLocales: List<String>
        get() = locales.filter { LocaleTags.language(it) != "ko" }

    val bundledLocales: Set<String> = setOf("en", "ko")

    val bundledPacks: Map<String, LanguagePack>
        get() = packs.filterKeys { it in bundledLocales }

    val bundledTemplates: Map<String, Map<String, String>>
        get() = templates.filterKeys { it in bundledLocales }
}
