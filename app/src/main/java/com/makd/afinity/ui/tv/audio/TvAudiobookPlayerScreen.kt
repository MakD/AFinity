package com.makd.afinity.ui.tv.audio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.player.audiobookshelf.AudiobookSource
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackState
import com.makd.afinity.ui.audiobookshelf.player.ABS_PLAY_METHOD_TRANSCODE
import com.makd.afinity.ui.audiobookshelf.player.AudiobookPlayerPanel
import com.makd.afinity.ui.audiobookshelf.player.AudiobookPlayerPanelWindows
import com.makd.afinity.ui.audiobookshelf.player.AudiobookPlayerPanels
import com.makd.afinity.ui.audiobookshelf.player.AudiobookshelfPlayerViewModel
import com.makd.afinity.ui.audiobookshelf.player.components.formatSpeed
import com.makd.afinity.ui.audiobookshelf.player.rememberAudiobookPlayerPanels
import com.makd.afinity.ui.audiobookshelf.withAbsWidth
import com.makd.afinity.ui.player.components.AudioFormatBadge
import com.makd.afinity.ui.player.components.AudioPlayerLayout
import com.makd.afinity.ui.player.components.rememberDominantColor
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.tv.components.TvActionButtonSize
import com.makd.afinity.ui.tv.player.TvPlaybackStats
import com.makd.afinity.ui.utils.requestFocusWhenReady

private const val MILLIS = 1_000

@Composable
internal fun TvAudiobookPlayerScreen(
    onNavigateBack: () -> Unit,
    viewModel: AudiobookshelfPlayerViewModel,
) {
    val livePlaybackState = viewModel.playbackState.collectAsStateWithLifecycle()
    val playbackState by
        remember(livePlaybackState) {
            derivedStateOf(structuralEqualityPolicy()) {
                livePlaybackState.value.copy(currentTime = 0.0, bufferedPosition = 0.0)
            }
        }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val panels = rememberAudiobookPlayerPanels()
    val playFocus = remember { FocusRequester() }
    val coverWidthPx = with(LocalDensity.current) { AudioPlayerLayout.CoverMaxSize.roundToPx() }

    var hadSession by remember { mutableStateOf(false) }
    LaunchedEffect(playbackState.sessionId) {
        if (playbackState.sessionId != null) {
            hadSession = true
        } else if (hadSession) {
            onNavigateBack()
        }
    }
    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }
    LaunchedEffect(uiState.showPlaybackStats) {
        if (!uiState.showPlaybackStats) playFocus.requestFocusWhenReady()
    }

    val accentColor by
        animateColorAsState(
            targetValue =
                rememberDominantColor(playbackState.coverUrl, MaterialTheme.colorScheme.surface),
            animationSpec = tween(durationMillis = 800),
            label = "audiobookAccent",
        )

    TvAudioPlayerFrame(
        accentColor = accentColor,
        canCalmDown = playbackState.isPlaying && !panels.isAnyOpen && !uiState.showPlaybackStats,
        progress = { livePlaybackState.value.shownProgress() },
        snackbarHostState = snackbarHostState,
        details = { calmness ->
            TvAudioDetails(
                title =
                    playbackState.displayTitle.ifEmpty { stringResource(R.string.unknown_title) },
                subtitle = playbackState.displayAuthor ?: stringResource(R.string.unknown_author),
                accentLine = playbackState.currentChapter?.title,
                accentColor = accentColor,
                calmness = calmness,
            ) { modifier ->
                TvAudioCover(
                    imageUrl = playbackState.coverUrl?.withAbsWidth(coverWidthPx),
                    blurHash = null,
                    placeholderIcon = painterResource(R.drawable.ic_book),
                    modifier = modifier,
                )
            }
        },
        controls = {
            AudiobookSeekBar(
                playbackState = playbackState,
                livePlaybackState = livePlaybackState,
                onSeek = viewModel::seekTo,
                modifier = Modifier.focusProperties { down = playFocus },
            ) {
                AudioFormatBadge(
                    codec = playbackState.audioTracks.firstOrNull()?.codec?.uppercase(),
                    isTranscoding = playbackState.playMethod == ABS_PLAY_METHOD_TRANSCODE,
                    accentColor = accentColor,
                )
            }
            AudiobookButtons(
                playbackState = playbackState,
                viewModel = viewModel,
                panels = panels,
                playFocus = playFocus,
            )
        },
        overlays = {
            AudiobookPlayerPanelWindows(
                panels = panels,
                viewModel = viewModel,
                livePlaybackState = livePlaybackState,
                showsShakeOption = false,
            )
            if (uiState.showPlaybackStats) {
                BackHandler(onBack = viewModel::togglePlaybackStats)
                TvPlaybackStats(
                    stats = uiState.playbackStats,
                    onClose = viewModel::togglePlaybackStats,
                )
            }
        },
    )
}

private fun AudiobookshelfPlaybackState.shownProgress(): Float {
    val start = currentChapter?.start ?: 0.0
    val length = (currentChapter?.end ?: duration) - start
    return if (length > 0.0) ((currentTime - start) / length).toFloat() else 0f
}

