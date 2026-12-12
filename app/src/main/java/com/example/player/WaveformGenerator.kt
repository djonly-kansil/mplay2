package com.example.player

import com.example.data.model.Song
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

object WaveformGenerator {

    fun generateForSong(song: Song, barCount: Int = 64): List<Float> {
        val seed = song.id * 31L + song.durationMs * 17L + song.title.hashCode().toLong()
        val rng = Random(seed)
        return List(barCount) { index ->
            val progress = index.toFloat() / (barCount - 1).coerceAtLeast(1)
            val envelope = 0.35f + 0.5f * abs(sin(progress * PI * 2.5)).toFloat()
            val detail = 0.2f + rng.nextFloat() * 0.8f
            (envelope * detail).coerceIn(0.14f, 1.0f)
        }
    }
}
