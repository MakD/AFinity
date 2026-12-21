package com.makd.afinity.ui.utils

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val PRESS_STEP = 0.4f
private val HoldStep = 40.dp

@Composable
fun Modifier.scrollTextOnTv(
    state: ScrollState,
    shape: Shape,
    inset: Dp = 0.dp,
    enabled: Boolean = true,
): Modifier {
    if (!LocalIsTelevision.current) return this
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val holdStep = with(LocalDensity.current) { HoldStep.toPx() }
    return onKeyEvent { event ->
            val direction =
                when (event.key) {
                    Key.DirectionUp -> -1
                    Key.DirectionDown -> 1
                    else -> return@onKeyEvent false
                }
            val canScroll = if (direction > 0) state.canScrollForward else state.canScrollBackward
            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
            val isHeld = event.nativeKeyEvent.repeatCount > 0
            if (!canScroll) return@onKeyEvent isHeld
            scope.launch {
                if (isHeld) state.scrollBy(direction * holdStep)
                else state.animateScrollBy(direction * state.viewportSize * PRESS_STEP)
            }
            true
        }
        .padding(inset)
        .tvFocusRing(interactionSource, shape)
        .focusable(enabled = enabled, interactionSource = interactionSource)
}
