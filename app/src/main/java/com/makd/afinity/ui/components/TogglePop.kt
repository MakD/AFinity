package com.makd.afinity.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.utils.LocalIsTelevision
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val POP_MILLIS = 380
private const val POP_PEAK_MILLIS = 160
private const val POP_DIP_MILLIS = 274
private const val POP_START_SCALE = 0.6f
private const val POP_PEAK_SCALE = 1.24f
private const val POP_DIP_SCALE = 0.95f
private const val RELEASE_MILLIS = 160
private const val RELEASE_START_SCALE = 0.86f
private const val RING_MILLIS = 420
private const val RING_START_SCALE = 0.7f
private const val RING_END_SCALE = 1.75f
private const val RING_ALPHA = 0.7f
private val RingStroke = 2.dp
private val PopEasing = CubicBezierEasing(0.2f, 0.7f, 0.3f, 1f)
private val RingEasing = CubicBezierEasing(0.2f, 0.6f, 0.3f, 1f)

@Stable
class TogglePop internal constructor(private val haptics: HapticFeedback?) {
    private val scale = Animatable(1f)
    private val ring = Animatable(1f)
    private var playsNext = false

    fun onTap() {
        playsNext = true
        haptics?.performHapticFeedback(HapticFeedbackType.ContextClick)
    }

    internal fun expectArrival() {
        playsNext = true
    }

    internal suspend fun play(isOn: Boolean) {
        val shouldPlay = playsNext
        playsNext = false
        if (!shouldPlay) {
            scale.snapTo(1f)
            ring.snapTo(1f)
            return
        }
        if (!isOn) {
            ring.snapTo(1f)
            scale.snapTo(RELEASE_START_SCALE)
            scale.animateTo(1f, tween(RELEASE_MILLIS, easing = LinearEasing))
            return
        }
        coroutineScope {
            launch {
                ring.snapTo(0f)
                ring.animateTo(1f, tween(RING_MILLIS, easing = RingEasing))
            }
            launch {
                scale.snapTo(POP_START_SCALE)
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec =
                        keyframes {
                            durationMillis = POP_MILLIS
                            POP_START_SCALE at 0 using PopEasing
                            POP_PEAK_SCALE at POP_PEAK_MILLIS using FastOutSlowInEasing
                            POP_DIP_SCALE at POP_DIP_MILLIS using LinearOutSlowInEasing
                        },
                )
            }
        }
    }

    internal fun icon(): Modifier = Modifier.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }

    internal fun ring(color: Color, iconSize: Dp): Modifier = Modifier.drawBehind {
        val progress = ring.value
        if (progress < 1f) {
            val ringScale = RING_START_SCALE + (RING_END_SCALE - RING_START_SCALE) * progress
            drawCircle(
                color = color,
                radius = iconSize.toPx() / 2f * ringScale,
                alpha = RING_ALPHA * (1f - progress),
                style = Stroke(RingStroke.toPx() * ringScale),
            )
        }
    }
}

@Composable
fun rememberTogglePop(isOn: Boolean): TogglePop {
    val haptics = LocalHapticFeedback.current.takeUnless { LocalIsTelevision.current }
    val pop = remember(haptics) { TogglePop(haptics) }
    LaunchedEffect(pop, isOn) { pop.play(isOn) }
    return pop
}

@Composable
fun rememberArrivalPop(isUnderway: Boolean, hasArrived: Boolean): TogglePop {
    val pop = remember { TogglePop(haptics = null) }
    LaunchedEffect(pop, isUnderway, hasArrived) {
        if (isUnderway) pop.expectArrival() else pop.play(hasArrived)
    }
    return pop
}
