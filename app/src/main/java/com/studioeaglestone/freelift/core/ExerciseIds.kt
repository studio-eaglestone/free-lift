package com.studioeaglestone.freelift.core

import java.text.Normalizer
import java.util.Locale

/** Builds stable, Unicode-aware slugs for custom and imported exercise IDs. */
object ExerciseIds {
    fun slug(raw: String): String {
        val normalized = Normalizer.normalize(raw.trim(), Normalizer.Form.NFC).lowercase(Locale.ROOT)
        val builder = StringBuilder()
        var separator = false
        for (ch in normalized) {
            if (isWordCharacter(ch)) {
                if (separator && builder.isNotEmpty()) builder.append('-')
                builder.append(ch)
                separator = false
            } else {
                separator = true
            }
        }
        return builder.toString().ifEmpty { "exercise" }
    }

    private fun isWordCharacter(ch: Char): Boolean =
        ch.isLetterOrDigit() ||
            Character.getType(ch) == Character.NON_SPACING_MARK.toInt() ||
            Character.getType(ch) == Character.COMBINING_SPACING_MARK.toInt()
}
