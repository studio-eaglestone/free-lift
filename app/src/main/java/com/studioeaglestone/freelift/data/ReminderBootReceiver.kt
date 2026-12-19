package com.studioeaglestone.freelift.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restores the next reminder after the device restarts. */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val appContext = context.applicationContext
        val data = AppDataStore(appContext).load()
        val settings = SettingsStore(appContext).load()
        ReminderScheduler(appContext).sync(data, settings)
    }
}
