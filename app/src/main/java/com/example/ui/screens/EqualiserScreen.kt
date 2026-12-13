package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.annotation.DrawableRes
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.EqBandMode
import com.example.data.model.EqGenrePreset
import com.example.data.model.EqualizerSettings
import com.example.data.prefs.SettingsRepository
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EqualiserScreen(
    equalizer: EqualizerSettings,
    onSetEnabled: (Boolean) -> Unit,
    onSelectMode: (EqBandMode) -> Unit,
    onBandGainChange: (EqBandMode, Int, Float) -> Unit,
    onStepBandGain: (EqBandMode, Int, Float) -> Unit,
    onSetAdjustStep: (Float) -> Unit,
    onApplyPreset: (EqBandMode, EqGenrePreset) -> Unit,
    onSetVolume: (Float) -> Unit,
    onSetSubwoofer: (Float) -> Unit,
    onResetMode: (EqBandMode) -> Unit
) {
    val context = LocalContext.current
    val activeMode = equalizer.activeMode
    val activeBands = equalizer.activeBands
    val frequencies = remember(activeMode) { EqualizerSettings.frequenciesFor(activeMode) }
    val primaryAccent = MaterialTheme.colorScheme.primary
    val modeLabel = when (activeMode) {
        EqBandMode.BANDS_3 -> stringResource(R.string.equaliser_mode_3)
        EqBandMode.BANDS_10 -> stringResource(R.string.equaliser_mode_10)
        EqBandMode.BANDS_31 -> stringResource(R.string.equaliser_mode_31)
    }

    var focusedBandIndex by remember(activeMode) { mutableIntStateOf(0) }
    var adjustStepText by remember { mutableStateOf(formatStepNumber(equalizer.adjustStepDb)) }

    LaunchedEffect(equalizer.adjustStepDb) {
        val currentParsed = parseStepText(adjustStepText)
        if (currentParsed == null || abs(currentParsed - equalizer.adjustStepDb) > 0.05f) {
            adjustStepText = formatStepNumber(equalizer.adjustStepDb)
        }
    }

    val effectiveStepDb = parseStepText(adjustStepText)
        ?.coerceIn(SettingsRepository.MIN_ADJUST_STEP_DB, SettingsRepository.MAX_ADJUST_STEP_DB)
        ?: equalizer.adjustStepDb

    val matchingPreset = remember(activeMode, activeBands) {
        EqGenrePreset.entries.firstOrNull { preset ->
            val target = preset.gainsForMode(activeMode)
            target.size == activeBands.size &&
                target.indices.all { i -> abs(target[i] - activeBands[i]) <= 0.1f }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("equaliser_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_graphic_eq),
                    contentDescription = null,
                    tint = primaryAccent,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.equaliser_title),
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            IconButton(
                onClick = {
                    onResetMode(activeMode)
                    Toast.makeText(
                        context,
                        context.getString(R.string.equaliser_reset_done, modeLabel),
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("equaliser_reset_button")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_restart_alt),
                    contentDescription = stringResource(R.string.equaliser_reset_mode),
                    tint = primaryAccent
                )
            }
        }

        // Master Switch Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (equalizer.isEnabled) {
                            "${stringResource(R.string.equaliser_master_on)} • $modeLabel"
                        } else {
                            stringResource(R.string.equaliser_master_off)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (equalizer.isEnabled) primaryAccent else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.equaliser_subtitle_independent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = equalizer.isEnabled,
                    onCheckedChange = onSetEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = primaryAccent,
                        checkedTrackColor = primaryAccent.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.testTag("equaliser_master_switch")
                )
            }
        }

        // Band Mode Selector (3 / 10 / 31)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EqBandMode.entries.forEach { mode ->
                val label = when (mode) {
                    EqBandMode.BANDS_3 -> stringResource(R.string.equaliser_mode_3)
                    EqBandMode.BANDS_10 -> stringResource(R.string.equaliser_mode_10)
                    EqBandMode.BANDS_31 -> stringResource(R.string.equaliser_mode_31)
                }
                val selected = mode == activeMode
                FilterChip(
                    selected = selected,
                    onClick = { onSelectMode(mode) },
                    label = {
                        Text(
                            text = label,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primaryAccent.copy(alpha = 0.20f),
                        selectedLabelColor = primaryAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("eq_mode_${mode.bandCount}")
                )
            }
        }

        // Popular Genre Presets Row
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.equaliser_presets_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp),
                modifier = Modifier.testTag("equaliser_presets_row")
            ) {
                items(EqGenrePreset.entries, key = { it.name }) { preset ->
                    val labelRes = presetLabelRes(preset)
                    val isSelected = matchingPreset == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = { onApplyPreset(activeMode, preset) },
                        label = {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent.copy(alpha = 0.20f),
                            selectedLabelColor = primaryAccent
                        ),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("eq_preset_${preset.name.lowercase()}")
                    )
                }
            }
        }

        // All Band Sliders Card with + above and - below every slider
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val safeIndex = focusedBandIndex.coerceIn(0, activeBands.lastIndex.coerceAtLeast(0))
                val focusedFreq = frequencies.getOrElse(safeIndex) { 1000f }
                val focusedGain = activeBands.getOrElse(safeIndex) { 0f }
                val formattedGain = if (focusedGain > 0f) "+${formatDb(focusedGain)}" else formatDb(focusedGain)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$modeLabel • -15 dB .. +15 dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = primaryAccent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${EqualizerSettings.formatFrequency(focusedFreq)} Hz : $formattedGain dB",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = primaryAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                when (activeMode) {
                    EqBandMode.BANDS_3 -> {
                        EqSliderRow(
                            bands = activeBands,
                            frequencies = frequencies,
                            startIndex = 0,
                            endExclusive = 3,
                            totalColumns = 3,
                            isEnabled = equalizer.isEnabled,
                            sliderHeight = 220.dp,
                            compactMode = false,
                            showGainAbove = true,
                            onBandFocused = { focusedBandIndex = it },
                            onBandGainChange = { index, gain ->
                                focusedBandIndex = index
                                onBandGainChange(activeMode, index, gain)
                            },
                            onStepBand = { index, deltaSign ->
                                focusedBandIndex = index
                                onStepBandGain(activeMode, index, deltaSign * effectiveStepDb)
                            }
                        )
                    }

                    EqBandMode.BANDS_10 -> {
                        EqSliderRow(
                            bands = activeBands,
                            frequencies = frequencies,
                            startIndex = 0,
                            endExclusive = 10,
                            totalColumns = 10,
                            isEnabled = equalizer.isEnabled,
                            sliderHeight = 220.dp,
                            compactMode = true,
                            showGainAbove = true,
                            onBandFocused = { focusedBandIndex = it },
                            onBandGainChange = { index, gain ->
                                focusedBandIndex = index
                                onBandGainChange(activeMode, index, gain)
                            },
                            onStepBand = { index, deltaSign ->
                                focusedBandIndex = index
                                onStepBandGain(activeMode, index, deltaSign * effectiveStepDb)
                            }
                        )
                    }

                    EqBandMode.BANDS_31 -> {
                        // Top Row: 16 sliders (indices 0..15)
                        EqSliderRow(
                            bands = activeBands,
                            frequencies = frequencies,
                            startIndex = 0,
                            endExclusive = 16,
                            totalColumns = 16,
                            isEnabled = equalizer.isEnabled,
                            sliderHeight = 148.dp,
                            compactMode = true,
                            showGainAbove = false,
                            onBandFocused = { focusedBandIndex = it },
                            onBandGainChange = { index, gain ->
                                focusedBandIndex = index
                                onBandGainChange(activeMode, index, gain)
                            },
                            onStepBand = { index, deltaSign ->
                                focusedBandIndex = index
                                onStepBandGain(activeMode, index, deltaSign * effectiveStepDb)
                            }
                        )

                        // Bottom Row: 15 sliders (indices 16..30) + 1 trailing spacer slot
                        EqSliderRow(
                            bands = activeBands,
                            frequencies = frequencies,
                            startIndex = 16,
                            endExclusive = 31,
                            totalColumns = 16,
                            isEnabled = equalizer.isEnabled,
                            sliderHeight = 148.dp,
                            compactMode = true,
                            showGainAbove = false,
                            onBandFocused = { focusedBandIndex = it },
                            onBandGainChange = { index, gain ->
                                focusedBandIndex = index
                                onBandGainChange(activeMode, index, gain)
                            },
                            onStepBand = { index, deltaSign ->
                                focusedBandIndex = index
                                onStepBandGain(activeMode, index, deltaSign * effectiveStepDb)
                            }
                        )
                    }
                }
            }
        }

        // Adjust - / + Step Card directly below the Bands Frame
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.equaliser_adjust_step_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.equaliser_adjust_step_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    value = adjustStepText,
                    onValueChange = { raw ->
                        val sanitized = sanitizeStepInput(raw)
                        adjustStepText = sanitized
                        parseStepText(sanitized)?.let { parsed ->
                            onSetAdjustStep(
                                parsed.coerceIn(
                                    SettingsRepository.MIN_ADJUST_STEP_DB,
                                    SettingsRepository.MAX_ADJUST_STEP_DB
                                )
                            )
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleSmall.copy(
                        textAlign = TextAlign.Center,
                        color = primaryAccent
                    ),
                    suffix = {
                        Text(
                            text = stringResource(R.string.equaliser_adjust_unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .width(104.dp)
                        .testTag("equaliser_adjust_step_input")
                )
            }
        }

        // System Volume & Subwoofer Horizontal Sliders Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalAudioControlRow(
                    iconRes = R.drawable.ic_volume_up,
                    label = stringResource(R.string.equaliser_volume),
                    value = equalizer.volumeLevel,
                    onValueChange = onSetVolume,
                    enabled = true,
                    testTag = "equaliser_volume_slider"
                )
                HorizontalAudioControlRow(
                    iconRes = R.drawable.ic_speaker,
                    label = stringResource(R.string.equaliser_subwoofer),
                    value = equalizer.subwooferLevel,
                    onValueChange = onSetSubwoofer,
                    enabled = equalizer.isEnabled,
                    testTag = "equaliser_subwoofer_slider"
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun EqSliderRow(
    bands: List<Float>,
    frequencies: List<Float>,
    startIndex: Int,
    endExclusive: Int,
    totalColumns: Int,
    isEnabled: Boolean,
    sliderHeight: Dp,
    compactMode: Boolean,
    showGainAbove: Boolean,
    onBandFocused: (Int) -> Unit,
    onBandGainChange: (Int, Float) -> Unit,
    onStepBand: (Int, Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compactMode) 1.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val safeEnd = endExclusive.coerceAtMost(bands.size)
        for (index in startIndex until safeEnd) {
            val gainDb = bands[index]
            val freqHz = frequencies.getOrElse(index) { 1000f }
            val freqLabel = remember(freqHz) { EqualizerSettings.formatFrequency(freqHz) }
            val latestOnGainChange by rememberUpdatedState(onBandGainChange)
            val latestOnFocused by rememberUpdatedState(onBandFocused)
            val latestOnStep by rememberUpdatedState(onStepBand)
            val onGain = remember(index) {
                { newGain: Float ->
                    latestOnFocused(index)
                    latestOnGainChange(index, newGain)
                }
            }
            val onInc = remember(index) { { latestOnStep(index, +1) } }
            val onDec = remember(index) { { latestOnStep(index, -1) } }
            EqVerticalBandFader(
                gainDb = gainDb,
                freqLabel = freqLabel,
                isEnabled = isEnabled,
                compactMode = compactMode,
                showGainAbove = showGainAbove,
                onGainChange = onGain,
                onIncrement = onInc,
                onDecrement = onDec,
                plusTestTag = "eq_band_plus_$index",
                minusTestTag = "eq_band_minus_$index",
                modifier = Modifier
                    .weight(1f)
                    .height(sliderHeight)
                    .testTag("eq_band_fader_$index")
            )
        }
        val renderedCount = (safeEnd - startIndex).coerceAtLeast(0)
        repeat((totalColumns - renderedCount).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun EqVerticalBandFader(
    gainDb: Float,
    freqLabel: String,
    isEnabled: Boolean,
    compactMode: Boolean,
    showGainAbove: Boolean,
    onGainChange: (Float) -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    plusTestTag: String,
    minusTestTag: String,
    modifier: Modifier = Modifier
) {
    val latestOnGainChange by rememberUpdatedState(onGainChange)
    var dragGain by remember { mutableStateOf<Float?>(null) }
    val displayGain = dragGain ?: gainDb

    val primaryAccent = MaterialTheme.colorScheme.primary
    val activeTrackColor = if (isEnabled) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val thumbColor = if (isEnabled) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant
    val inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

    Column(
        modifier = modifier.padding(horizontal = if (compactMode) 0.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showGainAbove) {
            val rounded = (displayGain * 10f).roundToInt() / 10f
            val gainText = if (rounded > 0f) "+${formatDb(rounded)}" else formatDb(rounded)

            Text(
                text = gainText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compactMode) 8.5.sp else 11.sp,
                    fontWeight = if (isEnabled) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (isEnabled && displayGain != 0f) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(2.dp))
        }

        // "+" button above slider
        EqStepButton(
            symbol = "+",
            compactMode = compactMode,
            isEnabled = isEnabled,
            onClick = onIncrement,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compactMode) 1.dp else 8.dp)
                .testTag(plusTestTag)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        val paddingPx = 8.dp.toPx()
                        val usable = (height - paddingPx * 2f).coerceAtLeast(1f)
                        val fraction = 1f - ((offset.y - paddingPx) / usable).coerceIn(0f, 1f)
                        val mapped = SettingsRepository.MIN_EQ_DB +
                            fraction * (SettingsRepository.MAX_EQ_DB - SettingsRepository.MIN_EQ_DB)
                        val snapped = (mapped * 2f).roundToInt() / 2f
                        dragGain = null
                        latestOnGainChange(snapped)
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { dragGain = null },
                        onDragCancel = { dragGain = null }
                    ) { change, _ ->
                        change.consume()
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        val paddingPx = 8.dp.toPx()
                        val usable = (height - paddingPx * 2f).coerceAtLeast(1f)
                        val fraction = 1f - ((change.position.y - paddingPx) / usable).coerceIn(0f, 1f)
                        val mapped = SettingsRepository.MIN_EQ_DB +
                            fraction * (SettingsRepository.MAX_EQ_DB - SettingsRepository.MIN_EQ_DB)
                        val snapped = (mapped * 2f).roundToInt() / 2f
                        if (dragGain != snapped) {
                            dragGain = snapped
                            latestOnGainChange(snapped)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val padY = 8.dp.toPx()
                val topY = padY
                val bottomY = (size.height - padY).coerceAtLeast(topY + 1f)
                val midY = (topY + bottomY) / 2f

                val tickHalfW = if (compactMode) 4.dp.toPx() else 10.dp.toPx()
                val railStroke = if (compactMode) 2.5.dp.toPx() else 4.dp.toPx()
                val activeStroke = if (compactMode) 3.dp.toPx() else 4.5.dp.toPx()
                val thumbRadius = if (compactMode) 5.dp.toPx() else 9.dp.toPx()

                drawLine(
                    color = inactiveTrackColor,
                    start = Offset(centerX - tickHalfW, midY),
                    end = Offset(centerX + tickHalfW, midY),
                    strokeWidth = 1.dp.toPx()
                )

                drawLine(
                    color = inactiveTrackColor,
                    start = Offset(centerX, topY),
                    end = Offset(centerX, bottomY),
                    strokeWidth = railStroke,
                    cap = StrokeCap.Round
                )

                val fraction = ((displayGain - SettingsRepository.MIN_EQ_DB) /
                    (SettingsRepository.MAX_EQ_DB - SettingsRepository.MIN_EQ_DB)).coerceIn(0f, 1f)
                val thumbY = bottomY - fraction * (bottomY - topY)

                drawLine(
                    color = activeTrackColor,
                    start = Offset(centerX, midY),
                    end = Offset(centerX, thumbY),
                    strokeWidth = activeStroke,
                    cap = StrokeCap.Round
                )

                drawCircle(
                    color = thumbColor,
                    radius = thumbRadius,
                    center = Offset(centerX, thumbY)
                )
            }
        }

        // "-" button below slider
        EqStepButton(
            symbol = "−",
            compactMode = compactMode,
            isEnabled = isEnabled,
            onClick = onDecrement,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compactMode) 1.dp else 8.dp)
                .testTag(minusTestTag)
        )

        Spacer(Modifier.height(3.dp))

        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (compactMode) 7.5.sp else 11.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun EqStepButton(
    symbol: String,
    compactMode: Boolean,
    isEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(if (compactMode) 6.dp else 10.dp)
    Box(
        modifier = modifier
            .height(if (compactMode) 22.dp else 30.dp)
            .clip(shape)
            .background(
                if (isEnabled) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = if (compactMode) 12.sp else 16.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (isEnabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun HorizontalAudioControlRow(
    @DrawableRes iconRes: Int,
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
    testTag: String
) {
    val primaryAccent = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (enabled) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "${(value * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = if (enabled) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                activeTrackColor = if (enabled) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

private fun sanitizeStepInput(raw: String): String {
    val normalized = raw.replace(',', '.')
    val builder = StringBuilder()
    var hasDot = false
    for (ch in normalized) {
        if (ch.isDigit()) {
            builder.append(ch)
        } else if (ch == '.' && !hasDot) {
            if (builder.isEmpty()) builder.append('0')
            builder.append('.')
            hasDot = true
        }
    }
    return builder.toString().take(5)
}

private fun parseStepText(text: String): Float? {
    val normalized = text.replace(',', '.').trim()
    if (normalized.isEmpty() || normalized == ".") return null
    return normalized.toFloatOrNull()?.takeIf { it > 0f }
}

private fun formatStepNumber(step: Float): String {
    val rounded = (step * 10f).roundToInt() / 10f
    return if (rounded % 1f == 0f) "${rounded.toInt()}" else String.format(java.util.Locale.US, "%.1f", rounded)
}

private fun presetLabelRes(preset: EqGenrePreset): Int = when (preset) {
    EqGenrePreset.FLAT -> R.string.eq_preset_flat
    EqGenrePreset.POP -> R.string.eq_preset_pop
    EqGenrePreset.ROCK -> R.string.eq_preset_rock
    EqGenrePreset.JAZZ -> R.string.eq_preset_jazz
    EqGenrePreset.HIP_HOP -> R.string.eq_preset_hiphop
    EqGenrePreset.EDM -> R.string.eq_preset_edm
    EqGenrePreset.CLASSICAL -> R.string.eq_preset_classical
    EqGenrePreset.ACOUSTIC -> R.string.eq_preset_acoustic
    EqGenrePreset.RNB -> R.string.eq_preset_rnb
}

private fun formatDb(db: Float): String {
    val rounded = (db * 10f).roundToInt() / 10f
    return if (rounded % 1f == 0f) "${rounded.toInt()}" else String.format(java.util.Locale.US, "%.1f", rounded)
}
