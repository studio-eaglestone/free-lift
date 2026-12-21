package com.studioeaglestone.freelift.data

import android.content.Context
import com.studioeaglestone.freelift.core.CycleWeightMode
import com.studioeaglestone.freelift.core.EquipmentCodec
import com.studioeaglestone.freelift.core.EquipmentProfile
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.WeightUnit

/** How a failed weighted exercise is handled on its next workout. */
enum class FailureMode {
    /** Repeat the same weight; three failures in a row trigger a 10% deload. */
    REPEAT_DELOAD,
    /** Repeat the same weight and never deload automatically. */
    REPEAT,
    /** Add the workout increase even after a failure. */
    INCREASE,
}

/** One-tap training styles built on the standard 5×5 rules. */
enum class TrainingPreset {
    BEGINNER_5X5,
    DELOAD_8_1,
    WAVE_5X5,
    CUSTOM,
}

data class UserSettings(
    val unit: WeightUnit = WeightUnit.KG,
    val restSeconds: Int = DEFAULT_REST_SECONDS,
    val reminderEnabled: Boolean = false,
    val reminderMinuteOfDay: Int = DEFAULT_REMINDER_MINUTE,
    val warmupEnabled: Boolean = true,
    val periodicDeloadEnabled: Boolean = false,
    val trainingWeeks: Int = PeriodizationCalculator.DEFAULT_TRAINING_WEEKS,
    /** Per-program cycle length in weeks. Missing entries use the program recommendation. */
    val programTrainingWeeks: Map<String, Int> = emptyMap(),
    val deloadWeeks: Int = PeriodizationCalculator.DEFAULT_DELOAD_WEEKS,
    /** Save an estimated 1RM from the last workout. When off, the user enters it by hand. */
    val oneRepMaxAutoEstimate: Boolean = true,
    /** Amount added to the previous cycle start for the higher-start mode, in kilograms. 0 = default. */
    val cycleIncreaseKg: Double = 0.0,
    val restTimerSoundEnabled: Boolean = true,
    val celebrationAnimationEnabled: Boolean = true,
    val failureIncreaseEnabled: Boolean = false,
    /** When off, failed weighted exercises repeat the same weight with no 10% deload. */
    val failureDeloadEnabled: Boolean = true,
    /** Weight added after each workout, in unit steps (2.5 kg or 5 lb per step). */
    val progressionSteps: Int = 1,
    /** Add weight to every weighted exercise when a new recovery cycle starts. */
    val nextCycleIncreaseEnabled: Boolean = false,
    val cycleIncreaseSteps: Int = 1,
    /** Weight used as the base when the next cycle starts after a recovery week. */
    val cycleWeightMode: CycleWeightMode = CycleWeightMode.PREVIOUS,
    /** Plate calculator equipment for kg. Values stay in kg when the unit changes. */
    val equipmentKg: EquipmentProfile = EquipmentProfile.typical(WeightUnit.KG),
    /** Plate calculator equipment for lb. Values stay in lb when the unit changes. */
    val equipmentLb: EquipmentProfile = EquipmentProfile.typical(WeightUnit.LB),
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

fun UserSettings.failureMode(): FailureMode = when {
    failureIncreaseEnabled -> FailureMode.INCREASE
    failureDeloadEnabled -> FailureMode.REPEAT_DELOAD
    else -> FailureMode.REPEAT
}

/** The preset that matches these rules, or [TrainingPreset.CUSTOM] when rules were changed. */
fun UserSettings.trainingPreset(): TrainingPreset {
    val weeks = PeriodizationCalculator.normalizedTrainingWeeks(trainingWeeks)
    val recoveryWeeks = PeriodizationCalculator.normalizedDeloadWeeks(deloadWeeks)
    val steps = progressionSteps.coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS)
    val cycleSteps = cycleIncreaseSteps.coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS)
    if (programTrainingWeeks.isNotEmpty()) return TrainingPreset.CUSTOM
    fun matches(periodic: Boolean, mode: CycleWeightMode, nextIncrease: Boolean): Boolean =
        periodicDeloadEnabled == periodic &&
            weeks == 8 &&
            recoveryWeeks == 1 &&
            steps == 1 &&
            cycleSteps == 1 &&
            !failureIncreaseEnabled &&
            failureDeloadEnabled &&
            cycleWeightMode == mode &&
            nextCycleIncreaseEnabled == nextIncrease

    return when {
        matches(periodic = false, mode = CycleWeightMode.PREVIOUS, nextIncrease = false) ->
            TrainingPreset.BEGINNER_5X5
        matches(periodic = true, mode = CycleWeightMode.PREVIOUS, nextIncrease = false) ->
            TrainingPreset.DELOAD_8_1
        matches(periodic = true, mode = CycleWeightMode.CYCLE_START, nextIncrease = true) ->
            TrainingPreset.WAVE_5X5
        else -> TrainingPreset.CUSTOM
    }
}

