package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun BoxScope.CardProgressBar(progress: Float) {
    if (progress <= 0f) return
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(4.dp).align(Alignment.BottomCenter),
        color = MaterialTheme.colorScheme.primary,
        trackColor = Color.Black.copy(alpha = 0.3f),
    )
}

@Composable
fun BoxScope.CardProgressBar(positionTicks: Long, runtimeTicks: Long) {
    if (positionTicks <= 0L || runtimeTicks <= 0L) return
    CardProgressBar(progress = positionTicks.toFloat() / runtimeTicks.toFloat())
}
