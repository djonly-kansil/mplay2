package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.DarkThemeStyle
import com.example.data.model.EqBandMode
import com.example.data.model.EqGenrePreset
import com.example.data.model.EqualizerSettings
import com.example.data.model.LyricsMode
import com.example.data.model.RepeatModeOption
import com.example.data.model.SortOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mplay_settings"
)

@androidx.compose.runtime.Immutable
data class AppSettings(
    val defaultLyricsMode: LyricsMode = LyricsMode.SYNCHRONIZED,
    val lyricsFontSizeSp: Float = 21f,
    val lyricsLineSpacingMultiplier: Float = 1.35f,
    val autoScrollLyrics: Boolean = true,
    val keepScreenOnFullscreen: Boolean = true,
    val darkThemeStyle: DarkThemeStyle = DarkThemeStyle.CHARCOAL,
    val defaultSortOption: SortOption = SortOption.TITLE
)

@androidx.compose.runtime.Immutable
data class PlaybackResumeState(
    val lastSongId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF
)

class SettingsRepository(private val context: Context) {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val liveEqualizerOverride = MutableStateFlow<EqualizerSettings?>(null)
    private var bandPersistJob: Job? = null
    private var subwooferPersistJob: Job? = null

    private object Keys {
        val DEFAULT_LYRICS_MODE = stringPreferencesKey("default_lyrics_mode")
        val LYRICS_FONT_SIZE_SP = floatPreferencesKey("lyrics_font_size_sp")
        val LYRICS_LINE_SPACING = floatPreferencesKey("lyrics_line_spacing")
        val AUTO_SCROLL_LYRICS = booleanPreferencesKey("auto_scroll_lyrics")
        val KEEP_SCREEN_ON_FULLSCREEN = booleanPreferencesKey("keep_screen_on_fullscreen")
        val DARK_THEME_STYLE = stringPreferencesKey("dark_theme_style")
        val DEFAULT_SORT_OPTION = stringPreferencesKey("default_sort_option")

        val LAST_SONG_ID = longPreferencesKey("last_song_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BAND_MODE = stringPreferencesKey("eq_band_mode")
        val EQ_BANDS_3 = stringPreferencesKey("eq_bands_3")
        val EQ_BANDS_10 = stringPreferencesKey("eq_bands_10")
        val EQ_BANDS_31 = stringPreferencesKey("eq_bands_31")
        val EQ_VOLUME_LEVEL = floatPreferencesKey("eq_volume_level")
        val EQ_SUBWOOFER_LEVEL = floatPreferencesKey("eq_subwoofer_level")
        val EQ_ADJUST_STEP_DB = floatPreferencesKey("eq_adjust_step_db")
    }