fun UserSettings.withPreset(preset: TrainingPreset): UserSettings = when (preset) {
    TrainingPreset.BEGINNER_5X5 -> copy(
        programTrainingWeeks = emptyMap(),
        periodicDeloadEnabled = false,
        trainingWeeks = 8,
        deloadWeeks = 1,
        progressionSteps = 1,
        failureIncreaseEnabled = false,
        failureDeloadEnabled = true,
        cycleWeightMode = CycleWeightMode.PREVIOUS,
        nextCycleIncreaseEnabled = false,
        cycleIncreaseSteps = 1,
    )
    TrainingPreset.DELOAD_8_1 -> copy(
        programTrainingWeeks = emptyMap(),
        periodicDeloadEnabled = true,
        trainingWeeks = 8,
        deloadWeeks = 1,
        progressionSteps = 1,
        failureIncreaseEnabled = false,
        failureDeloadEnabled = true,
        cycleWeightMode = CycleWeightMode.PREVIOUS,
        nextCycleIncreaseEnabled = false,
        cycleIncreaseSteps = 1,
    )
    TrainingPreset.WAVE_5X5 -> copy(
        programTrainingWeeks = emptyMap(),
        periodicDeloadEnabled = true,
        trainingWeeks = 8,
        deloadWeeks = 1,
        progressionSteps = 1,
        failureIncreaseEnabled = false,
        failureDeloadEnabled = true,
        cycleWeightMode = CycleWeightMode.CYCLE_START,
        nextCycleIncreaseEnabled = true,
        cycleIncreaseSteps = 1,
    )
    TrainingPreset.CUSTOM -> this
}

/**
 * Cycle length for [programId]: the user's choice for that program, else the built-in
 * recommendation, else the general [UserSettings.trainingWeeks] value.
 */
fun UserSettings.cycleWeeksFor(programId: String): Int {
    val weeks = programTrainingWeeks[programId]
        ?: com.studioeaglestone.freelift.core.ProgramCycleDefaults.recommendedWeeks(programId)
        ?: trainingWeeks
    return PeriodizationCalculator.normalizedTrainingWeeks(weeks)
}

