package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RestTimerRulesTest {

    @Test
    fun `normal set keeps the chosen rest time`() {
        assertEquals(60, RestTimerRules.durationSeconds(60, afterFailed = false))
        assertEquals(120, RestTimerRules.durationSeconds(120, afterFailed = false))
        assertEquals(180, RestTimerRules.durationSeconds(180, afterFailed = false))
        assertEquals(300, RestTimerRules.durationSeconds(300, afterFailed = false))
    }

    @Test
    fun `failed set adds two minutes up to five minutes`() {
        assertEquals(180, RestTimerRules.durationSeconds(60, afterFailed = true))
        assertEquals(240, RestTimerRules.durationSeconds(120, afterFailed = true))
        assertEquals(300, RestTimerRules.durationSeconds(180, afterFailed = true))
        assertEquals(300, RestTimerRules.durationSeconds(300, afterFailed = true))
    }

    @Test
    fun `remaining seconds round up and never go below zero`() {
        assertEquals(180, RestTimerRules.remainingSeconds(endAtMillis = 180_000L, now = 0L))
        assertEquals(180, RestTimerRules.remainingSeconds(endAtMillis = 180_000L, now = 500L))
        assertEquals(179, RestTimerRules.remainingSeconds(endAtMillis = 180_000L, now = 1_001L))
        assertEquals(1, RestTimerRules.remainingSeconds(endAtMillis = 180_000L, now = 179_001L))
        assertEquals(0, RestTimerRules.remainingSeconds(endAtMillis = 180_000L, now = 180_000L))
        assertEquals(0, RestTimerRules.remainingSeconds(endAtMillis = 180_000L, now = 200_000L))
    }
}
