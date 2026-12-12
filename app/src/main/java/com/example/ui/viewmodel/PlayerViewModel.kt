package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.library.MusicLibraryRepository
import com.example.data.model.LyricsDocument
import com.example.data.model.LyricsMode
import com.example.data.model.LyricsSource
import com.example.data.model.Song
import com.example.data.prefs.AppSettings
import com.example.data.prefs.SettingsRepository
import com.example.lyrics.LrcParser
import com.example.lyrics.LyricsRepository
import com.example.player.PlaybackController
import com.example.player.PlaybackState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlayerUiState(
    val playback: PlaybackState = PlaybackState(),
    val lyrics: LyricsDocument = LyricsDocument(source = LyricsSource.NONE),
    val lyricsMode: LyricsMode = LyricsMode.SYNCHRONIZED,
    val activeLyricIndex: Int = -1,
    val showSecondaryLine: Boolean = true,
    val isLoadingLyrics: Boolean = false,
    val isCurrentFavorite: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val statusMessage: String? = null
)

class PlayerViewModel(
    private val playbackController: PlaybackController,
    private val libraryRepository: MusicLibraryRepository,
    private val lyricsRepository: LyricsRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _lyrics = MutableStateFlow(LyricsDocument(source = LyricsSource.NONE))
    private val _lyricsMode = MutableStateFlow(LyricsMode.SYNCHRONIZED)
    private val _showSecondaryLine = MutableStateFlow(true)
    private val _isLoadingLyrics = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            libraryRepository.songs.collectLatest { songs ->
                playbackController.updateCatalog(songs)
            }
        }

        viewModelScope.launch {
            _lyricsMode.value = settingsRepository.settingsFlow.first().defaultLyricsMode
        }

        viewModelScope.launch {
            playbackController.state
                .map { it.currentSong }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collectLatest { song ->
                    if (song == null) {
                        _lyrics.value = LyricsDocument(source = LyricsSource.NONE)
                        _isLoadingLyrics.value = false
                    } else {
                        loadLyrics(song)
                    }
                }
        }
    }

    val uiState: StateFlow<PlayerUiState> = combine(
        playbackController.state,
        _lyrics,
        _lyricsMode,
        _showSecondaryLine,
        _isLoadingLyrics,
        libraryRepository.favoriteSongIds,
        settingsRepository.settingsFlow,
        _statusMessage
    ) { values ->
        val playback = values[0] as PlaybackState
        val doc = values[1] as LyricsDocument
        val mode = values[2] as LyricsMode
        val showSecondary = values[3] as Boolean
        val loading = values[4] as Boolean
        @Suppress("UNCHECKED_CAST")
        val favIds = values[5] as Set<Long>
        val settings = values[6] as AppSettings
        val message = values[7] as String?

        val effectiveMode = if (doc.hasTimestamps) mode else LyricsMode.STATIC
        val activeIdx = if (effectiveMode == LyricsMode.SYNCHRONIZED) {
            LrcParser.findActiveLineIndex(doc, playback.positionMs)
        } else {
            -1
        }
        val isFav = playback.currentSong?.id?.let { it in favIds } ?: false

        PlayerUiState(
            playback = playback,
            lyrics = doc,
            lyricsMode = effectiveMode,
            activeLyricIndex = activeIdx,
            showSecondaryLine = showSecondary,
            isLoadingLyrics = loading,
            isCurrentFavorite = isFav,
            settings = settings,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlayerUiState()
    )

    private suspend fun loadLyrics(song: Song) {
        _isLoadingLyrics.value = true
        try {
            val doc = lyricsRepository.loadLyricsForSong(song)
            _lyrics.value = doc
            val preferredDefault = settingsRepository.settingsFlow.first().defaultLyricsMode
            _lyricsMode.value = if (doc.hasTimestamps) preferredDefault else LyricsMode.STATIC
        } finally {
            _isLoadingLyrics.value = false
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        playbackController.playSongs(songs, startIndex)
    }

    fun playSingleSong(song: Song, contextList: List<Song>) {
        val index = contextList.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playbackController.playSongs(contextList.ifEmpty { listOf(song) }, index)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

    fun skipNext() = playbackController.skipNext()

    fun skipPrevious() = playbackController.skipPrevious()

    fun toggleShuffle() = playbackController.toggleShuffle()

    fun cycleRepeatMode() = playbackController.cycleRepeatMode()

    fun addToQueue(song: Song) = playbackController.addToQueue(song)

    fun addAllToQueue(songs: List<Song>) = playbackController.addAllToQueue(songs)

    fun playQueueIndex(index: Int) = playbackController.playQueueIndex(index)

    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)

    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playbackController.moveQueueItem(fromIndex, toIndex)

    fun toggleFavoriteCurrent() {
        val songId = uiState.value.playback.currentSong?.id ?: return
        viewModelScope.launch {
            libraryRepository.toggleFavorite(songId)
        }
    }

    fun toggleLyricsMode() {
        val doc = _lyrics.value
        if (!doc.hasTimestamps) return
        _lyricsMode.value = if (_lyricsMode.value == LyricsMode.SYNCHRONIZED) {
            LyricsMode.STATIC
        } else {
            LyricsMode.SYNCHRONIZED
        }
    }

    fun toggleSecondaryLine() {
        _showSecondaryLine.value = !_showSecondaryLine.value
    }

    fun linkManualLrc(uri: Uri, successMsg: String, failMsg: String) {
        val song = uiState.value.playback.currentSong ?: return
        viewModelScope.launch {
            val parsed = lyricsRepository.linkManualLrc(song.id, uri)
            if (parsed != null) {
                _lyrics.value = parsed
                _lyricsMode.value = if (parsed.hasTimestamps) {
                    settingsRepository.settingsFlow.first().defaultLyricsMode
                } else {
                    LyricsMode.STATIC
                }
                _statusMessage.value = successMsg
            } else {
                _statusMessage.value = failMsg
            }
        }
    }

    fun unlinkManualLrc() {
        val song = uiState.value.playback.currentSong ?: return
        viewModelScope.launch {
            lyricsRepository.unlinkManualLrc(song.id)
            loadLyrics(song)
        }
    }

    fun setLyricsFontSize(sizeSp: Float) {
        viewModelScope.launch { settingsRepository.setLyricsFontSize(sizeSp) }
    }

    fun setLyricsLineSpacing(multiplier: Float) {
        viewModelScope.launch { settingsRepository.setLyricsLineSpacing(multiplier) }
    }

    fun setKeepScreenOnFullscreen(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setKeepScreenOnFullscreen(enabled) }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    class Factory(
        private val playbackController: PlaybackController,
        private val libraryRepository: MusicLibraryRepository,
        private val lyricsRepository: LyricsRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(
                playbackController,
                libraryRepository,
                lyricsRepository,
                settingsRepository
            ) as T
        }
    }
}
