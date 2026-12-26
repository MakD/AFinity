package com.makd.afinity.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.makd.afinity.R

private const val LEAVE_MILLIS = 110
private const val ARRIVE_MILLIS = 220
private const val ARRIVE_DELAY_MILLIS = 60
private const val SMALL_SCALE = 0.8f

@Composable
fun <T> IconSwap(
    target: T,
    modifier: Modifier = Modifier,
    popsIn: (T) -> Boolean = { false },
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        transitionSpec = {
            ContentTransform(
                targetContentEnter = arrival(popsIn(targetState)),
                initialContentExit =
                    fadeOut(tween(LEAVE_MILLIS)) +
                        scaleOut(tween(LEAVE_MILLIS), targetScale = SMALL_SCALE),
                sizeTransform = null,
            )
        },
        contentAlignment = Alignment.Center,
        label = "iconSwap",
    ) { state ->
        content(state)
    }
}

private fun arrival(popsIn: Boolean): EnterTransition =
    if (popsIn) {
        fadeIn(tween(LEAVE_MILLIS))
    } else {
        fadeIn(tween(ARRIVE_MILLIS, ARRIVE_DELAY_MILLIS)) +
            scaleIn(tween(ARRIVE_MILLIS, ARRIVE_DELAY_MILLIS), initialScale = SMALL_SCALE)
    }

private enum class PlayPauseFace {
    MORPH,
    OWN_ICON,
    BUFFERING,
}

@Composable
fun PlayPauseIcon(
    isPlaying: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    @DrawableRes playIconRes: Int = R.drawable.ic_player_play_filled,
    playDescription: String? = stringResource(R.string.cd_play),
    pauseDescription: String? = stringResource(R.string.cd_pause),
    isBuffering: Boolean = false,
    bufferingIndicator: @Composable () -> Unit = {},
) {
    val hasOwnPlayIcon = playIconRes != R.drawable.ic_player_play_filled
    val face =
        when {
            isBuffering -> PlayPauseFace.BUFFERING
            hasOwnPlayIcon && !isPlaying -> PlayPauseFace.OWN_ICON
            else -> PlayPauseFace.MORPH
        }
    IconSwap(target = face, modifier = modifier) { shown ->
        when (shown) {
            PlayPauseFace.BUFFERING -> bufferingIndicator()
            PlayPauseFace.MORPH -> {
                val showsPause = isPlaying || isBuffering || hasOwnPlayIcon
                PlayPauseMorph(
                    showsPause = showsPause,
                    size = size,
                    tint = tint,
                    description = if (showsPause) pauseDescription else playDescription,
                )
            }
            PlayPauseFace.OWN_ICON ->
                Icon(
                    painter = painterResource(playIconRes),
                    contentDescription = playDescription,
                    tint = tint,
                    modifier = Modifier.size(size),
                )
        }
    }
}
