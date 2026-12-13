package com.example.data.library

import com.example.data.db.PlaylistDao
import com.example.data.db.PlaylistSummary
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.MusicFolder
import com.example.data.model.Song
import com.example.data.model.SortOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MusicLibraryRepository(
    private val scanner: MediaStoreScanner,
    private val playlistDao: PlaylistDao
) {
    private val scanMutex = Mutex()
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasScannedOnce = MutableStateFlow(false)
    val hasScannedOnce: StateFlow<Boolean> = _hasScannedOnce.asStateFlow()

    val playlists: Flow<List<PlaylistSummary>> = playlistDao.observePlaylists()
    val favoriteSongIds: Flow<Set<Long>> = playlistDao.observeFavoriteSongIds().let { flow ->
        kotlinx.coroutines.flow.flow {
            flow.collect { ids -> emit(ids.toSet()) }
        }
    }

    val favoriteSongs: Flow<List<Song>> = combine(_songs, playlistDao.observeFavoriteSongIds()) { allSongs, favIds ->
        val byId = allSongs.associateBy { it.id }
        favIds.mapNotNull { byId[it] }
    }

    suspend fun refreshIfNeeded() {
        if (_hasScannedOnce.value) return
        rescanLibrary()
    }

    suspend fun rescanLibrary() {
        scanMutex.withLock {
            _isScanning.value = true
            try {
                _songs.value = scanner.scanLocalAudio()
                _hasScannedOnce.value = true
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun sortSongs(list: List<Song>, sortOption: SortOption): List<Song> {
        return when (sortOption) {
            SortOption.TITLE -> list.sortedBy { it.title.lowercase() }
            SortOption.ARTIST -> list.sortedWith(
                compareBy<Song> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
            )
            SortOption.ALBUM -> list.sortedWith(
                compareBy<Song> { it.album.lowercase() }.thenBy { it.trackNumber }.thenBy { it.title.lowercase() }
            )
            SortOption.DURATION -> list.sortedByDescending { it.durationMs }
        }
    }

    fun groupAlbums(list: List<Song>): List<Album> {
        return list.groupBy { it.albumId to it.album }
            .map { (key, albumSongs) ->
                val sorted = albumSongs.sortedWith(compareBy<Song> { it.trackNumber }.thenBy { it.title.lowercase() })
                val first = sorted.first()
                Album(
                    id = key.first,
                    title = key.second,
                    artist = first.artist,
                    artUri = first.albumArtUri,
                    songs = sorted
                )
            }
            .sortedBy { it.title.lowercase() }
    }

    fun groupArtists(list: List<Song>): List<Artist> {
        return list.groupBy { it.artist }
            .map { (artistName, artistSongs) ->
                Artist(
                    name = artistName,
                    songs = artistSongs.sortedBy { it.title.lowercase() },
                    albumCount = artistSongs.map { it.albumId }.distinct().size
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun groupFolders(list: List<Song>): List<MusicFolder> {
        return list.groupBy { it.relativePath.trimEnd('/') }
            .map { (cleanPath, folderSongs) ->
                val name = cleanPath.substringAfterLast('/').ifBlank { "Internal Storage" }
                MusicFolder(
                    path = cleanPath,
                    name = name,
                    songs = folderSongs.sortedWith(
                        compareBy<Song> { it.trackNumber }.thenBy { it.title.lowercase() }
                    )
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    // Playlists & Favorites
    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        return playlistDao.insertPlaylist(com.example.data.db.PlaylistEntity(name = trimmed))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            playlistDao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        playlistDao.addSongToPlaylist(playlistId, songId)
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
    }

    fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> {
        return combine(_songs, playlistDao.observeSongIdsInPlaylist(playlistId)) { allSongs, ids ->
            val byId = allSongs.associateBy { it.id }
            ids.mapNotNull { byId[it] }
        }
    }

    fun observePlaylistName(playlistId: Long): Flow<String> {
        return playlistDao.observePlaylistById(playlistId).let { flow ->
            kotlinx.coroutines.flow.flow {
                flow.collect { emit(it?.name.orEmpty()) }
            }
        }
    }

    suspend fun toggleFavorite(songId: Long): Boolean = playlistDao.toggleFavorite(songId)

    suspend fun cleanupDeletedSong(songId: Long) {
        playlistDao.removeSongFromAllPlaylists(songId)
        playlistDao.removeFavorite(songId)
        playlistDao.deleteLinkedLyrics(songId)
    }
}
