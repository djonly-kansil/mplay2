package com.example.player

import androidx.compose.runtime.Immutable
import com.example.data.model.RepeatModeOption
import com.example.data.model.Song

@Immutable
data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

@Immutable
data class PlaybackState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val waveform: List<Float> = emptyList(),
    val isConnected: Boolean = false
)
