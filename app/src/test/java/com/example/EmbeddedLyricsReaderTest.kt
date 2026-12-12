package com.example

import com.example.lyrics.EmbeddedLyricsReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

class EmbeddedLyricsReaderTest {

    @Test
    fun `extracts ID3v2 USLT lyrics frame`() {
        val payload = ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("eng".toByteArray(StandardCharsets.US_ASCII))
            write(0) // empty content descriptor null terminator
            write("[00:05.00]Hello from ID3 USLT".toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()

        val frameHeader = ByteArrayOutputStream().apply {
            write("USLT".toByteArray(StandardCharsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(payload.size).array())
            write(byteArrayOf(0, 0))
            write(payload)
        }.toByteArray()

        val tagSize = frameHeader.size
        val synchsafe = byteArrayOf(
            ((tagSize shr 21) and 0x7F).toByte(),
            ((tagSize shr 14) and 0x7F).toByte(),
            ((tagSize shr 7) and 0x7F).toByte(),
            (tagSize and 0x7F).toByte()
        )

        val id3Bytes = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(StandardCharsets.US_ASCII))
            write(byteArrayOf(3, 0, 0))
            write(synchsafe)
            write(frameHeader)
        }.toByteArray()

        val extracted = EmbeddedLyricsReader.parseContainerBytes(id3Bytes)
        assertEquals("[00:05.00]Hello from ID3 USLT", extracted)
    }

    @Test
    fun `extracts FLAC Vorbis LYRICS comment`() {
        val commentEntry = "LYRICS=Line one\nLine two".toByteArray(StandardCharsets.UTF_8)
        val vendor = "Mplay".toByteArray(StandardCharsets.UTF_8)
        val vorbisPayload = ByteArrayOutputStream().apply {
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(vendor.size).array())
            write(vendor)
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(1).array())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(commentEntry.size).array())
            write(commentEntry)
        }.toByteArray()

        val blockLen = vorbisPayload.size
        val flacBytes = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(StandardCharsets.US_ASCII))
            write(0x84) // last block = true, type = 4 (VORBIS_COMMENT)
            write((blockLen shr 16) and 0xFF)
            write((blockLen shr 8) and 0xFF)
            write(blockLen and 0xFF)
            write(vorbisPayload)
        }.toByteArray()

        val extracted = EmbeddedLyricsReader.parseContainerBytes(flacBytes)
        assertEquals("Line one\nLine two", extracted)
    }

    @Test
    fun `returns null safely on truncated or unknown bytes`() {
        assertNull(EmbeddedLyricsReader.parseContainerBytes(byteArrayOf(1, 2, 3)))
        assertNull(EmbeddedLyricsReader.parseContainerBytes("ID3\u0003\u0000\u0000\u0000\u0000\u0000\u007F".toByteArray()))
    }
}
