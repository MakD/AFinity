package com.makd.afinity.ui.player.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.EmphasizedEasing
import com.makd.afinity.ui.utils.LocalIsLeaving
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal const val CONTROLS_MILLIS = 300
internal const val DRAWER_ENTER_MILLIS = 360
internal const val DRAWER_EXIT_MILLIS = 220
private const val PANEL_ENTER_MILLIS = 220
private const val PANEL_EXIT_MILLIS = 150
private const val PANEL_SCALE = 0.92f
private const val NUDGE_MILLIS = 300
private const val NUDGE_PEAK_MILLIS = 110
private const val NUDGE_DEGREES = 16f
private val NudgeDistance = 9.dp
private val ControlsTravel = 24.dp

internal class ControlsMotion(
    val topEnter: EnterTransition,
    val topExit: ExitTransition,
    val bottomEnter: EnterTransition,
    val bottomExit: ExitTransition,
)

@Composable
internal fun rememberControlsMotion(): ControlsMotion {
    val travel = with(LocalDensity.current) { ControlsTravel.roundToPx() }
    return remember(travel) {
        ControlsMotion(
            topEnter = slideInVertically(tween(CONTROLS_MILLIS, 0, EmphasizedEasing)) { -travel },
            topExit = slideOutVertically(tween(CONTROLS_MILLIS)) { -travel },
            bottomEnter = slideInVertically(tween(CONTROLS_MILLIS, 0, EmphasizedEasing)) { travel },
            bottomExit = slideOutVertically(tween(CONTROLS_MILLIS)) { travel },
        )
    }
}

@Composable
internal fun PlayerPanelVisibility(
    visible: Boolean,
    transformOrigin: TransformOrigin = TransformOrigin.Center,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    LeavingAwareVisibility(
        visible = visible,
        enter =
            fadeIn(tween(PANEL_ENTER_MILLIS)) +
                scaleIn(
                    animationSpec = tween(PANEL_ENTER_MILLIS, 0, EmphasizedEasing),
                    initialScale = PANEL_SCALE,
                    transformOrigin = transformOrigin,
                ),
        exit =
            fadeOut(tween(PANEL_EXIT_MILLIS)) +
                scaleOut(
                    animationSpec = tween(PANEL_EXIT_MILLIS),
                    targetScale = PANEL_SCALE,
                    transformOrigin = transformOrigin,
                ),
        content = content,
    )
}

@Composable
internal fun PlayerDrawerVisibility(
    visible: Boolean,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    LeavingAwareVisibility(
        visible = visible,
        enter = fadeIn(tween(DRAWER_ENTER_MILLIS)),
        exit = fadeOut(tween(DRAWER_EXIT_MILLIS)),
        content = content,
    )
}

@Composable
private fun LeavingAwareVisibility(
    visible: Boolean,
    enter: EnterTransition,
    exit: ExitTransition,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    AnimatedVisibility(visible = visible, enter = enter, exit = exit) {
        val isLeaving = transition.targetState == EnterExitState.PostExit
        CompositionLocalProvider(LocalIsLeaving provides isLeaving) {
            Box(
                modifier = Modifier.onPreviewKeyEvent { isLeaving }.ignoresTouches(isLeaving),
                propagateMinConstraints = true,
            ) {
                content()
            }
        }
    }
}

private class Held<T>(var value: T)

@Composable
internal fun <T> heldWhileLeaving(value: T): T {
    val held = remember { Held(value) }
    if (!LocalIsLeaving.current) held.value = value
    return held.value
}

private fun Modifier.ignoresTouches(isIgnoring: Boolean): Modifier =
    pointerInput(isIgnoring) {
        if (!isIgnoring) return@pointerInput
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }

@Stable
internal class SkipNudge(private val scope: CoroutineScope, private val direction: Float) {
    private val progress = Animatable(0f)

    val modifier: Modifier = Modifier.graphicsLayer {
        translationX = NudgeDistance.toPx() * direction * progress.value
        rotationZ = NUDGE_DEGREES * direction * progress.value
    }

    fun play() {
        scope.launch {
            progress.animateTo(
                targetValue = 0f,
                animationSpec =
                    keyframes {
                        durationMillis = NUDGE_MILLIS
                        1f at NUDGE_PEAK_MILLIS using FastOutSlowInEasing
                    },
            )
        }
    }
}

@Composable
internal fun rememberSkipNudge(isForward: Boolean): SkipNudge {
    val scope = rememberCoroutineScope()
    return remember(scope, isForward) { SkipNudge(scope, if (isForward) 1f else -1f) }
}
