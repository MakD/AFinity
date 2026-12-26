package com.makd.afinity.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset

private const val FADE_MILLIS = 180
private const val SLIDE_MILLIS = 340

internal val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private val FadeSpec: FiniteAnimationSpec<Float> = tween(FADE_MILLIS)
private val SlideSpec: FiniteAnimationSpec<IntOffset> = tween(SLIDE_MILLIS, 0, EmphasizedEasing)

internal fun LazyItemScope.closesGap(): Modifier =
    Modifier.animateItem(
        fadeInSpec = FadeSpec,
        placementSpec = SlideSpec,
        fadeOutSpec = FadeSpec,
    )

internal fun LazyGridItemScope.closesGap(): Modifier =
    Modifier.animateItem(
        fadeInSpec = FadeSpec,
        placementSpec = SlideSpec,
        fadeOutSpec = FadeSpec,
    )

internal fun LazyStaggeredGridItemScope.closesGap(): Modifier =
    Modifier.animateItem(
        fadeInSpec = FadeSpec,
        placementSpec = SlideSpec,
        fadeOutSpec = FadeSpec,
    )
