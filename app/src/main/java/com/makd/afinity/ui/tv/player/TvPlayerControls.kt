package com.makd.afinity.ui.tv.player

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.player.PlayerEvent
import com.makd.afinity.data.models.syncplay.SyncPlayMemberInfo
import com.makd.afinity.ui.player.PlayerViewModel
import com.makd.afinity.ui.player.components.CONTROLS_MILLIS
import com.makd.afinity.ui.player.components.PauseDetailsOverlay
import com.makd.afinity.ui.player.components.PlayerPanelState
import com.makd.afinity.ui.player.components.PlayerPanels
import com.makd.afinity.ui.player.components.PlayerPrompts
import com.makd.afinity.ui.player.components.PlayerTitle
import com.makd.afinity.ui.player.components.SeekBarAnchor
import com.makd.afinity.ui.player.components.rememberControlsMotion
import com.makd.afinity.ui.player.components.rememberPauseDetailsVisible
import com.makd.afinity.ui.theme.TvScreenInset
import com.makd.afinity.ui.utils.requestFocusWhenReady
import com.makd.afinity.ui.utils.tvPanelFocus
import java.util.UUID

internal val TvPlayerInset = TvScreenInset
internal val TvPlayerControlsClearance = 134.dp
private val VerticalInset = 20.dp

internal enum class PanelButton {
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

internal class PanelButtonFocus {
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
    var showPauseDetails by rememberPauseDetailsVisible(uiState, isSuspended = uiState.isSeeking)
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
    BackHandler(enabled = uiState.isSeeking && !isCoveredByOverlay) {
        onPlayerEvent(PlayerEvent.OnSeekBarDragCancelled)
    }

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
            targetValue = if (showControls) TvPlayerControlsClearance else 32.dp,
            animationSpec = tween(300),
            label = "promptBottomPadding",
        )
    val controlsMotion = rememberControlsMotion()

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
                sideInset = TvPlayerInset,
            )
        }
        AnimatedVisibility(
            visible = !showPauseDetails && (!uiState.logoAutoHide || showControls),
            modifier = Modifier.align(Alignment.TopStart),
            enter = fadeIn(tween(CONTROLS_MILLIS)) + controlsMotion.topEnter,
            exit = fadeOut(tween(CONTROLS_MILLIS)) + controlsMotion.topExit,
        ) {
            PlayerTitle(
                uiState = uiState,
                playlistQueue = playlistQueue,
                currentPlaylistIndex = currentPlaylistIndex,
                modifier = Modifier.padding(horizontal = TvPlayerInset, vertical = VerticalInset),
            )
        }
        AnimatedVisibility(
            visible = showControls && !showPauseDetails,
            enter = fadeIn(tween(CONTROLS_MILLIS)) + controlsMotion.bottomEnter,
            exit = fadeOut(tween(CONTROLS_MILLIS)) + controlsMotion.bottomExit,
        ) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .padding(horizontal = TvPlayerInset, vertical = VerticalInset),
            ) {
                Column(
                    modifier =
                        Modifier.align(Alignment.BottomCenter)
                            .padding(bottom = TvPlayerBarNameSpace),
                ) {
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
                    }
                    TvPlayerBar(
                        uiState = uiState,
                        onPlayerEvent = onPlayerEvent,
                        panels = panels,
                        panelButtons = panelButtons,
                        playFocusRequester = playFocusRequester,
                        hasQueueNeighbors = playlistQueue.size > 1,
                        hasEpisodes = playlistQueue.size - playlistContentStartIndex > 1,
                        onNextClick = onNextClick,
                        onPreviousClick = onPreviousClick,
                        onVersionToggleRequest = onVersionToggleRequest,
                        isSyncPlay = isSyncPlay,
                        onSyncPlayClick = {
                            if (isSyncPlay) {
                                panelButtons.openFrom(PanelButton.MEMBERS) {
                                    panels.members = true
                                }
                            } else {
                                onSyncPlayClick()
                            }
                        },
                        modifier = Modifier.padding(top = 6.dp),
                    )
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
                modifier = Modifier.padding(horizontal = TvPlayerInset, vertical = 56.dp),
            )
        }
        PlayerPrompts(
            uiState = uiState,
            playlistQueue = playlistQueue,
            currentPlaylistIndex = currentPlaylistIndex,
            bottomPadding = { promptBottomPadding.value },
            onPlayerEvent = onPlayerEvent,
            controlsVisible = showControls && !showPauseDetails,
            endPadding = TvPlayerInset,
            onSkipFocusLost = {
                if (controlsTakeFocus) playFocusRequester.requestFocusWhenReady()
            },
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
