package com.makd.afinity.ui.tv.player

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.player.PlayerEvent
import com.makd.afinity.data.models.syncplay.SyncPlayMemberInfo
import com.makd.afinity.ui.components.AfinityIconButton
import com.makd.afinity.ui.components.formatClock
import com.makd.afinity.ui.player.PlayerViewModel
import com.makd.afinity.ui.player.components.LabeledControl
import com.makd.afinity.ui.player.components.PauseDetailsOverlay
import com.makd.afinity.ui.player.components.PlaybackBadges
import com.makd.afinity.ui.player.components.PlayerPanelState
import com.makd.afinity.ui.player.components.PlayerPanels
import com.makd.afinity.ui.player.components.PlayerPrompts
import com.makd.afinity.ui.player.components.PlayerTitle
import com.makd.afinity.ui.player.components.SeekBarAnchor
import com.makd.afinity.ui.player.components.rememberPauseDetailsVisible
import com.makd.afinity.ui.utils.requestFocusWhenReady
import com.makd.afinity.ui.utils.tvFocusFillIndication
import com.makd.afinity.ui.utils.tvPanelFocus
import java.util.UUID

private val HorizontalInset = 32.dp
private val VerticalInset = 20.dp
private val SecondaryTint = Color.White.copy(alpha = 0.72f)
private val FocusFill = Color.White.copy(alpha = 0.28f)
private val SmallButtonSize = Modifier.sizeIn(minWidth = 40.dp, minHeight = 40.dp)

private enum class PanelButton {
    MEMBERS,
    TRACKS,
    SPEED,
    SLEEP_TIMER,
    QUALITY,
    VERSIONS,
    CHAPTERS,
    EPISODES,
    PLAYBACK_INFO,
}

private class PanelButtonFocus {
    private val requesters = PanelButton.entries.associateWith { FocusRequester() }
    private var opener: PanelButton? = null

    val hasOpener: Boolean
        get() = opener != null

    fun requesterFor(button: PanelButton): FocusRequester = requesters.getValue(button)

    fun openFrom(button: PanelButton, open: () -> Unit) {
        rememberOpener(button)
        open()
    }

    fun rememberOpener(button: PanelButton) {
        opener = button
    }

    fun forgetOpener() {
        opener = null
    }

