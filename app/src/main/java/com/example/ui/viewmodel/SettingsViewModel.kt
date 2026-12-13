package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.library.MusicLibraryRepository
import com.example.data.model.DarkThemeStyle
import com.example.data.model.EqBandMode
import com.example.data.model.EqGenrePreset
import com.example.data.model.EqualizerSettings
import com.example.data.model.LyricsMode
import com.example.data.model.SortOption
import com.example.data.prefs.AppSettings
import com.example.data.prefs.SettingsRepository
import com.example.player.SystemVolumeController
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val equalizer: EqualizerSettings = EqualizerSettings(),
    val isRefreshing: Boolean = false,
    val totalSongs: Int = 0,
    val appVersion: String = BuildConfig.VERSION_NAME
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val libraryRepository: MusicLibraryRepository,
    private val systemVolumeController: SystemVolumeController
) : ViewModel() {

    val themeStyle: StateFlow<DarkThemeStyle> = settingsRepository.darkThemeStyleFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DarkThemeStyle.CHARCOAL
        )

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsFlow,
        settingsRepository.equalizerFlow,
        systemVolumeController.volumeFraction,
        libraryRepository.isScanning,
        libraryRepository.songs
    ) { settings, equalizer, systemVolume, scanning, songs ->
        SettingsUiState(
            settings = settings,
            equalizer = equalizer.copy(volumeLevel = systemVolume),
            isRefreshing = scanning,
            totalSongs = songs.size,
            appVersion = BuildConfig.VERSION_NAME
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun setDefaultLyricsMode(mode: LyricsMode) {
        viewModelScope.launch { settingsRepository.setDefaultLyricsMode(mode) }
    }

    fun setLyricsFontSize(sizeSp: Float) {
        viewModelScope.launch { settingsRepository.setLyricsFontSize(sizeSp) }
    }

    fun setLyricsLineSpacing(multiplier: Float) {
        viewModelScope.launch { settingsRepository.setLyricsLineSpacing(multiplier) }
    }

    fun setAutoScrollLyrics(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoScrollLyrics(enabled) }
    }

    fun setKeepScreenOnFullscreen(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setKeepScreenOnFullscreen(enabled) }
    }

    fun setDarkThemeStyle(style: DarkThemeStyle) {
        viewModelScope.launch { settingsRepository.setDarkThemeStyle(style) }
    }

    fun setDefaultSortOption(sortOption: SortOption) {
        viewModelScope.launch { settingsRepository.setDefaultSortOption(sortOption) }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEqualizerEnabled(enabled) }
    }

    fun setEqualizerMode(mode: EqBandMode) {
        viewModelScope.launch { settingsRepository.setEqualizerMode(mode) }
    }

    fun setEqualizerBandGain(mode: EqBandMode, bandIndex: Int, gainDb: Float) {
        settingsRepository.setEqualizerBandGainLive(mode, bandIndex, gainDb)
    }

    fun stepEqualizerBandGain(mode: EqBandMode, bandIndex: Int, deltaDb: Float) {
        viewModelScope.launch { settingsRepository.stepEqualizerBandGain(mode, bandIndex, deltaDb) }
    }

    fun setEqualizerAdjustStep(stepDb: Float) {
        viewModelScope.launch { settingsRepository.setEqualizerAdjustStep(stepDb) }
    }

    fun resetEqualizerMode(mode: EqBandMode) {
        viewModelScope.launch { settingsRepository.resetEqualizerMode(mode) }
    }

    fun applyEqualizerPreset(mode: EqBandMode, preset: EqGenrePreset) {
        viewModelScope.launch { settingsRepository.applyEqualizerPreset(mode, preset) }
    }

    fun setEqualizerVolume(volume: Float) {
        systemVolumeController.setSystemVolume(volume)
    }

    fun setEqualizerSubwoofer(level: Float) {
        settingsRepository.setEqualizerSubwooferLive(level)
    }

    fun refreshLibrary() {
        viewModelScope.launch { libraryRepository.rescanLibrary() }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val libraryRepository: MusicLibraryRepository,
        private val systemVolumeController: SystemVolumeController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                settingsRepository = settingsRepository,
                libraryRepository = libraryRepository,
                systemVolumeController = systemVolumeController
            ) as T
        }
    }
}
