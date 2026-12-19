package com.makd.afinity.ui.player.components

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.makd.afinity.ui.utils.skipFocusOnTv
import com.makd.afinity.ui.utils.tvPanelFocus

@Composable
internal fun Modifier.panelBackdrop(onDismiss: () -> Unit): Modifier =
    skipFocusOnTv().clickable(interactionSource = null, indication = null, onClick = onDismiss)

@Composable
internal fun Modifier.panelSurface(focusKey: Any? = Unit): Modifier =
    skipFocusOnTv().clickable(interactionSource = null, indication = null) {}.tvPanelFocus(focusKey)
