package com.studioeaglestone.freelift.data

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Gives a short vibration when the rest timer ends. */
class RestNotifier(context: Context) {
    private val appContext = context.applicationContext

    fun vibrateFinished() {
        runCatching {
            val effect = VibrationEffect.createWaveform(longArrayOf(0L, 200L, 120L, 200L), -1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val vibrator = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(effect)
            }
        }
    }
}
