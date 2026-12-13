package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.LyricLine
import com.example.data.model.LyricsMode
import com.example.data.model.Song
import com.example.player.PlaybackProgress
import com.example.ui.components.EditLyricsDialog
import com.example.ui.components.LiveWaveformScrubber
import com.example.ui.theme.MplayGold
import com.example.ui.theme.MplayGoldBright
import com.example.ui.viewmodel.PlayerUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun FullscreenLyricsScreen(
    uiState: PlayerUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    activeLyricIndexFlow: StateFlow<Int>,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleLyricsMode: () -> Unit,
    onToggleSecondaryLine: () -> Unit,
    onPickLrcFile: (Uri) -> Unit,
    onLoadEditableLyrics: suspend (Song) -> String,
    onSaveEditedLyrics: (Song, String) -> Unit,
    onUnlinkManualLrc: () -> Unit,
    onSetFontSize: (Float) -> Unit,
    onSetLineSpacing: (Float) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onClearStatusMessage: () -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    // Keep screen on option controlled via settings
    DisposableEffect(view, uiState.settings.keepScreenOnFullscreen) {
        view.keepScreenOn = uiState.settings.keepScreenOnFullscreen
        onDispose {
            view.keepScreenOn = false
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            onClearStatusMessage()
        }
    }

    val lrcPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onPickLrcFile(uri)
        }
    }

    var showOptionsSheet by remember { mutableStateOf(false) }
    var editingLyricsInitial by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val song = uiState.playback.currentSong
    val doc = uiState.lyrics
    val activeIndex by activeLyricIndexFlow.collectAsStateWithLifecycle()

    fun openLyricsEditor() {
        val currentSong = song ?: return
        scope.launch {
            editingLyricsInitial = onLoadEditableLyrics(currentSong)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("fullscreen_lyrics_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .align(Alignment.Center)
                .padding(top = 14.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = song?.title ?: stringResource(R.string.no_track_playing),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (song != null) {
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fullscreen_lyrics_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_collapse),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Maximized Lyrics Area
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val lyricsAreaHeight = maxHeight
                val centerPaddingDp = (lyricsAreaHeight * 0.42f).coerceAtLeast(88.dp)
                val defaultItemHeightPx = with(LocalDensity.current) { 64.dp.roundToPx() }

                // Smoothly auto-scroll so the active highlighted lyric stays vertically centered
                LaunchedEffect(
                    activeIndex,
                    doc.lines.size,
                    uiState.lyricsMode,
                    uiState.settings.autoScrollLyrics
                ) {
                    if (uiState.lyricsMode == LyricsMode.SYNCHRONIZED &&
                        uiState.settings.autoScrollLyrics &&
                        activeIndex in doc.lines.indices
                    ) {
                        val layoutInfo = listState.layoutInfo
                        val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                        val itemHeight = layoutInfo.visibleItemsInfo
                            .firstOrNull { it.index == activeIndex }
                            ?.size
                            ?: defaultItemHeightPx
                        val desiredItemOffset = viewportCenter - (itemHeight / 2)
                        listState.animateScrollToItem(
                            index = activeIndex,
                            scrollOffset = -desiredItemOffset
                        )
                    }
                }

                when {
                    uiState.isLoadingLyrics -> {
                        CircularProgressIndicator(
                            color = MplayGold,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    doc.isEmpty -> {
                        LyricsEmptyState(
                            onPickLrcClick = { lrcPickerLauncher.launch(arrayOf("*/*")) },
                            onEditLyricsClick = ::openLyricsEditor,
                            canEdit = song != null,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                start = 24.dp,
                                end = 24.dp,
                                top = centerPaddingDp,
                                bottom = centerPaddingDp
                            ),
                            verticalArrangement = Arrangement.spacedBy(
                                (16f * uiState.settings.lyricsLineSpacingMultiplier).dp
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("lyrics_list")
                        ) {
                            itemsIndexed(
                                items = doc.lines,
                                key = { index, line -> "${index}_${line.timestampMs}_${line.primaryText.hashCode()}" }
                            ) { index, line ->
                                LyricLineItem(
                                    line = line,
                                    isSynchronized = uiState.lyricsMode == LyricsMode.SYNCHRONIZED,
                                    isActive = uiState.lyricsMode == LyricsMode.SYNCHRONIZED && index == activeIndex,
                                    showSecondary = uiState.showSecondaryLine,
                                    fontSizeSp = uiState.settings.lyricsFontSizeSp,
                                    lineSpacingMultiplier = uiState.settings.lyricsLineSpacingMultiplier,
                                    onClick = {
                                        if (uiState.lyricsMode == LyricsMode.SYNCHRONIZED) {
                                            val targetMs = doc.effectiveTimestampMs(index)
                                            if (targetMs != null) {
                                                onSeek(targetMs)
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        // Subtle top & bottom fade masks
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.background,
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.background
                                        )
                                    )
                                )
                        )
                    }
                }
            }

            // Bottom Waveform + Controls + Mode Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LiveWaveformScrubber(
                    waveform = uiState.playback.waveform,
                    progressFlow = progressFlow,
                    onSeek = onSeek,
                    barHeight = 36.dp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Lyrics-only single control row: [Translate/Mode] [Prev] [Play/Pause] [Next] [More]
                val hasBilingual = doc.lines.any { !it.secondaryText.isNullOrBlank() }
                val modeButtonActive = (hasBilingual && uiState.showSecondaryLine) ||
                    (!hasBilingual && uiState.lyricsMode == LyricsMode.SYNCHRONIZED)
                val primaryAccent = MaterialTheme.colorScheme.primary

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            if (hasBilingual) onToggleSecondaryLine() else onToggleLyricsMode()
                        },
                        shape = CircleShape,
                        color = if (modeButtonActive) {
                            primaryAccent.copy(alpha = 0.20f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("lyrics_translate_or_mode_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_translate),
                                contentDescription = "Toggle lyrics display mode",
                                tint = if (modeButtonActive) {
                                    primaryAccent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("control_previous")
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_previous),
                            contentDescription = stringResource(R.string.cd_previous),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .size(60.dp)
                            .testTag("control_play_pause")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    brush = Brush.radialGradient(
                                        colors = listOf(MplayGoldBright, MplayGold)
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (uiState.playback.isPlaying) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_pause),
                                    contentDescription = stringResource(R.string.cd_pause),
                                    tint = Color(0xFF141106),
                                    modifier = Modifier.size(32.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play),
                                    tint = Color(0xFF141106),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("control_next")
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_next),
                            contentDescription = stringResource(R.string.cd_next),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Surface(
                        onClick = { showOptionsSheet = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("lyrics_options_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_horiz),
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOptionsSheet) {
        LyricsOptionsBottomSheet(
            uiState = uiState,
            onToggleLyricsMode = onToggleLyricsMode,
            onToggleSecondaryLine = onToggleSecondaryLine,
            onSetFontSize = onSetFontSize,
            onSetLineSpacing = onSetLineSpacing,
            onSetKeepScreenOn = onSetKeepScreenOn,
            onPickLrcFile = {
                showOptionsSheet = false
                lrcPickerLauncher.launch(arrayOf("*/*"))
            },
            onEditLyrics = {
                showOptionsSheet = false
                openLyricsEditor()
            },
            onUnlinkManualLrc = {
                onUnlinkManualLrc()
                showOptionsSheet = false
            },
            onDismiss = { showOptionsSheet = false }
        )
    }

    editingLyricsInitial?.let { initialText ->
        val activeSong = song
        if (activeSong != null) {
            val currentProgress by progressFlow.collectAsStateWithLifecycle()
            EditLyricsDialog(
                initialLyrics = initialText,
                currentPositionMs = currentProgress.positionMs,
                onDismiss = { editingLyricsInitial = null },
                onSave = { updatedLyrics ->
                    onSaveEditedLyrics(activeSong, updatedLyrics)
                }
            )
        }
    }
}

@Composable
private fun LyricLineItem(
    line: LyricLine,
    isSynchronized: Boolean,
    isActive: Boolean,
    showSecondary: Boolean,
    fontSizeSp: Float,
    lineSpacingMultiplier: Float,
    onClick: () -> Unit
) {
    if (line.primaryText.isBlank() && line.secondaryText.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        return
    }

    val onBg = MaterialTheme.colorScheme.onBackground
    val accent = MaterialTheme.colorScheme.primary

    val primaryColor by animateColorAsState(
        targetValue = when {
            !isSynchronized -> onBg.copy(alpha = 0.92f)
            isActive -> onBg
            else -> onBg.copy(alpha = 0.38f)
        },
        animationSpec = tween(durationMillis = 240),
        label = "lyricPrimaryColor"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when {
            !isSynchronized -> accent.copy(alpha = 0.85f)
            isActive -> accent
            else -> accent.copy(alpha = 0.45f)
        },
        animationSpec = tween(durationMillis = 240),
        label = "lyricSecondaryColor"
    )

    val effectiveSize = if (isActive) (fontSizeSp + 2f) else fontSizeSp
    val lineHeight = (effectiveSize * lineSpacingMultiplier).sp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = isSynchronized && line.timestampMs != null, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = line.primaryText,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = effectiveSize.sp,
                lineHeight = lineHeight,
                fontWeight = if (isActive || !isSynchronized) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = primaryColor,
            textAlign = TextAlign.Center
        )

        if (showSecondary && !line.secondaryText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = line.secondaryText,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = (effectiveSize * 0.72f).coerceAtLeast(13f).sp,
                    lineHeight = (effectiveSize * 0.72f * lineSpacingMultiplier).sp,
                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal
                ),
                color = secondaryColor,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LyricsEmptyState(
    onPickLrcClick: () -> Unit,
    onEditLyricsClick: () -> Unit,
    canEdit: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_lyrics),
            contentDescription = null,
            tint = MplayGold.copy(alpha = 0.75f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.lyrics_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.lyrics_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onPickLrcClick,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MplayGold),
                modifier = Modifier
                    .weight(1f)
                    .testTag("pick_lrc_empty_button")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder_open),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.lyrics_pick_lrc))
            }
            if (canEdit) {
                Button(
                    onClick = onEditLyricsClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MplayGold,
                        contentColor = Color(0xFF141106)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_lyrics_empty_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.lyrics_edit))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LyricsOptionsBottomSheet(
    uiState: PlayerUiState,
    onToggleLyricsMode: () -> Unit,
    onToggleSecondaryLine: () -> Unit,
    onSetFontSize: (Float) -> Unit,
    onSetLineSpacing: (Float) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onPickLrcFile: () -> Unit,
    onEditLyrics: () -> Unit,
    onUnlinkManualLrc: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.lyrics_options_title),
                style = MaterialTheme.typography.titleLarge
            )

            if (uiState.lyrics.hasTimestamps) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_mode_sync),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(
                        checked = uiState.lyricsMode == LyricsMode.SYNCHRONIZED,
                        onCheckedChange = { onToggleLyricsMode() },
                        colors = SwitchDefaults.colors(checkedThumbColor = MplayGold, checkedTrackColor = MplayGold.copy(alpha = 0.35f))
                    )
                }
            }

            if (uiState.lyrics.lines.any { !it.secondaryText.isNullOrBlank() }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bilingual / Secondary Line",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(
                        checked = uiState.showSecondaryLine,
                        onCheckedChange = { onToggleSecondaryLine() },
                        colors = SwitchDefaults.colors(checkedThumbColor = MplayGold, checkedTrackColor = MplayGold.copy(alpha = 0.35f))
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.lyrics_font_size), style = MaterialTheme.typography.bodyLarge)
                    Text("${uiState.settings.lyricsFontSizeSp.toInt()} sp", color = MplayGold)
                }
                Slider(
                    value = uiState.settings.lyricsFontSizeSp,
                    onValueChange = onSetFontSize,
                    valueRange = 15f..32f,
                    colors = SliderDefaults.colors(thumbColor = MplayGold, activeTrackColor = MplayGold)
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.lyrics_line_spacing), style = MaterialTheme.typography.bodyLarge)
                    Text(String.format("%.2fx", uiState.settings.lyricsLineSpacingMultiplier), color = MplayGold)
                }
                Slider(
                    value = uiState.settings.lyricsLineSpacingMultiplier,
                    onValueChange = onSetLineSpacing,
                    valueRange = 1.1f..1.9f,
                    colors = SliderDefaults.colors(thumbColor = MplayGold, activeTrackColor = MplayGold)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lyrics_fullscreen_keep_screen_on),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = uiState.settings.keepScreenOnFullscreen,
                    onCheckedChange = onSetKeepScreenOn,
                    colors = SwitchDefaults.colors(checkedThumbColor = MplayGold, checkedTrackColor = MplayGold.copy(alpha = 0.35f))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPickLrcFile,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MplayGold),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lyrics_sheet_pick_button")
                ) {
                    Icon(painterResource(R.drawable.ic_folder_open), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.lyrics_pick_lrc))
                }

                Button(
                    onClick = onEditLyrics,
                    colors = ButtonDefaults.buttonColors(containerColor = MplayGold, contentColor = Color(0xFF141106)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lyrics_sheet_edit_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.lyrics_edit))
                }
            }

            if (uiState.lyrics.manualLrcUri != null) {
                OutlinedButton(
                    onClick = onUnlinkManualLrc,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.lyrics_remove_lrc))
                }
            }
        }
    }
}
