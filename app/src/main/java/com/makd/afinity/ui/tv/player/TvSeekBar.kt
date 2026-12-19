package com.makd.afinity.ui.tv.player

import androidx.annotation.OptIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.ui.livetv.components.LiveBadge
import com.makd.afinity.ui.player.PlayerViewModel
import com.makd.afinity.ui.player.components.SeekBarAnchor
import com.makd.afinity.ui.player.components.SeekTimeLabel

private val TrackHeight = 6.dp
private val BarHeight = 22.dp

@OptIn(UnstableApi::class)
@Composable
internal fun TvSeekBar(
    uiState: PlayerViewModel.PlayerUiState,
    playbackProgress: State<PlayerViewModel.PlaybackProgress>,
    seekBarAnchor: SeekBarAnchor,
    modifier: Modifier = Modifier,
    onFocusChange: ((Boolean) -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (uiState.isLiveChannel) {
            Box(
                modifier =
                    Modifier.weight(1f)
                        .height(TrackHeight)
                        .background(Color.Red.copy(alpha = 0.8f), RoundedCornerShape(3.dp)),
            )
            LiveBadge()
        } else {
            val position: () -> Long = {
                if (uiState.isSeeking) uiState.seekPosition
                else playbackProgress.value.currentPosition
            }
            SeekTrack(
                uiState = uiState,
                position = position,
                buffered = { playbackProgress.value.bufferedPosition },
                seekBarAnchor = seekBarAnchor,
                onFocusChange = onFocusChange,
                modifier = Modifier.weight(1f),
            )
            SeekTimeLabel(
                position = position,
                duration = uiState.duration,
                showRemainingTime = uiState.showRemainingTime,
                style = LocalTextStyle.current.copy(fontSize = 14.sp, fontFeatureSettings = "tnum"),
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun SeekTrack(
    uiState: PlayerViewModel.PlayerUiState,
    position: () -> Long,
    buffered: () -> Long,
    seekBarAnchor: SeekBarAnchor,
    onFocusChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val anchorOwner = remember { Any() }
    val currentOnFocusChange by rememberUpdatedState(onFocusChange)
    DisposableEffect(seekBarAnchor) {
        onDispose {
            seekBarAnchor.release(anchorOwner)
            currentOnFocusChange?.invoke(false)
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val thumbRadius =
        animateDpAsState(
            targetValue = if (focused || uiState.isSeeking) 10.dp else 6.dp,
            label = "seekThumb",
        )
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val duration = uiState.duration.coerceAtLeast(0L)
    val fractionOf: (Long) -> Float = { time ->
        if (duration > 0L) (time.toFloat() / duration).coerceIn(0f, 1f) else 0f
    }
    val focusModifier =
        if (onFocusChange != null) {
            Modifier.onFocusChanged { currentOnFocusChange?.invoke(it.hasFocus) }
                .focusable(interactionSource = interactionSource)
        } else {
            Modifier
        }

    Canvas(
        modifier =
            modifier
                .height(BarHeight)
                .onGloballyPositioned { seekBarAnchor.report(anchorOwner, it.boundsInWindow()) }
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(fractionOf(position()), 0f..1f)
                }
                .then(focusModifier),
    ) {
        val played = fractionOf(position()) * size.width
        val bufferedEnd = fractionOf(buffered()) * size.width
        drawTrack(Color.White.copy(alpha = 0.3f), 0f, size.width)
        drawTrack(Color.White.copy(alpha = 0.55f), played, bufferedEnd)
        drawTrack(primary, 0f, played)
        val markerRadius = 2.dp.toPx()
        if (duration > 0L && size.width > markerRadius * 2) {
            uiState.chapters.forEach { chapter ->
                val x = fractionOf(chapter.startPosition) * size.width
                drawCircle(
                    color =
                        if (x < played) onPrimary.copy(alpha = 0.85f)
                        else Color.White.copy(alpha = 0.8f),
                    radius = markerRadius,
                    center = Offset(x.coerceIn(markerRadius, size.width - markerRadius), center.y),
                )
            }
        }
        drawCircle(
            color = primary,
            radius = thumbRadius.value.toPx(),
            center = Offset(played, center.y),
        )
    }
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
