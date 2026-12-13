package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EqBandMode
import com.example.data.model.EqualizerSettings
import com.example.data.prefs.SettingsRepository
import com.example.ui.theme.MplayGold
import com.example.ui.theme.MplayGoldBright
import kotlin.math.roundToInt

@Composable
fun EqualiserScreen(
    equalizer: EqualizerSettings,
    onSetEnabled: (Boolean) -> Unit,
    onSelectMode: (EqBandMode) -> Unit,
    onBandGainChange: (EqBandMode, Int, Float) -> Unit,
    onResetMode: (EqBandMode) -> Unit
) {
    val context = LocalContext.current
    val activeMode = equalizer.activeMode
    val activeBands = equalizer.activeBands
    val frequencies = remember(activeMode) { EqualizerSettings.frequenciesFor(activeMode) }
    val modeLabel = when (activeMode) {
        EqBandMode.BANDS_3 -> stringResource(R.string.equaliser_mode_3)
        EqBandMode.BANDS_10 -> stringResource(R.string.equaliser_mode_10)
        EqBandMode.BANDS_31 -> stringResource(R.string.equaliser_mode_31)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("equaliser_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MplayGold,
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
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = stringResource(R.string.equaliser_reset_mode),
                    tint = MplayGold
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
                    .padding(horizontal = 16.dp, vertical = 14.dp),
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
                        color = if (equalizer.isEnabled) MplayGold else MaterialTheme.colorScheme.onSurface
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
                        checkedThumbColor = MplayGold,
                        checkedTrackColor = MplayGold.copy(alpha = 0.35f)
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
                        selectedContainerColor = MplayGold.copy(alpha = 0.22f),
                        selectedLabelColor = MplayGold
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("eq_mode_${mode.bandCount}")
                )
            }
        }

        // Fader Rack Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 16.dp)
            ) {
                // dB scale column
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(top = 26.dp, bottom = 26.dp, end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text("+15", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("0 dB", style = MaterialTheme.typography.labelSmall, color = MplayGold.copy(alpha = 0.8f))
                    Text("-15", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val useFillWidth = activeMode == EqBandMode.BANDS_3
                    val horizontalScrollState = rememberScrollState()

                    Row(
                        modifier = if (useFillWidth) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxHeight()
                                .horizontalScroll(horizontalScrollState)
                        },
                        horizontalArrangement = if (useFillWidth) Arrangement.SpaceEvenly else Arrangement.spacedBy(4.dp)
                    ) {
                        activeBands.forEachIndexed { index, gainDb ->
                            val freqHz = frequencies.getOrElse(index) { 1000f }
                            EqVerticalBandFader(
                                gainDb = gainDb,
                                freqLabel = EqualizerSettings.formatFrequency(freqHz),
                                isEnabled = equalizer.isEnabled,
                                onGainChange = { newGain ->
                                    onBandGainChange(activeMode, index, newGain)
                                },
                                modifier = if (useFillWidth) {
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                } else {
                                    Modifier
                                        .width(52.dp)
                                        .fillMaxHeight()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EqVerticalBandFader(
    gainDb: Float,
    freqLabel: String,
    isEnabled: Boolean,
    onGainChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnGainChange by rememberUpdatedState(onGainChange)
    var localGain by remember(gainDb) { mutableFloatStateOf(gainDb) }

    val activeTrackColor = if (isEnabled) MplayGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val thumbColor = if (isEnabled) MplayGoldBright else MaterialTheme.colorScheme.onSurfaceVariant
    val inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val rounded = (localGain * 2f).roundToInt() / 2f
        val gainText = if (rounded > 0f) "+${formatDb(rounded)}" else formatDb(rounded)

        Text(
            text = gainText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isEnabled) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (isEnabled && localGain != 0f) MplayGold else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )

        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        val paddingPx = 12.dp.toPx()
                        val usable = (height - paddingPx * 2f).coerceAtLeast(1f)
                        val fraction = 1f - ((offset.y - paddingPx) / usable).coerceIn(0f, 1f)
                        val mapped = SettingsRepository.MIN_EQ_DB +
                            fraction * (SettingsRepository.MAX_EQ_DB - SettingsRepository.MIN_EQ_DB)
                        val snapped = (mapped * 2f).roundToInt() / 2f
                        localGain = snapped
                        latestOnGainChange(snapped)
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        val paddingPx = 12.dp.toPx()
                        val usable = (height - paddingPx * 2f).coerceAtLeast(1f)
                        val fraction = 1f - ((change.position.y - paddingPx) / usable).coerceIn(0f, 1f)
                        val mapped = SettingsRepository.MIN_EQ_DB +
                            fraction * (SettingsRepository.MAX_EQ_DB - SettingsRepository.MIN_EQ_DB)
                        val snapped = (mapped * 2f).roundToInt() / 2f
                        localGain = snapped
                        latestOnGainChange(snapped)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val padY = 12.dp.toPx()
                val topY = padY
                val bottomY = (size.height - padY).coerceAtLeast(topY + 1f)
                val midY = (topY + bottomY) / 2f

                // Zero reference tick
                drawLine(
                    color = inactiveTrackColor,
                    start = Offset(centerX - 10.dp.toPx(), midY),
                    end = Offset(centerX + 10.dp.toPx(), midY),
                    strokeWidth = 1.5.dp.toPx()
                )

                // Background rail
                drawLine(
                    color = inactiveTrackColor,
                    start = Offset(centerX, topY),
                    end = Offset(centerX, bottomY),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val fraction = ((localGain - SettingsRepository.MIN_EQ_DB) /
                    (SettingsRepository.MAX_EQ_DB - SettingsRepository.MIN_EQ_DB)).coerceIn(0f, 1f)
                val thumbY = bottomY - fraction * (bottomY - topY)

                // Active segment from 0 dB center to thumb
                drawLine(
                    color = activeTrackColor,
                    start = Offset(centerX, midY),
                    end = Offset(centerX, thumbY),
                    strokeWidth = 4.5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Thumb
                drawCircle(
                    color = thumbColor,
                    radius = 9.dp.toPx(),
                    center = Offset(centerX, thumbY)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun formatDb(db: Float): String {
    return if (db % 1f == 0f) "${db.toInt()}" else String.format(java.util.Locale.US, "%.1f", db)
}
