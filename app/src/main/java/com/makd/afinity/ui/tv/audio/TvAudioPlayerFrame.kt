package com.makd.afinity.ui.tv.audio

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.player.components.AudioCoverArt
import com.makd.afinity.ui.player.components.AudioCoverStyle
import com.makd.afinity.ui.player.components.audioPlayerAccentTextColor
import com.makd.afinity.ui.player.components.audioPlayerContainerColor
import com.makd.afinity.ui.player.components.audioPlayerGradient
import com.makd.afinity.ui.player.components.plainClickable
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private const val CALM_MILLIS = 600
private const val CALM_GROWTH = 0.15f
private val CalmDelay = 10.seconds
private val CalmShift = 46.dp
private val HorizontalInset = 48.dp
private val CoverMaxHeight = 280.dp
private val CalmProgressHeight = 3.dp

private val CoverStyle =
    AudioCoverStyle(
        cornerRadius = 18.dp,
        elevation = 16.dp,
        placeholderIconSize = 64.dp,
        horizontalOverflow = 0.dp,
    )

private val WakeKeys =
    setOf(
        Key.DirectionLeft,
        Key.DirectionRight,
        Key.DirectionUp,
        Key.DirectionDown,
        Key.DirectionCenter,
        Key.Enter,
        Key.NumPadEnter,
    )

private class TvCalmState {
    var isCalm by mutableStateOf(false)
    var presses by mutableIntStateOf(0)
        private set

    private var wakingKey: Key? = null

    fun onKey(event: KeyEvent): Boolean {
        if (event.type == KeyEventType.KeyUp) {
            val wasWaking = event.key == wakingKey
            if (wasWaking) wakingKey = null
            return wasWaking
        }
        if (event.key == wakingKey) return true
        val wakes = isCalm && event.key in WakeKeys
        wakingKey = if (wakes) event.key else null
        isCalm = false
        presses++
        return wakes
    }
}

@Composable
internal fun TvAudioPlayerFrame(
    accentColor: Color,
    canCalmDown: Boolean,
    progress: () -> Float,
    snackbarHostState: SnackbarHostState,
    details: @Composable BoxScope.(calmness: () -> Float) -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
    overlays: @Composable () -> Unit,
) {
    val calm = remember { TvCalmState() }
    LaunchedEffect(canCalmDown, calm.presses) {
        calm.isCalm = false
        if (!canCalmDown) return@LaunchedEffect
        delay(CalmDelay)
        calm.isCalm = true
    }
    val calmness =
        animateFloatAsState(
            targetValue = if (calm.isCalm) 1f else 0f,
            animationSpec = tween(CALM_MILLIS),
            label = "calmness",
        )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = audioPlayerContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(Brush.linearGradient(audioPlayerGradient(accentColor)))
                    .onPreviewKeyEvent(calm::onKey),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = HorizontalInset)) {
                Box(
                    modifier =
                        Modifier.fillMaxWidth().weight(1f).padding(top = 40.dp, bottom = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    details { calmness.value }
                }
                Column(
                    modifier =
                        Modifier.fillMaxWidth().padding(bottom = 24.dp).graphicsLayer {
                            alpha = 1f - calmness.value
                        },
                    content = controls,
                )
            }
            CalmProgressLine(
                progress = progress,
                calmness = { calmness.value },
                modifier = Modifier.align(Alignment.BottomStart),
            )
            SnackbarHost(
                hostState = snackbarHostState,
                snackbar = { AFinitySnackbar(it) },
                modifier = Modifier.align(Alignment.TopCenter).padding(24.dp),
            )
            overlays()
        }
    }
}

@Composable
private fun CalmProgressLine(
    progress: () -> Float,
    calmness: () -> Float,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
    Canvas(modifier = modifier.fillMaxWidth().height(CalmProgressHeight)) {
        val alpha = calmness()
        if (alpha > 0f) {
            drawRect(
                color = color,
                topLeft = Offset.Zero,
                size = Size(size.width * progress().coerceIn(0f, 1f), size.height),
                alpha = alpha,
            )
        }
    }
}

@Composable
internal fun TvAudioCover(
    imageUrl: String?,
    blurHash: String?,
    placeholderIcon: Painter,
    modifier: Modifier = Modifier,
) {
    AudioCoverArt(
        imageUrl = imageUrl,
        blurHash = blurHash,
        placeholderIcon = placeholderIcon,
        style = CoverStyle,
        modifier = modifier,
    )
}

@Composable
internal fun TvAudioDetails(
    title: String,
    subtitle: String,
    accentLine: String?,
    accentColor: Color,
    calmness: () -> Float,
    onSubtitleClick: (() -> Unit)? = null,
    onAccentLineClick: (() -> Unit)? = null,
    cover: @Composable (Modifier) -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth().graphicsLayer {
                val growth = 1f + CALM_GROWTH * calmness()
                scaleX = growth
                scaleY = growth
                translationY = CalmShift.toPx() * calmness()
                transformOrigin = TransformOrigin(0f, 0.5f)
            },
        horizontalArrangement = Arrangement.spacedBy(36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cover(
            Modifier.heightIn(max = CoverMaxHeight)
                .fillMaxHeight()
                .aspectRatio(1f, matchHeightConstraintsFirst = true),
        )
        Column(
            modifier = Modifier.weight(1f).padding(end = 130.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.plainClickable(onSubtitleClick),
                )
            }
            if (!accentLine.isNullOrBlank()) {
                Text(
                    text = accentLine,
                    style = MaterialTheme.typography.titleMedium,
                    color = audioPlayerAccentTextColor(accentColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.plainClickable(onAccentLineClick),
                )
            }
        }
    }
}
