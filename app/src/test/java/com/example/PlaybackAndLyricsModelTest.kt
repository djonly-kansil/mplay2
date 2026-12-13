package com.example

import com.example.data.model.EqBandMode
import com.example.data.model.EqualizerSettings
import com.example.data.model.LyricLine
import com.example.data.model.LyricsDocument
import com.example.data.model.LyricsSource
import com.example.data.model.RepeatModeOption
import com.example.data.prefs.SettingsRepository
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

    @Test
    fun `EqualizerSettings keeps 3 10 and 31 band presets isolated and clamps dB`() {
        val eq = EqualizerSettings(
            isEnabled = true,
            activeMode = EqBandMode.BANDS_31,
            bands3 = listOf(4f, 0f, -2f),
            bands10 = List(10) { idx -> (idx - 5).toFloat() },
            bands31 = List(31) { 1.5f }
        )

        assertEquals(listOf(4f, 0f, -2f), eq.bandsFor(EqBandMode.BANDS_3))
        assertEquals(10, eq.bandsFor(EqBandMode.BANDS_10).size)
        assertEquals(31, eq.activeBands.size)

        val serialized = SettingsRepository.serializeBandLevels(listOf(25f, -30f, 3.5f))
        val parsed = SettingsRepository.parseBandLevels(serialized, 3)
        assertEquals(listOf(15f, -15f, 3.5f), parsed)
        assertEquals("1k", EqualizerSettings.formatFrequency(1000f))
        assertEquals("31.5", EqualizerSettings.formatFrequency(31.5f))
    }
}
