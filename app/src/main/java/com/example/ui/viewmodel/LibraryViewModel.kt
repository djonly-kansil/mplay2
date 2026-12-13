package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.PlaylistSummary
import com.example.data.library.MusicLibraryRepository
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.MusicFolder
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.data.prefs.SettingsRepository
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MarkScope {
    NONE,
    SONGS,
    ALBUMS,
    FOLDERS,
    FOLDER_SONGS
}

@Immutable
data class MarkSelectionState(
    val isMarkMode: Boolean = false,
    val scope: MarkScope = MarkScope.NONE,
    val markedSongIds: Set<Long> = emptySet(),
    val markedAlbumKeys: Set<String> = emptySet(),
    val markedFolderPaths: Set<String> = emptySet()
)

@Immutable
data class LibraryUiState(
    val allSongs: List<Song> = emptyList(),
    val songs: List<Song> = emptyList(),
    val recentSongs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<MusicFolder> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val favoriteSongs: List<Song> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.TITLE,
    val isScanning: Boolean = false,
    val hasScannedOnce: Boolean = false,
    val markState: MarkSelectionState = MarkSelectionState()
) {
    val markedSongsToPlay: List<Song>
        get() = when {
            markState.markedSongIds.isNotEmpty() -> {
                val byId = allSongs.associateBy { it.id }
                markState.markedSongIds.mapNotNull { byId[it] }
            }
            markState.markedAlbumKeys.isNotEmpty() -> {
                albums.filter { albumKey(it) in markState.markedAlbumKeys }.flatMap { it.songs }
            }
            markState.markedFolderPaths.isNotEmpty() -> {
                folders.filter { it.path in markState.markedFolderPaths }.flatMap { it.songs }
            }
            else -> emptyList()
        }

    val markedItemsCount: Int
        get() = when {
            markState.markedSongIds.isNotEmpty() -> markState.markedSongIds.size
            markState.markedAlbumKeys.isNotEmpty() -> markState.markedAlbumKeys.size
            markState.markedFolderPaths.isNotEmpty() -> markState.markedFolderPaths.size
            else -> 0
        }

    companion object {
        fun albumKey(album: Album): String = "${album.id}::${album.title}"
    }
}

private data class ProcessedLibraryCollections(
    val allSongs: List<Song>,
    val songs: List<Song>,
    val recentSongs: List<Song>,
    val albums: List<Album>,
    val artists: List<Artist>,
    val folders: List<MusicFolder>,
    val searchQuery: String,
    val sortOption: SortOption
)

class LibraryViewModel(
    private val libraryRepository: MusicLibraryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _sortOption = MutableStateFlow(SortOption.TITLE)
    private val _markState = MutableStateFlow(MarkSelectionState())

    init {
        viewModelScope.launch {
            _sortOption.value = settingsRepository.settingsFlow.first().defaultSortOption
        }
    }

    private val processedCollectionsFlow: Flow<ProcessedLibraryCollections> = combine(
        libraryRepository.songs,
        _searchQuery,
        _sortOption
    ) { allSongs, query, sort ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            allSongs
        } else {
            allSongs.filter { song ->
                song.title.contains(trimmed, ignoreCase = true) ||
                    song.artist.contains(trimmed, ignoreCase = true) ||
                    song.album.contains(trimmed, ignoreCase = true) ||
                    song.relativePath.contains(trimmed, ignoreCase = true)
            }
        }
        ProcessedLibraryCollections(
            allSongs = allSongs,
            songs = libraryRepository.sortSongs(filtered, sort),
            recentSongs = allSongs.sortedByDescending { it.dateAddedSec }.take(10),
            albums = libraryRepository.groupAlbums(filtered),
            artists = libraryRepository.groupArtists(filtered),
            folders = libraryRepository.groupFolders(filtered),
            searchQuery = query,
            sortOption = sort
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<LibraryUiState> = combine(
        processedCollectionsFlow,
        libraryRepository.playlists,
        libraryRepository.favoriteSongs,
        libraryRepository.favoriteSongIds,
        libraryRepository.isScanning,
        libraryRepository.hasScannedOnce,
        _markState
    ) { values ->
        val collections = values[0] as ProcessedLibraryCollections
        @Suppress("UNCHECKED_CAST")
        val playlists = values[1] as List<PlaylistSummary>
        @Suppress("UNCHECKED_CAST")
        val favSongs = values[2] as List<Song>
        @Suppress("UNCHECKED_CAST")
        val favIds = values[3] as Set<Long>
        val scanning = values[4] as Boolean
        val scannedOnce = values[5] as Boolean
        val markState = values[6] as MarkSelectionState

        LibraryUiState(
            allSongs = collections.allSongs,
            songs = collections.songs,
            recentSongs = collections.recentSongs,
            albums = collections.albums,
            artists = collections.artists,
            folders = collections.folders,
            playlists = playlists,
            favoriteSongs = favSongs,
            favoriteIds = favIds,
            searchQuery = collections.searchQuery,
            sortOption = collections.sortOption,
            isScanning = scanning,
            hasScannedOnce = scannedOnce,
            markState = markState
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

    // Tandai / Multi-Select Controls
    fun toggleMarkMode(targetScope: MarkScope) {
        _markState.update { current ->
            if (current.isMarkMode && current.scope == targetScope) {
                MarkSelectionState()
            } else {
                MarkSelectionState(isMarkMode = true, scope = targetScope)
            }
        }
    }

    fun clearMarks() {
        _markState.value = MarkSelectionState()
    }

    fun toggleSongMark(songId: Long) {
        _markState.update { current ->
            val next = current.markedSongIds.toMutableSet()
            if (!next.add(songId)) next.remove(songId)
            current.copy(
                isMarkMode = true,
                scope = if (current.scope == MarkScope.FOLDER_SONGS) MarkScope.FOLDER_SONGS else MarkScope.SONGS,
                markedSongIds = next,
                markedAlbumKeys = emptySet(),
                markedFolderPaths = emptySet()
            )
        }
    }

    fun toggleAlbumMark(album: Album) {
        val key = LibraryUiState.albumKey(album)
        _markState.update { current ->
            val next = current.markedAlbumKeys.toMutableSet()
            if (!next.add(key)) next.remove(key)
            current.copy(
                isMarkMode = true,
                scope = MarkScope.ALBUMS,
                markedSongIds = emptySet(),
                markedAlbumKeys = next,
                markedFolderPaths = emptySet()
            )
        }
    }

    fun toggleFolderMark(folder: MusicFolder) {
        _markState.update { current ->
            val next = current.markedFolderPaths.toMutableSet()
            if (!next.add(folder.path)) next.remove(folder.path)
            current.copy(
                isMarkMode = true,
                scope = MarkScope.FOLDERS,
                markedSongIds = emptySet(),
                markedAlbumKeys = emptySet(),
                markedFolderPaths = next
            )
        }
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

    fun observeFolder(folderPath: String): Flow<MusicFolder?> =
        uiState.map { state -> state.folders.firstOrNull { it.path == folderPath } }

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
