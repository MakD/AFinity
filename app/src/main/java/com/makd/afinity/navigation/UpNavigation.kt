package com.makd.afinity.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavKey

@Immutable
class UpNavigation(
    val onBack: () -> Unit,
    val onHome: (() -> Unit)?,
    val hasPrevious: Boolean,
)

private class LastBelow(var key: NavKey? = null)

@Composable
fun rememberUpNavigation(navigator: Navigator, key: NavKey): UpNavigation {
    val keys = navigator.visibleKeys
    val index = keys.lastIndexOf(key)
    val lastBelow = remember(key) { LastBelow() }
    if (index >= 0) lastBelow.key = if (index > 0) keys[index - 1] else null
    val below = lastBelow.key

    val onBack: () -> Unit =
        remember(navigator, key) {
            {
                if (navigator.currentKey == key) {
                    if (navigator.visibleKeys.size > 1) {
                        navigator.goBack()
                    } else {
                        navigator.navigateHome()
                    }
                }
            }
        }
    val onHome: () -> Unit =
        remember(navigator, key) { { if (navigator.currentKey == key) navigator.navigateHome() } }

    return remember(onBack, onHome, below) {
        UpNavigation(
            onBack = onBack,
            onHome = onHome.takeIf { below != HomeKey },
            hasPrevious = below != null && below != SplashKey,
        )
    }
}
