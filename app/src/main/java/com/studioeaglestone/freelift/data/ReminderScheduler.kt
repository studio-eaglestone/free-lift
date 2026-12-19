package com.studioeaglestone.freelift.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.ReminderSchedule

/** Schedules one local workout reminder for the next planned workout day. */
class ReminderScheduler(context: Context) {
    private val appContext = context.applicationContext

    fun sync(data: AppData, settings: UserSettings, now: Long = System.currentTimeMillis()) {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = pendingIntent()
        alarmManager.cancel(pendingIntent)
        if (!settings.reminderEnabled) return
        val triggerAt = ReminderSchedule.nextTriggerMillis(data, now, settings.reminderMinuteOfDay)
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        REQUEST_CODE,
        Intent(appContext, WorkoutReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val REQUEST_CODE = 4101
    }
}
