package com.makd.afinity.ui.components

import android.view.View
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.makd.afinity.cast.CastManager
import com.makd.afinity.ui.utils.LocalIsTelevision
import kotlinx.coroutines.launch
import timber.log.Timber

@Composable
fun rememberCastChooserLauncher(castManager: CastManager): (() -> Unit)? {
    if (LocalIsTelevision.current) return null
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val button = remember(context) { MediaRouteButton(context).apply { visibility = View.GONE } }

    AndroidView(factory = { button }, modifier = Modifier.size(0.dp))

    return remember<() -> Unit>(button, castManager, scope) {
        {
            scope.launch {
                if (!castManager.awaitCastReady()) return@launch
                if (button.routeSelector.isEmpty) {
                    runCatching { CastButtonFactory.setUpMediaRouteButton(context, button) }
                        .onFailure {
                            Timber.w(it, "Failed to set up MediaRouteButton")
                            return@launch
                        }
                }
                button.performClick()
            }
        }
    }
}
