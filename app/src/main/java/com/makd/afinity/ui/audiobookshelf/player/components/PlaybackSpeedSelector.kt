package com.makd.afinity.ui.audiobookshelf.player.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityIconButton as FilledIconButton
import com.makd.afinity.ui.components.AfinitySlider
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.player.components.PlayerSheet
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.skipFocusOnTv
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val SPEED_STEPS_PER_UNIT = 20f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSpeedSelector(
    currentSpeed: Float,
    onSpeedSelected: (Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberAfinitySheetState()
    val coroutineScope = rememberCoroutineScope()
    val isTelevision = LocalIsTelevision.current
    val hideSheet: () -> Unit = {
        if (isTelevision) {
            onDismiss()
        } else {
            coroutineScope.launch {
                sheetState.hide()
                onDismiss()
            }
        }
    }

    val presets = listOf(0.5f, 0.75f, 1.0f, 1.1f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
    val changeByStep: (Int) -> Unit = { direction ->
        val steps = (currentSpeed * SPEED_STEPS_PER_UNIT).roundToInt() + direction
        onSpeedSelected(
            (steps / SPEED_STEPS_PER_UNIT).coerceIn(presets.first(), presets.last()),
        )
    }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        val index = presets.indexOfFirst { it == currentSpeed }
        if (index != -1) {
            listState.scrollToItem((index - 1).coerceAtLeast(0))
        }
    }

    PlayerSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.abs_playback_speed_label),
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.abs_playback_speed_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                letterSpacing = 2.sp,
            )
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "${formatSpeed(currentSpeed)}x",
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                FilledIconButton(
                    onClick = {
                        if (isTelevision) {
                            changeByStep(-1)
                        } else {
                            val prev =
                                presets.lastOrNull { it < currentSpeed - 0.01f } ?: presets.first()
                            onSpeedSelected(prev)
                        }
                    },
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_minus),
                        contentDescription = stringResource(R.string.cd_abs_previous_preset),
                    )
                }

                AfinitySlider(
                    value = currentSpeed,
                    onValueChange = { value ->
                        val snapped =
                            (value * SPEED_STEPS_PER_UNIT).roundToInt() / SPEED_STEPS_PER_UNIT
                        onSpeedSelected(snapped)
                    },
                    onValueChangeFinished = hideSheet,
                    valueRange = presets.first()..presets.last(),
                    modifier = Modifier.weight(1f).skipFocusOnTv(),
                )

                FilledIconButton(
                    onClick = {
                        if (isTelevision) {
                            changeByStep(1)
                        } else {
                            val next =
                                presets.firstOrNull { it > currentSpeed + 0.01f } ?: presets.last()
                            onSpeedSelected(next)
                        }
                    },
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_plus),
                        contentDescription = stringResource(R.string.cd_abs_next_preset),
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 0.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(presets, key = { it }) { speed ->
                    PresetSpeedItem(
                        speed = speed,
                        isSelected = speed == currentSpeed,
                        onClick = {
                            onSpeedSelected(speed)
                            hideSheet()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetSpeedItem(speed: Float, isSelected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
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
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = formatSpeed(speed),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color =
                    if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (speed == 1.0f) {
            Text(
                text = stringResource(R.string.abs_speed_normal),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(text = " ", style = MaterialTheme.typography.labelSmall)
        }
    }
}

internal fun formatSpeed(speed: Float): String {
    return if (speed == speed.toLong().toFloat()) "${speed.toLong()}" else "$speed"
}