fun UserSettings.effectiveCycleIncreaseKg(profile: EquipmentProfile): Double =
    if (cycleIncreaseKg > 0.0) {
        cycleIncreaseKg
    } else {
        com.studioeaglestone.freelift.core.ProgramCycleDefaults.defaultIncreaseKg(profile, unit)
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
        programTrainingWeeks = decodeProgramWeeks(prefs.getString(KEY_PROGRAM_TRAINING_WEEKS, null)),
        deloadWeeks = PeriodizationCalculator.normalizedDeloadWeeks(
            prefs.getInt(KEY_DELOAD_WEEKS, PeriodizationCalculator.DEFAULT_DELOAD_WEEKS),
        ),
        oneRepMaxAutoEstimate = prefs.getBoolean(KEY_ONE_REP_MAX_AUTO, true),
        cycleIncreaseKg = prefs.getFloat(KEY_CYCLE_INCREASE_KG, 0f).toDouble().takeIf { it > 0.0 } ?: 0.0,
        restTimerSoundEnabled = prefs.getBoolean(KEY_REST_TIMER_SOUND_ENABLED, true),
        celebrationAnimationEnabled = prefs.getBoolean(KEY_CELEBRATION_ANIMATION_ENABLED, true),
        failureIncreaseEnabled = prefs.getBoolean(KEY_FAILURE_INCREASE_ENABLED, false),
        failureDeloadEnabled = prefs.getBoolean(KEY_FAILURE_DELOAD_ENABLED, true),
        progressionSteps = prefs.getInt(
            KEY_PROGRESSION_STEPS,
            prefs.getInt(KEY_LEGACY_FAILURE_INCREASE_STEPS, 1),
        ).coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS),
        nextCycleIncreaseEnabled = prefs.getBoolean(KEY_NEXT_CYCLE_INCREASE_ENABLED, false),
        cycleIncreaseSteps = prefs.getInt(KEY_CYCLE_INCREASE_STEPS, 1)
            .coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS),
        cycleWeightMode = CycleWeightMode.fromCode(
            prefs.getString(KEY_CYCLE_WEIGHT_MODE, null),
        ),
        equipmentKg = EquipmentCodec.decode(prefs.getString(KEY_EQUIPMENT_KG, null), WeightUnit.KG),
        equipmentLb = EquipmentCodec.decode(prefs.getString(KEY_EQUIPMENT_LB, null), WeightUnit.LB),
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
            .putString(KEY_PROGRAM_TRAINING_WEEKS, encodeProgramWeeks(settings.programTrainingWeeks))
            .putInt(KEY_DELOAD_WEEKS, PeriodizationCalculator.normalizedDeloadWeeks(settings.deloadWeeks))
            .putBoolean(KEY_ONE_REP_MAX_AUTO, settings.oneRepMaxAutoEstimate)
            .putFloat(KEY_CYCLE_INCREASE_KG, if (settings.cycleIncreaseKg > 0.0) settings.cycleIncreaseKg.toFloat() else 0f)
            .putBoolean(KEY_REST_TIMER_SOUND_ENABLED, settings.restTimerSoundEnabled)
            .putBoolean(KEY_CELEBRATION_ANIMATION_ENABLED, settings.celebrationAnimationEnabled)
            .putBoolean(KEY_FAILURE_INCREASE_ENABLED, settings.failureIncreaseEnabled)
            .putBoolean(KEY_FAILURE_DELOAD_ENABLED, settings.failureDeloadEnabled)
            .putInt(
                KEY_PROGRESSION_STEPS,
                settings.progressionSteps.coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS),
            )
            .putBoolean(KEY_NEXT_CYCLE_INCREASE_ENABLED, settings.nextCycleIncreaseEnabled)
            .putInt(
                KEY_CYCLE_INCREASE_STEPS,
                settings.cycleIncreaseSteps.coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS),
            )
            .putString(KEY_CYCLE_WEIGHT_MODE, settings.cycleWeightMode.code)
            .putString(KEY_EQUIPMENT_KG, EquipmentCodec.encode(settings.equipmentKg, WeightUnit.KG))
            .putString(KEY_EQUIPMENT_LB, EquipmentCodec.encode(settings.equipmentLb, WeightUnit.LB))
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

    private fun encodeProgramWeeks(map: Map<String, Int>): String =
        map.entries.joinToString(";") { (id, weeks) -> "$id=${PeriodizationCalculator.normalizedTrainingWeeks(weeks)}" }

    private fun decodeProgramWeeks(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(";").mapNotNull { part ->
            val pieces = part.split("=")
            if (pieces.size != 2) return@mapNotNull null
            val id = pieces[0].trim()
            val weeks = pieces[1].trim().toIntOrNull() ?: return@mapNotNull null
            if (id.isEmpty()) null else id to PeriodizationCalculator.normalizedTrainingWeeks(weeks)
        }.toMap()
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
        const val KEY_PROGRAM_TRAINING_WEEKS = "program_training_weeks"
        const val KEY_DELOAD_WEEKS = "deload_weeks"
        const val KEY_ONE_REP_MAX_AUTO = "one_rep_max_auto"
        const val KEY_CYCLE_INCREASE_KG = "cycle_increase_kg"
        const val KEY_REST_TIMER_SOUND_ENABLED = "rest_timer_sound_enabled"
        const val KEY_CELEBRATION_ANIMATION_ENABLED = "celebration_animation_enabled"
        const val KEY_FAILURE_INCREASE_ENABLED = "failure_increase_enabled"
        const val KEY_FAILURE_DELOAD_ENABLED = "failure_deload_enabled"
        const val KEY_PROGRESSION_STEPS = "progression_steps"
        const val KEY_LEGACY_FAILURE_INCREASE_STEPS = "failure_increase_steps"
        const val KEY_NEXT_CYCLE_INCREASE_ENABLED = "next_cycle_increase_enabled"
        const val KEY_CYCLE_INCREASE_STEPS = "cycle_increase_steps"
        const val KEY_CYCLE_WEIGHT_MODE = "cycle_weight_mode"
        const val KEY_EQUIPMENT_KG = "equipment_kg"
        const val KEY_EQUIPMENT_LB = "equipment_lb"
    }
}
