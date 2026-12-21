package com.studioeaglestone.freelift.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.studioeaglestone.freelift.R

/** Plays the short two-note completion chime that goes with the workout celebration. */
object CelebrationSound {
    fun play(context: Context) {
        runCatching {
            val appContext = context.applicationContext
            val descriptor = appContext.resources.openRawResourceFd(R.raw.celebration_chime)
            try {
                val player = MediaPlayer()
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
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
