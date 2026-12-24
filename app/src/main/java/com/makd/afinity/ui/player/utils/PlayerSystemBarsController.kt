package com.makd.afinity.ui.player.utils

import android.app.Activity
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@ComposableTarget("androidx.compose.ui.UiComposable")
@Composable
fun PlayerSystemBarsController(
    isControlsVisible: Boolean = false,
    restoreBarsWhenPaused: Boolean = false,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val currentControlsVisible by rememberUpdatedState(isControlsVisible)

    LaunchedEffect(isControlsVisible) {
        activity?.let { if (isControlsVisible) showSystemBars(it) else hideSystemBars(it) }
    }
    if (restoreBarsWhenPaused) {
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { activity?.let(::showSystemBars) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            if (!currentControlsVisible) activity?.let(::hideSystemBars)
        }
    }
    DisposableEffect(Unit) { onDispose { activity?.let(::showSystemBars) } }
}

private fun showSystemBars(activity: Activity) {
    val window = activity.window
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.show(WindowInsetsCompat.Type.systemBars())
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
}

@ComposableTarget("androidx.compose.ui.UiComposable")
@Composable
fun HideSystemBarsInDialog() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    DisposableEffect(window) {
        window?.let(::hideSystemBars)
        onDispose {}
    }
}

private fun hideSystemBars(activity: Activity) {
    hideSystemBars(activity.window)
}

private fun hideSystemBars(window: Window) {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.hide(WindowInsetsCompat.Type.systemBars())
    controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
}
