package com.makd.afinity.ui.utils

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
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

val LocalIsLeaving = compositionLocalOf { false }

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
    val isLeaving = LocalIsLeaving.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(key, isLeaving) {
        if (isLeaving) return@LaunchedEffect
        if (startFocus?.requestFocusWhenReady() != true) focusRequester.requestFocusWhenReady()
    }
    return focusRequester(focusRequester)
        .focusProperties {
            onEnter = { if (isLeaving) cancelFocusChange() }
            onExit = { if (!isLeaving) cancelFocusChange() }
        }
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
fun Modifier.quietScrollStopOnTv(
    shape: Shape = QuietStopShape,
    onClick: (() -> Unit)? = null,
): Modifier {
    if (!LocalIsTelevision.current) return this
    val interactionSource = remember { MutableInteractionSource() }
    val highlighted =
        tvFocusFill(
            interactionSource = interactionSource,
            shape = shape,
            fill = MaterialTheme.colorScheme.onSurface.copy(alpha = QUIET_STOP_ALPHA),
            isOnTop = true,
        )
    return if (onClick != null) {
        highlighted.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
    } else {
        highlighted.focusable(interactionSource = interactionSource)
    }
}

@Stable
class TvSwapFocus internal constructor() {
    internal val requester = FocusRequester()
    internal var hasFocus = false
    internal var isPending = false

    val modifier: Modifier =
        Modifier.focusRequester(requester).onFocusChanged { hasFocus = it.hasFocus }

    fun requestFocus() {
        requester.requestFocus()
    }
}

@Composable
fun rememberTvSwapFocus(shown: Any?): TvSwapFocus? {
    if (!LocalIsTelevision.current) return null
    val focus = remember { TvSwapFocus() }
    val hadFocus = remember(shown) { focus.hasFocus || focus.isPending }
    LaunchedEffect(shown) {
        if (!hadFocus) return@LaunchedEffect
        focus.isPending = true
        focus.requester.requestFocusWhenReady()
        focus.isPending = false
    }
    return focus
}

@Composable
fun Modifier.moveFocusVerticallyOnTv(sideways: Boolean = false): Modifier {
    if (!LocalIsTelevision.current) return this
    val focusManager = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        val direction =
            when {
                event.key == Key.DirectionUp -> FocusDirection.Up
                event.key == Key.DirectionDown -> FocusDirection.Down
                sideways && event.key == Key.DirectionLeft -> FocusDirection.Left
                sideways && event.key == Key.DirectionRight -> FocusDirection.Right
                else -> return@onPreviewKeyEvent false
            }
        if (event.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
        true
    }
}
