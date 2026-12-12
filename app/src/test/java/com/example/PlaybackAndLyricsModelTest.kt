package com.example

import com.example.data.model.LyricLine
import com.example.data.model.LyricsDocument
import com.example.data.model.LyricsSource
import com.example.data.model.RepeatModeOption
import com.example.player.PlaybackState
import com.example.ui.components.formatTimeMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAndLyricsModelTest {

    @Test
    fun `formatTimeMs formats minutes and zero-padded seconds`() {
        assertEquals("0:00", formatTimeMs(0L))
        assertEquals("1:03", formatTimeMs(63_400L))
        assertEquals("2:52", formatTimeMs(172_000L))
    }

    @Test
    fun `LyricsDocument static plain text preserves bilingual and primary lines`() {
        val doc = LyricsDocument(
            lines = listOf(
                LyricLine(1000L, "Hello world", "Halo dunia"),
                LyricLine(2000L, "Second line", null)
            ),
            source = LyricsSource.EXTERNAL_LRC,
            hasTimestamps = true
        )
        assertEquals(listOf("Hello world", "Halo dunia", "Second line"), doc.toStaticPlainText())
    }

    @Test
    fun `PlaybackState defaults are safe offline and idle`() {
        val state = PlaybackState()
        assertFalse(state.isPlaying)
        assertEquals(0L, state.positionMs)
        assertEquals(RepeatModeOption.OFF, state.repeatMode)
        assertTrue(state.queue.isEmpty())
    }
}
