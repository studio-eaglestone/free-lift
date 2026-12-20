package com.studioeaglestone.freelift.ui

import android.text.format.DateFormat as AndroidDateFormat
import com.studioeaglestone.freelift.core.LocaleTags
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal const val SKELETON_SHORT_DATE = "MMMd"
internal const val SKELETON_DATE_WITH_WEEKDAY = "EEEMMMd"
internal const val SKELETON_MONTH = "yMMMM"
internal const val SKELETON_DATE_WITH_YEAR = "yMMMd"

private val FALLBACK_PATTERNS = mapOf(
    SKELETON_SHORT_DATE to "MMM d",
    SKELETON_DATE_WITH_WEEKDAY to "EEE, MMM d",
    SKELETON_MONTH to "MMMM y",
    SKELETON_DATE_WITH_YEAR to "MMM d, y",
)

/** Test seam for Android's CLDR-backed skeleton pattern resolver. */
internal var datePatternProvider: (Locale, String) -> String = { locale, skeleton ->
    AndroidDateFormat.getBestDateTimePattern(locale, skeleton)
}

internal fun formatShortDate(millis: Long, localeCode: String): String =
    formatDate(millis, localeCode, SKELETON_SHORT_DATE)

internal fun formatDateWithWeekday(millis: Long, localeCode: String): String =
    formatDate(millis, localeCode, SKELETON_DATE_WITH_WEEKDAY)

internal fun formatMonth(year: Int, month: Int, localeCode: String): String {
    val calendar = Calendar.getInstance().apply {
        clear()
        set(year, month, 1, 0, 0, 0)
    }
    return formatDate(calendar.timeInMillis, localeCode, SKELETON_MONTH)
}

internal fun formatDateWithYear(millis: Long, localeCode: String, withYear: Boolean): String =
    formatDate(millis, localeCode, if (withYear) SKELETON_DATE_WITH_YEAR else SKELETON_SHORT_DATE)

internal fun formatDate(millis: Long, localeCode: String, skeleton: String): String {
    val locale = localeFor(localeCode)
    return SimpleDateFormat(datePattern(locale, skeleton), locale).format(Date(millis))
}

internal fun formatShortTime(millis: Long, localeCode: String): String =
    java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, localeFor(localeCode)).format(Date(millis))

internal fun localeFor(localeCode: String): Locale {
    val tag = LocaleTags.normalize(localeCode).ifEmpty { LocaleTags.FALLBACK }
    return Locale.forLanguageTag(tag)
}

internal fun datePattern(locale: Locale, skeleton: String): String {
    val pattern = runCatching { datePatternProvider(locale, skeleton) }.getOrDefault("")
    return pattern.ifBlank { FALLBACK_PATTERNS[skeleton] ?: skeleton }
}
