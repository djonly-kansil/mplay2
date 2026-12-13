package com.example.data.model

import android.net.Uri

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

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val artUri: Uri?,
    val songs: List<Song>
) {
    val songCount: Int get() = songs.size
}

data class Artist(
    val name: String,
    val songs: List<Song>,
    val albumCount: Int
) {
    val songCount: Int get() = songs.size
}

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

data class EqualizerSettings(
    val isEnabled: Boolean = false,
    val activeMode: EqBandMode = EqBandMode.BANDS_10,
    val bands3: List<Float> = List(3) { 0f },
    val bands10: List<Float> = List(10) { 0f },
    val bands31: List<Float> = List(31) { 0f }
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
    AMOLED
}

enum class RepeatModeOption {
    OFF,
    ONE,
    ALL
}
