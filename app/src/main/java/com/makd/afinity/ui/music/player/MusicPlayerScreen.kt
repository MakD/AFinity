package com.makd.afinity.ui.music.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.MusicPlaybackState
import com.makd.afinity.data.models.music.RepeatMode
import com.makd.afinity.data.models.music.mainArtist
import com.makd.afinity.data.models.player.PlaybackStats
import com.makd.afinity.ui.components.formatClock
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.rememberCastChooserLauncher
import com.makd.afinity.ui.components.rememberTogglePop
import com.makd.afinity.ui.music.components.AddToPlaylistViewModel
import com.makd.afinity.ui.music.player.components.MusicPlayerControls
import com.makd.afinity.ui.player.components.AudioCoverArt
import com.makd.afinity.ui.player.components.AudioCoverStyle
import com.makd.afinity.ui.player.components.AudioPlayerControlSlot
import com.makd.afinity.ui.player.components.AudioPlayerLayout
import com.makd.afinity.ui.player.components.AudioPlayerScaffold
import com.makd.afinity.ui.player.components.AudioPlayerTitleBlock
import com.makd.afinity.ui.player.components.PlaybackStatsOverlay
import com.makd.afinity.ui.player.components.PlayerSheetState
import com.makd.afinity.ui.player.components.SwipeCoverItem
import com.makd.afinity.ui.player.components.SwipeableCover
import com.makd.afinity.ui.player.components.rememberDominantColor
import com.makd.afinity.ui.player.components.rememberSleepTimerRemainingMs
import com.makd.afinity.ui.player.components.sheetContent
import com.makd.afinity.ui.player.components.sheetCover
import com.makd.afinity.ui.player.components.sheetCoverArea
import java.util.UUID
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlayerScreen(
    sheet: PlayerSheetState,
    onNavigateBack: () -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (AfinityArtist) -> Unit,
    viewModel: MusicPlayerViewModel = hiltViewModel(),
    addToPlaylistViewModel: AddToPlaylistViewModel = hiltViewModel(),
) {
    val livePlaybackState = viewModel.playbackState.collectAsStateWithLifecycle()
    val playbackState by
        remember(livePlaybackState) {
            derivedStateOf(structuralEqualityPolicy()) {
                livePlaybackState.value.withoutPosition()
            }
        }
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val showLyrics by viewModel.showLyrics.collectAsStateWithLifecycle()
    val lyricsLoading by viewModel.lyricsLoading.collectAsStateWithLifecycle()
    val isMusicCasting by viewModel.isMusicCasting.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val showPlaybackStats by viewModel.showPlaybackStats.collectAsStateWithLifecycle()
    val playbackStats by viewModel.playbackStats.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val panels = rememberMusicPlayerPanels()
    val launchCastChooser = rememberCastChooserLauncher(viewModel.castManager)

    var hadTrack by remember { mutableStateOf(false) }
    LaunchedEffect(playbackState.currentTrack) {
        if (playbackState.currentTrack != null) {
            hadTrack = true
        } else if (hadTrack) {
            onNavigateBack()
        }
    }

    val coverUrl = playbackState.currentTrack?.images?.primary?.toString()
    val coverBlurHash = playbackState.currentTrack?.images?.primaryImageBlurHash
    val defaultColor = MaterialTheme.colorScheme.surface
    val dominantColor = rememberDominantColor(coverUrl, defaultColor)
    val animatedColor by
        animateColorAsState(
            targetValue = dominantColor,
            animationSpec = tween(durationMillis = 800),
            label = "color",
        )

    val isLandscape = isLandscapeWindow()

    val sleepTimerLabel = rememberSleepTimerLabel(playbackState)

    AudioPlayerScaffold(
        sheet = sheet,
        isLandscape = isLandscape,
        isCasting = isMusicCasting,
        accentColor = animatedColor,
        snackbarHostState = snackbarHostState,
        onMinimize = onNavigateBack,
        onCastClick = launchCastChooser,
        onMoreClick = { panels.open(MusicPlayerPanel.MORE) },
        sleepTimerLabel = sleepTimerLabel,
        onSleepTimerClick = { panels.open(MusicPlayerPanel.SLEEP_TIMER) },
        castRemote = {
            MusicCastRemote(
                viewModel = viewModel,
                coverUrl = coverUrl,
                accentColor = animatedColor,
                showLyrics = showLyrics,
                lyrics = lyrics,
                lyricsLoading = lyricsLoading,
                onNavigateBack = onNavigateBack,
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToArtist = onNavigateToArtist,
                onOpenQueue = { panels.open(MusicPlayerPanel.QUEUE) },
                onOpenMore = { panels.open(MusicPlayerPanel.MORE) },
            )
        },
        cover = { style ->
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(400)) },
                label = "lyricsToggle",
                modifier = Modifier.fillMaxSize(),
            ) { lyricsVisible ->
                if (lyricsVisible) {
                    Box(modifier = Modifier.fillMaxSize().sheetContent(sheet)) {
                        MusicLyricsView(
                            lyrics = lyrics,
                            playback = livePlaybackState,
                            isLoading = lyricsLoading,
                            onSeek = viewModel::seekTo,
                            accentColor = animatedColor,
                        )
                    }
                } else {
                    MusicSwipeableCover(
                        sheet = sheet,
                        viewModel = viewModel,
                        coverUrl = coverUrl,
                        coverBlurHash = coverBlurHash,
                        currentTrackId = playbackState.currentTrack?.id,
                        repeatMode = playbackState.repeatMode,
                        isMusicCasting = isMusicCasting,
                        style = style,
                    )
                }
            }
        },
        info = {
            val track = playbackState.currentTrack
            val album = track?.album
            AudioPlayerTitleBlock(
                title = track?.name ?: stringResource(R.string.music_player_nothing_playing),
                subtitle = track?.let { it.artist ?: it.artists.firstOrNull() ?: "" } ?: "",
                accentLine = album,
                accentColor = animatedColor,
                isLandscape = isLandscape,
                onSubtitleClick =
                    track?.mainArtist()?.let { artist -> { onNavigateToArtist(artist) } },
                onAccentLineClick =
                    track
                        ?.albumId
                        ?.takeIf { album != null }
                        ?.let { id -> { onNavigateToAlbum(id.toString()) } },
                trailing = {
                    if (!isOffline) {
                        val pop = rememberTogglePop(track?.favorite == true)
                        IconButton(
                            onClick = {
                                pop.onTap()
                                viewModel.toggleCurrentTrackFavorite()
                            },
                            modifier = pop.ring(MaterialTheme.colorScheme.error, 24.dp),
                        ) {
                            Icon(
                                modifier = pop.icon(),
                                painter =
                                    painterResource(
                                        if (track?.favorite == true) R.drawable.ic_favorite_filled
                                        else R.drawable.ic_favorite,
                                    ),
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint =
                                    if (track?.favorite == true) MaterialTheme.colorScheme.error
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                            alpha = 0.8f,
                                        ),
                            )
                        }
                    }
                },
            )
        },
        controls = {
            val livePlayback = livePlaybackState.value
            MusicPlayerControls(
                positionMs = livePlayback.positionMs,
                durationMs = playbackState.durationMs,
                bufferedPositionMs = livePlayback.bufferedPositionMs,
                isPlaying = playbackState.isPlaying,
                isBuffering = playbackState.isBuffering,
                onPlayPauseClick = viewModel::togglePlayPause,
                onPrevious = viewModel::skipPrevious,
                onNext = viewModel::skipNext,
                onSeek = viewModel::seekTo,
                onSeekBackward = viewModel::seekBackward,
                onSeekForward = viewModel::seekForward,
                accentColor = animatedColor,
                audioCodec = playbackState.audioCodec?.let { PlaybackStats.friendlyCodecName(it) },
                isServerTranscode = playbackState.isServerTranscode,
            )
        },
        actions = {
            AudioPlayerControlSlot(
                painter = painterResource(R.drawable.ic_arrows_shuffle),
                contentDescription = stringResource(R.string.cd_music_shuffle),
                onClick = viewModel::toggleShuffle,
                active = playbackState.shuffled,
                activeColor = animatedColor,
            )
            AudioPlayerControlSlot(
                painter =
                    painterResource(
                        when (playbackState.repeatMode) {
                            RepeatMode.OFF -> R.drawable.ic_repeat_off
                            RepeatMode.ALL -> R.drawable.ic_repeat
                            RepeatMode.ONE -> R.drawable.ic_repeat_once
                        },
                    ),
                contentDescription = stringResource(R.string.cd_music_repeat),
                onClick = viewModel::cycleRepeatMode,
                active = playbackState.repeatMode != RepeatMode.OFF,
                activeColor = animatedColor,
            )
            AudioPlayerControlSlot(
                painter = painterResource(R.drawable.ic_article),
                contentDescription = stringResource(R.string.cd_music_lyrics),
                onClick = viewModel::toggleLyrics,
                active = showLyrics,
                activeColor = animatedColor,
            )
            AudioPlayerControlSlot(
                painter = painterResource(R.drawable.ic_playlist_alt),
                contentDescription = stringResource(R.string.cd_music_queue),
                onClick = { panels.open(MusicPlayerPanel.QUEUE) },
            )
        },
    ) {
        MusicPlayerPanelWindows(
            panels = panels,
            viewModel = viewModel,
            addToPlaylistViewModel = addToPlaylistViewModel,
            playbackState = playbackState,
            sleepTimerLabel = sleepTimerLabel,
            onMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
        ) { onDismiss ->
            MusicQueueSheet(onDismiss = onDismiss, viewModel = viewModel)
        }

        if (showPlaybackStats) {
            PlaybackStatsOverlay(
                stats = playbackStats,
                onClose = viewModel::togglePlaybackStats,
            )
        }
    }
}

