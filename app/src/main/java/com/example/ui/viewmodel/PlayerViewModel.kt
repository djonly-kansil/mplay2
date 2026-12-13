package com.example.ui.viewmodel

import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.library.AudioTagEditor
import com.example.data.library.EditableSongTags
import com.example.data.library.MusicLibraryRepository
import com.example.data.library.TagWriteOutcome
import com.example.data.model.AudioMetadataEdit
import com.example.data.model.LyricsDocument
import com.example.data.model.LyricsMode
import com.example.data.model.LyricsSource
import com.example.data.model.Song
import com.example.data.prefs.AppSettings
import com.example.data.prefs.SettingsRepository
import com.example.lyrics.LrcParser
import com.example.lyrics.LyricsRepository
import androidx.compose.runtime.Immutable
import com.example.player.PlaybackController
import com.example.player.PlaybackProgress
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

sealed interface PendingTagWriteAction {
    val intentSender: IntentSender

    data class Metadata(
        val song: Song,
        val edit: AudioMetadataEdit,
        val successMsg: String,
        val failMsg: String,
        override val intentSender: IntentSender
    ) : PendingTagWriteAction

    data class Lyrics(
        val song: Song,
        val lyricsText: String,
        val successMsg: String,
        val failMsg: String,
        override val intentSender: IntentSender
    ) : PendingTagWriteAction

    data class Delete(
        val song: Song,
        val successMsg: String,
        val failMsg: String,
        override val intentSender: IntentSender
    ) : PendingTagWriteAction
}

@Immutable
data class PlayerUiState(
    val playback: PlaybackState = PlaybackState(),
    val lyrics: LyricsDocument = LyricsDocument(source = LyricsSource.NONE),
    val lyricsMode: LyricsMode = LyricsMode.SYNCHRONIZED,
    val showSecondaryLine: Boolean = true,
    val isLoadingLyrics: Boolean = false,
    val isCurrentFavorite: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val statusMessage: String? = null,
    val pendingTagWrite: PendingTagWriteAction? = null,
    val isSavingTag: Boolean = false
)

