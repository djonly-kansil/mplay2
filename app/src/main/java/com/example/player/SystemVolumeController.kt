package com.example.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Synchronizes the in-app Volume slider directly with Android's STREAM_MUSIC system volume,
 * reflecting both in-app slider adjustments and physical hardware volume key presses.
 */
class SystemVolumeController(private val context: Context) {

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val maxStreamVolume: Int
        get() = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    private val _volumeFraction = MutableStateFlow(readCurrentFraction())
    val volumeFraction: StateFlow<Float> = _volumeFraction.asStateFlow()

    private val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refresh()
        }
    }

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == VOLUME_CHANGED_ACTION) {
                val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC)
                if (streamType == AudioManager.STREAM_MUSIC) {
                    refresh()
                }
            }
        }
    }

    init {
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                contentObserver
            )
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                volumeReceiver,
                IntentFilter(VOLUME_CHANGED_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    fun setSystemVolume(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val maxVol = maxStreamVolume
        val targetIndex = (clamped * maxVol).roundToInt().coerceIn(0, maxVol)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0)
        }
        _volumeFraction.value = targetIndex.toFloat() / maxVol.toFloat()
    }

    fun refresh() {
        _volumeFraction.value = readCurrentFraction()
    }

    private fun readCurrentFraction(): Float {
        return runCatching {
            val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            (current.toFloat() / maxStreamVolume.toFloat()).coerceIn(0f, 1f)
        }.getOrDefault(1.0f)
    }

    fun release() {
        runCatching { context.contentResolver.unregisterContentObserver(contentObserver) }
        runCatching { context.unregisterReceiver(volumeReceiver) }
    }

    companion object {
        private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
    }
}
