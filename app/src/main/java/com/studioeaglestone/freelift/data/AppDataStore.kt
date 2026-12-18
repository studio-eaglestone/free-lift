package com.studioeaglestone.freelift.data

import android.content.Context
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.AppDataCodec

class AppDataStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppData {
        val json = prefs.getString(KEY_DATA, null) ?: return AppData()
        return runCatching { AppDataCodec.decode(json) }.getOrDefault(AppData())
    }

    fun save(data: AppData) {
        prefs.edit().putString(KEY_DATA, AppDataCodec.encode(data)).apply()
    }

    private companion object {
        const val PREFS_NAME = "workout_data"
        const val KEY_DATA = "data_json"
    }
}
