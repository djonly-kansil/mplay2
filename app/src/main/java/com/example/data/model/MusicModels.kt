package com.example.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class Song(
    val id: Long,
    val contentUri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val albumArtUri: Uri?,
    val durationMs: Long,
    val displayName: String,
    val relativePath: String,
    val dateAddedSec: Long,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val filePath: String = ""
)

@Immutable
data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val artUri: Uri?,
    val songs: List<Song>
) {
    val songCount: Int get() = songs.size
}

@Immutable
data class Artist(
    val name: String,
    val songs: List<Song>,
    val albumCount: Int
) {
    val songCount: Int get() = songs.size
}

@Immutable
data class MusicFolder(
    val path: String,
    val name: String,
    val songs: List<Song>
) {
    val songCount: Int get() = songs.size
}

enum class EqBandMode(val bandCount: Int) {
    BANDS_3(3),
    BANDS_10(10),
    BANDS_31(31)
}

@Immutable
data class EqualizerSettings(
    val isEnabled: Boolean = false,
    val activeMode: EqBandMode = EqBandMode.BANDS_10,
    val bands3: List<Float> = List(3) { 0f },
    val bands10: List<Float> = List(10) { 0f },
    val bands31: List<Float> = List(31) { 0f },
    val volumeLevel: Float = 1.0f,
    val subwooferLevel: Float = 0.0f,
    val adjustStepDb: Float = 1.0f
) {
    fun bandsFor(mode: EqBandMode): List<Float> = when (mode) {
        EqBandMode.BANDS_3 -> bands3
        EqBandMode.BANDS_10 -> bands10
        EqBandMode.BANDS_31 -> bands31
    }

    val activeBands: List<Float> get() = bandsFor(activeMode)

    companion object {
        val FREQUENCIES_3_HZ = listOf(100f, 1000f, 10000f)
        val FREQUENCIES_10_HZ = listOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
        )
        val FREQUENCIES_31_HZ = listOf(
            20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
            200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
            2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f
        )

        fun frequenciesFor(mode: EqBandMode): List<Float> = when (mode) {
            EqBandMode.BANDS_3 -> FREQUENCIES_3_HZ
            EqBandMode.BANDS_10 -> FREQUENCIES_10_HZ
            EqBandMode.BANDS_31 -> FREQUENCIES_31_HZ
        }

        fun formatFrequency(hz: Float): String = when {
            hz >= 1000f -> {
                val khz = hz / 1000f
                if (khz % 1f == 0f) "${khz.toInt()}k" else String.format(java.util.Locale.US, "%.1fk", khz)
            }
            hz % 1f == 0f -> "${hz.toInt()}"
            else -> String.format(java.util.Locale.US, "%.1f", hz)
        }
    }
}

enum class EqGenrePreset(
    val gains10Band: List<Float>
) {
    FLAT(listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    POP(listOf(-1.5f, 0.5f, 3.0f, 4.5f, 3.5f, 0.5f, -1.0f, 0.5f, 2.5f, 3.0f)),
    ROCK(listOf(4.5f, 3.5f, 1.5f, -1.0f, -2.0f, -0.5f, 2.0f, 4.0f, 5.0f, 5.0f)),
    JAZZ(listOf(3.0f, 2.0f, 1.0f, 2.0f, -1.5f, -1.5f, 0.5f, 2.0f, 3.5f, 4.0f)),
    HIP_HOP(listOf(5.5f, 5.0f, 3.5f, 1.0f, -1.0f, -0.5f, 1.5f, 1.0f, 2.5f, 3.5f)),
    EDM(listOf(5.5f, 4.5f, 2.0f, -1.5f, -2.5f, 0.5f, 2.0f, 4.0f, 5.0f, 5.5f)),
    CLASSICAL(listOf(4.0f, 3.0f, 2.0f, 1.5f, -1.0f, -1.0f, 0.5f, 2.5f, 3.5f, 4.5f)),
    ACOUSTIC(listOf(2.5f, 2.0f, 1.5f, 0.5f, 1.5f, 2.0f, 3.0f, 3.5f, 3.0f, 2.0f)),
    RNB(listOf(4.5f, 4.0f, 2.5f, 0.5f, -1.5f, 0.5f, 2.5f, 2.0f, 2.5f, 3.0f));

    fun gainsForMode(mode: EqBandMode): List<Float> {
        if (mode == EqBandMode.BANDS_10) return gains10Band
        val refFreqs = EqualizerSettings.FREQUENCIES_10_HZ
        val targetFreqs = EqualizerSettings.frequenciesFor(mode)
        return targetFreqs.map { hz ->
            interpolateLogFrequency(refFreqs, gains10Band, hz)
        }
    }

    private fun interpolateLogFrequency(
        refFreqs: List<Float>,
        refGains: List<Float>,
        targetHz: Float
    ): Float {
        if (targetHz <= refFreqs.first()) return refGains.first()
        if (targetHz >= refFreqs.last()) return refGains.last()
        for (i in 0 until refFreqs.lastIndex) {
            val f0 = refFreqs[i]
            val f1 = refFreqs[i + 1]
            if (targetHz in f0..f1) {
                val log0 = kotlin.math.ln(f0)
                val log1 = kotlin.math.ln(f1)
                val logT = kotlin.math.ln(targetHz)
                val t = ((logT - log0) / (log1 - log0)).coerceIn(0f, 1f)
                val raw = refGains[i] + t * (refGains[i + 1] - refGains[i])
                return kotlin.math.round(raw * 2f) / 2f
            }
        }
        return 0f
    }
}

data class AudioMetadataEdit(
    val title: String,
    val artist: String,
    val album: String,
    val trackNumber: String,
    val year: String
)

enum class SortOption {
    TITLE,
    ARTIST,
    ALBUM,
    DURATION
}

enum class DarkThemeStyle {
    CHARCOAL,
    AMOLED,
    LIGHT
}

enum class RepeatModeOption {
    OFF,
    ONE,
    ALL
}
