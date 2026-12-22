package com.makd.afinity.ui.player.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.player.common.EQ_BAND_LABELS
import com.makd.afinity.player.common.EQ_MAX_DB
import com.makd.afinity.player.common.EQ_MIN_DB
import com.makd.afinity.player.common.EqualizerPreset
import com.makd.afinity.player.common.EqualizerState
import com.makd.afinity.ui.components.AfinitySheetTitle
import com.makd.afinity.ui.components.AfinitySlider
import com.makd.afinity.ui.components.AfinitySwitch
import com.makd.afinity.ui.utils.LocalIsTelevision
import kotlin.math.roundToInt

@Composable
fun EqualizerBottomSheet(
    state: EqualizerState,
    onEnabled: (Boolean) -> Unit,
    onPresetSelected: (EqualizerPreset) -> Unit,
    onBandChanged: (bandIndex: Int, gainDb: Int) -> Unit,
    onVolumeBoostChanged: (Int) -> Unit,
    onDismiss: () -> Unit,
    skipSilenceEnabled: Boolean = false,
    onSkipSilenceToggle: ((Boolean) -> Unit)? = null,
    presets: List<EqualizerPreset> = EqualizerPreset.SPOKEN_WORD,
) {
    PlayerSheet(onDismissRequest = onDismiss, title = stringResource(R.string.cd_equalizer)) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 48.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AfinitySheetTitle(
                    text = stringResource(R.string.cd_equalizer),
                    horizontalPadding = 0.dp,
                    modifier = Modifier.weight(1f).padding(end = 16.dp),
                )
                AfinitySwitch(checked = state.isEnabled, onCheckedChange = onEnabled)
            }

            Spacer(modifier = Modifier.height(16.dp))

            val presetsToShow =
                if (state.currentPreset == EqualizerPreset.CUSTOM) {
                    listOf(EqualizerPreset.CUSTOM) + presets
                } else {
                    presets
                }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 0.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(presetsToShow, key = { it.name }) { preset ->
                    PresetChip(
                        preset = preset,
                        isSelected = preset == state.currentPreset,
                        onClick =
                            if (preset != EqualizerPreset.CUSTOM) {
                                { onPresetSelected(preset) }
                            } else null,
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (LocalIsTelevision.current) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    state.bandGains.forEachIndexed { index, gain ->
                        BandRow(
                            label = EQ_BAND_LABELS[index],
                            gainDb = gain,
                            isEnabled = state.isEnabled,
                            onGainChanged = { db -> onBandChanged(index, db) },
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.bandGains.forEachIndexed { index, gain ->
                        BandColumn(
                            label = EQ_BAND_LABELS[index],
                            gainDb = gain,
                            isEnabled = state.isEnabled,
                            onGainChanged = { db -> onBandChanged(index, db) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (onSkipSilenceToggle != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 24.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                        Text(
                            text = stringResource(R.string.abs_skip_silence),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.abs_skip_silence_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AfinitySwitch(
                        checked = skipSilenceEnabled,
                        onCheckedChange = onSkipSilenceToggle,
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.abs_volume_boost),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text =
                        if (state.volumeBoostDb > 0)
                            stringResource(
                                R.string.unit_decibels_fmt,
                                "+${state.volumeBoostDb}",
                            )
                        else stringResource(R.string.state_toggle_off),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color =
                        if (state.volumeBoostDb > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            AfinitySlider(
                value = state.volumeBoostDb.toFloat(),
                onValueChange = { onVolumeBoostChanged(it.roundToInt()) },
                valueRange = 0f..10f,
                steps = 9,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.unit_decibels_fmt, "0"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.unit_decibels_fmt, "+10"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PresetChip(
    preset: EqualizerPreset,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.clip(RoundedCornerShape(50))
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent,
                )
                .border(
                    BorderStroke(
                        1.dp,
                        if (isSelected) Color.Transparent
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    RoundedCornerShape(50),
                )
                .then(
                    if (onClick != null)
                        Modifier.selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = onClick,
                        )
                    else Modifier,
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = preset.displayName,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color =
                if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun gainText(gainDb: Int): String = if (gainDb > 0) "+$gainDb" else "$gainDb"

@Composable
private fun BandRow(
    label: String,
    gainDb: Int,
    isEnabled: Boolean,
    onGainChanged: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(56.dp),
        )
        AfinitySlider(
            value = gainDb.toFloat(),
            onValueChange = { onGainChanged(it.roundToInt()) },
            valueRange = EQ_MIN_DB.toFloat()..EQ_MAX_DB.toFloat(),
            steps = EQ_MAX_DB - EQ_MIN_DB - 1,
            enabled = isEnabled,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = gainText(gainDb),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color =
                if (isEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(32.dp),
        )
    }
}

@Composable
private fun BandColumn(
    label: String,
    gainDb: Int,
    isEnabled: Boolean,
    onGainChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = gainText(gainDb),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color =
                if (isEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        AfinitySlider(
            value = gainDb.toFloat(),
            onValueChange = { onGainChanged(it.roundToInt()) },
            valueRange = EQ_MIN_DB.toFloat()..EQ_MAX_DB.toFloat(),
            enabled = isEnabled,
            modifier =
                Modifier.weight(1f)
                    .padding(vertical = 12.dp)
                    .layout { measurable, constraints ->
                        val placeable =
                            measurable.measure(
                                Constraints(
                                    minWidth = constraints.minHeight,
                                    maxWidth = constraints.maxHeight,
                                    minHeight = constraints.minWidth,
                                    maxHeight = constraints.maxWidth,
                                ),
                            )
                        layout(placeable.height, placeable.width) {
                            placeable.place(
                                x = -(placeable.width / 2 - placeable.height / 2),
                                y = -(placeable.height / 2 - placeable.width / 2),
                            )
                        }
                    }
                    .graphicsLayer {
                        rotationZ = -90f
                        transformOrigin = TransformOrigin.Center
                    },
        )

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
