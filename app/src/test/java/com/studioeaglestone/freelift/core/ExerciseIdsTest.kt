package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ExerciseIdsTest {

    @Test
    fun `ascii and korean slugs keep their previous form`() {
        assertEquals("landmine-press", ExerciseIds.slug("Landmine Press"))
        assertEquals("plank", ExerciseIds.slug("Plank"))
        assertEquals("pull-up", ExerciseIds.slug("  Pull--Up!  "))
        assertEquals("스쿼트", ExerciseIds.slug("스쿼트"))
        assertEquals("exercise", ExerciseIds.slug("!!!"))
        assertEquals("exercise", ExerciseIds.slug("   "))
    }

    @Test
    fun `unicode names get stable distinct slugs`() {
        assertEquals("スクワット", ExerciseIds.slug("スクワット"))
        assertEquals("ضغط-الصدر", ExerciseIds.slug("ضغط الصدر"))
        assertEquals("đẩy-ngực", ExerciseIds.slug("Đẩy ngực"))
        assertNotEquals(ExerciseIds.slug("スクワット"), ExerciseIds.slug("ベンチプレス"))
        assertEquals(ExerciseIds.slug("スクワット"), ExerciseIds.slug("スクワット"))
    }

    @Test
    fun `nfc and nfd forms produce the same slug`() {
        val composed = "が"
        val decomposed = "か\u3099"
        assertEquals(ExerciseIds.slug(composed), ExerciseIds.slug(decomposed))
    }
}
