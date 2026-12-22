package com.makd.afinity.ui.tv.audio

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.player.components.BufferingIndicator
import com.makd.afinity.ui.theme.isDarkSurface
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.tv.components.TvActionButtonSize
import com.makd.afinity.ui.tv.components.TvActionSpacing
import com.makd.afinity.ui.utils.tvFocusFill

private const val FOCUSED_PLAY_SCALE = 1.12f
private const val UNAVAILABLE_ALPHA = 0.38f
private const val VALUE_CONTAINER_ALPHA = 0.88f
private val PlayButtonSize = 60.dp
private val PlayButtonShape = RoundedCornerShape(24.dp)

@Composable
internal fun TvAudioButtonRow(
    start: @Composable RowScope.() -> Unit,
    center: @Composable RowScope.() -> Unit,
    end: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().height(PlayButtonSize + 12.dp)) {
        ButtonGroup(modifier = Modifier.align(Alignment.CenterStart), content = start)
        ButtonGroup(modifier = Modifier.align(Alignment.Center), content = center)
        ButtonGroup(modifier = Modifier.align(Alignment.CenterEnd), content = end)
    }
}

@Composable
private fun ButtonGroup(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(TvActionSpacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun TvAudioPlayButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isDark = isDarkSurface()
    val containerColor = if (isDark) Color.White else MaterialTheme.colorScheme.primary
    val contentColor = if (isDark) Color.Black else MaterialTheme.colorScheme.onPrimary
    val label = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play)
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale =
        animateFloatAsState(
            targetValue = if (isFocused) FOCUSED_PLAY_SCALE else 1f,
            label = "tvPlayButtonScale",
        )

    Box(
        modifier =
            modifier
                .padding(horizontal = 8.dp)
                .size(PlayButtonSize)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clip(PlayButtonShape)
                .background(containerColor)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (isBuffering && isPlaying) {
            BufferingIndicator(size = 28.dp, strokeWidth = 3.dp, color = contentColor)
        } else {
            Icon(
                painter =
                    painterResource(
                        if (isPlaying) R.drawable.ic_player_pause_filled
                        else R.drawable.ic_player_play_filled,
                    ),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@Composable
internal fun TvTransportButton(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
    isAvailable: Boolean = true,
    isActive: Boolean = false,
) {
    val color =
        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    TvActionButton(
        iconRes = iconRes,
        label = label,
        onClick = { if (isAvailable) onClick() },
        size = TvActionButtonSize,
        iconTint = if (isAvailable) color else color.copy(alpha = UNAVAILABLE_ALPHA),
        showsLabel = false,
    )
}

@Composable
internal fun TvAudioValueButton(
    value: String,
    description: String,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier.height(TvActionButtonSize)
                .widthIn(min = TvActionButtonSize)
                .clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                        alpha = VALUE_CONTAINER_ALPHA,
                    ),
                )
                .tvFocusFill(interactionSource, CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { contentDescription = description }
                .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color =
                if (isActive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
