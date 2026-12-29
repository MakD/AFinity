package com.makd.afinity.ui.item.components.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.data.models.media.runtimeTicksFor
import com.makd.afinity.ui.utils.LocalIsTelevision
import timber.log.Timber

@Composable
fun PrimaryPlaybackButton(
    item: AfinityItem,
    nextEpisode: AfinityEpisode?,
    selectedMediaSource: MediaSourceOption?,
    isLoading: Boolean,
    onPlayRequested: (AfinityItem, PlaybackSelection) -> Unit,
    versionPositions: Map<String, Long> = emptyMap(),
    compactHeight: Dp? = null,
) {
    val targetItem =
        when (item) {
            is AfinityShow,
            is AfinitySeason -> nextEpisode
            else -> item
        }

    val playableItem = targetItem?.takeUnless { (it as? AfinityEpisode)?.missing == true }
    val isWaiting = isLoading && targetItem == null
    val sources = playableItem?.sources.orEmpty()
    val mediaSourceId =
        selectedMediaSource?.id
            ?: sources.firstOrNull { it.type == AfinitySourceType.LOCAL }?.id
            ?: sources.firstOrNull()?.id
            ?: ""
    val runtimeTicks = playableItem?.runtimeTicksFor(mediaSourceId) ?: 0L
    val positionTicks = versionPositions[mediaSourceId] ?: playableItem?.playbackPositionTicks ?: 0L

    val canResume = positionTicks in 1..<runtimeTicks

    val (textRes, iconRes) =
        when {
            isWaiting -> R.string.status_loading to null
            playableItem == null ->
                R.string.play_error_missing_source to R.drawable.ic_alert_triangle
            positionTicks > 0 && positionTicks >= runtimeTicks ->
                R.string.action_rewatch to R.drawable.ic_replay
            canResume -> R.string.action_resume to R.drawable.ic_player_play_filled
            else -> R.string.action_play to R.drawable.ic_player_play_filled
        }

    val play = { startPositionMs: Long, explicitStart: Boolean ->
        when {
            playableItem == null -> Unit
            sources.isEmpty() -> Timber.w("Item ${playableItem.name} has no media sources")
            else ->
                onPlayRequested(
                    playableItem,
                    PlaybackSelection(
                        mediaSourceId = mediaSourceId,
                        audioStreamIndex = null,
                        subtitleStreamIndex = null,
                        videoStreamIndex = null,
                        startPositionMs = startPositionMs,
                        explicitStart = explicitStart,
                    ),
                )
        }
    }

    PlayRestartButtons(
        text = stringResource(textRes),
        icon = iconRes?.let { painterResource(id = it) },
        enabled = playableItem != null || LocalIsTelevision.current,
        isLoading = isWaiting,
        compactHeight = compactHeight,
        onPlay = { play(if (positionTicks > 0) positionTicks / 10000 else 0L, false) },
        onRestart = if (canResume && playableItem != null) ({ play(0L, true) }) else null,
    )
}
