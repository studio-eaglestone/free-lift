package com.studioeaglestone.freelift.core

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks that every release note follows `.change-log/TEMPLATE.md` and that
 * the current app version has a matching changelog file.
 */
class ReleaseNotesTest {
    private val rootDir = File(System.getProperty("releaseNotesDir") ?: "../.change-log")
    private val appVersion = System.getProperty("appVersionName") ?: "0.3.0"

    private val categoryOrder = listOf(
        "✨ New features",
        "🐛 Bug fixes",
        "⚙️ Improvements",
        "🔒 Privacy and permissions",
        "📝 Documentation and tooling",
        "📌 Not included",
    )

    private val changelogName = Regex("^CHANGELOG-\\d+\\.\\d+(?:\\.\\d+)?\\.md$")

    private val changelogs: List<File>
        get() = rootDir.listFiles { file -> file.isFile && changelogName.matches(file.name) }
            ?.sortedBy { it.name }
            .orEmpty()

    private fun notesCandidatesFor(version: String): List<String> {
        val exact = "CHANGELOG-$version.md"
        return if (version.endsWith(".0")) {
            listOf(exact, "CHANGELOG-${version.substringBeforeLast('.')}.md")
        } else {
            listOf(exact)
        }
    }

    @Test
    fun `current app version has a matching release notes file`() {
        assertTrue("Release notes directory not found: ${rootDir.absolutePath}", rootDir.isDirectory)
        val candidates = notesCandidatesFor(appVersion)
        assertTrue(
            "Missing release notes for $appVersion. Expected one of $candidates in ${rootDir.absolutePath}.",
            candidates.any { File(rootDir, it).isFile },
        )
    }

    @Test
    fun `every changelog file follows the release note template`() {
        assertTrue("No changelog files found in ${rootDir.absolutePath}", changelogs.isNotEmpty())
        for (file in changelogs) {
            validate(file)
        }
    }

    private fun validate(file: File) {
        val name = file.name
        val text = file.readText(Charsets.UTF_8).replace("\r\n", "\n").trimEnd()
        val fileVersion = name.removePrefix("CHANGELOG-").removeSuffix(".md")

        val header = Regex("^<div align=\"center\">\\n\\n# FreeLift v(\\d+\\.\\d+\\.\\d+)\\n").find(text)
        assertTrue("$name must start with the centered FreeLift v<version> header.", header != null)
        val version = header!!.groupValues[1]
        assertTrue(
            "$name header version v$version does not match its file name.",
            version == fileVersion || version.startsWith("$fileVersion."),
        )

        val status = if (version.substringBefore('.').toInt() >= 1) "Stable" else "Pre-release"
        assertTrue(
            "$name is missing the status line '**$status** · Android 8.0+ · `com.studioeaglestone.freelift`'.",
            text.contains("\n**$status** · Android 8.0+ · `com.studioeaglestone.freelift`\n"),
        )

        val apkUrl = "https://github.com/studio-eaglestone/free-lift/releases/download/v$version/FreeLift-v$version.apk"
        val checksumUrl = "$apkUrl.sha256"
        assertTrue(
            "$name is missing the download badge for v$version.",
            text.contains(
                "[![Download FreeLift v$version APK](https://img.shields.io/badge/Download-FreeLift_v${version}_APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)]($apkUrl)",
            ),
        )
        assertTrue("$name is missing the [APK file] link.", text.contains("[APK file]($apkUrl)"))
        assertTrue("$name is missing the [SHA-256 checksum] link.", text.contains("[SHA-256 checksum]($checksumUrl)"))
        assertTrue(
            "$name is missing the [Install guide] link.",
            text.contains("[Install guide](https://github.com/studio-eaglestone/free-lift/wiki/Install)"),
        )
        assertTrue(
            "$name is missing the [User manual] link.",
            text.contains("[User manual](https://github.com/studio-eaglestone/free-lift/wiki/User-Guide)"),
        )

        val versionsLine = text.lines().firstOrNull { it.startsWith("**Versions:**") }
        assertTrue("$name is missing the Versions line.", versionsLine != null)
        assertTrue(
            "$name Versions line must mark **v$version (this release)**.",
            versionsLine!!.contains("**v$version (this release)**"),
        )
        assertTrue(
            "$name Versions line must link to all releases.",
            versionsLine.contains("[All releases](https://github.com/studio-eaglestone/free-lift/releases)"),
        )

        assertTrue(
            "$name is missing the install note below the summary.",
            text.contains("> FreeLift is installed directly from GitHub Releases, not an app store."),
        )
        val intro = Regex("</div>\\n\\n---\\n\\n(.+?)\\n\\n> FreeLift is installed directly", RegexOption.DOT_MATCHES_ALL)
            .find(text)
        assertTrue(
            "$name must have a short summary between the header and the install note.",
            intro != null && intro.groupValues[1].isNotBlank(),
        )

        val expectedSections = listOf("Release details", "Before you update", "Links", "License")
        val actualSections = Regex("^## (.+)$", RegexOption.MULTILINE).findAll(text)
            .map { it.groupValues[1] }
            .toList()
        assertEquals("$name top-level sections must follow the template order.", expectedSections, actualSections)

        val categories = Regex("<summary><b>(.+?)</b></summary>").findAll(text)
            .map { it.groupValues[1] }
            .toList()
        assertTrue("$name must have at least one details category.", categories.isNotEmpty())
        assertEquals("$name must not repeat a details category.", categories.size, categories.toSet().size)
        var lastCategoryIndex = -1
        for (category in categories) {
            val index = categoryOrder.indexOf(category)
            assertTrue("$name uses a category outside the template: '$category'.", index >= 0)
            assertTrue("$name categories are out of template order: '$category'.", index > lastCategoryIndex)
            lastCategoryIndex = index
        }

        val detailBlocks = Regex(
            "<details>\\n<summary><b>.+?</b></summary>\\n\\n(.+?)\\n\\n</details>",
            RegexOption.DOT_MATCHES_ALL,
        ).findAll(text).map { it.groupValues[1] }.toList()
        assertEquals("$name details accordions must match the category count.", categories.size, detailBlocks.size)
        for (block in detailBlocks) {
            assertTrue(
                "$name has a details category without bullet items.",
                block.lines().any { it.startsWith("- ") },
            )
        }

        assertTrue(
            "$name is missing the template Links line.",
            text.contains(
                "[GitHub repository](https://github.com/studio-eaglestone/free-lift) · " +
                    "[All releases](https://github.com/studio-eaglestone/free-lift/releases) · " +
                    "[GitHub Issues](https://github.com/studio-eaglestone/free-lift/issues) · " +
                    "[User manual](https://github.com/studio-eaglestone/free-lift/wiki) · " +
                    "[Full feature list](https://github.com/studio-eaglestone/free-lift/blob/main/docs/features.md) · " +
                    "[Privacy details](https://github.com/studio-eaglestone/free-lift/blob/main/docs/privacy.md)",
            ),
        )
        assertTrue(
            "$name is missing the template License line.",
            text.contains(
                "FreeLift is source-available under the PolyForm Strict License 1.0.0. " +
                    "See [LICENSE](https://github.com/studio-eaglestone/free-lift/blob/main/LICENSE). " +
                    "Copyright (C) 2026 studio-eaglestone.",
            ),
        )

        val placeholders = listOf(
            "<version>",
            "<previous>",
            "Feature group name",
            "Describe one new capability",
            "Add any backup, restore, or migration notes here.",
        )
        for (placeholder in placeholders) {
            assertFalse("$name still contains template placeholder text: '$placeholder'.", text.contains(placeholder))
        }
    }
}
