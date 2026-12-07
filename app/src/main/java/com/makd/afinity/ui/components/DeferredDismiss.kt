package com.makd.afinity.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

@Composable
fun rememberDismissWhenCovered(onDismiss: () -> Unit): () -> Unit {
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var pending by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (pending) {
            pending = false
            currentOnDismiss()
        }
    }
    LaunchedEffect(pending) {
        if (pending) {
            delay(3.seconds)
            pending = false
            currentOnDismiss()
        }
    }
    return remember { { pending = true } }
}
