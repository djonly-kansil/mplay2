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
    val trackNumber: Int = 0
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
