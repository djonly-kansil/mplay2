package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DarkThemeStyle
import com.example.data.model.LyricsMode
import com.example.data.model.SortOption
import com.example.ui.viewmodel.SettingsUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onSetDefaultLyricsMode: (LyricsMode) -> Unit,
    onSetLyricsFontSize: (Float) -> Unit,
    onSetLyricsLineSpacing: (Float) -> Unit,
    onSetAutoScroll: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetDarkThemeStyle: (DarkThemeStyle) -> Unit,
    onSetDefaultSort: (SortOption) -> Unit,
    onRefreshLibrary: () -> Unit
) {
    val context = LocalContext.current
    val settings = uiState.settings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.titleLarge
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section: Lyrics
            item {
                SectionHeader(stringResource(R.string.settings_section_lyrics))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_default_lyrics_mode),
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LyricsMode.entries.forEach { mode ->
                        val label = if (mode == LyricsMode.SYNCHRONIZED) {
                            stringResource(R.string.lyrics_mode_sync)
                        } else {
                            stringResource(R.string.lyrics_mode_static)
                        }
                        FilterChip(
                            selected = settings.defaultLyricsMode == mode,
                            onClick = { onSetDefaultLyricsMode(mode) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.lyrics_font_size), style = MaterialTheme.typography.bodyLarge)
                    Text("${settings.lyricsFontSizeSp.toInt()} sp", color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.lyricsFontSizeSp,
                    onValueChange = onSetLyricsFontSize,
                    valueRange = 15f..32f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.lyrics_line_spacing), style = MaterialTheme.typography.bodyLarge)
                    Text(String.format("%.2fx", settings.lyricsLineSpacingMultiplier), color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.lyricsLineSpacingMultiplier,
                    onValueChange = onSetLyricsLineSpacing,
                    valueRange = 1.1f..1.9f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            item {
                SettingsToggleRow(
                    title = stringResource(R.string.lyrics_auto_scroll),
                    checked = settings.autoScrollLyrics,
                    onCheckedChange = onSetAutoScroll
                )
                Spacer(Modifier.height(8.dp))
                SettingsToggleRow(
                    title = stringResource(R.string.lyrics_fullscreen_keep_screen_on),
                    checked = settings.keepScreenOnFullscreen,
                    onCheckedChange = onSetKeepScreenOn
                )
            }

            item { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)) }

            // Section: Appearance
            item {
                SectionHeader(stringResource(R.string.settings_section_appearance))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_dark_theme_style),
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DarkThemeStyle.entries.forEach { style ->
                        val label = when (style) {
                            DarkThemeStyle.CHARCOAL -> stringResource(R.string.theme_charcoal)
                            DarkThemeStyle.AMOLED -> stringResource(R.string.theme_amoled)
                            DarkThemeStyle.LIGHT -> stringResource(R.string.theme_light)
                        }
                        FilterChip(
                            selected = settings.darkThemeStyle == style,
                            onClick = { onSetDarkThemeStyle(style) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("theme_chip_${style.name}")
                        )
                    }
                }
            }

            item { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)) }

            // Section: Library & About
            item {
                SectionHeader(stringResource(R.string.settings_section_library))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_default_sort),
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SortOption.entries.forEach { option ->
                        val label = when (option) {
                            SortOption.TITLE -> stringResource(R.string.sort_title)
                            SortOption.ARTIST -> stringResource(R.string.sort_artist)
                            SortOption.ALBUM -> stringResource(R.string.sort_album)
                            SortOption.DURATION -> stringResource(R.string.sort_duration)
                        }
                        FilterChip(
                            selected = settings.defaultSortOption == option,
                            onClick = { onSetDefaultSort(option) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            item {
                val refreshedLabel = stringResource(R.string.library_refreshed)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onRefreshLibrary()
                            Toast.makeText(context, refreshedLabel, Toast.LENGTH_SHORT).show()
                        }
                        .testTag("settings_refresh_library")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_refresh_library),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${stringResource(R.string.settings_refresh_subtitle)} (${uiState.totalSongs})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (uiState.isRefreshing) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_shield), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_offline_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.settings_app_version),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "v${uiState.appVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.primary,
                checkedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            )
        )
    }
}
