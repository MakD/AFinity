package com.makd.afinity.ui.tv.audio

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.formatClock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private const val STEPS_PER_TRACK = 40
private const val MIN_STEP_MS = 5_000L
private const val MAX_STEP_MS = 60_000L
private val SettleTime = 1.seconds
private val TrackHeight = 4.dp
private val BarHeight = 22.dp

@Composable
internal fun TvAudioSeekBar(
    position: () -> Long,
    bufferedPosition: () -> Long,
    duration: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    timeRowCenter: @Composable () -> Unit = {},
) {
    var target by remember(duration) { mutableStateOf<Long?>(null) }
    var isSettling by remember(duration) { mutableStateOf(false) }
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentPosition by rememberUpdatedState(position)
    val shownPosition = { target ?: currentPosition() }

    LaunchedEffect(isSettling, target) {
        if (!isSettling) return@LaunchedEffect
        delay(SettleTime)
        target = null
        isSettling = false
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val thumbRadius = animateDpAsState(if (isFocused) 10.dp else 6.dp, label = "audioSeekThumb")
    val activeColor = MaterialTheme.colorScheme.onSurface
    val fractionOf = { time: Long ->
        if (duration > 0L) (time.toFloat() / duration).coerceIn(0f, 1f) else 0f
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier =
                Modifier.fillMaxWidth()
                    .height(BarHeight)
                    .semantics {
                        progressBarRangeInfo =
                            ProgressBarRangeInfo(fractionOf(shownPosition()), 0f..1f)
                    }
                    .onKeyEvent { event ->
                        val direction =
                            when (event.key) {
                                Key.DirectionLeft -> -1
                                Key.DirectionRight -> 1
                                else -> return@onKeyEvent false
                            }
                        if (duration <= 0L) return@onKeyEvent true
                        if (event.type == KeyEventType.KeyDown) {
                            isSettling = false
                            val step =
                                (duration / STEPS_PER_TRACK).coerceIn(MIN_STEP_MS, MAX_STEP_MS)
                            target = (shownPosition() + direction * step).coerceIn(0L, duration)
                        } else if (event.type == KeyEventType.KeyUp) {
                            target?.let(currentOnSeek)
                            isSettling = true
                        }
                        true
                    }
                    .focusable(interactionSource = interactionSource),
        ) {
            val played = fractionOf(shownPosition()) * size.width
            val buffered = fractionOf(bufferedPosition()) * size.width
            drawTrack(activeColor.copy(alpha = 0.22f), 0f, size.width)
            drawTrack(activeColor.copy(alpha = 0.4f), played, buffered)
            drawTrack(activeColor, 0f, played)
            drawCircle(
                color = activeColor,
                radius = thumbRadius.value.toPx(),
                center = Offset(played, center.y),
            )
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            TimeText(time = shownPosition, modifier = Modifier.align(Alignment.CenterStart))
            Box(modifier = Modifier.align(Alignment.Center)) { timeRowCenter() }
            TimeText(time = { duration }, modifier = Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun TimeText(time: () -> Long, modifier: Modifier = Modifier) {
    Text(
        text = formatClock(time()),
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

private fun DrawScope.drawTrack(color: Color, start: Float, end: Float) {
    if (end <= start) return
    val height = TrackHeight.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(start, center.y - height / 2f),
        size = Size(end - start, height),
        cornerRadius = CornerRadius(height / 2f),
    )
}