class PlayerViewModel(
    private val playbackController: PlaybackController,
    private val libraryRepository: MusicLibraryRepository,
    private val lyricsRepository: LyricsRepository,
    private val settingsRepository: SettingsRepository,
    private val audioTagEditor: AudioTagEditor
) : ViewModel() {

    private val _lyrics = MutableStateFlow(LyricsDocument(source = LyricsSource.NONE))
    private val _lyricsMode = MutableStateFlow(LyricsMode.SYNCHRONIZED)
    private val _showSecondaryLine = MutableStateFlow(true)
    private val _isLoadingLyrics = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _pendingTagWrite = MutableStateFlow<PendingTagWriteAction?>(null)
    private val _isSavingTag = MutableStateFlow(false)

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

    val progressState: StateFlow<PlaybackProgress> = playbackController.progress

    val activeLyricIndex: StateFlow<Int> = combine(
        playbackController.progress,
        _lyrics,
        _lyricsMode
    ) { progress, doc, mode ->
        val effectiveMode = if (doc.hasTimestamps) mode else LyricsMode.STATIC
        if (effectiveMode == LyricsMode.SYNCHRONIZED) {
            LrcParser.findActiveLineIndex(doc, progress.positionMs)
        } else {
            -1
        }
    }.distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = -1
        )

    val uiState: StateFlow<PlayerUiState> = combine(
        playbackController.state,
        _lyrics,
        _lyricsMode,
        _showSecondaryLine,
        _isLoadingLyrics,
        libraryRepository.favoriteSongIds,
        settingsRepository.settingsFlow,
        _statusMessage,
        _pendingTagWrite,
        _isSavingTag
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
        val pendingWrite = values[8] as PendingTagWriteAction?
        val savingTag = values[9] as Boolean

        val effectiveMode = if (doc.hasTimestamps) mode else LyricsMode.STATIC
        val isFav = playback.currentSong?.id?.let { it in favIds } ?: false

        PlayerUiState(
            playback = playback,
            lyrics = doc,
            lyricsMode = effectiveMode,
            showSecondaryLine = showSecondary,
            isLoadingLyrics = loading,
            isCurrentFavorite = isFav,
            settings = settings,
            statusMessage = message,
            pendingTagWrite = pendingWrite,
            isSavingTag = savingTag
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlayerUiState()
    )

    fun setHighPrecisionProgress(highPrecision: Boolean) {
        playbackController.setHighPrecisionProgress(highPrecision)
    }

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

    suspend fun loadEditableTags(song: Song): EditableSongTags {
        val tags = audioTagEditor.readTags(song)
        if (tags.lyrics.isNotBlank()) return tags
        // If audio file has no embedded tag yet, prefill from currently displayed lyrics if available
        val currentDoc = if (uiState.value.playback.currentSong?.id == song.id) _lyrics.value else null
        val prefill = currentDoc?.takeIf { !it.isEmpty }?.toRawLrcOrPlain().orEmpty()
        return tags.copy(lyrics = prefill)
    }

    fun saveSongMetadata(
        song: Song,
        edit: AudioMetadataEdit,
        successMsg: String,
        failMsg: String
    ) {
        viewModelScope.launch {
            _isSavingTag.value = true
            try {
                when (val outcome = audioTagEditor.writeMetadata(song, edit)) {
                    is TagWriteOutcome.Success -> {
                        libraryRepository.rescanLibrary()
                        _statusMessage.value = successMsg
                    }
                    is TagWriteOutcome.NeedsWritePermission -> {
                        _pendingTagWrite.value = PendingTagWriteAction.Metadata(
                            song = song,
                            edit = edit,
                            successMsg = successMsg,
                            failMsg = failMsg,
                            intentSender = outcome.intentSender
                        )
                    }
                    is TagWriteOutcome.Error -> {
                        _statusMessage.value = "$failMsg (${outcome.message})"
                    }
                }
            } finally {
                _isSavingTag.value = false
            }
        }
    }

    fun saveSongLyrics(
        song: Song,
        lyricsText: String,
        successMsg: String,
        failMsg: String
    ) {
        viewModelScope.launch {
            _isSavingTag.value = true
            try {
                when (val outcome = audioTagEditor.writeLyrics(song, lyricsText)) {
                    is TagWriteOutcome.Success -> {
                        lyricsRepository.unlinkManualLrc(song.id)
                        val parsed = LrcParser.parse(
                            rawText = lyricsText,
                            source = LyricsSource.EMBEDDED
                        )
                        if (uiState.value.playback.currentSong?.id == song.id) {
                            _lyrics.value = parsed
                            val preferred = settingsRepository.settingsFlow.first().defaultLyricsMode
                            _lyricsMode.value = if (parsed.hasTimestamps) preferred else LyricsMode.STATIC
                        }
                        _statusMessage.value = successMsg
                    }
                    is TagWriteOutcome.NeedsWritePermission -> {
                        _pendingTagWrite.value = PendingTagWriteAction.Lyrics(
                            song = song,
                            lyricsText = lyricsText,
                            successMsg = successMsg,
                            failMsg = failMsg,
                            intentSender = outcome.intentSender
                        )
                    }
                    is TagWriteOutcome.Error -> {
                        _statusMessage.value = "$failMsg (${outcome.message})"
                    }
                }
            } finally {
                _isSavingTag.value = false
            }
        }
    }

    fun requestDeleteSong(
        song: Song,
        successMsg: String,
        failMsg: String
    ) {
        viewModelScope.launch {
            when (val outcome = audioTagEditor.requestDeleteSong(song)) {
                is TagWriteOutcome.Success -> {
                    playbackController.removeSongFromQueueById(song.id)
                    libraryRepository.cleanupDeletedSong(song.id)
                    libraryRepository.rescanLibrary()
                    _statusMessage.value = successMsg
                }
                is TagWriteOutcome.NeedsWritePermission -> {
                    _pendingTagWrite.value = PendingTagWriteAction.Delete(
                        song = song,
                        successMsg = successMsg,
                        failMsg = failMsg,
                        intentSender = outcome.intentSender
                    )
                }
                is TagWriteOutcome.Error -> {
                    _statusMessage.value = "$failMsg (${outcome.message})"
                }
            }
        }
    }

    fun onWritePermissionResult(granted: Boolean, deniedMsg: String) {
        val pending = _pendingTagWrite.value
        _pendingTagWrite.value = null
        if (pending == null) return
        if (!granted) {
            _statusMessage.value = deniedMsg
            return
        }
        when (pending) {
            is PendingTagWriteAction.Metadata ->
                saveSongMetadata(pending.song, pending.edit, pending.successMsg, pending.failMsg)
            is PendingTagWriteAction.Lyrics ->
                saveSongLyrics(pending.song, pending.lyricsText, pending.successMsg, pending.failMsg)
            is PendingTagWriteAction.Delete -> {
                viewModelScope.launch {
                    playbackController.removeSongFromQueueById(pending.song.id)
                    libraryRepository.cleanupDeletedSong(pending.song.id)
                    libraryRepository.rescanLibrary()
                    _statusMessage.value = pending.successMsg
                }
            }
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

    private fun LyricsDocument.toRawLrcOrPlain(): String {
        return lines.joinToString("\n") { line ->
            val tsPrefix = line.timestampMs?.let { ms ->
                val mins = ms / 60_000L
                val secs = (ms % 60_000L) / 1000L
                val cs = (ms % 1000L) / 10L
                String.format(java.util.Locale.US, "[%02d:%02d.%02d]", mins, secs, cs)
            }.orEmpty()
            if (line.secondaryText.isNullOrBlank()) {
                "$tsPrefix${line.primaryText}"
            } else {
                "$tsPrefix${line.primaryText}\n$tsPrefix${line.secondaryText}"
            }
        }
    }

    class Factory(
        private val playbackController: PlaybackController,
        private val libraryRepository: MusicLibraryRepository,
        private val lyricsRepository: LyricsRepository,
        private val settingsRepository: SettingsRepository,
        private val audioTagEditor: AudioTagEditor
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(
                playbackController,
                libraryRepository,
                lyricsRepository,
                settingsRepository,
                audioTagEditor
            ) as T
        }
    }
}
