package com.makd.afinity.ui.audiobookshelf.player.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinitySheetTitle
import com.makd.afinity.ui.components.formatClock
import com.makd.afinity.ui.player.components.PlayerSheet
import com.makd.afinity.ui.player.components.rememberSleepTimerRemainingMs
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.skipFocusOnTv

private const val SLEEP_TIMER_ADJUST_MINUTES = 5
private const val MIN_SLEEP_TIMER_REMAINING_MS = 60_000L

@Composable
fun SleepTimerDialog(
    currentTimerEndTime: Long?,
    onTimerSelected: (Int) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    chapterCount: Int = 0,
    currentChapterIndex: Int = -1,
    isPodcast: Boolean = false,
    chapterTargetRemainingSeconds: (Int) -> Double? = { null },
    onChapterTimerSelected: (Int) -> Unit = {},
    activeChapterTarget: Int? = null,
    activeTargetRemainingSeconds: Double? = null,
    onAdjustMinutes: (Int) -> Unit = {},
    onAdjustChapters: (Int) -> Unit = {},
) {
    val isTelevision = LocalIsTelevision.current
    val timerOptions = listOf(5, 10, 15, 30, 45, 60, 90, 120)

    val durationRemainingMs = rememberSleepTimerRemainingMs(currentTimerEndTime)
    val isDurationTimerActive = currentTimerEndTime != null && durationRemainingMs > 0L
    val isChapterTimerActive = activeTargetRemainingSeconds != null
    val isTimerActive = isDurationTimerActive || isChapterTimerActive
    val remainingMs =
        if (isChapterTimerActive) (activeTargetRemainingSeconds * 1000).toLong()
        else durationRemainingMs

    var extraChapters by remember { mutableIntStateOf(0) }

    PlayerSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.player_sleep_timer_title),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 48.dp),
        ) {
            AfinitySheetTitle(
                text = stringResource(R.string.player_sleep_timer_title),
                horizontalPadding = 0.dp,
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (isTimerActive) {
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(20.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_timer),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text =
                                stringResource(
                                    R.string.player_time_left,
                                    formatClock(remainingMs),
                                ),
                            style =
                                MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (isChapterTimerActive && activeChapterTarget != null) {
                            SleepTimerAdjustRow(
                                label =
                                    stringResource(
                                        if (isPodcast) R.string.abs_sleep_timer_adjust_episode
                                        else R.string.abs_sleep_timer_adjust_chapter,
                                    ),
                                decreaseDescription =
                                    stringResource(R.string.cd_sleep_timer_chapter_earlier),
                                increaseDescription =
                                    stringResource(R.string.cd_sleep_timer_chapter_later),
                                canDecrease =
                                    activeChapterTarget > currentChapterIndex.coerceAtLeast(0),
                                canIncrease = activeChapterTarget < chapterCount - 1,
                                onDecrease = { onAdjustChapters(-1) },
                                onIncrease = { onAdjustChapters(1) },
                            )
                        } else if (isDurationTimerActive) {
                            SleepTimerAdjustRow(
                                label =
                                    stringResource(
                                        R.string.abs_minutes_fmt,
                                        SLEEP_TIMER_ADJUST_MINUTES,
                                    ),
                                decreaseDescription =
                                    stringResource(
                                        R.string.cd_sleep_timer_less_minutes_fmt,
                                        SLEEP_TIMER_ADJUST_MINUTES,
                                    ),
                                increaseDescription =
                                    stringResource(
                                        R.string.cd_sleep_timer_more_minutes_fmt,
                                        SLEEP_TIMER_ADJUST_MINUTES,
                                    ),
                                canDecrease = durationRemainingMs > MIN_SLEEP_TIMER_REMAINING_MS,
                                canIncrease = true,
                                onDecrease = { onAdjustMinutes(-SLEEP_TIMER_ADJUST_MINUTES) },
                                onIncrease = { onAdjustMinutes(SLEEP_TIMER_ADJUST_MINUTES) },
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                onCancelTimer()
                                if (isTelevision) onDismiss()
                            },
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(painterResource(id = R.drawable.ic_timer_off), null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.abs_sleep_timer_stop))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    stringResource(R.string.abs_sleep_timer_set_new),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            val chapterRemaining = chapterTargetRemainingSeconds(extraChapters)
            if (chapterRemaining != null) {
                val maxExtra =
                    if (chapterCount > 0 && currentChapterIndex >= 0)
                        chapterCount - 1 - currentChapterIndex
                    else 0

                ChapterTimerRow(
                    label =
                        stringResource(
                            if (isPodcast) R.string.abs_sleep_timer_end_of_episode
                            else R.string.abs_sleep_timer_end_of_chapter,
                        ),
                    extraChapters = extraChapters,
                    canDecrease = extraChapters > 0,
                    canIncrease = extraChapters < maxExtra,
                    remainingSeconds = chapterRemaining,
                    selected = activeChapterTarget != null,
                    onDecrease = { extraChapters = (extraChapters - 1).coerceAtLeast(0) },
                    onIncrease = { extraChapters = (extraChapters + 1).coerceAtMost(maxExtra) },
                    onClick = { onChapterTimerSelected(extraChapters) },
                )

                Spacer(modifier = Modifier.height(16.dp))
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(timerOptions, key = { it }) { minutes ->
                    TimerTile(minutes = minutes, onClick = { onTimerSelected(minutes) })
                }
            }
        }
    }
}

@Composable
private fun SleepTimerAdjustRow(
    label: String,
    decreaseDescription: String,
    increaseDescription: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val isTelevision = LocalIsTelevision.current
    Row(
        modifier = Modifier.padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = { if (canDecrease) onDecrease() },
            enabled = canDecrease || isTelevision,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_minus),
                contentDescription = decreaseDescription,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        IconButton(
            onClick = { if (canIncrease) onIncrease() },
            enabled = canIncrease || isTelevision,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_plus),
                contentDescription = increaseDescription,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ChapterTimerRow(
    label: String,
    extraChapters: Int,
    canDecrease: Boolean,
    canIncrease: Boolean,
    remainingSeconds: Double,
    selected: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onClick: () -> Unit,
) {
    val isTelevision = LocalIsTelevision.current
    val countKeys =
        if (isTelevision) {
            Modifier.onPreviewKeyEvent { event ->
                val change =
                    when (event.key) {
                        Key.DirectionLeft -> onDecrease
                        Key.DirectionRight -> onIncrease
                        else -> return@onPreviewKeyEvent false
                    }
                if (event.type == KeyEventType.KeyDown) change()
                true
            }
        } else {
            Modifier
        }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .then(countKeys)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                )
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (extraChapters > 0) "$label +$extraChapters" else label,
                style = MaterialTheme.typography.bodyLarge,
                color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text =
                    stringResource(
                        R.string.player_time_left,
                        formatClock((remainingSeconds * 1000).toLong()),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(
            onClick = onDecrease,
            enabled = canDecrease,
            modifier = Modifier.skipFocusOnTv(),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_minus),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = onIncrease,
            enabled = canIncrease,
            modifier = Modifier.skipFocusOnTv(),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_plus),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun TimerTile(minutes: Int, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier.aspectRatio(1.2f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = minutes.toString(),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.unit_minutes_short),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