@Composable
private fun AudiobookSeekBar(
    playbackState: AudiobookshelfPlaybackState,
    livePlaybackState: State<AudiobookshelfPlaybackState>,
    onSeek: (Double) -> Unit,
    modifier: Modifier = Modifier,
    timeRowCenter: @Composable () -> Unit,
) {
    val chapterStart = playbackState.currentChapter?.start ?: 0.0
    val chapterEnd = playbackState.currentChapter?.end ?: playbackState.duration
    val toBarTime = { seconds: Double ->
        ((seconds - chapterStart) * MILLIS).toLong().coerceAtLeast(0L)
    }
    TvAudioSeekBar(
        position = { toBarTime(livePlaybackState.value.currentTime) },
        bufferedPosition = { toBarTime(livePlaybackState.value.bufferedPosition) },
        duration = toBarTime(chapterEnd),
        onSeek = { time -> onSeek(chapterStart + time.toDouble() / MILLIS) },
        modifier = modifier,
        timeRowCenter = timeRowCenter,
    )
}

@Composable
private fun AudiobookButtons(
    playbackState: AudiobookshelfPlaybackState,
    viewModel: AudiobookshelfPlayerViewModel,
    panels: AudiobookPlayerPanels,
    playFocus: FocusRequester,
) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val seekBackStep by viewModel.seekBackStep.collectAsStateWithLifecycle()
    val seekForwardStep by viewModel.seekForwardStep.collectAsStateWithLifecycle()
    val canBookmark = playbackState.source == AudiobookSource.ABS
    val hasBookmarks = canBookmark && bookmarks.isNotEmpty()
    val chapters = playbackState.chapters
    val chapterIndex = playbackState.currentChapterIndex
    val activeTint = MaterialTheme.colorScheme.primary
    val normalTint = MaterialTheme.colorScheme.onSurface

    TvAudioButtonRow(
        modifier = Modifier.padding(top = 4.dp),
        start = {
            TvAudioValueButton(
                value = "${formatSpeed(playbackState.playbackSpeed)}x",
                description = stringResource(R.string.abs_playback_speed_label),
                isActive = playbackState.playbackSpeed != 1.0f,
                onClick = { panels.open(AudiobookPlayerPanel.SPEED) },
            )
            TvActionButton(
                iconRes =
                    if (playbackState.hasSleepTimer) R.drawable.ic_moon_filled
                    else R.drawable.ic_moon,
                label = stringResource(R.string.cd_music_sleep_timer),
                onClick = { panels.open(AudiobookPlayerPanel.SLEEP_TIMER) },
                size = TvActionButtonSize,
                iconTint = if (playbackState.hasSleepTimer) activeTint else normalTint,
            )
        },
        center = {
            TvTransportButton(
                iconRes = R.drawable.ic_player_skip_back,
                label = stringResource(R.string.cd_previous),
                onClick = { viewModel.seekToChapter(chapterIndex - 1) },
                isAvailable = chapterIndex > 0,
            )
            TvTransportButton(
                iconRes = seekBackStep.backIcon,
                label = stringResource(R.string.cd_rewind_seconds_fmt, seekBackStep.seconds),
                onClick = viewModel::skipBackward,
            )
            TvAudioPlayButton(
                isPlaying = playbackState.isPlaying,
                isBuffering = playbackState.isBuffering,
                onClick = viewModel::togglePlayPause,
                modifier = Modifier.focusRequester(playFocus),
            )
            TvTransportButton(
                iconRes = seekForwardStep.forwardIcon,
                label = stringResource(R.string.cd_forward_seconds_fmt, seekForwardStep.seconds),
                onClick = viewModel::skipForward,
            )
            TvTransportButton(
                iconRes = R.drawable.ic_player_skip_forward,
                label = stringResource(R.string.cd_next),
                onClick = { viewModel.seekToChapter(chapterIndex + 1) },
                isAvailable = chapterIndex < chapters.lastIndex,
            )
        },
        end = {
            TvActionButton(
                iconRes = R.drawable.ic_playlist_alt,
                label = stringResource(R.string.cd_abs_chapters),
                onClick = { panels.open(AudiobookPlayerPanel.CHAPTERS) },
                size = TvActionButtonSize,
            )
            if (canBookmark) {
                TvActionButton(
                    iconRes =
                        if (hasBookmarks) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
                    label = stringResource(R.string.cd_abs_bookmarks),
                    onClick = {
                        panels.open(AudiobookPlayerPanel.BOOKMARKS)
                        viewModel.refreshBookmarks()
                    },
                    size = TvActionButtonSize,
                    iconTint = if (hasBookmarks) activeTint else normalTint,
                )
            }
            TvActionButton(
                iconRes = R.drawable.ic_options,
                label = stringResource(R.string.cd_music_more_options),
                onClick = { panels.open(AudiobookPlayerPanel.MORE) },
                size = TvActionButtonSize,
            )
        },
    )
}
