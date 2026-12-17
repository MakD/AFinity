package com.makd.afinity.ui.player.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.data.models.player.VideoZoomMode
import com.makd.afinity.player.mpv.MPVPlayer
import com.makd.afinity.player.mpv.MpvVideoLayout

@UnstableApi
@Composable
fun MpvSurface(
    modifier: Modifier = Modifier,
    player: MPVPlayer,
    zoomMode: VideoZoomMode = VideoZoomMode.FIT,
    hdrOutput: Boolean = true,
) {
    key(player) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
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
