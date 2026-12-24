package com.makd.afinity.ui.player.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.data.models.player.VideoZoomMode
import com.makd.afinity.player.mpv.MPVPlayer
import com.makd.afinity.player.mpv.MpvVideoLayout

private const val MAX_SUBTITLE_RAISE = 0.5f

@UnstableApi
@Composable
fun MpvSurface(
    modifier: Modifier = Modifier,
    player: MPVPlayer,
    zoomMode: VideoZoomMode = VideoZoomMode.FIT,
    hdrOutput: Boolean = true,
    subtitleClearance: Int = 0,
) {
    key(player) {
        var surfaceSize by remember { mutableStateOf(IntSize.Zero) }
        LaunchedEffect(subtitleClearance, surfaceSize, zoomMode) {
            player.raiseSubtitles(
                coveredVideoFraction(subtitleClearance, surfaceSize, player.videoSize, zoomMode),
            )
        }
        AndroidView(
            modifier = modifier.fillMaxSize().onSizeChanged { surfaceSize = it },
            factory = { context -> MpvVideoLayout(context, player) },
            update = { layout ->
                layout.scale =
                    when (zoomMode) {
                        VideoZoomMode.FIT -> MpvVideoLayout.Scale.FIT
                        VideoZoomMode.ZOOM -> MpvVideoLayout.Scale.ZOOM
                        VideoZoomMode.STRETCH -> MpvVideoLayout.Scale.STRETCH
                    }
                layout.hdrOutput = hdrOutput
            },
        )
    }
}

@UnstableApi
private fun coveredVideoFraction(
    clearance: Int,
    surface: IntSize,
    video: VideoSize,
    zoomMode: VideoZoomMode,
): Float {
    if (clearance == 0 || surface.width == 0 || surface.height == 0) return 0f
    val surfaceHeight = surface.height.toFloat()
    val videoHeight =
        if (zoomMode == VideoZoomMode.FIT && video.width > 0 && video.height > 0) {
            minOf(surfaceHeight, surface.width.toFloat() * video.height / video.width)
        } else {
            surfaceHeight
        }
    val spaceBelow = (surfaceHeight - videoHeight) / 2
    return ((clearance - spaceBelow) / videoHeight).coerceIn(0f, MAX_SUBTITLE_RAISE)
}
