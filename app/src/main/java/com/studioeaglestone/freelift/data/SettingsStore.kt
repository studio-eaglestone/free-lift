package com.studioeaglestone.freelift.data

import android.content.Context
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.WeightUnit

data class UserSettings(
    val unit: WeightUnit = WeightUnit.KG,
    val restSeconds: Int = DEFAULT_REST_SECONDS,
    val reminderEnabled: Boolean = false,
    val reminderMinuteOfDay: Int = DEFAULT_REMINDER_MINUTE,
    val warmupEnabled: Boolean = true,
    val periodicDeloadEnabled: Boolean = false,
    val trainingWeeks: Int = PeriodizationCalculator.DEFAULT_TRAINING_WEEKS,
    val deloadWeeks: Int = PeriodizationCalculator.DEFAULT_DELOAD_WEEKS,
    val restTimerSoundEnabled: Boolean = true,
    val celebrationAnimationEnabled: Boolean = true,
    val failureIncreaseEnabled: Boolean = false,
    /** Weight added after each workout, in unit steps (2.5 kg or 5 lb per step). */
    val progressionSteps: Int = 1,
    /** Add weight to every weighted exercise when a new recovery cycle starts. */
    val nextCycleIncreaseEnabled: Boolean = false,
    val cycleIncreaseSteps: Int = 1,
) {
    companion object {
        const val DEFAULT_REST_SECONDS = 180
        const val DEFAULT_REMINDER_MINUTE = 18 * 60
        const val MAX_PROGRESSION_STEPS = 10
        const val MAX_CYCLE_INCREASE_STEPS = 10
        val REST_OPTIONS = listOf(60, 120, 180, 300)
        val REMINDER_TIME_OPTIONS = listOf(7 * 60, 9 * 60, 18 * 60, 20 * 60)
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): UserSettings = UserSettings(
        unit = WeightUnit.fromCode(prefs.getString(KEY_UNIT, null)),
        restSeconds = prefs.getInt(KEY_REST_SECONDS, UserSettings.DEFAULT_REST_SECONDS),
        reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false),
        reminderMinuteOfDay = prefs.getInt(KEY_REMINDER_MINUTE, UserSettings.DEFAULT_REMINDER_MINUTE)
            .coerceIn(0, 23 * 60 + 59),
        warmupEnabled = prefs.getBoolean(KEY_WARMUP_ENABLED, true),
        periodicDeloadEnabled = prefs.getBoolean(KEY_PERIODIC_DELOAD_ENABLED, false),
        trainingWeeks = PeriodizationCalculator.normalizedTrainingWeeks(
            prefs.getInt(KEY_TRAINING_WEEKS, PeriodizationCalculator.DEFAULT_TRAINING_WEEKS),
        ),
        deloadWeeks = PeriodizationCalculator.normalizedDeloadWeeks(
            prefs.getInt(KEY_DELOAD_WEEKS, PeriodizationCalculator.DEFAULT_DELOAD_WEEKS),
        ),
        restTimerSoundEnabled = prefs.getBoolean(KEY_REST_TIMER_SOUND_ENABLED, true),
        celebrationAnimationEnabled = prefs.getBoolean(KEY_CELEBRATION_ANIMATION_ENABLED, true),
        failureIncreaseEnabled = prefs.getBoolean(KEY_FAILURE_INCREASE_ENABLED, false),
        progressionSteps = prefs.getInt(
            KEY_PROGRESSION_STEPS,
            prefs.getInt(KEY_LEGACY_FAILURE_INCREASE_STEPS, 1),
        ).coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS),
        nextCycleIncreaseEnabled = prefs.getBoolean(KEY_NEXT_CYCLE_INCREASE_ENABLED, false),
        cycleIncreaseSteps = prefs.getInt(KEY_CYCLE_INCREASE_STEPS, 1)
            .coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS),
    )

    fun save(settings: UserSettings) {
        prefs.edit()
            .putString(KEY_UNIT, settings.unit.code)
            .putInt(KEY_REST_SECONDS, settings.restSeconds)
            .putBoolean(KEY_REMINDER_ENABLED, settings.reminderEnabled)
            .putInt(KEY_REMINDER_MINUTE, settings.reminderMinuteOfDay.coerceIn(0, 23 * 60 + 59))
            .putBoolean(KEY_WARMUP_ENABLED, settings.warmupEnabled)
            .putBoolean(KEY_PERIODIC_DELOAD_ENABLED, settings.periodicDeloadEnabled)
            .putInt(KEY_TRAINING_WEEKS, PeriodizationCalculator.normalizedTrainingWeeks(settings.trainingWeeks))
            .putInt(KEY_DELOAD_WEEKS, PeriodizationCalculator.normalizedDeloadWeeks(settings.deloadWeeks))
            .putBoolean(KEY_REST_TIMER_SOUND_ENABLED, settings.restTimerSoundEnabled)
            .putBoolean(KEY_CELEBRATION_ANIMATION_ENABLED, settings.celebrationAnimationEnabled)
            .putBoolean(KEY_FAILURE_INCREASE_ENABLED, settings.failureIncreaseEnabled)
            .putInt(
                KEY_PROGRESSION_STEPS,
                settings.progressionSteps.coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS),
            )
            .putBoolean(KEY_NEXT_CYCLE_INCREASE_ENABLED, settings.nextCycleIncreaseEnabled)
            .putInt(
                KEY_CYCLE_INCREASE_STEPS,
                settings.cycleIncreaseSteps.coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS),
            )
            .apply()
    }

    fun saveUnit(unit: WeightUnit) {
        prefs.edit().putString(KEY_UNIT, unit.code).apply()
    }

    fun saveRestSeconds(seconds: Int) {
        prefs.edit().putInt(KEY_REST_SECONDS, seconds).apply()
    }

    fun saveReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER_ENABLED, enabled).apply()
    }

    fun saveReminderMinute(minuteOfDay: Int) {
        prefs.edit().putInt(KEY_REMINDER_MINUTE, minuteOfDay.coerceIn(0, 23 * 60 + 59)).apply()
    }

    fun saveWarmupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WARMUP_ENABLED, enabled).apply()
    }

    fun loadRestEndAt(): Long? = prefs.getLong(KEY_REST_END_AT, 0L).takeIf { it > 0L }

    fun saveRestEndAt(endAtMillis: Long?) {
        prefs.edit().apply {
            if (endAtMillis == null) remove(KEY_REST_END_AT) else putLong(KEY_REST_END_AT, endAtMillis)
        }.apply()
    }

    fun loadRestAfterFailed(): Boolean = prefs.getBoolean(KEY_REST_AFTER_FAILED, false)

    fun saveRestAfterFailed(afterFailed: Boolean) {
        prefs.edit().putBoolean(KEY_REST_AFTER_FAILED, afterFailed).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "settings_prefs"
        const val KEY_UNIT = "unit"
        const val KEY_REST_SECONDS = "rest_seconds"
        const val KEY_REMINDER_ENABLED = "reminder_enabled"
        const val KEY_REMINDER_MINUTE = "reminder_minute"
        const val KEY_REST_END_AT = "rest_end_at"
        const val KEY_REST_AFTER_FAILED = "rest_after_failed"
        const val KEY_WARMUP_ENABLED = "warmup_enabled"
        const val KEY_PERIODIC_DELOAD_ENABLED = "periodic_deload_enabled"
        const val KEY_TRAINING_WEEKS = "training_weeks"
        const val KEY_DELOAD_WEEKS = "deload_weeks"
        const val KEY_REST_TIMER_SOUND_ENABLED = "rest_timer_sound_enabled"
        const val KEY_CELEBRATION_ANIMATION_ENABLED = "celebration_animation_enabled"
        const val KEY_FAILURE_INCREASE_ENABLED = "failure_increase_enabled"
        const val KEY_PROGRESSION_STEPS = "progression_steps"
        const val KEY_LEGACY_FAILURE_INCREASE_STEPS = "failure_increase_steps"
        const val KEY_NEXT_CYCLE_INCREASE_ENABLED = "next_cycle_increase_enabled"
        const val KEY_CYCLE_INCREASE_STEPS = "cycle_increase_steps"
    }
}
