package com.meditrack.app.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log

object AlarmTonePlayer {
    private const val TAG = "AlarmTonePlayer"
    private const val MAX_ALARM_DURATION_MS = 16_000L

    private var activePlayer: MediaPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { stop() }

    @Synchronized
    fun playPreview(
        context: Context,
        toneId: String,
        onFinished: () -> Unit = {}
    ) {
        stop()
        runCatching {
            val wavFile = AlarmToneCatalog.ensureToneWavFile(context.applicationContext, toneId)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(wavFile.absolutePath)
                isLooping = false
                setOnCompletionListener {
                    stop()
                    mainHandler.post { onFinished() }
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    mainHandler.post { onFinished() }
                    true
                }
                prepare()
                start()
            }
            activePlayer = player
        }.onFailure { err ->
            Log.w(TAG, "Preview playback failed: ${err.message}")
            mainHandler.post { onFinished() }
        }
    }

    @Synchronized
    fun playAlarm(context: Context, toneId: String?) {
        stop()
        runCatching {
            val wavFile = AlarmToneCatalog.ensureToneWavFile(context.applicationContext, toneId)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(wavFile.absolutePath)
                isLooping = true
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                prepare()
                start()
            }
            activePlayer = player
            mainHandler.removeCallbacks(autoStopRunnable)
            mainHandler.postDelayed(autoStopRunnable, MAX_ALARM_DURATION_MS)
        }.onFailure { err ->
            Log.w(TAG, "Alarm tone playback failed: ${err.message}")
        }
    }

    @Synchronized
    fun stop() {
        mainHandler.removeCallbacks(autoStopRunnable)
        val player = activePlayer ?: return
        activePlayer = null
        runCatching {
            if (player.isPlaying) {
                player.stop()
            }
        }
        runCatching {
            player.release()
        }
    }
}