    val darkThemeStyleFlow: Flow<DarkThemeStyle> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            prefs[Keys.DARK_THEME_STYLE]
                ?.let { runCatching { DarkThemeStyle.valueOf(it) }.getOrNull() }
                ?: DarkThemeStyle.CHARCOAL
        }
        .distinctUntilChanged()

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            AppSettings(
                defaultLyricsMode = prefs[Keys.DEFAULT_LYRICS_MODE]
                    ?.let { runCatching { LyricsMode.valueOf(it) }.getOrNull() }
                    ?: LyricsMode.SYNCHRONIZED,
                lyricsFontSizeSp = (prefs[Keys.LYRICS_FONT_SIZE_SP] ?: 21f).coerceIn(14f, 34f),
                lyricsLineSpacingMultiplier = (prefs[Keys.LYRICS_LINE_SPACING] ?: 1.35f).coerceIn(1.0f, 2.0f),
                autoScrollLyrics = prefs[Keys.AUTO_SCROLL_LYRICS] ?: true,
                keepScreenOnFullscreen = prefs[Keys.KEEP_SCREEN_ON_FULLSCREEN] ?: true,
                darkThemeStyle = prefs[Keys.DARK_THEME_STYLE]
                    ?.let { runCatching { DarkThemeStyle.valueOf(it) }.getOrNull() }
                    ?: DarkThemeStyle.CHARCOAL,
                defaultSortOption = prefs[Keys.DEFAULT_SORT_OPTION]
                    ?.let { runCatching { SortOption.valueOf(it) }.getOrNull() }
                    ?: SortOption.TITLE
            )
        }
        .distinctUntilChanged()

    val resumeStateFlow: Flow<PlaybackResumeState> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            PlaybackResumeState(
                lastSongId = prefs[Keys.LAST_SONG_ID] ?: -1L,
                lastPositionMs = (prefs[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
                shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
                repeatMode = prefs[Keys.REPEAT_MODE]
                    ?.let { runCatching { RepeatModeOption.valueOf(it) }.getOrNull() }
                    ?: RepeatModeOption.OFF
            )
        }
        .distinctUntilChanged()

    private val storedEqualizerFlow: Flow<EqualizerSettings> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            EqualizerSettings(
                isEnabled = prefs[Keys.EQ_ENABLED] ?: false,
                activeMode = prefs[Keys.EQ_BAND_MODE]
                    ?.let { runCatching { EqBandMode.valueOf(it) }.getOrNull() }
                    ?: EqBandMode.BANDS_10,
                bands3 = parseBandLevels(prefs[Keys.EQ_BANDS_3], 3),
                bands10 = parseBandLevels(prefs[Keys.EQ_BANDS_10], 10),
                bands31 = parseBandLevels(prefs[Keys.EQ_BANDS_31], 31),
                volumeLevel = (prefs[Keys.EQ_VOLUME_LEVEL] ?: 1.0f).coerceIn(0f, 1f),
                subwooferLevel = (prefs[Keys.EQ_SUBWOOFER_LEVEL] ?: 0.0f).coerceIn(0f, 1f),
                adjustStepDb = (prefs[Keys.EQ_ADJUST_STEP_DB] ?: 1.0f).coerceIn(MIN_ADJUST_STEP_DB, MAX_ADJUST_STEP_DB)
            )
        }
        .distinctUntilChanged()

    val equalizerFlow: Flow<EqualizerSettings> = combine(
        storedEqualizerFlow,
        liveEqualizerOverride
    ) { stored, live ->
        live ?: stored
    }.distinctUntilChanged()

    suspend fun setDefaultLyricsMode(mode: LyricsMode) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_LYRICS_MODE] = mode.name }
    }

    suspend fun setLyricsFontSize(sizeSp: Float) {
        context.settingsDataStore.edit { it[Keys.LYRICS_FONT_SIZE_SP] = sizeSp.coerceIn(14f, 34f) }
    }

    suspend fun setLyricsLineSpacing(multiplier: Float) {
        context.settingsDataStore.edit { it[Keys.LYRICS_LINE_SPACING] = multiplier.coerceIn(1.0f, 2.0f) }
    }

    suspend fun setAutoScrollLyrics(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SCROLL_LYRICS] = enabled }
    }

    suspend fun setKeepScreenOnFullscreen(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_SCREEN_ON_FULLSCREEN] = enabled }
    }

    suspend fun setDarkThemeStyle(style: DarkThemeStyle) {
        context.settingsDataStore.edit { it[Keys.DARK_THEME_STYLE] = style.name }
    }

    suspend fun setDefaultSortOption(sortOption: SortOption) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_SORT_OPTION] = sortOption.name }
    }

    suspend fun savePlaybackPosition(songId: Long, positionMs: Long) {
        context.settingsDataStore.edit {
            it[Keys.LAST_SONG_ID] = songId
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun savePlaybackModes(shuffleEnabled: Boolean, repeatMode: RepeatModeOption) {
        context.settingsDataStore.edit {
            it[Keys.SHUFFLE_ENABLED] = shuffleEnabled
            it[Keys.REPEAT_MODE] = repeatMode.name
        }
    }

    suspend fun setEqualizerEnabled(enabled: Boolean) {
        liveEqualizerOverride.value = liveEqualizerOverride.value?.copy(isEnabled = enabled)
        context.settingsDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
        liveEqualizerOverride.value = null
    }

    suspend fun setEqualizerMode(mode: EqBandMode) {
        liveEqualizerOverride.value = liveEqualizerOverride.value?.copy(activeMode = mode)
        context.settingsDataStore.edit { it[Keys.EQ_BAND_MODE] = mode.name }
        liveEqualizerOverride.value = null
    }

    fun setEqualizerBandGainLive(mode: EqBandMode, bandIndex: Int, gainDb: Float) {
        val clamped = gainDb.coerceIn(MIN_EQ_DB, MAX_EQ_DB)
        ioScope.launch {
            val base = liveEqualizerOverride.value ?: storedEqualizerFlow.first()
            val updatedList = base.bandsFor(mode).toMutableList()
            if (bandIndex !in updatedList.indices) return@launch
            updatedList[bandIndex] = clamped
            val updated = when (mode) {
                EqBandMode.BANDS_3 -> base.copy(bands3 = updatedList)
                EqBandMode.BANDS_10 -> base.copy(bands10 = updatedList)
                EqBandMode.BANDS_31 -> base.copy(bands31 = updatedList)
            }
            liveEqualizerOverride.value = updated
            bandPersistJob?.cancel()
            bandPersistJob = ioScope.launch {
                delay(180L)
                val key = keyForMode(mode)
                val latest = (liveEqualizerOverride.value ?: updated).bandsFor(mode)
                context.settingsDataStore.edit { prefs ->
                    prefs[key] = serializeBandLevels(latest)
                }
                liveEqualizerOverride.value = null
            }
        }
    }

    suspend fun setEqualizerBandGain(mode: EqBandMode, bandIndex: Int, gainDb: Float) {
        bandPersistJob?.cancel()
        liveEqualizerOverride.value = null
        val key = keyForMode(mode)
        context.settingsDataStore.edit { prefs ->
            val current = parseBandLevels(prefs[key], mode.bandCount).toMutableList()
            if (bandIndex in current.indices) {
                current[bandIndex] = gainDb.coerceIn(MIN_EQ_DB, MAX_EQ_DB)
                prefs[key] = serializeBandLevels(current)
            }
        }
    }

    suspend fun resetEqualizerMode(mode: EqBandMode) {
        bandPersistJob?.cancel()
        liveEqualizerOverride.value = null
        val key = keyForMode(mode)
        context.settingsDataStore.edit { prefs ->
            prefs[key] = serializeBandLevels(List(mode.bandCount) { 0f })
        }
    }

    suspend fun applyEqualizerPreset(mode: EqBandMode, preset: EqGenrePreset) {
        bandPersistJob?.cancel()
        liveEqualizerOverride.value = null
        val key = keyForMode(mode)
        val gains = preset.gainsForMode(mode)
        context.settingsDataStore.edit { prefs ->
            prefs[key] = serializeBandLevels(gains)
        }
    }

    suspend fun setEqualizerVolume(volume: Float) {
        context.settingsDataStore.edit {
            it[Keys.EQ_VOLUME_LEVEL] = volume.coerceIn(0f, 1f)
        }
    }

    fun setEqualizerSubwooferLive(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        ioScope.launch {
            val base = liveEqualizerOverride.value ?: storedEqualizerFlow.first()
            val updated = base.copy(subwooferLevel = clamped)
            liveEqualizerOverride.value = updated
            subwooferPersistJob?.cancel()
            subwooferPersistJob = ioScope.launch {
                delay(180L)
                val latestLevel = (liveEqualizerOverride.value ?: updated).subwooferLevel
                context.settingsDataStore.edit {
                    it[Keys.EQ_SUBWOOFER_LEVEL] = latestLevel.coerceIn(0f, 1f)
                }
                liveEqualizerOverride.value = null
            }
        }
    }

    suspend fun setEqualizerSubwoofer(level: Float) {
        subwooferPersistJob?.cancel()
        liveEqualizerOverride.value = null
        context.settingsDataStore.edit {
            it[Keys.EQ_SUBWOOFER_LEVEL] = level.coerceIn(0f, 1f)
        }
    }

    suspend fun setEqualizerAdjustStep(stepDb: Float) {
        context.settingsDataStore.edit {
            it[Keys.EQ_ADJUST_STEP_DB] = roundToTenth(stepDb.coerceIn(MIN_ADJUST_STEP_DB, MAX_ADJUST_STEP_DB))
        }
    }

    suspend fun stepEqualizerBandGain(mode: EqBandMode, bandIndex: Int, deltaDb: Float) {
        bandPersistJob?.cancel()
        liveEqualizerOverride.value = null
        val key = keyForMode(mode)
        context.settingsDataStore.edit { prefs ->
            val current = parseBandLevels(prefs[key], mode.bandCount).toMutableList()
            if (bandIndex in current.indices) {
                val stepped = roundToTenth((current[bandIndex] + deltaDb).coerceIn(MIN_EQ_DB, MAX_EQ_DB))
                current[bandIndex] = stepped
                prefs[key] = serializeBandLevels(current)
            }
        }
    }

    private fun keyForMode(mode: EqBandMode): Preferences.Key<String> = when (mode) {
        EqBandMode.BANDS_3 -> Keys.EQ_BANDS_3
        EqBandMode.BANDS_10 -> Keys.EQ_BANDS_10
        EqBandMode.BANDS_31 -> Keys.EQ_BANDS_31
    }

    companion object {
        const val MIN_EQ_DB = -15f
        const val MAX_EQ_DB = 15f
        const val MIN_ADJUST_STEP_DB = 0.1f
        const val MAX_ADJUST_STEP_DB = 15f

        fun roundToTenth(value: Float): Float = kotlin.math.round(value * 10f) / 10f

        fun parseBandLevels(raw: String?, expectedSize: Int): List<Float> {
            if (raw.isNullOrBlank()) return List(expectedSize) { 0f }
            val parsed = raw.split(",").mapNotNull { it.trim().toFloatOrNull()?.coerceIn(MIN_EQ_DB, MAX_EQ_DB) }
            return List(expectedSize) { idx -> parsed.getOrElse(idx) { 0f } }
        }

        fun serializeBandLevels(levels: List<Float>): String =
            levels.joinToString(",") { value ->
                String.format(java.util.Locale.US, "%.2f", value.coerceIn(MIN_EQ_DB, MAX_EQ_DB))
            }
    }
}
