package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.LinkedLyricsEntity
import com.example.data.db.MplayDatabase
import com.example.data.db.PlaylistEntity
import com.example.data.model.RepeatModeOption
import com.example.data.model.Song
import com.example.player.PlaybackState
import com.example.player.WaveformGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MplayRobolectricTest {

    private lateinit var db: MplayDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MplayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches Mplay`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Mplay", context.getString(R.string.app_name))
    }

    @Test
    fun `playlist CRUD and favorites work reliably in Room`() = runTest {
        val dao = db.playlistDao()

        val playlistId = dao.insertPlaylist(PlaylistEntity(name = "Night Vibes"))
        assertTrue(playlistId > 0L)

        dao.addSongToPlaylist(playlistId, 101L)
        dao.addSongToPlaylist(playlistId, 202L)
        assertEquals(listOf(101L, 202L), dao.getSongIdsInPlaylist(playlistId))

        dao.renamePlaylist(playlistId, "Late Night")
        val summaries = dao.observePlaylists().first()
        assertEquals(1, summaries.size)
        assertEquals("Late Night", summaries[0].name)
        assertEquals(2, summaries[0].songCount)

        dao.removeSongFromPlaylist(playlistId, 101L)
        assertEquals(listOf(202L), dao.getSongIdsInPlaylist(playlistId))

        // Favorite toggle
        assertTrue(dao.toggleFavorite(202L))
        assertTrue(dao.isFavorite(202L))
        assertFalse(dao.toggleFavorite(202L))
        assertFalse(dao.isFavorite(202L))

        // Linked LRC persistence
        dao.upsertLinkedLyrics(LinkedLyricsEntity(202L, "content://lrc/202", "track.lrc"))
        assertNotNull(dao.getLinkedLyrics(202L))
        dao.deleteLinkedLyrics(202L)
        assertNull(dao.getLinkedLyrics(202L))

        dao.deletePlaylist(playlistId)
        assertTrue(dao.observePlaylists().first().isEmpty())
    }

    @Test
    fun `playback state and waveform generation produce deterministic bounded output`() {
        val song = Song(
            id = 42L,
            contentUri = Uri.parse("content://media/external/audio/media/42"),
            title = "Senja",
            artist = "Mplay Artist",
            album = "Offline",
            albumId = 7L,
            albumArtUri = null,
            durationMs = 180_000L,
            displayName = "senja.mp3",
            relativePath = "Music/",
            dateAddedSec = 1_700_000_000L
        )

        val bars = WaveformGenerator.generateForSong(song, barCount = 48)
        assertEquals(48, bars.size)
        assertTrue(bars.all { it in 0.14f..1.0f })

        val state = PlaybackState(
            currentSong = song,
            isPlaying = true,
            positionMs = 45_000L,
            durationMs = 180_000L,
            shuffleEnabled = true,
            repeatMode = RepeatModeOption.ALL,
            queue = listOf(song),
            currentIndex = 0,
            waveform = bars,
            isConnected = true
        )
        assertEquals("Senja", state.currentSong?.title)
        assertTrue(state.isPlaying)
        assertEquals(RepeatModeOption.ALL, state.repeatMode)
    }

    @Test
    fun `groupFolders groups songs by relativePath cleanly`() {
        val s1 = Song(
            id = 1L,
            contentUri = Uri.parse("content://media/external/audio/media/1"),
            title = "A",
            artist = "X",
            album = "Al",
            albumId = 1L,
            albumArtUri = null,
            durationMs = 120_000L,
            displayName = "a.mp3",
            relativePath = "Music/Indo/",
            dateAddedSec = 100L
        )
        val s2 = s1.copy(id = 2L, title = "B", relativePath = "Music/Indo/")
        val s3 = s1.copy(id = 3L, title = "C", relativePath = "Download/")

        val repo = com.example.data.library.MusicLibraryRepository(
            scanner = com.example.data.library.MediaStoreScanner(ApplicationProvider.getApplicationContext()),
            playlistDao = db.playlistDao()
        )
        val folders = repo.groupFolders(listOf(s1, s2, s3))
        assertEquals(2, folders.size)
        assertEquals("Download", folders[0].name)
        assertEquals(1, folders[0].songCount)
        assertEquals("Indo", folders[1].name)
        assertEquals(2, folders[1].songCount)
    }
}