    suspend fun returnToOpener(): Boolean {
        val button = opener ?: return false
        opener = null
        return requesterFor(button).requestFocusWhenReady()
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun TvPlayerControls(
    uiState: PlayerViewModel.PlayerUiState,
    playbackProgress: State<PlayerViewModel.PlaybackProgress>,
    player: Player,
    onPlayerEvent: (PlayerEvent) -> Unit,
    onShowControls: () -> Unit,
    onHideControls: () -> Unit,
    onNextClick: () -> Unit,
    onPreviousClick: () -> Unit,
    playlistQueue: List<AfinityItem>,
    currentPlaylistIndex: Int,
    playlistContentStartIndex: Int,
    playlistCollectionName: String?,
    onJumpToEpisode: (UUID) -> Unit,
    isVersionPickerOpen: Boolean,
    onVersionToggleRequest: () -> Unit,
    isSyncPlay: Boolean,
    isSyncPlayWindowOpen: Boolean,
    onSyncPlayClick: () -> Unit,
    syncPlayMembers: List<String>,
    syncPlayGroupName: String,
    syncPlayMemberInfo: Map<String, SyncPlayMemberInfo>,
    onPanelOpenChange: (Boolean) -> Unit,
    onSeekBarFocusChange: (Boolean) -> Unit,
    seekBarAnchor: SeekBarAnchor,
) {
    val panels = remember { PlayerPanelState() }
    var showPauseDetails by rememberPauseDetailsVisible(uiState)
    val isPanelOpen =
        panels.isAnyOpen(
            hasQueue = playlistQueue.isNotEmpty(),
            hasChapters = uiState.chapters.isNotEmpty(),
            isSyncPlay = isSyncPlay,
        )
    val takesOverRemote = isPanelOpen || showPauseDetails
    DisposableEffect(takesOverRemote) {
        onPanelOpenChange(takesOverRemote)
        onDispose { onPanelOpenChange(false) }
    }

    val showControls = uiState.showControls && !uiState.showPlaybackStats
    val isCoveredByOverlay = isVersionPickerOpen || uiState.showPlaybackStats
    BackHandler(enabled = showControls && !isCoveredByOverlay, onBack = onHideControls)
    BackHandler(enabled = showPauseDetails && !isCoveredByOverlay) { showPauseDetails = false }

    val panelButtons = remember { PanelButtonFocus() }
    LaunchedEffect(isSyncPlayWindowOpen) {
        if (isSyncPlayWindowOpen) panelButtons.rememberOpener(PanelButton.MEMBERS)
    }
    val isCovered = isPanelOpen || isCoveredByOverlay || isSyncPlayWindowOpen
    LaunchedEffect(isCovered) {
        if (isCovered || !panelButtons.hasOpener) return@LaunchedEffect
        if (uiState.sleepTimerExpired) panelButtons.forgetOpener() else onShowControls()
    }

    val playFocusRequester = remember { FocusRequester() }
    val controlsTakeFocus = showControls && !isCovered && !showPauseDetails
    LaunchedEffect(controlsTakeFocus) {
        if (controlsTakeFocus && !panelButtons.returnToOpener()) {
            playFocusRequester.requestFocusWhenReady()
        }
    }

    val promptBottomPadding =
        animateDpAsState(
            targetValue = if (showControls) 112.dp else 32.dp,
            animationSpec = tween(300),
            label = "promptBottomPadding",
        )

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.46f)))
        }
        AnimatedVisibility(
            visible = showPauseDetails,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
        ) {
            PauseDetailsOverlay(
                uiState = uiState,
                playbackProgress = playbackProgress,
                onPlayerEvent = onPlayerEvent,
                modifier = Modifier.tvPanelFocus(isPanelOpen),
            )
        }
        AnimatedVisibility(
            visible = !showPauseDetails && (!uiState.logoAutoHide || showControls),
            modifier = Modifier.align(Alignment.TopStart),
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(300)),
        ) {
            PlayerTitle(
                uiState = uiState,
                playlistQueue = playlistQueue,
                currentPlaylistIndex = currentPlaylistIndex,
                modifier = Modifier.padding(horizontal = HorizontalInset, vertical = VerticalInset),
            )
        }
        AnimatedVisibility(
            visible = showControls && !showPauseDetails,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(300)),
        ) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .padding(horizontal = HorizontalInset, vertical = VerticalInset),
            ) {
                TopActions(
                    uiState = uiState,
                    onPlayerEvent = onPlayerEvent,
                    isSyncPlay = isSyncPlay,
                    onSyncPlayClick = {
                        if (isSyncPlay) {
                            panelButtons.openFrom(PanelButton.MEMBERS) { panels.members = true }
                        } else {
                            onSyncPlayClick()
                        }
                    },
                    syncPlayFocus = panelButtons.requesterFor(PanelButton.MEMBERS),
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                TransportRow(
                    uiState = uiState,
                    onPlayerEvent = onPlayerEvent,
                    hasQueueNeighbors = playlistQueue.size > 1,
                    onNextClick = onNextClick,
                    onPreviousClick = onPreviousClick,
                    playFocusRequester = playFocusRequester,
                    modifier = Modifier.align(Alignment.Center),
                )
                Column(modifier = Modifier.align(Alignment.BottomCenter)) {
                    if (uiState.isPlayingIntro) {
                        Text(
                            text = stringResource(R.string.playing_intro_text),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.sp,
                        )
                    } else {
                        TvSeekBar(
                            uiState = uiState,
                            playbackProgress = playbackProgress,
                            seekBarAnchor = seekBarAnchor,
                            onFocusChange = onSeekBarFocusChange,
                        )
                        CompositionLocalProvider(
                            LocalIndication provides tvFocusFillIndication(FocusFill),
                        ) {
                            BottomActions(
                                uiState = uiState,
                                onPlayerEvent = onPlayerEvent,
                                panels = panels,
                                panelButtons = panelButtons,
                                hasEpisodes = playlistQueue.size - playlistContentStartIndex > 1,
                                onVersionToggleRequest = onVersionToggleRequest,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = uiState.isSeeking && !showControls,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            TvSeekBar(
                uiState = uiState,
                playbackProgress = playbackProgress,
                seekBarAnchor = seekBarAnchor,
                modifier = Modifier.padding(horizontal = HorizontalInset, vertical = 56.dp),
            )
        }
        PlayerPrompts(
            uiState = uiState,
            playlistQueue = playlistQueue,
            currentPlaylistIndex = currentPlaylistIndex,
            bottomPadding = { promptBottomPadding.value },
            onPlayerEvent = onPlayerEvent,
        )
        PlayerPanels(
            panels = panels,
            uiState = uiState,
            playbackProgress = playbackProgress,
            player = player,
            onPlayerEvent = onPlayerEvent,
            playlistQueue = playlistQueue,
            currentPlaylistIndex = currentPlaylistIndex,
            playlistContentStartIndex = playlistContentStartIndex,
            playlistCollectionName = playlistCollectionName,
            onJumpToEpisode = onJumpToEpisode,
            isSyncPlay = isSyncPlay,
            onSyncPlayClick = onSyncPlayClick,
            syncPlayMembers = syncPlayMembers,
            syncPlayGroupName = syncPlayGroupName,
            syncPlayMemberInfo = syncPlayMemberInfo,
            onPanelOpenChange = {},
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TopActions(
    uiState: PlayerViewModel.PlayerUiState,
    onPlayerEvent: (PlayerEvent) -> Unit,
    isSyncPlay: Boolean,
    onSyncPlayClick: () -> Unit,
    syncPlayFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        PlayerButton(
            painter = painterResource(id = R.drawable.ic_users_group),
            label = stringResource(R.string.cd_watch_party),
            onClick = onSyncPlayClick,
            modifier = Modifier.focusRequester(syncPlayFocus),
            size = 40.dp,
            iconSize = 20.dp,
            tint = if (isSyncPlay) MaterialTheme.colorScheme.primary else SecondaryTint,
        )
        PlayerButton(
            painter = uiState.videoZoomMode.getIconPainter(),
            label = stringResource(R.string.cd_aspect_ratio),
            onClick = { onPlayerEvent(PlayerEvent.CycleVideoZoomMode) },
            size = 40.dp,
            iconSize = 20.dp,
            tint = SecondaryTint,
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TransportRow(
    uiState: PlayerViewModel.PlayerUiState,
    onPlayerEvent: (PlayerEvent) -> Unit,
    hasQueueNeighbors: Boolean,
    onNextClick: () -> Unit,
    onPreviousClick: () -> Unit,
    playFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val canChangeItem = hasQueueNeighbors && !uiState.isPlayingIntro
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canChangeItem) {
            PlayerButton(
                painter = painterResource(id = R.drawable.ic_player_skip_back),
                label = stringResource(R.string.cd_previous),
                onClick = onPreviousClick,
            )
        }
        if (!uiState.isPlayingIntro) {
            PlayerButton(
                painter = painterResource(id = uiState.seekBackStep.backIcon),
                label =
                    stringResource(R.string.cd_rewind_seconds_fmt, uiState.seekBackStep.seconds),
                onClick = {
                    onPlayerEvent(PlayerEvent.SeekRelative(-uiState.seekBackStep.millis))
                },
            )
        }
        AfinityIconButton(
            onClick = {
                onPlayerEvent(if (uiState.isPlaying) PlayerEvent.Pause else PlayerEvent.Play)
            },
            modifier = Modifier.focusRequester(playFocusRequester).size(60.dp),
            tvFill = FocusFill,
        ) {
            if (uiState.isBuffering && uiState.playWhenReady) {
                CircularProgressIndicator(
                    modifier = Modifier.size(40.dp),
                    color = Color.White,
                    strokeWidth = 4.dp,
                )
            } else {
                Icon(
                    painter =
                        painterResource(
                            id =
                                if (uiState.isPlaying) R.drawable.ic_player_pause_filled
                                else R.drawable.ic_player_play_filled,
                        ),
                    contentDescription =
                        stringResource(
                            if (uiState.isPlaying) R.string.cd_pause else R.string.cd_play,
                        ),
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        if (!uiState.isPlayingIntro) {
            PlayerButton(
                painter = painterResource(id = uiState.seekForwardStep.forwardIcon),
                label =
                    stringResource(
                        R.string.cd_forward_seconds_fmt,
                        uiState.seekForwardStep.seconds,
                    ),
                onClick = {
                    onPlayerEvent(PlayerEvent.SeekRelative(uiState.seekForwardStep.millis))
                },
            )
        }
        if (canChangeItem) {
            PlayerButton(
                painter = painterResource(id = R.drawable.ic_player_skip_forward),
                label = stringResource(R.string.cd_next),
                onClick = onNextClick,
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun BottomActions(
    uiState: PlayerViewModel.PlayerUiState,
    onPlayerEvent: (PlayerEvent) -> Unit,
    panels: PlayerPanelState,
    panelButtons: PanelButtonFocus,
    hasEpisodes: Boolean,
    onVersionToggleRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    fun buttonModifier(button: PanelButton): Modifier =
        SmallButtonSize.focusRequester(panelButtons.requesterFor(button))

    val sleepTimerArmed = uiState.isSleepTimerArmed
    val canChangeQuality =
        uiState.availableQualities.size > 1 && !uiState.isLiveChannel && !uiState.isQualityLocked
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LabeledControl(
            painter = painterResource(id = R.drawable.ic_subtitles),
            label = stringResource(R.string.player_tracks_label),
            modifier = buttonModifier(PanelButton.TRACKS),
            showLabel = false,
            onClick = { panelButtons.openFrom(PanelButton.TRACKS) { panels.tracks = true } },
        )
        if (!uiState.isLiveChannel) {
            LabeledControl(
                painter = painterResource(id = R.drawable.ic_speed),
                label = stringResource(R.string.cd_speed),
                modifier = buttonModifier(PanelButton.SPEED),
                showLabel = false,
                onClick = { panelButtons.openFrom(PanelButton.SPEED) { panels.speed = true } },
            )
        }
        LabeledControl(
            painter =
                painterResource(
                    id = if (sleepTimerArmed) R.drawable.ic_moon_filled else R.drawable.ic_moon,
                ),
            label =
                if (sleepTimerArmed) formatClock(uiState.sleepTimerRemainingMs)
                else stringResource(R.string.player_sleep_timer_title),
            modifier = buttonModifier(PanelButton.SLEEP_TIMER),
            tint = if (sleepTimerArmed) MaterialTheme.colorScheme.primary else SecondaryTint,
            showLabel = sleepTimerArmed,
            onClick = {
                panelButtons.openFrom(PanelButton.SLEEP_TIMER) { panels.sleepTimer = true }
            },
        )
        Spacer(modifier = Modifier.weight(1f))
        PlaybackBadges(
            uiState = uiState,
            onClick =
                if (canChangeQuality) {
                    { panelButtons.openFrom(PanelButton.QUALITY) { panels.quality = true } }
                } else {
                    null
                },
            modifier = Modifier.focusRequester(panelButtons.requesterFor(PanelButton.QUALITY)),
        )
        if (uiState.availableSources.size > 1) {
            LabeledControl(
                painter = painterResource(id = R.drawable.ic_versions),
                label = stringResource(R.string.cd_version_selector),
                modifier = buttonModifier(PanelButton.VERSIONS),
                showLabel = false,
                onClick = {
                    panelButtons.openFrom(PanelButton.VERSIONS, onVersionToggleRequest)
                },
            )
        }
        if (uiState.chapters.isNotEmpty()) {
            LabeledControl(
                painter = painterResource(id = R.drawable.ic_bookmarks),
                label = stringResource(R.string.chapters_title),
                modifier = buttonModifier(PanelButton.CHAPTERS),
                showLabel = false,
                onClick = {
                    panelButtons.openFrom(PanelButton.CHAPTERS) { panels.chapters = true }
                },
            )
        }
        if (hasEpisodes) {
            LabeledControl(
                painter = painterResource(id = R.drawable.ic_episodes_list),
                label = stringResource(R.string.cd_episodes),
                modifier = buttonModifier(PanelButton.EPISODES),
                showLabel = false,
                onClick = {
                    panelButtons.openFrom(PanelButton.EPISODES) { panels.episodes = true }
                },
            )
        }
        LabeledControl(
            painter = painterResource(id = R.drawable.ic_info),
            label = stringResource(R.string.cd_playback_info),
            modifier = buttonModifier(PanelButton.PLAYBACK_INFO),
            showLabel = false,
            onClick = {
                panelButtons.openFrom(PanelButton.PLAYBACK_INFO) {
                    onPlayerEvent(PlayerEvent.TogglePlaybackStats)
                }
            },
        )
    }
}

@Composable
private fun PlayerButton(
    painter: Painter,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 60.dp,
    iconSize: Dp = 32.dp,
    tint: Color = Color.White,
) {
    AfinityIconButton(onClick = onClick, modifier = modifier.size(size), tvFill = FocusFill) {
        Icon(
            painter = painter,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}
