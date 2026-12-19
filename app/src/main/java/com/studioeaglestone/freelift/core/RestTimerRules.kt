package com.studioeaglestone.freelift.core

import kotlin.math.ceil

/** Rules for rest time after sets. Pure Kotlin so they can be unit tested. */
object RestTimerRules {
    const val FAILED_EXTRA_SECONDS = 120
    const val MAX_FAILED_REST_SECONDS = 300
    const val WARMUP_REST_SECONDS = 60

    fun durationSeconds(baseSeconds: Int, afterFailed: Boolean): Int {
        if (!afterFailed) return baseSeconds
        return (baseSeconds + FAILED_EXTRA_SECONDS).coerceAtMost(MAX_FAILED_REST_SECONDS)
    }

    fun remainingSeconds(endAtMillis: Long, now: Long): Int {
        if (now >= endAtMillis) return 0
        return ceil((endAtMillis - now) / 1000.0).toInt()
    }
}
