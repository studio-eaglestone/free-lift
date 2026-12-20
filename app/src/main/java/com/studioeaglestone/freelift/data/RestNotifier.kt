package com.studioeaglestone.freelift.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.studioeaglestone.freelift.R

/** Notifies the user when the rest timer finishes. */
class RestNotifier(context: Context) {
    private val appContext = context.applicationContext

    fun notifyFinished(soundEnabled: Boolean = true) {
        vibrateFinished()
        if (soundEnabled) playFinished()
    }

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

    fun playFinished() {
        runCatching {
            val descriptor = appContext.resources.openRawResourceFd(R.raw.rest_timer_bell)
            try {
                val player = MediaPlayer()
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                player.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
                player.setOnCompletionListener { it.release() }
                player.setOnErrorListener { mediaPlayer, _, _ ->
                    mediaPlayer.release()
                    true
                }
                player.prepare()
                player.start()
            } finally {
                descriptor.close()
            }
        }
    }
}