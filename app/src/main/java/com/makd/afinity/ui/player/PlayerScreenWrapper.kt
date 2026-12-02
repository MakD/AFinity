package com.makd.afinity.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.player.components.BufferingIndicator
import com.makd.afinity.ui.player.components.ErrorIndicator
import java.util.UUID
import kotlinx.coroutines.launch

@androidx.media3.common.util.UnstableApi
@Composable
fun PlayerScreenWrapper(
    modifier: Modifier = Modifier,
    itemId: UUID,
    mediaSourceId: String,
    audioStreamIndex: Int? = null,
    subtitleStreamIndex: Int? = null,
    startPositionMs: Long = 0L,
    seasonId: UUID? = null,
    shuffle: Boolean = false,
    playlistId: UUID? = null,
    collectionId: UUID? = null,
    isLiveChannel: Boolean = false,
    channelName: String? = null,
    liveStreamUrl: String? = null,
    attachToCast: Boolean = false,
    explicitStart: Boolean = false,
    onBackPressed: () -> Unit,
    viewModel: PlayerWrapperViewModel = hiltViewModel(),
) {
    val item by viewModel.item.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val fetchedStreamUrl by viewModel.liveStreamUrl.collectAsStateWithLifecycle()
    val livePlaybackInfo by viewModel.livePlaybackInfo.collectAsStateWithLifecycle()
    val streamError by viewModel.streamError.collectAsStateWithLifecycle()

    val defaultChannelName = stringResource(R.string.channel_default_name)
    LaunchedEffect(itemId, isLiveChannel, defaultChannelName) {
        if (isLiveChannel) {
            viewModel.loadLiveChannel(itemId, channelName ?: defaultChannelName)
        } else {
            viewModel.loadItem(itemId)
        }
    }

    val playerViewModel: PlayerViewModel = hiltViewModel()
    LaunchedEffect(isLiveChannel) {
        if (isLiveChannel) {
            launch {
                playerViewModel.liveStreamFailedEvent.collect {
                    viewModel.retryLiveChannelWithoutDirectPlay()
                }
            }
            launch { playerViewModel.liveRetuneEvent.collect { viewModel.retuneLiveChannel() } }
        }
    }

    val effectiveStreamUrl = if (isLiveChannel) fetchedStreamUrl else liveStreamUrl
    val isItemStale = item != null && item?.id != itemId

    when {
        isLoading ||
            isItemStale ||
            (isLiveChannel && effectiveStreamUrl == null && streamError == null) -> {
            Box(
                modifier = modifier.fillMaxSize().background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BufferingIndicator()
                    if (isLiveChannel && item != null) {
                        Text(
                            text =
                                stringResource(
                                    R.string.player_live_tuning_fmt,
                                    item?.name ?: channelName ?: "",
                                ),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        streamError != null -> {
            Box(
                modifier = modifier.fillMaxSize().background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                ErrorIndicator(
                    isVisible = true,
                    errorMessage = streamError ?: stringResource(R.string.player_error_stream_load),
                    onRetryClick = viewModel::retuneLiveChannel,
                    onCloseClick = onBackPressed,
                )
            }
        }

        item != null -> {
            PlayerScreen(
                item = item!!,
                mediaSourceId = mediaSourceId,
                audioStreamIndex = audioStreamIndex,
                subtitleStreamIndex = subtitleStreamIndex,
                startPositionMs = startPositionMs,
                seasonId = seasonId,
                shuffle = shuffle,
                playlistId = playlistId,
                collectionId = collectionId,
                isLiveChannel = isLiveChannel,
                liveStreamUrl = effectiveStreamUrl,
                livePlaybackInfo = livePlaybackInfo,
                attachToCast = attachToCast,
                explicitStart = explicitStart,
                onBackPressed = onBackPressed,
                modifier = modifier,
            )
        }

        else -> {
            Box(
                modifier = modifier.fillMaxSize().background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = stringResource(R.string.player_error_media_load), color = Color.White)
            }
        }
    }
}
