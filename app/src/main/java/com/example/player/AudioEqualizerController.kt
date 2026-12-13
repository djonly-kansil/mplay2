package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.util.Log
import com.example.data.model.EqBandMode
import com.example.data.model.EqualizerSettings
import kotlin.math.abs

/**
 * Applies real-time 3-band, 10-band, or 31-band equalization to an ExoPlayer audioSessionId
 * using Android's DynamicsProcessing API (API 28+), with a graceful fallback to hardware
 * Equalizer if an OEM audio HAL rejects a high band count.
 */
class AudioEqualizerController {

    private var currentSessionId: Int = 0
    private var currentMode: EqBandMode? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var lastSettings: EqualizerSettings = EqualizerSettings()

    fun attachAudioSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == currentSessionId) return
        currentSessionId = sessionId
        releaseEffects()
        applySettings(lastSettings, forceRecreate = true)
    }

    fun applySettings(settings: EqualizerSettings, forceRecreate: Boolean = false) {
        val modeChanged = currentMode != settings.activeMode
        lastSettings = settings
        val sessionId = currentSessionId
        if (sessionId <= 0) return

        val needsRecreate = forceRecreate || modeChanged || (dynamicsProcessing == null && legacyEqualizer == null)
        if (needsRecreate) {
            releaseEffects()
            createEffectForMode(sessionId, settings.activeMode)
            createBassBoost(sessionId)
            currentMode = settings.activeMode
        }
        applySubwoofer(settings)

        val activeGains = settings.activeBands
        val activeFreqs = EqualizerSettings.frequenciesFor(settings.activeMode)

        val dp = dynamicsProcessing
        if (dp != null) {
            runCatching {
                val eqBandsCount = dp.getPreEqByChannelIndex(0).bandCount
                val eq = DynamicsProcessing.Eq(true, true, eqBandsCount)
                if (eqBandsCount == activeGains.size) {
                    for (i in 0 until eqBandsCount) {
                        eq.setBand(
                            i,
                            DynamicsProcessing.EqBand(
                                true,
                                activeFreqs[i],
                                activeGains[i].coerceIn(-15f, 15f)
                            )
                        )
                    }
                } else {
                    // Interpolated mapping when OEM HAL uses reduced band count
                    val fallbackFreqs = EqualizerSettings.frequenciesFor(EqBandMode.BANDS_10)
                    for (i in 0 until eqBandsCount) {
                        val targetFreq = fallbackFreqs.getOrElse(i) { 1000f }
                        val mappedGain = sampleGainAtFrequency(activeFreqs, activeGains, targetFreq)
                        eq.setBand(
                            i,
                            DynamicsProcessing.EqBand(true, targetFreq, mappedGain)
                        )
                    }
                }
                dp.setPreEqAllChannelsTo(eq)
                dp.enabled = settings.isEnabled
            }.onFailure { err ->
                Log.w(TAG, "Failed to update DynamicsProcessing: ${err.message}")
            }
            return
        }

        val eq = legacyEqualizer ?: return
        runCatching {
            val numBands = eq.numberOfBands.toInt()
            val levelRange = eq.bandLevelRange
            val minMb = levelRange[0].toInt()
            val maxMb = levelRange[1].toInt()
            for (band in 0 until numBands) {
                val centerHz = (eq.getCenterFreq(band.toShort()) / 1000f).coerceAtLeast(20f)
                val gainDb = sampleGainAtFrequency(activeFreqs, activeGains, centerHz)
                val millibels = (gainDb * 100f).toInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(band.toShort(), millibels)
            }
            eq.enabled = settings.isEnabled
        }.onFailure { err ->
            Log.w(TAG, "Failed to update legacy Equalizer: ${err.message}")
        }
    }

    private fun createEffectForMode(sessionId: Int, mode: EqBandMode) {
        val createdDp = runCatching {
            buildDynamicsProcessing(sessionId, mode.bandCount)
        }.getOrElse { primaryError ->
            Log.w(TAG, "DynamicsProcessing(${mode.bandCount}) unavailable: ${primaryError.message}")
            if (mode == EqBandMode.BANDS_31) {
                runCatching { buildDynamicsProcessing(sessionId, 10) }.getOrNull()
            } else {
                null
            }
        }

        if (createdDp != null) {
            dynamicsProcessing = createdDp
            return
        }

        legacyEqualizer = runCatching {
            Equalizer(0, sessionId)
        }.onFailure { err ->
            Log.w(TAG, "Legacy Equalizer fallback unavailable: ${err.message}")
        }.getOrNull()
    }

    private fun createBassBoost(sessionId: Int) {
        bassBoost = runCatching {
            BassBoost(0, sessionId)
        }.onFailure { err ->
            Log.w(TAG, "BassBoost unavailable: ${err.message}")
        }.getOrNull()
    }

    private fun applySubwoofer(settings: EqualizerSettings) {
        val boost = bassBoost ?: return
        runCatching {
            val strength = (settings.subwooferLevel.coerceIn(0f, 1f) * 1000f).toInt().coerceIn(0, 1000)
            if (boost.strengthSupported) {
                boost.setStrength(strength.toShort())
            }
            boost.enabled = settings.isEnabled && strength > 0
        }.onFailure { err ->
            Log.w(TAG, "Failed to update BassBoost: ${err.message}")
        }
    }

    private fun buildDynamicsProcessing(sessionId: Int, bandCount: Int): DynamicsProcessing {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            1,
            true,
            bandCount,
            false,
            0,
            false,
            0,
            true
        ).apply {
            setLimiterAllChannelsTo(
                DynamicsProcessing.Limiter(
                    true,
                    true,
                    0,
                    1f,
                    60f,
                    10f,
                    -0.5f,
                    0f
                )
            )
        }.build()
        return DynamicsProcessing(0, sessionId, config)
    }

    private fun sampleGainAtFrequency(
        freqs: List<Float>,
        gains: List<Float>,
        targetHz: Float
    ): Float {
        if (freqs.isEmpty() || gains.isEmpty()) return 0f
        var bestIdx = 0
        var bestDiff = Float.MAX_VALUE
        for (i in freqs.indices) {
            val diff = abs(freqs[i] - targetHz)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = i
            }
        }
        return gains.getOrElse(bestIdx) { 0f }.coerceIn(-15f, 15f)
    }

    fun release() {
        releaseEffects()
        currentSessionId = 0
        currentMode = null
    }

    private fun releaseEffects() {
        runCatching { dynamicsProcessing?.release() }
        dynamicsProcessing = null
        runCatching { legacyEqualizer?.release() }
        legacyEqualizer = null
        runCatching { bassBoost?.release() }
        bassBoost = null
    }

    companion object {
        private const val TAG = "MplayEqController"
    }
}