@Composable
internal fun rememberSleepTimerLabel(playbackState: MusicPlaybackState): String? {
    val remainingMs = rememberSleepTimerRemainingMs(playbackState.sleepTimerEndMs)
    return when {
        playbackState.sleepTimerEndOfTrack ->
            stringResource(R.string.music_sleep_timer_end_of_track_short)
        playbackState.sleepTimerEndMs != null -> formatClock(remainingMs)
        else -> null
    }
}

private data class MusicCoverImage(val url: String?, val blurHash: String?)

private fun AfinityTrack.toCoverImage() =
    MusicCoverImage(url = images.primary?.toString(), blurHash = images.primaryImageBlurHash)

private fun neighbourIndex(queueSize: Int, index: Int, step: Int, repeatMode: RepeatMode): Int? {
    if (queueSize < 2) return null
    val target = index + step
    return when {
        target in 0 until queueSize -> target
        repeatMode == RepeatMode.ALL -> Math.floorMod(target, queueSize)
        else -> null
    }
}

@Composable
private fun MusicSwipeableCover(
    sheet: PlayerSheetState,
    viewModel: MusicPlayerViewModel,
    coverUrl: String?,
    coverBlurHash: String?,
    currentTrackId: UUID?,
    repeatMode: RepeatMode,
    isMusicCasting: Boolean,
    style: AudioCoverStyle,
) {
    val swipeEnabled by viewModel.swipeToSkipEnabled.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val currentIndex by viewModel.currentIndex.collectAsStateWithLifecycle()

    val canSlide =
        !isMusicCasting &&
            currentTrackId != null &&
            queue.getOrNull(currentIndex)?.id == currentTrackId
    val previousIndex =
        if (canSlide) neighbourIndex(queue.size, currentIndex, -1, repeatMode) else null
    val nextIndex = if (canSlide) neighbourIndex(queue.size, currentIndex, 1, repeatMode) else null
    val coverModifier = AudioPlayerLayout.CoverSizeCap.aspectRatio(1f)

    SwipeableCover(
        current = SwipeCoverItem(currentIndex, MusicCoverImage(coverUrl, coverBlurHash)),
        enabled = swipeEnabled,
        hasPrevious = isMusicCasting || previousIndex != null,
        hasNext = isMusicCasting || nextIndex != null,
        onPrevious = viewModel::skipToPreviousTrack,
        onNext = viewModel::skipNext,
        horizontalOverflow = style.horizontalOverflow,
        modifier = Modifier.fillMaxSize().sheetCoverArea(sheet),
        previous = previousIndex?.let { SwipeCoverItem(it, queue[it].toCoverImage()) },
        next = nextIndex?.let { SwipeCoverItem(it, queue[it].toCoverImage()) },
    ) { image, isCurrent ->
        AudioCoverArt(
            imageUrl = image.url,
            blurHash = image.blurHash,
            placeholderIcon = painterResource(R.drawable.ic_music),
            style = if (isCurrent) style.flat() else style,
            modifier = if (isCurrent) coverModifier.sheetCover(sheet, style) else coverModifier,
        )
    }
}

internal fun MusicPlaybackState.withoutPosition(): MusicPlaybackState =
    copy(positionMs = 0L, bufferedPositionMs = 0L, positionSampledAtMs = 0L)
