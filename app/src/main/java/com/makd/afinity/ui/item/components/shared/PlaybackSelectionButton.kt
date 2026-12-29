package com.makd.afinity.ui.item.components.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.ui.tv.components.TvActionSpacing

data class PlaybackSelection(
    val mediaSourceId: String,
    val audioStreamIndex: Int?,
    val subtitleStreamIndex: Int?,
    val videoStreamIndex: Int?,
    val startPositionMs: Long = 0L,
    val explicitStart: Boolean = false,
)

data class MediaSourceOption(
    val id: String,
    val name: String,
    val quality: String,
    val codec: String,
    val size: Long,
    val isDefault: Boolean = false,
    val runtimeTicks: Long? = null,
)

@Composable
fun PlaybackSelectionButton(
    item: AfinityItem,
    buttonText: String,
    buttonIcon: Painter,
    onPlayClick: (PlaybackSelection) -> Unit,
    modifier: Modifier = Modifier,
    compactHeight: Dp? = null,
    tvSpacing: Dp = TvActionSpacing,
) {
    val play = { startPositionMs: Long, explicitStart: Boolean ->
        val selectedSource =
            item.sources.firstOrNull { it.type == AfinitySourceType.LOCAL }
                ?: item.sources.firstOrNull()

        onPlayClick(
            PlaybackSelection(
                mediaSourceId = selectedSource?.id ?: "",
                audioStreamIndex = null,
                subtitleStreamIndex = null,
                videoStreamIndex = null,
                startPositionMs = startPositionMs,
                explicitStart = explicitStart,
            ),
        )
    }

    PlayRestartButtons(
        text = buttonText,
        icon = buttonIcon,
        modifier = modifier,
        compactHeight = compactHeight,
        tvSpacing = tvSpacing,
        onPlay = { play(item.playbackPositionTicks.coerceAtLeast(0L) / 10000, false) },
        onRestart = if (item.playbackPositionTicks > 0) ({ play(0L, true) }) else null,
    )
}
