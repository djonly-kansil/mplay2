package com.example.player

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.RepeatModeOption
import com.example.data.model.Song
import com.example.data.prefs.SettingsRepository
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackController(
    private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgress())
    val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionJob: Job? = null
    private var lastSavedPositionTick = 0L
    private var songCatalogById: Map<Long, Song> = emptyMap()
    private var hasAttemptedRestore = false
    private var isUiActive = true
    private var highPrecisionProgress = false
    private val waveformCache = object : LinkedHashMap<Long, List<Float>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, List<Float>>?): Boolean =
            size > 16
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromController(rebuildQueue = false)
            if (isPlaying) {
                startPositionTicker()
            } else {
                stopPositionTicker()
                persistCurrentPosition()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromController(rebuildQueue = false)
            persistCurrentPosition()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController(rebuildQueue = false)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncFromController(rebuildQueue = false)
            persistModes()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncFromController(rebuildQueue = false)
            persistModes()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncFromController(rebuildQueue = true)
        }
    }

    fun initialize() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { mediaController ->
                controller = mediaController
                mediaController.addListener(playerListener)
                _state.update { it.copy(isConnected = true) }
                scope.launch {
                    val resume = settingsRepository.resumeStateFlow.first()
                    if (mediaController.mediaItemCount == 0) {
                        mediaController.shuffleModeEnabled = resume.shuffleEnabled
                        mediaController.repeatMode = when (resume.repeatMode) {
                            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
                            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
                            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
                        }
                    }
                    syncFromController(rebuildQueue = true)
                    tryRestoreLastSession()
                    if (mediaController.isPlaying) {
                        startPositionTicker()
                    }
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun setUiActive(active: Boolean) {
        if (isUiActive == active) return
        isUiActive = active
        if (active) {
            val mediaController = controller
            if (mediaController != null) {
                val pos = mediaController.currentPosition.coerceAtLeast(0L)
                val dur = mediaController.duration.takeIf { it > 0L }
                    ?: (_state.value.currentSong?.durationMs ?: 0L)
                _progress.value = PlaybackProgress(pos, dur)
                if (mediaController.isPlaying) {
                    startPositionTicker()
                }
            }
        } else {
            stopPositionTicker()
            persistCurrentPosition()
        }
    }

    fun setHighPrecisionProgress(highPrecision: Boolean) {
        highPrecisionProgress = highPrecision
    }

    fun updateCatalog(songs: List<Song>) {
        songCatalogById = songs.associateBy { it.id }
        tryRestoreLastSession()
        syncFromController(rebuildQueue = true)
    }

    private fun tryRestoreLastSession() {
        val mediaController = controller ?: return
        if (hasAttemptedRestore || songCatalogById.isEmpty() || mediaController.mediaItemCount > 0) {
            return
        }
        hasAttemptedRestore = true
        scope.launch {
            val resume = settingsRepository.resumeStateFlow.first()
            val lastSong = songCatalogById[resume.lastSongId] ?: return@launch
            val allSongs = songCatalogById.values.toList()
            val startIndex = allSongs.indexOfFirst { it.id == lastSong.id }.coerceAtLeast(0)
            mediaController.setMediaItems(
                allSongs.map { it.toMediaItem() },
                startIndex,
                resume.lastPositionMs
            )
            mediaController.prepare()
            mediaController.pause()
            syncFromController(rebuildQueue = true)
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        val mediaController = controller ?: return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        mediaController.setMediaItems(songs.map { it.toMediaItem() }, safeIndex, 0L)
        mediaController.prepare()
        mediaController.play()
        syncFromController(rebuildQueue = true)
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) {
            mediaController.pause()
        } else {
            if (mediaController.playbackState == Player.STATE_IDLE && mediaController.mediaItemCount > 0) {
                mediaController.prepare()
            }
            mediaController.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val mediaController = controller ?: return
        val dur = mediaController.duration.takeIf { it > 0L }
            ?: (_state.value.currentSong?.durationMs ?: 0L)
        val clamped = positionMs.coerceIn(0L, dur.coerceAtLeast(0L))
        mediaController.seekTo(clamped)
        _progress.value = PlaybackProgress(clamped, dur)
        _state.update { it.copy(positionMs = clamped, durationMs = dur) }
        persistCurrentPosition()
    }

    fun skipNext() {
        val mediaController = controller ?: return
        if (mediaController.hasNextMediaItem()) {
            mediaController.seekToNextMediaItem()
            mediaController.play()
        }
    }

    fun skipPrevious() {
        val mediaController = controller ?: return
        if (mediaController.currentPosition > 3_500L) {
            mediaController.seekTo(0L)
        } else if (mediaController.hasPreviousMediaItem()) {
            mediaController.seekToPreviousMediaItem()
            mediaController.play()
        } else {
            mediaController.seekTo(0L)
        }
    }

    fun toggleShuffle() {
        val mediaController = controller ?: return
        mediaController.shuffleModeEnabled = !mediaController.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val mediaController = controller ?: return
        mediaController.repeatMode = when (mediaController.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun addToQueue(song: Song) {
        val mediaController = controller ?: return
        if (mediaController.mediaItemCount == 0) {
            playSongs(listOf(song), 0)
        } else {
            mediaController.addMediaItem(song.toMediaItem())
            syncFromController()
        }
    }

    fun addAllToQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        val mediaController = controller ?: return
        if (mediaController.mediaItemCount == 0) {
            playSongs(songs, 0)
        } else {
            mediaController.addMediaItems(songs.map { it.toMediaItem() })
            syncFromController()
        }
    }

    fun playQueueIndex(index: Int) {
        val mediaController = controller ?: return
        if (index in 0 until mediaController.mediaItemCount) {
            mediaController.seekToDefaultPosition(index)
            mediaController.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val mediaController = controller ?: return
        if (index in 0 until mediaController.mediaItemCount && mediaController.mediaItemCount > 1) {
            mediaController.removeMediaItem(index)
            syncFromController()
        }
    }

    fun removeSongFromQueueById(songId: Long) {
        val mediaController = controller ?: return
        val targetId = songId.toString()
        val indices = buildList {
            for (i in 0 until mediaController.mediaItemCount) {
                if (mediaController.getMediaItemAt(i).mediaId == targetId) {
                    add(i)
                }
            }
        }
        if (indices.isEmpty()) return
        for (idx in indices.asReversed()) {
            mediaController.removeMediaItem(idx)
        }
        if (mediaController.mediaItemCount == 0) {
            mediaController.stop()
            mediaController.clearMediaItems()
        }
        syncFromController()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val mediaController = controller ?: return
        val count = mediaController.mediaItemCount
        if (fromIndex in 0 until count && toIndex in 0 until count && fromIndex != toIndex) {
            mediaController.moveMediaItem(fromIndex, toIndex)
            syncFromController()
        }
    }

    private fun startPositionTicker() {
        positionJob?.cancel()
        if (!isUiActive) return
        positionJob = scope.launch {
            while (isActive && isUiActive) {
                val mediaController = controller ?: break
                val pos = mediaController.currentPosition.coerceAtLeast(0L)
                val dur = mediaController.duration.takeIf { it > 0L }
                    ?: (_state.value.currentSong?.durationMs ?: 0L)
                _progress.value = PlaybackProgress(positionMs = pos, durationMs = dur)
                if (pos - lastSavedPositionTick >= 10_000L || pos < lastSavedPositionTick) {
                    lastSavedPositionTick = pos
                    persistCurrentPosition()
                }
                delay(if (highPrecisionProgress) 200L else 450L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun syncFromController(rebuildQueue: Boolean = true) {
        val mediaController = controller ?: return
        val existingQueue = _state.value.queue
        val queue = if (!rebuildQueue && existingQueue.size == mediaController.mediaItemCount) {
            existingQueue
        } else {
            buildList {
                for (i in 0 until mediaController.mediaItemCount) {
                    val item = mediaController.getMediaItemAt(i)
                    val id = item.mediaId.toLongOrNull()
                    val song = id?.let { songCatalogById[it] } ?: item.toFallbackSong()
                    add(song)
                }
            }
        }
        val currentIdx = mediaController.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val currentSong = queue.getOrNull(currentIdx)
        val pos = mediaController.currentPosition.coerceAtLeast(0L)
        val duration = mediaController.duration.takeIf { it > 0L } ?: (currentSong?.durationMs ?: 0L)
        val waveform = currentSong?.let { song ->
            if (_state.value.currentSong?.id == song.id && _state.value.waveform.isNotEmpty()) {
                _state.value.waveform
            } else {
                waveformCache.getOrPut(song.id) { WaveformGenerator.generateForSong(song) }
            }
        } ?: emptyList()

        _progress.value = PlaybackProgress(positionMs = pos, durationMs = duration)
        _state.update {
            it.copy(
                currentSong = currentSong,
                isPlaying = mediaController.isPlaying,
                positionMs = pos,
                durationMs = duration,
                shuffleEnabled = mediaController.shuffleModeEnabled,
                repeatMode = when (mediaController.repeatMode) {
                    Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
                    Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
                    else -> RepeatModeOption.OFF
                },
                queue = queue,
                currentIndex = currentIdx,
                waveform = waveform,
                isConnected = true
            )
        }
    }

    private fun persistCurrentPosition() {
        val songId = _state.value.currentSong?.id ?: return
        val pos = _progress.value.positionMs
        scope.launch {
            settingsRepository.savePlaybackPosition(songId, pos)
        }
    }

    private fun persistModes() {
        val shuffle = _state.value.shuffleEnabled
        val repeat = _state.value.repeatMode
        scope.launch {
            settingsRepository.savePlaybackModes(shuffle, repeat)
        }
    }

    fun release() {
        stopPositionTicker()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    private fun Song.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putLong("album_id", albumId)
            putLong("duration_ms", durationMs)
        }
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(albumArtUri)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    private fun MediaItem.toFallbackSong(): Song {
        val meta = mediaMetadata
        return Song(
            id = mediaId.toLongOrNull() ?: -1L,
            contentUri = localConfiguration?.uri ?: android.net.Uri.EMPTY,
            title = meta.title?.toString().orEmpty().ifBlank { "Untitled" },
            artist = meta.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
            album = meta.albumTitle?.toString().orEmpty().ifBlank { "Unknown Album" },
            albumId = meta.extras?.getLong("album_id") ?: 0L,
            albumArtUri = meta.artworkUri,
            durationMs = meta.extras?.getLong("duration_ms") ?: 0L,
            displayName = "",
            relativePath = "",
            dateAddedSec = 0L
        )
    }
}
