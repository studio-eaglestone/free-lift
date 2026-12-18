package com.studioeaglestone.freelift.data

import android.content.Context
import com.studioeaglestone.freelift.core.WeightUnit

data class UserSettings(
    val unit: WeightUnit = WeightUnit.KG,
    val restSeconds: Int = DEFAULT_REST_SECONDS,
) {
    companion object {
        const val DEFAULT_REST_SECONDS = 180
        val REST_OPTIONS = listOf(60, 120, 180, 300)
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): UserSettings = UserSettings(
        unit = WeightUnit.fromCode(prefs.getString(KEY_UNIT, null)),
        restSeconds = prefs.getInt(KEY_REST_SECONDS, UserSettings.DEFAULT_REST_SECONDS),
    )

    fun saveUnit(unit: WeightUnit) {
        prefs.edit().putString(KEY_UNIT, unit.code).apply()
    }

    fun saveRestSeconds(seconds: Int) {
        prefs.edit().putInt(KEY_REST_SECONDS, seconds).apply()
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
        const val KEY_REST_END_AT = "rest_end_at"
        const val KEY_REST_AFTER_FAILED = "rest_after_failed"
    }
}
