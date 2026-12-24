package com.makd.afinity.ui.utils

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp

private const val FOCUS_ATTEMPTS = 30
private const val QUIET_STOP_ALPHA = 0.08f
private val QuietStopShape = RoundedCornerShape(12.dp)

suspend fun FocusRequester.requestFocusWhenReady(): Boolean {
    repeat(FOCUS_ATTEMPTS) {
        if (requestFocus()) return true
        withFrameNanos {}
    }
    return false
}

@Composable
fun rememberHideKeyboard(): () -> Unit {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val isTelevision = LocalIsTelevision.current
    return remember<() -> Unit>(focusManager, keyboard, isTelevision) {
        { if (isTelevision) keyboard?.hide() else focusManager.clearFocus() }
    }
}

@Composable
fun Modifier.skipFocusOnTv(): Modifier =
    if (LocalIsTelevision.current) focusProperties { canFocus = false } else this

@Composable
fun Modifier.tvPanelFocus(key: Any? = Unit, startFocus: FocusRequester? = null): Modifier {
    if (!LocalIsTelevision.current) return this
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(key) {
        if (startFocus?.requestFocusWhenReady() != true) focusRequester.requestFocusWhenReady()
    }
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
fun Modifier.scrollStopOnTv(): Modifier {
    if (!LocalIsTelevision.current) return this
    val interactionSource = remember { MutableInteractionSource() }
    return indication(interactionSource, LocalIndication.current)
        .focusable(interactionSource = interactionSource)
}

@Composable
fun Modifier.quietScrollStopOnTv(): Modifier {
    if (!LocalIsTelevision.current) return this
    val interactionSource = remember { MutableInteractionSource() }
    return tvFocusFill(
            interactionSource = interactionSource,
            shape = QuietStopShape,
            fill = MaterialTheme.colorScheme.onSurface.copy(alpha = QUIET_STOP_ALPHA),
            isOnTop = true,
        )
        .focusable(interactionSource = interactionSource)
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
