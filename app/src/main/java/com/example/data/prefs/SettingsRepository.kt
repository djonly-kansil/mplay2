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
import com.example.data.model.LyricsMode
import com.example.data.model.RepeatModeOption
import com.example.data.model.SortOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mplay_settings"
)

data class AppSettings(
    val defaultLyricsMode: LyricsMode = LyricsMode.SYNCHRONIZED,
    val lyricsFontSizeSp: Float = 21f,
    val lyricsLineSpacingMultiplier: Float = 1.35f,
    val autoScrollLyrics: Boolean = true,
    val keepScreenOnFullscreen: Boolean = true,
    val darkThemeStyle: DarkThemeStyle = DarkThemeStyle.CHARCOAL,
    val defaultSortOption: SortOption = SortOption.TITLE
)

data class PlaybackResumeState(
    val lastSongId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF
)

class SettingsRepository(private val context: Context) {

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
    }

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
}
