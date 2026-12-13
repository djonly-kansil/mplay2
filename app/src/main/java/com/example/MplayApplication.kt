package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.db.MplayDatabase
import com.example.data.library.AudioTagEditor
import com.example.data.library.MediaStoreScanner
import com.example.data.library.MusicLibraryRepository
import com.example.data.prefs.SettingsRepository
import com.example.lyrics.EmbeddedLyricsReader
import com.example.lyrics.LyricsRepository
import com.example.player.PlaybackController
import com.example.player.SystemVolumeController

class MplayApplication : Application(), ImageLoaderFactory {

    lateinit var database: MplayDatabase
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var musicLibraryRepository: MusicLibraryRepository
        private set

    lateinit var lyricsRepository: LyricsRepository
        private set

    lateinit var audioTagEditor: AudioTagEditor
        private set

    lateinit var playbackController: PlaybackController
        private set

    lateinit var systemVolumeController: SystemVolumeController
        private set

    override fun onCreate() {
        super.onCreate()
        database = MplayDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        musicLibraryRepository = MusicLibraryRepository(
            scanner = MediaStoreScanner(this),
            playlistDao = database.playlistDao()
        )
        val embeddedReader = EmbeddedLyricsReader(this)
        lyricsRepository = LyricsRepository(
            context = this,
            playlistDao = database.playlistDao(),
            embeddedLyricsReader = embeddedReader
        )
        audioTagEditor = AudioTagEditor(
            context = this,
            embeddedLyricsReader = embeddedReader
        )
        playbackController = PlaybackController(
            context = this,
            settingsRepository = settingsRepository
        )
        playbackController.initialize()
        systemVolumeController = SystemVolumeController(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(32L * 1024 * 1024)
                    .build()
            }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .build()
    }
}
