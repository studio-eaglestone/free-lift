package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocaleTagsTest {

    @Test
    fun `normalize canonicalizes bcp 47 tags`() {
        assertEquals("pt-BR", LocaleTags.normalize("pt_br"))
        assertEquals("zh-Hant", LocaleTags.normalize("ZH-hant"))
        assertEquals("en", LocaleTags.normalize(" EN "))
        assertEquals("", LocaleTags.normalize("  "))
    }

    @Test
    fun `language match prefers exact tag then base language`() {
        val locales = listOf("ko", "en", "vi")
        assertEquals("en", LocaleTags.matchLocale("en-US", locales))
        assertEquals("ko", LocaleTags.matchLocale("ko-KR", locales))
        assertEquals("vi", LocaleTags.matchLocale("vi-VN", locales))
        assertNull(LocaleTags.matchLocale("ja-JP", locales))
        assertNull(LocaleTags.matchLocale("", locales))
        assertEquals("pt-BR", LocaleTags.matchLocale("pt", listOf("en", "pt-BR")))
        assertEquals("pt-BR", LocaleTags.matchLocale("pt-PT", listOf("en", "pt-BR")))
        assertEquals("zh-Hant", LocaleTags.matchLocale("zh", listOf("en", "zh-Hant")))
        assertEquals("zh-Hant", LocaleTags.matchLocale("zh-Hant-TW", listOf("en", "zh-Hant", "zh-Hans")))
        assertEquals("zh-Hant", LocaleTags.matchLocale("zh-TW", listOf("en", "zh-Hant")))
        assertEquals("pt-BR", LocaleTags.matchLocale("pt_BR", listOf("en", "pt-BR")))
    }

    @Test
    fun `exact tag wins over base language pack`() {
        val locales = listOf("pt", "pt-BR", "en")
        assertEquals("pt-BR", LocaleTags.matchLocale("pt-BR", locales))
        assertEquals("pt", LocaleTags.matchLocale("pt-PT", locales))
        assertEquals("pt-BR", LocaleTags.matchLocale("pt-BR-x-custom", locales))
    }

    @Test
    fun `script variant matches when requested tag has a script`() {
        val locales = listOf("zh-Hans", "zh-Hant")
        assertEquals("zh-Hant", LocaleTags.matchLocale("zh-Hant-HK", locales))
        assertEquals("zh-Hans", LocaleTags.matchLocale("zh-Hans-CN", locales))
    }

    @Test
    fun `chinese regions pick their likely script pack`() {
        val locales = listOf("zh-Hans", "zh-Hant")
        assertEquals("zh-Hant", LocaleTags.matchLocale("zh-TW", locales))
        assertEquals("zh-Hant", LocaleTags.matchLocale("zh-HK", locales))
        assertEquals("zh-Hant", LocaleTags.matchLocale("zh-MO", locales))
        assertEquals("zh-Hans", LocaleTags.matchLocale("zh-CN", locales))
        assertEquals("zh-Hans", LocaleTags.matchLocale("zh-SG", locales))
        assertEquals("zh-Hans", LocaleTags.matchLocale("zh", locales))
    }

    @Test
    fun `resolve locale tries device locales then english then first sorted pack`() {
        val packs = listOf("ko", "en", "vi")
        assertEquals("en", LocaleTags.resolveLocale(listOf("ja-JP", "en-US"), packs))
        assertEquals("en", LocaleTags.resolveLocale(listOf("ja-JP"), packs))
        assertEquals("pt-BR", LocaleTags.resolveLocale(listOf("fr-CA", "pt-PT"), listOf("en", "pt-BR")))
        assertEquals("en", LocaleTags.resolveLocale(emptyList(), packs))
        assertEquals("ko", LocaleTags.resolveLocale(listOf("ja"), listOf("vi", "ko")))
        assertEquals(null, LocaleTags.resolveLocale(listOf("ja"), emptyList()))
    }

    @Test
    fun `lookup keys remove subtags from the end`() {
        assertEquals(
            listOf("zh-Hant-TW", "zh-Hant", "zh-TW", "zh"),
            LocaleTags.lookupKeys("zh-Hant-TW"),
        )
        assertEquals(listOf("pt-BR", "pt"), LocaleTags.lookupKeys("pt-BR"))
        assertEquals(listOf("ja"), LocaleTags.lookupKeys("ja"))
    }
}
