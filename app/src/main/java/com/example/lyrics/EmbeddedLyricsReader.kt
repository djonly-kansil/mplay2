package com.example.lyrics

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin offline embedded lyrics extractor supporting:
 * - ID3v2 (v2.2 / v2.3 / v2.4) USLT and SYLT frames (MP3 / WAV / AIFF)
 * - FLAC Vorbis Comments (LYRICS, UNSYNCEDLYRICS, SYNCEDLYRICS)
 * - OGG / Opus Vorbis Comments
 * - MP4 / M4A iTunes ©lyr atom
 */
class EmbeddedLyricsReader(private val context: Context) {

    suspend fun extractLyrics(audioUri: Uri): String? = withContext(Dispatchers.IO) {
        val fromTagLib = runCatching {
            context.contentResolver.openFileDescriptor(audioUri, "r")?.use { pfd ->
                val map = com.kyant.taglib.TagLib.getMetadata(pfd.dup().detachFd(), false)?.propertyMap
                if (map != null) {
                    val preferredKeys = listOf("LYRICS", "SYNCEDLYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS", "LYRIC")
                    preferredKeys.firstNotNullOfOrNull { key ->
                        map.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
                            ?.value?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                    }
                } else null
            }
        }.getOrNull()
        if (!fromTagLib.isNullOrBlank()) {
            return@withContext fromTagLib
        }

        val headerBytes = readBoundedHeader(audioUri)
        if (headerBytes != null && headerBytes.size >= 12) {
            val fromTags = parseContainerBytes(headerBytes)
            if (!fromTags.isNullOrBlank()) {
                return@withContext fromTags.trim()
            }
        }

        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, audioUri)
                null
            } finally {
                retriever.release()
            }
        }.getOrNull()
    }

    private fun readBoundedHeader(uri: Uri): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            readUpTo(stream, MAX_HEADER_READ_BYTES)
        }
    }.getOrNull()

    private fun readUpTo(stream: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(16 * 1024)
        val out = ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buffer.size, maxBytes - total)
            val read = stream.read(buffer, 0, toRead)
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    companion object {
        private const val MAX_HEADER_READ_BYTES = 2 * 1024 * 1024
        private val LYRIC_COMMENT_KEYS = setOf(
            "LYRICS",
            "UNSYNCEDLYRICS",
            "UNSYNCED LYRICS",
            "SYNCEDLYRICS",
            "LYRIC"
        )

        fun parseContainerBytes(bytes: ByteArray): String? {
            if (bytes.size < 10) return null
            return when {
                bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte() ->
                    parseId3v2(bytes)
                bytes[0] == 'f'.code.toByte() && bytes[1] == 'L'.code.toByte() &&
                    bytes[2] == 'a'.code.toByte() && bytes[3] == 'C'.code.toByte() ->
                    parseFlacVorbisComments(bytes)
                bytes[0] == 'O'.code.toByte() && bytes[1] == 'g'.code.toByte() &&
                    bytes[2] == 'g'.code.toByte() && bytes[3] == 'S'.code.toByte() ->
                    parseOggVorbisComments(bytes)
                bytes.size >= 8 && bytes[4] == 'f'.code.toByte() && bytes[5] == 't'.code.toByte() &&
                    bytes[6] == 'y'.code.toByte() && bytes[7] == 'p'.code.toByte() ->
                    parseMp4LyricsAtom(bytes)
                else -> null
            }
        }

        private fun parseId3v2(bytes: ByteArray): String? {
            if (bytes.size < 10) return null
            val majorVersion = bytes[3].toInt() and 0xFF
            val flags = bytes[5].toInt() and 0xFF
            val tagSize = readSynchsafeInt(bytes, 6)
            val tagEnd = minOf(bytes.size, 10 + tagSize)
            var offset = 10

            if ((flags and 0x40) != 0 && offset + 4 <= tagEnd) {
                val extSize = if (majorVersion >= 4) readSynchsafeInt(bytes, offset) else readInt32BE(bytes, offset)
                offset += extSize.coerceAtLeast(0)
                if (majorVersion == 3) offset += 4
            }

            var unsyncedFallback: String? = null
            while (offset + 10 <= tagEnd) {
                if (majorVersion == 2) {
                    if (offset + 6 > tagEnd) break
                    val frameId = String(bytes, offset, 3, StandardCharsets.US_ASCII)
                    val frameSize = ((bytes[offset + 3].toInt() and 0xFF) shl 16) or
                        ((bytes[offset + 4].toInt() and 0xFF) shl 8) or
                        (bytes[offset + 5].toInt() and 0xFF)
                    offset += 6
                    if (frameSize <= 0 || offset + frameSize > tagEnd) break
                    if (frameId == "ULT") {
                        parseUsltPayload(bytes, offset, frameSize)?.let { return it }
                    }
                    offset += frameSize
                } else {
                    val frameId = String(bytes, offset, 4, StandardCharsets.US_ASCII)
                    if (frameId.all { it == '\u0000' }) break
                    val frameSize = if (majorVersion >= 4) {
                        readSynchsafeInt(bytes, offset + 4)
                    } else {
                        readInt32BE(bytes, offset + 4)
                    }
                    offset += 10
                    if (frameSize <= 0 || offset + frameSize > tagEnd) break

                    when (frameId) {
                        "SYLT" -> parseSyltPayload(bytes, offset, frameSize)?.let { return it }
                        "USLT" -> {
                            if (unsyncedFallback == null) {
                                unsyncedFallback = parseUsltPayload(bytes, offset, frameSize)
                            }
                        }
                    }
                    offset += frameSize
                }
            }
            return unsyncedFallback
        }

        private fun parseUsltPayload(bytes: ByteArray, start: Int, size: Int): String? {
            if (size < 5) return null
            val encoding = bytes[start].toInt() and 0xFF
            val contentStart = start + 4
            val contentEnd = start + size
            if (contentStart >= contentEnd) return null

            val charset = id3Charset(encoding)
            val afterDescriptor = skipNullTerminated(bytes, contentStart, contentEnd, isDoubleByte(encoding))
            if (afterDescriptor >= contentEnd) return null
            val text = decodeId3Text(bytes, afterDescriptor, contentEnd - afterDescriptor, encoding, charset)
            return text.trim().takeIf { it.isNotEmpty() }
        }

        private fun parseSyltPayload(bytes: ByteArray, start: Int, size: Int): String? {
            if (size < 7) return null
            val encoding = bytes[start].toInt() and 0xFF
            val timeFormat = bytes[start + 4].toInt() and 0xFF
            if (timeFormat != 2) return null

            val contentEnd = start + size
            val doubleByte = isDoubleByte(encoding)
            var pos = skipNullTerminated(bytes, start + 6, contentEnd, doubleByte)
            val charset = id3Charset(encoding)
            val sb = StringBuilder()

            while (pos < contentEnd) {
                val textStart = pos
                val textEnd = findNullTerminator(bytes, textStart, contentEnd, doubleByte)
                val line = decodeId3Text(bytes, textStart, textEnd - textStart, encoding, charset)
                    .replace("\r", "")
                    .replace("\n", " ")
                    .trim()
                pos = textEnd + if (doubleByte) 2 else 1
                if (pos + 4 > contentEnd) break
                val timestampMs = readInt32BE(bytes, pos).toLong() and 0xFFFFFFFFL
                pos += 4
                if (line.isNotEmpty()) {
                    val mins = timestampMs / 60_000L
                    val secs = (timestampMs % 60_000L) / 1000L
                    val cs = (timestampMs % 1000L) / 10L
                    sb.append(String.format("[%02d:%02d.%02d]%s\n", mins, secs, cs, line))
                }
            }
            return sb.toString().trim().takeIf { it.isNotEmpty() }
        }

        private fun parseFlacVorbisComments(bytes: ByteArray): String? {
            var offset = 4
            while (offset + 4 <= bytes.size) {
                val headerByte = bytes[offset].toInt() and 0xFF
                val isLast = (headerByte and 0x80) != 0
                val blockType = headerByte and 0x7F
                val blockLen = ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
                    ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                    (bytes[offset + 3].toInt() and 0xFF)
                offset += 4
                if (blockLen < 0 || offset + blockLen > bytes.size) break
                if (blockType == 4) {
                    parseVorbisCommentBlock(bytes, offset, offset + blockLen)?.let { return it }
                }
                offset += blockLen
                if (isLast) break
            }
            return null
        }

        private fun parseOggVorbisComments(bytes: ByteArray): String? {
            val vorbisMarker = byteArrayOf(0x03, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
            val opusMarker = "OpusTags".toByteArray(StandardCharsets.US_ASCII)

            val vorbisIdx = indexOfSequence(bytes, vorbisMarker)
            if (vorbisIdx >= 0) {
                return parseVorbisCommentBlock(bytes, vorbisIdx + vorbisMarker.size, bytes.size)
            }
            val opusIdx = indexOfSequence(bytes, opusMarker)
            if (opusIdx >= 0) {
                return parseVorbisCommentBlock(bytes, opusIdx + opusMarker.size, bytes.size)
            }
            return null
        }

        private fun parseVorbisCommentBlock(bytes: ByteArray, start: Int, end: Int): String? {
            if (start + 8 > end) return null
            var offset = start
            val vendorLen = readInt32LE(bytes, offset)
            offset += 4
            if (vendorLen < 0 || offset + vendorLen + 4 > end) return null
            offset += vendorLen

            val commentCount = readInt32LE(bytes, offset)
            offset += 4
            if (commentCount <= 0 || commentCount > 2048) return null

            var fallback: String? = null
            for (i in 0 until commentCount) {
                if (offset + 4 > end) break
                val len = readInt32LE(bytes, offset)
                offset += 4
                if (len < 0 || offset + len > end) break
                val entry = String(bytes, offset, len, StandardCharsets.UTF_8)
                offset += len
                val eqIdx = entry.indexOf('=')
                if (eqIdx > 0) {
                    val key = entry.substring(0, eqIdx).uppercase()
                    val value = entry.substring(eqIdx + 1).trim()
                    if (key in LYRIC_COMMENT_KEYS && value.isNotEmpty()) {
                        if (key == "SYNCEDLYRICS" || key == "LYRICS") return value
                        if (fallback == null) fallback = value
                    }
                }
            }
            return fallback
        }

        private fun parseMp4LyricsAtom(bytes: ByteArray): String? {
            val lyrMarker = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
            val lyrIdx = indexOfSequence(bytes, lyrMarker)
            if (lyrIdx < 4 || lyrIdx + 8 > bytes.size) return null
            val atomSize = readInt32BE(bytes, lyrIdx - 4)
            val atomEnd = minOf(bytes.size, (lyrIdx - 4) + atomSize)

            var pos = lyrIdx + 4
            while (pos + 16 <= atomEnd) {
                val childSize = readInt32BE(bytes, pos)
                val childType = String(bytes, pos + 4, 4, StandardCharsets.US_ASCII)
                if (childSize < 16 || pos + childSize > atomEnd) break
                if (childType == "data") {
                    val payloadStart = pos + 16
                    val payloadLen = childSize - 16
                    if (payloadLen > 0) {
                        return String(bytes, payloadStart, payloadLen, StandardCharsets.UTF_8).trim()
                            .takeIf { it.isNotEmpty() }
                    }
                }
                pos += childSize
            }
            return null
        }

        private fun indexOfSequence(haystack: ByteArray, needle: ByteArray): Int {
            if (needle.isEmpty() || haystack.size < needle.size) return -1
            outer@ for (i in 0..(haystack.size - needle.size)) {
                for (j in needle.indices) {
                    if (haystack[i + j] != needle[j]) continue@outer
                }
                return i
            }
            return -1
        }

        private fun id3Charset(encoding: Int): Charset = when (encoding) {
            1 -> StandardCharsets.UTF_16
            2 -> StandardCharsets.UTF_16BE
            3 -> StandardCharsets.UTF_8
            else -> StandardCharsets.ISO_8859_1
        }

        private fun isDoubleByte(encoding: Int): Boolean = encoding == 1 || encoding == 2

        private fun findNullTerminator(bytes: ByteArray, start: Int, end: Int, doubleByte: Boolean): Int {
            var i = start
            if (doubleByte) {
                while (i + 1 < end) {
                    if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte()) return i
                    i += 2
                }
                return end
            } else {
                while (i < end) {
                    if (bytes[i] == 0.toByte()) return i
                    i++
                }
                return end
            }
        }

        private fun skipNullTerminated(bytes: ByteArray, start: Int, end: Int, doubleByte: Boolean): Int {
            val term = findNullTerminator(bytes, start, end, doubleByte)
            return if (term >= end) end else term + if (doubleByte) 2 else 1
        }

        private fun decodeId3Text(
            bytes: ByteArray,
            start: Int,
            len: Int,
            encoding: Int,
            charset: Charset
        ): String {
            if (len <= 0) return ""
            return if (encoding == 1 && len >= 2) {
                String(bytes, start, len, StandardCharsets.UTF_16)
            } else {
                String(bytes, start, len, charset)
            }
        }

        private fun readSynchsafeInt(bytes: ByteArray, offset: Int): Int {
            return ((bytes[offset].toInt() and 0x7F) shl 21) or
                ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
                ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
                (bytes[offset + 3].toInt() and 0x7F)
        }

        private fun readInt32BE(bytes: ByteArray, offset: Int): Int {
            return ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int
        }

        private fun readInt32LE(bytes: ByteArray, offset: Int): Int {
            return ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int
        }
    }
}
