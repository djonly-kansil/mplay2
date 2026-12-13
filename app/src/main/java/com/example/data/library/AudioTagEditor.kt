package com.example.data.library

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.provider.MediaStore
import com.example.data.model.AudioMetadataEdit
import com.example.data.model.Song
import com.example.lyrics.EmbeddedLyricsReader
import com.kyant.taglib.TagLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

data class EditableSongTags(
    val title: String,
    val artist: String,
    val album: String,
    val trackNumber: String,
    val year: String,
    val lyrics: String
)

sealed interface TagWriteOutcome {
    data object Success : TagWriteOutcome
    data class NeedsWritePermission(val intentSender: IntentSender) : TagWriteOutcome
    data class Error(val message: String) : TagWriteOutcome
}

class AudioTagEditor(
    private val context: Context,
    private val embeddedLyricsReader: EmbeddedLyricsReader
) {

    suspend fun readTags(song: Song): EditableSongTags = withContext(Dispatchers.IO) {
        val map = runCatching {
            context.contentResolver.openFileDescriptor(song.contentUri, "r")?.use { pfd ->
                TagLib.getMetadata(pfd.dup().detachFd(), false)?.propertyMap
            }
        }.getOrNull()

        fun firstValue(vararg keys: String): String? {
            if (map == null) return null
            return keys.firstNotNullOfOrNull { key ->
                map.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
                    ?.value?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            }
        }

        val fallbackLyrics = embeddedLyricsReader.extractLyrics(song.contentUri).orEmpty()

        EditableSongTags(
            title = firstValue("TITLE") ?: song.title,
            artist = firstValue("ARTIST") ?: song.artist,
            album = firstValue("ALBUM") ?: song.album,
            trackNumber = firstValue("TRACKNUMBER", "TRACK")
                ?.substringBefore('/')
                ?: song.trackNumber.takeIf { it > 0 }?.toString().orEmpty(),
            year = firstValue("DATE", "YEAR")
                ?.take(4)
                ?: song.year.takeIf { it > 0 }?.toString().orEmpty(),
            lyrics = firstValue("LYRICS", "SYNCEDLYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS", "LYRIC")
                ?: fallbackLyrics
        )
    }

    suspend fun writeMetadata(song: Song, edit: AudioMetadataEdit): TagWriteOutcome =
        withContext(Dispatchers.IO) {
            writeTagMap(song) { propertyMap ->
                val cleanTitle = edit.title.trim()
                val cleanArtist = edit.artist.trim()
                val cleanAlbum = edit.album.trim()
                val cleanTrack = edit.trackNumber.trim()
                val cleanYear = edit.year.trim()

                if (cleanTitle.isNotEmpty()) {
                    setPropertyCaseInsensitive(propertyMap, "TITLE", cleanTitle)
                }
                if (cleanArtist.isNotEmpty()) {
                    setPropertyCaseInsensitive(propertyMap, "ARTIST", cleanArtist)
                }
                if (cleanAlbum.isNotEmpty()) {
                    setPropertyCaseInsensitive(propertyMap, "ALBUM", cleanAlbum)
                }
                if (cleanTrack.isNotEmpty()) {
                    setPropertyCaseInsensitive(propertyMap, "TRACKNUMBER", cleanTrack)
                } else {
                    removePropertiesCaseInsensitive(propertyMap, "TRACKNUMBER", "TRACK")
                }
                if (cleanYear.isNotEmpty()) {
                    setPropertyCaseInsensitive(propertyMap, "DATE", cleanYear)
                } else {
                    removePropertiesCaseInsensitive(propertyMap, "DATE", "YEAR")
                }
            }.also { outcome ->
                if (outcome is TagWriteOutcome.Success) {
                    syncMediaStoreColumns(song, edit)
                    rescanFilePath(song.filePath)
                }
            }
        }

    suspend fun writeLyrics(song: Song, lyricsText: String): TagWriteOutcome =
        withContext(Dispatchers.IO) {
            val cleaned = lyricsText.trimEnd()
            writeTagMap(song) { propertyMap ->
                removePropertiesCaseInsensitive(
                    propertyMap,
                    "UNSYNCEDLYRICS",
                    "UNSYNCED LYRICS",
                    "SYNCEDLYRICS",
                    "LYRIC"
                )
                if (cleaned.isNotBlank()) {
                    setPropertyCaseInsensitive(propertyMap, "LYRICS", cleaned)
                } else {
                    removePropertiesCaseInsensitive(propertyMap, "LYRICS")
                }
            }.also { outcome ->
                if (outcome is TagWriteOutcome.Success) {
                    rescanFilePath(song.filePath)
                }
            }
        }

    private fun writeTagMap(
        song: Song,
        mutate: (HashMap<String, Array<String>>) -> Unit
    ): TagWriteOutcome {
        return try {
            val pfd = context.contentResolver.openFileDescriptor(song.contentUri, "rw")
                ?: return requestWritePermissionOutcome(song)
                    ?: TagWriteOutcome.Error("Cannot open audio file for editing")

            pfd.use { descriptor ->
                val existing = TagLib.getMetadata(descriptor.dup().detachFd(), false)
                    ?.propertyMap
                    ?.let { HashMap(it) }
                    ?: HashMap()

                mutate(existing)

                val saved = TagLib.savePropertyMap(descriptor.dup().detachFd(), existing)
                if (saved) {
                    TagWriteOutcome.Success
                } else {
                    TagWriteOutcome.Error("Failed to save tags into audio file")
                }
            }
        } catch (recoverable: RecoverableSecurityException) {
            TagWriteOutcome.NeedsWritePermission(recoverable.userAction.actionIntent.intentSender)
        } catch (sec: SecurityException) {
            requestWritePermissionOutcome(song)
                ?: TagWriteOutcome.Error(sec.message ?: "Write permission required")
        } catch (t: Throwable) {
            TagWriteOutcome.Error(t.message ?: "Error writing audio tags")
        }
    }

    suspend fun requestDeleteSong(song: Song): TagWriteOutcome = withContext(Dispatchers.IO) {
        runCatching {
            val pendingIntent = MediaStore.createDeleteRequest(
                context.contentResolver,
                listOf(song.contentUri)
            )
            TagWriteOutcome.NeedsWritePermission(pendingIntent.intentSender)
        }.getOrElse { err ->
            TagWriteOutcome.Error(err.message ?: "Failed to create system delete request")
        }
    }

    private fun requestWritePermissionOutcome(song: Song): TagWriteOutcome.NeedsWritePermission? {
        return runCatching {
            val pendingIntent = MediaStore.createWriteRequest(
                context.contentResolver,
                listOf(song.contentUri)
            )
            TagWriteOutcome.NeedsWritePermission(pendingIntent.intentSender)
        }.getOrNull()
    }

    private fun setPropertyCaseInsensitive(
        map: HashMap<String, Array<String>>,
        canonicalKey: String,
        value: String
    ) {
        val keysToRemove = map.keys.filter { it.equals(canonicalKey, ignoreCase = true) && it != canonicalKey }
        keysToRemove.forEach { map.remove(it) }
        map[canonicalKey] = arrayOf(value)
    }

    private fun removePropertiesCaseInsensitive(
        map: HashMap<String, Array<String>>,
        vararg keys: String
    ) {
        val toRemove = map.keys.filter { existing ->
            keys.any { target -> existing.equals(target, ignoreCase = true) }
        }
        toRemove.forEach { map.remove(it) }
    }

    private fun syncMediaStoreColumns(song: Song, edit: AudioMetadataEdit) {
        runCatching {
            val values = ContentValues().apply {
                edit.title.trim().takeIf { it.isNotEmpty() }?.let {
                    put(MediaStore.Audio.Media.TITLE, it)
                }
                edit.artist.trim().takeIf { it.isNotEmpty() }?.let {
                    put(MediaStore.Audio.Media.ARTIST, it)
                }
                edit.album.trim().takeIf { it.isNotEmpty() }?.let {
                    put(MediaStore.Audio.Media.ALBUM, it)
                }
                edit.trackNumber.trim().toIntOrNull()?.let {
                    put(MediaStore.Audio.Media.TRACK, it)
                }
                edit.year.trim().toIntOrNull()?.let {
                    put(MediaStore.Audio.Media.YEAR, it)
                }
            }
            if (values.size() > 0) {
                context.contentResolver.update(song.contentUri, values, null, null)
            }
        }
    }

    private suspend fun rescanFilePath(filePath: String) {
        if (filePath.isBlank()) return
        runCatching {
            suspendCancellableCoroutine { cont ->
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(filePath),
                    null
                ) { _, _ ->
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
    }
}
