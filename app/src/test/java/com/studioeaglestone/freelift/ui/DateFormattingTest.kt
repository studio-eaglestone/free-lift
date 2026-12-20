package com.studioeaglestone.freelift.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateFormattingTest {
    private val originalProvider = datePatternProvider

    @After
    fun restoreProvider() {
        datePatternProvider = originalProvider
    }

    private fun millis(): Long = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.DECEMBER, 19, 12, 0, 0)
    }.timeInMillis

    @Test
    fun `localeFor uses the bcp 47 tag and english for blank input`() {
        assertEquals("ko", localeFor("ko").language)
        assertEquals("vi", localeFor("vi-VN").language)
        assertEquals("ja", localeFor("ja").language)
        assertEquals("en", localeFor("").language)
        assertEquals("Hant", localeFor("zh-Hant").script)
    }

    @Test
    fun `date helpers pass pack locale and skeleton to the cldr provider`() {
        assertEquals("MMMd", SKELETON_SHORT_DATE)
        assertEquals("EEEMMMd", SKELETON_DATE_WITH_WEEKDAY)
        assertEquals("yMMMM", SKELETON_MONTH)
        assertEquals("yMMMd", SKELETON_DATE_WITH_YEAR)
        val calls = mutableListOf<Pair<String, String>>()
        datePatternProvider = { locale, skeleton ->
            calls += locale.toLanguageTag() to skeleton
            when (skeleton) {
                SKELETON_SHORT_DATE -> if (locale.language == "ko") "M월 d일" else "MMM d"
                SKELETON_DATE_WITH_WEEKDAY -> if (locale.language == "ko") "M월 d일 (E)" else "EEE, MMM d"
                SKELETON_MONTH -> if (locale.language == "ko") "y년 MMMM" else "MMMM y"
                SKELETON_DATE_WITH_YEAR -> if (locale.language == "ko") "y년 M월 d일" else "MMM d, y"
                else -> ""
            }
        }
        val time = millis()
        assertTrue(formatShortDate(time, "ko").contains("12월 19일"))
        assertTrue(formatShortDate(time, "en").contains("Dec 19"))
        assertTrue(formatDateWithWeekday(time, "ko").contains("12월 19일"))
        assertTrue(formatMonth(2026, Calendar.DECEMBER, "en").contains("December 2026"))
        assertTrue(formatDateWithYear(time, "en", withYear = true).contains("Dec 19, 2026"))
        assertEquals(
            formatShortDate(time, "en"),
            formatDateWithYear(time, "en", withYear = false),
        )
        assertEquals(
            listOf(
                "ko" to "MMMd",
                "en" to "MMMd",
                "ko" to "EEEMMMd",
                "en" to "yMMMM",
                "en" to "yMMMd",
                "en" to "MMMd",
                "en" to "MMMd",
            ),
            calls,
        )
    }

    @Test
    fun `blank pattern or provider failure uses the fallback pattern`() {
        val time = millis()
        val expected = SimpleDateFormat("MMM d", Locale.forLanguageTag("en")).format(Date(time))
        datePatternProvider = { _, _ -> "" }
        assertEquals(expected, formatShortDate(time, "en"))
        datePatternProvider = { _, _ -> error("no cldr data") }
        assertEquals(expected, formatShortDate(time, "en"))
        assertEquals("EEE, MMM d", datePattern(Locale.forLanguageTag("en"), SKELETON_DATE_WITH_WEEKDAY))
    }
}
