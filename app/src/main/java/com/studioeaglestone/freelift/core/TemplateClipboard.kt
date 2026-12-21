package com.studioeaglestone.freelift.core

/** Plain-text helpers for program copy, paste, and portable sharing. */
object TemplateClipboard {
    const val MAX_BYTES = 32 * 1024
    const val MAX_LINES = 400

    /** Removes a leading BOM and converts CRLF to LF. Keeps all other text unchanged. */
    fun normalize(raw: String): String =
        raw.removePrefix("\uFEFF").replace("\r\n", "\n")

    /** True when the normalized text fits the editor byte and line limits. */
    fun fitsLimits(text: String): Boolean {
        val normalized = normalize(text)
        return normalized.toByteArray(Charsets.UTF_8).size <= MAX_BYTES &&
            normalized.count { it == '\n' } + 1 <= MAX_LINES
    }

    /**
     * Rewrites built-in exercise names in the first field to stable IDs so the text can be
     * parsed in any language. Custom exercise names, comments, and other fields stay as written.
     */
    fun toPortable(text: String, locale: String, catalog: ExerciseCatalog): String {
        var inDay = false
        return normalize(text).lines().joinToString("\n") { raw ->
            val line = raw.trim()
            if (line.startsWith("##")) {
                inDay = true
                return@joinToString raw
            }
            if (!inDay || line.isEmpty() || line.startsWith("#") || line.startsWith("//")) {
                return@joinToString raw
            }
            val slash = raw.indexOf('/')
            if (slash < 0) return@joinToString raw
            val indent = raw.takeWhile { it.isWhitespace() }
            val beforeSlash = raw.substring(indent.length, slash)
            val gap = beforeSlash.takeLastWhile { it == ' ' || it == '\t' }.ifEmpty { " " }
            val name = beforeSlash.trim()
            val builtIn = catalog.find(name)?.id ?: return@joinToString raw
            indent + builtIn + gap + raw.substring(slash)
        }
    }
}
