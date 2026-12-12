package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.PlaylistSummary
import com.example.data.library.MusicLibraryRepository
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val songs: List<Song> = emptyList(),
    val recentSongs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val favoriteSongs: List<Song> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.TITLE,
    val isScanning: Boolean = false,
    val hasScannedOnce: Boolean = false
)

class LibraryViewModel(
    private val libraryRepository: MusicLibraryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _sortOption = MutableStateFlow(SortOption.TITLE)

    init {
        viewModelScope.launch {
            _sortOption.value = settingsRepository.settingsFlow.first().defaultSortOption
        }
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        libraryRepository.songs,
        libraryRepository.playlists,
        libraryRepository.favoriteSongs,
        libraryRepository.favoriteSongIds,
        _searchQuery,
        _sortOption,
        libraryRepository.isScanning,
        libraryRepository.hasScannedOnce
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allSongs = values[0] as List<Song>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[1] as List<PlaylistSummary>
        @Suppress("UNCHECKED_CAST")
        val favSongs = values[2] as List<Song>
        @Suppress("UNCHECKED_CAST")
        val favIds = values[3] as Set<Long>
        val query = values[4] as String
        val sort = values[5] as SortOption
        val scanning = values[6] as Boolean
        val scannedOnce = values[7] as Boolean

        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            allSongs
        } else {
            allSongs.filter { song ->
                song.title.contains(trimmed, ignoreCase = true) ||
                    song.artist.contains(trimmed, ignoreCase = true) ||
                    song.album.contains(trimmed, ignoreCase = true)
            }
        }

        val sortedSongs = libraryRepository.sortSongs(filtered, sort)
        val recent = allSongs.sortedByDescending { it.dateAddedSec }.take(10)
        val albums = libraryRepository.groupAlbums(filtered)
        val artists = libraryRepository.groupArtists(filtered)

        LibraryUiState(
            songs = sortedSongs,
            recentSongs = recent,
            albums = albums,
            artists = artists,
            playlists = playlists,
            favoriteSongs = favSongs,
            favoriteIds = favIds,
            searchQuery = query,
            sortOption = sort,
            isScanning = scanning,
            hasScannedOnce = scannedOnce
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState()
    )

    fun ensureLibraryScanned() {
        viewModelScope.launch {
            libraryRepository.refreshIfNeeded()
        }
    }

    fun rescanLibrary() {
        viewModelScope.launch {
            libraryRepository.rescanLibrary()
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onSortOptionChange(option: SortOption) {
        _sortOption.value = option
    }

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch {
            libraryRepository.toggleFavorite(songId)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            libraryRepository.createPlaylist(name)
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            libraryRepository.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            libraryRepository.addSongToPlaylist(playlistId, songId)
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            libraryRepository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> =
        libraryRepository.observePlaylistSongs(playlistId)

    fun observePlaylistName(playlistId: Long): Flow<String> =
        libraryRepository.observePlaylistName(playlistId)

    fun observeAlbum(albumId: Long): Flow<Album?> =
        uiState.map { state -> state.albums.firstOrNull { it.id == albumId } }

    fun observeArtist(artistName: String): Flow<Artist?> =
        uiState.map { state -> state.artists.firstOrNull { it.name == artistName } }

    class Factory(
        private val libraryRepository: MusicLibraryRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(libraryRepository, settingsRepository) as T
        }
    }
}
