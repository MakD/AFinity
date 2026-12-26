package com.makd.afinity.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val REVEAL_MILLIS = 260
private const val SPINNER_FADE_MILLIS = 200
private const val SPINNER_DELAY_MILLIS = 700
private val DetailHeaderSpacing = 16.dp

val LocalDetailReveal = compositionLocalOf<State<Float>?> { null }

@Composable
fun rememberDetailReveal(isLoaded: Boolean): State<Float> =
    animateFloatAsState(
        targetValue = if (isLoaded) 1f else 0f,
        animationSpec = tween(REVEAL_MILLIS),
        label = "detailReveal",
    )

@Composable
fun Modifier.detailReveal(reveal: State<Float>? = LocalDetailReveal.current): Modifier {
    if (reveal == null) return this
    val isRevealing by remember(reveal) { derivedStateOf { reveal.value < 1f } }
    if (!isRevealing) return this
    return graphicsLayer {
        alpha = reveal.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

@Composable
fun DetailHeader(
    isLoaded: Boolean,
    title: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = DetailHeaderSpacing,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        title()
        if (isLoaded) {
            Column(
                modifier = Modifier.fillMaxWidth().detailReveal(),
                verticalArrangement = Arrangement.spacedBy(spacing),
                content = content,
            )
        } else {
            DetailContentLoading()
        }
    }
}

@Composable
fun DetailContentLoading() {
    val spinnerAlpha = remember { Animatable(0f) }
    LaunchedEffect(spinnerAlpha) {
        spinnerAlpha.animateTo(
            targetValue = 1f,
            animationSpec =
                tween(
                    durationMillis = SPINNER_FADE_MILLIS,
                    delayMillis = SPINNER_DELAY_MILLIS,
                ),
        )
    }
    ScreenSpinner(
        modifier = Modifier.padding(vertical = 48.dp).graphicsLayer { alpha = spinnerAlpha.value },
    )
}
