package com.studioeaglestone.freelift.core

import com.studioeaglestone.freelift.i18n.LanguagePack
import com.studioeaglestone.freelift.i18n.parseLanguagePack
import java.io.File

/** Strict loader for bundled language packs used by tests. */
object TestLanguagePacks {
    val packs: Map<String, LanguagePack> by lazy {
        val dir = File(System.getProperty("languagePackDir") ?: "../language-pack")
        val files = dir.listFiles { file -> file.isFile && file.extension == "json" }
            .orEmpty()
            .sortedBy { it.name }
        check(files.isNotEmpty()) { "No language packs found in ${dir.absolutePath}" }
        val result = linkedMapOf<String, LanguagePack>()
        for (file in files) {
            val pack = parseLanguagePack(file.readText(Charsets.UTF_8))
            check(pack.locale == file.nameWithoutExtension) {
                "${file.name}: locale '${pack.locale}' must match the file name"
            }
            check(result.put(pack.locale, pack) == null) {
                "Duplicate language pack locale: ${pack.locale}"
            }
        }
        result
    }

    val locales: List<String> get() = packs.keys.sorted()

    val nonKoreanLocales: List<String>
        get() = locales.filter { LocaleTags.language(it) != "ko" }
}
