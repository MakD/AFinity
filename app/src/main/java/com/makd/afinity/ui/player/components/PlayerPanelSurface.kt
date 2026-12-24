package com.makd.afinity.ui.player.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.utils.skipFocusOnTv
import com.makd.afinity.ui.utils.tvPanelFocus

internal val PlayerPanelShape = RoundedCornerShape(28.dp)

@Composable
internal fun PlayerPanel(
    onDismiss: () -> Unit,
    maxWidth: Dp,
    maxHeight: Dp = Dp.Unspecified,
    focusKey: Any? = Unit,
    startFocus: FocusRequester? = null,
    content: @Composable () -> Unit,
) {
    PlayerPanelFrame(onDismiss = onDismiss, maxWidth = maxWidth, maxHeight = maxHeight) {
        PlayerPanelCard(
            modifier = it,
            focusKey = focusKey,
            startFocus = startFocus,
            content = content,
        )
    }
}

@Composable
internal fun PlayerPanelFrame(
    onDismiss: () -> Unit,
    maxWidth: Dp,
    maxHeight: Dp = Dp.Unspecified,
    panel: @Composable (Modifier) -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().panelBackdrop(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        panel(
            Modifier.playerOverlayInsets()
                .padding(horizontal = 24.dp)
                .widthIn(max = maxWidth)
                .heightIn(max = maxHeight),
        )
    }
}

@Composable
internal fun PlayerPanelCard(
    modifier: Modifier = Modifier,
    focusKey: Any? = Unit,
    startFocus: FocusRequester? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = PlayerPanelShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier.panelSurface(focusKey, startFocus),
        content = content,
    )
}

@Composable
internal fun Modifier.panelBackdrop(onDismiss: () -> Unit): Modifier =
    skipFocusOnTv().clickable(interactionSource = null, indication = null, onClick = onDismiss)

@Composable
internal fun Modifier.blockPanelTaps(): Modifier =
    skipFocusOnTv().clickable(interactionSource = null, indication = null) {}

@Composable
internal fun Modifier.panelSurface(
    focusKey: Any? = Unit,
    startFocus: FocusRequester? = null,
): Modifier = blockPanelTaps().tvPanelFocus(focusKey, startFocus)
