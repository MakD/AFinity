package com.makd.afinity.ui.item.components.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.ConnectedButtonGroup
import com.makd.afinity.ui.components.GroupButton
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.tv.components.TvActionButtonSize
import com.makd.afinity.ui.tv.components.TvActionSpacing
import com.makd.afinity.ui.utils.LocalIsTelevision

@Composable
internal fun PlayRestartButtons(
    text: String,
    icon: Painter?,
    onPlay: () -> Unit,
    onRestart: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    compactHeight: Dp? = null,
    tvSpacing: Dp = TvActionSpacing,
) {
    if (LocalIsTelevision.current) {
        TvPlayRestartButtons(
            text = text,
            icon = icon,
            onPlay = onPlay,
            onRestart = onRestart,
            modifier = modifier,
            enabled = enabled,
            isLoading = isLoading,
            height = compactHeight ?: TvActionButtonSize,
            spacing = tvSpacing,
        )
        return
    }

    if (onRestart != null && icon != null) {
        ConnectedButtonGroup(
            buttons =
                listOf(
                    GroupButton.Wide(text = text, icon = icon, onClick = onPlay, filled = true),
                    GroupButton.IconOnly(
                        icon = painterResource(id = R.drawable.ic_restore),
                        contentDescription = stringResource(R.string.player_restart),
                        onClick = onRestart,
                    ),
                ),
            modifier = modifier,
        )
    } else {
        DetailPrimaryButton(
            text = text,
            onClick = onPlay,
            modifier = modifier,
            icon = icon,
            enabled = enabled,
            isLoading = isLoading,
            compactHeight = compactHeight,
        )
    }
}

@Composable
private fun TvPlayRestartButtons(
    text: String,
    icon: Painter?,
    onPlay: () -> Unit,
    onRestart: (() -> Unit)?,
    modifier: Modifier,
    enabled: Boolean,
    isLoading: Boolean,
    height: Dp,
    spacing: Dp,
) {
    val playFocus = remember { FocusRequester() }
    val canRestart = onRestart != null
    var isRestartFocused by remember { mutableStateOf(false) }
    val lostFocusedRestart = remember(canRestart) { !canRestart && isRestartFocused }

    LaunchedEffect(lostFocusedRestart) {
        if (lostFocusedRestart) {
            withFrameNanos {}
            playFocus.requestFocus()
        }
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DetailPrimaryButton(
            text = text,
            onClick = onPlay,
            modifier = Modifier.focusRequester(playFocus),
            icon = icon,
            enabled = enabled,
            isLoading = isLoading,
            compactHeight = height,
        )
        if (onRestart != null) {
            TvActionButton(
                iconRes = R.drawable.ic_restore,
                label = stringResource(R.string.player_restart),
                onClick = onRestart,
                size = height,
                modifier = Modifier.onFocusChanged { isRestartFocused = it.isFocused },
            )
        }
    }
}
