package com.studioeaglestone.freelift.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.content.ContextCompat
import com.studioeaglestone.freelift.MainActivity
import com.studioeaglestone.freelift.R
import com.studioeaglestone.freelift.core.CycleMath
import com.studioeaglestone.freelift.core.dayAnchorMillis
import com.studioeaglestone.freelift.i18n.LanguageRepository

class WorkoutReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val data = AppDataStore(appContext).load()
        val settings = SettingsStore(appContext).load()
        val now = System.currentTimeMillis()
        val todayStart = CycleMath.startOfDayMillis(now)
        val doneToday = data.history.any { CycleMath.startOfDayMillis(it.dayAnchorMillis()) == todayStart }
        val activeToday = data.activeWorkout?.let { CycleMath.startOfDayMillis(it.startedAt) == todayStart } == true
        if (settings.reminderEnabled && !doneToday && !activeToday) {
            showNotification(appContext)
        }
        ReminderScheduler(appContext).sync(data, settings, now + 60_000L)
    }

    private fun showNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.app_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        manager.createNotificationChannel(channel)

        val strings = LanguageRepository.getInstance(context).let { repository ->
            repository.stringsFor(repository.initialLocale())
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_reminder)
            .setLargeIcon(BitmapFactory.decodeResource(context.resources, R.drawable.ic_logo))
            .setContentTitle(strings["notification.reminder_title"])
            .setContentText(strings["notification.reminder_body"])
            .setStyle(Notification.BigTextStyle().bigText(strings["notification.reminder_body"]))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    private companion object {
        const val CHANNEL_ID = "workout_reminders"
        const val NOTIFICATION_ID = 4101
    }
}
