package com.example.lyrics

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.db.LinkedLyricsEntity
import com.example.data.db.PlaylistDao
import com.example.data.model.LyricsDocument
import com.example.data.model.LyricsSource
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LyricsRepository(
    private val context: Context,
    private val playlistDao: PlaylistDao,
    private val embeddedLyricsReader: EmbeddedLyricsReader
) {

    suspend fun loadLyricsForSong(song: Song): LyricsDocument = withContext(Dispatchers.IO) {
        // 1. Check user-linked manual .lrc URI first
        val linked = playlistDao.getLinkedLyrics(song.id)
        if (linked != null) {
            val manualText = readTextFromUri(Uri.parse(linked.lrcUri))
            if (!manualText.isNullOrBlank()) {
                val parsed = LrcParser.parse(
                    rawText = manualText,
                    source = LyricsSource.EXTERNAL_LRC,
                    manualLrcUri = linked.lrcUri
                )
                if (!parsed.isEmpty) return@withContext parsed
            }
        }

        // 2. Auto-match external .lrc file via MediaStore.Files
        val autoLrcText = findAutoMatchedExternalLrc(song)
        if (!autoLrcText.isNullOrBlank()) {
            val parsed = LrcParser.parse(
                rawText = autoLrcText,
                source = LyricsSource.EXTERNAL_LRC
            )
            if (!parsed.isEmpty) return@withContext parsed
        }

        // 3. Fallback to embedded lyrics inside the audio file
        val embeddedText = embeddedLyricsReader.extractLyrics(song.contentUri)
        if (!embeddedText.isNullOrBlank()) {
            val parsed = LrcParser.parse(
                rawText = embeddedText,
                source = LyricsSource.EMBEDDED
            )
            if (!parsed.isEmpty) return@withContext parsed
        }

        // 4. Not found
        LyricsDocument(source = LyricsSource.NONE)
    }

    suspend fun linkManualLrc(songId: Long, uri: Uri): LyricsDocument? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val text = readTextFromUri(uri) ?: return@withContext null
        val parsed = LrcParser.parse(
            rawText = text,
            source = LyricsSource.EXTERNAL_LRC,
            manualLrcUri = uri.toString()
        )
        if (parsed.isEmpty) return@withContext null

        val fileName = resolveFileName(uri) ?: "lyrics.lrc"
        playlistDao.upsertLinkedLyrics(
            LinkedLyricsEntity(
                songId = songId,
                lrcUri = uri.toString(),
                fileName = fileName
            )
        )
        parsed
    }

    suspend fun unlinkManualLrc(songId: Long) = withContext(Dispatchers.IO) {
        playlistDao.deleteLinkedLyrics(songId)
    }

    private fun findAutoMatchedExternalLrc(song: Song): String? {
        val baseAudioName = song.displayName.substringBeforeLast('.').trim()
        val normalizedBase = normalizeName(baseAudioName)
        val normalizedTitle = normalizeName(song.title)
        val normalizedArtistTitle = normalizeName("${song.artist} - ${song.title}")
        val normalizedTitleArtist = normalizeName("${song.title} - ${song.artist}")

        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.RELATIVE_PATH
        )
        val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%.lrc")

        var bestUri: Uri? = null
        var bestScore = 0

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.RELATIVE_PATH)

                while (cursor.moveToNext()) {
                    val fileName = cursor.getString(nameCol).orEmpty()
                    val stem = normalizeName(fileName.substringBeforeLast('.'))
                    val relPath = cursor.getString(pathCol).orEmpty()
                    val sameFolder = song.relativePath.isNotEmpty() && relPath == song.relativePath

                    val score = when {
                        sameFolder && stem == normalizedBase && normalizedBase.isNotEmpty() -> 100
                        stem == normalizedBase && normalizedBase.isNotEmpty() -> 80
                        sameFolder && stem == normalizedArtistTitle -> 75
                        stem == normalizedArtistTitle || stem == normalizedTitleArtist -> 65
                        sameFolder && stem == normalizedTitle && normalizedTitle.isNotEmpty() -> 55
                        stem == normalizedTitle && normalizedTitle.length >= 4 -> 40
                        else -> 0
                    }

                    if (score > bestScore) {
                        bestScore = score
                        bestUri = ContentUris.withAppendedId(collection, cursor.getLong(idCol))
                    }
                }
            }
        }

        return bestUri?.let { readTextFromUri(it) }
    }

    private fun normalizeName(raw: String): String {
        return raw.lowercase()
            .replace(Regex("""[^\p{L}\p{N}]"""), "")
    }

    private fun readTextFromUri(uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        }
    }.getOrNull()

    private fun resolveFileName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
}
