package com.makd.afinity.ui.tv.homebutton

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private val ButtonReleaseTime = 400.milliseconds

@Composable
internal fun TvHomeBackHandler(
    enabled: Boolean,
    startsScreensaver: Boolean,
    isHomeShown: () -> Boolean,
    onStartScreensaver: () -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var isStarting by remember { mutableStateOf(false) }

    BackHandler(enabled = enabled) { isStarting = startsScreensaver && isHomeShown() }

    LaunchedEffect(isStarting) {
        if (!isStarting) return@LaunchedEffect
        delay(ButtonReleaseTime)
        val isInFront = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        if (isInFront && isHomeShown()) onStartScreensaver()
        isStarting = false
    }
}
