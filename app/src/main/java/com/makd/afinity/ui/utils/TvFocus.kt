package com.makd.afinity.ui.utils

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager

private const val FOCUS_ATTEMPTS = 30

suspend fun FocusRequester.requestFocusWhenReady(): Boolean {
    repeat(FOCUS_ATTEMPTS) {
        if (requestFocus()) return true
        withFrameNanos {}
    }
    return false
}

@Composable
fun Modifier.skipFocusOnTv(): Modifier =
    if (LocalIsTelevision.current) focusProperties { canFocus = false } else this

@Composable
fun Modifier.tvPanelFocus(key: Any? = Unit): Modifier {
    if (!LocalIsTelevision.current) return this
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(key) { focusRequester.requestFocusWhenReady() }
    return focusRequester(focusRequester)
        .focusProperties { onExit = { cancelFocusChange() } }
        .focusGroup()
}

@Composable
fun Modifier.takeFocusOnTv(enabled: Boolean): Modifier {
    if (!LocalIsTelevision.current || !enabled) return this
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequester) { focusRequester.requestFocusWhenReady() }
    return focusRequester(focusRequester).focusGroup()
}

@Composable
fun Modifier.moveFocusVerticallyOnTv(): Modifier {
    if (!LocalIsTelevision.current) return this
    val focusManager = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        val direction =
            when (event.key) {
                Key.DirectionUp -> FocusDirection.Up
                Key.DirectionDown -> FocusDirection.Down
                else -> return@onPreviewKeyEvent false
            }
        if (event.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
        true
    }
}
