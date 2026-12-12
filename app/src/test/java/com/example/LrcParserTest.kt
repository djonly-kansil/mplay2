package com.example

import com.example.data.model.LyricsMode
import com.example.data.model.LyricsSource
import com.example.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses standard timestamps metadata and unicode Indonesian lyrics`() {
        val lrc = """
            [ti:Langit Senja]
            [ar:Nadia]
            [00:05.50]Mentari mulai tenggelam di ufuk barat
            [00:12.00]Angin berhembus lembut menyapa hati
        """.trimIndent()

        val doc = LrcParser.parse(lrc, LyricsSource.EXTERNAL_LRC)
        assertEquals("Langit Senja", doc.title)
        assertEquals("Nadia", doc.artist)
        assertTrue(doc.hasTimestamps)
        assertEquals(2, doc.lines.size)
        assertEquals(5500L, doc.lines[0].timestampMs)
        assertEquals("Mentari mulai tenggelam di ufuk barat", doc.lines[0].primaryText)
        assertEquals(12000L, doc.lines[1].timestampMs)
    }

    @Test
    fun `expands multiple timestamps on a single line in chronological order`() {
        val lrc = """
            [00:10.00][01:05.25]Reff: Kita melangkah bersama
            [00:30.00]Bait kedua
        """.trimIndent()

        val doc = LrcParser.parse(lrc)
        assertEquals(3, doc.lines.size)
        assertEquals(10_000L, doc.lines[0].timestampMs)
        assertEquals("Reff: Kita melangkah bersama", doc.lines[0].primaryText)
        assertEquals(30_000L, doc.lines[1].timestampMs)
        assertEquals("Bait kedua", doc.lines[1].primaryText)
        assertEquals(65_250L, doc.lines[2].timestampMs)
        assertEquals("Reff: Kita melangkah bersama", doc.lines[2].primaryText)
    }

    @Test
    fun `applies positive and negative offset when finding active line`() {
        val lrc = """
            [offset:500]
            [00:10.00]Line one
            [00:20.00]Line two
        """.trimIndent()

        val doc = LrcParser.parse(lrc)
        assertEquals(500L, doc.offsetMs)
        // Effective timestamp of Line one is 10000 - 500 = 9500ms
        assertEquals(9500L, doc.effectiveTimestampMs(0))
        assertEquals(-1, LrcParser.findActiveLineIndex(doc, 9400L))
        assertEquals(0, LrcParser.findActiveLineIndex(doc, 9500L))
        assertEquals(1, LrcParser.findActiveLineIndex(doc, 19500L))
    }

    @Test
    fun `merges bilingual dual-line timestamps and inline separator`() {
        val lrc = """
            [00:12.00]And rally for the rights of everybody in humanity
            [00:12.00]Na kukusanyika kwa ajili ya haki za kila mtu
            [00:18.00]Black, blue, white, green // Nyeusi, bluu, nyeupe, kijani
        """.trimIndent()

        val doc = LrcParser.parse(lrc)
        assertEquals(2, doc.lines.size)
        assertEquals("And rally for the rights of everybody in humanity", doc.lines[0].primaryText)
        assertEquals("Na kukusanyika kwa ajili ya haki za kila mtu", doc.lines[0].secondaryText)
        assertEquals("Black, blue, white, green", doc.lines[1].primaryText)
        assertEquals("Nyeusi, bluu, nyeupe, kijani", doc.lines[1].secondaryText)
        assertEquals("DUAL", doc.languageHint)
    }

    @Test
    fun `parses plain static lyrics without timestamps`() {
        val plain = """
            Baris pertama tanpa waktu
            Baris kedua tetap tampil rapi
        """.trimIndent()

        val doc = LrcParser.parse(plain, LyricsSource.EMBEDDED)
        assertFalse(doc.hasTimestamps)
        assertEquals(LyricsSource.EMBEDDED, doc.source)
        assertEquals(2, doc.lines.size)
        assertNull(doc.lines[0].timestampMs)
        assertEquals(-1, LrcParser.findActiveLineIndex(doc, 5000L))
    }

    @Test
    fun `handles empty and malformed lyrics safely without crashing`() {
        val emptyDoc = LrcParser.parse("   \n  ")
        assertTrue(emptyDoc.isEmpty)
        assertEquals(LyricsSource.NONE, emptyDoc.source)

        val malformed = """
            [99:99.xx]Ignored invalid seconds
            [broken_tag]
            [00:04.10]Valid lyric survives
        """.trimIndent()
        val parsed = LrcParser.parse(malformed)
        assertTrue(parsed.hasTimestamps)
        assertEquals(1, parsed.lines.size)
        assertEquals("Valid lyric survives", parsed.lines[0].primaryText)
    }
}
