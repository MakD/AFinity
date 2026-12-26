package com.makd.afinity.ui.tv.audio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityLyricLine
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.MusicPlaybackState
import com.makd.afinity.data.models.music.RepeatMode
import com.makd.afinity.data.models.music.isSynced
import com.makd.afinity.data.models.music.mainArtist
import com.makd.afinity.data.models.player.PlaybackStats
import com.makd.afinity.ui.music.components.AddToPlaylistViewModel
import com.makd.afinity.ui.music.player.MusicLyricsView
import com.makd.afinity.ui.music.player.MusicPlayerPanel
import com.makd.afinity.ui.music.player.MusicPlayerPanelWindows
import com.makd.afinity.ui.music.player.MusicPlayerPanels
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.music.player.PlainLyricLine
import com.makd.afinity.ui.music.player.UnsyncedLabel
import com.makd.afinity.ui.music.player.rememberMusicPlayerPanels
import com.makd.afinity.ui.music.player.rememberSleepTimerLabel
import com.makd.afinity.ui.music.player.withoutPosition
import com.makd.afinity.ui.player.components.AudioFormatBadge
import com.makd.afinity.ui.player.components.rememberDominantColor
import com.makd.afinity.ui.player.utils.KeepScreenOn
import com.makd.afinity.ui.theme.isDarkSurface
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.tv.components.TvActionButtonSize
import com.makd.afinity.ui.tv.components.TvFavoriteButton
import com.makd.afinity.ui.tv.player.TvPlaybackStats
import com.makd.afinity.ui.utils.requestFocusWhenReady
import com.makd.afinity.ui.utils.scrollTextOnTv
import kotlinx.coroutines.launch

private const val LYRICS_FADE_MILLIS = 400
private val LyricsCoverWidth = 230.dp

@Composable
internal fun TvMusicPlayerScreen(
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
    val showPlaybackStats by viewModel.showPlaybackStats.collectAsStateWithLifecycle()
    val playbackStats by viewModel.playbackStats.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val panels = rememberMusicPlayerPanels()
    val playFocus = remember { FocusRequester() }
    val sleepTimerLabel = rememberSleepTimerLabel(playbackState)
    val track = playbackState.currentTrack

    var hadTrack by remember { mutableStateOf(false) }
    LaunchedEffect(track) {
        if (track != null) {
            hadTrack = true
        } else if (hadTrack) {
            onNavigateBack()
        }
    }
    LaunchedEffect(showPlaybackStats) {
        if (!showPlaybackStats) playFocus.requestFocusWhenReady()
    }

    val accentColor by
        animateColorAsState(
            targetValue =
                rememberDominantColor(
                    track?.images?.primary?.toString(),
                    MaterialTheme.colorScheme.surface,
                ),
            animationSpec = tween(durationMillis = 800),
            label = "musicAccent",
        )

    TvAudioPlayerFrame(
        accentColor = accentColor,
        canCalmDown = playbackState.isPlaying && !panels.isAnyOpen && !showPlaybackStats,
        progress = {
            val state = livePlaybackState.value
            if (state.durationMs > 0L) state.positionMs.toFloat() / state.durationMs else 0f
        },
        snackbarHostState = snackbarHostState,
        details = { calmness ->
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    fadeIn(tween(LYRICS_FADE_MILLIS)) togetherWith
                        fadeOut(tween(LYRICS_FADE_MILLIS))
                },
                contentAlignment = Alignment.CenterStart,
                label = "tvLyrics",
                modifier = Modifier.fillMaxSize(),
            ) { lyricsVisible ->
                if (lyricsVisible) {
                    LyricsDetails(
                        track = track,
                        lyrics = lyrics,
                        isLoading = lyricsLoading,
                        playback = livePlaybackState,
                        accentColor = accentColor,
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        TrackDetails(
                            track = track,
                            accentColor = accentColor,
                            calmness = calmness,
                            onNavigateToAlbum = onNavigateToAlbum,
                            onNavigateToArtist = onNavigateToArtist,
                        )
                    }
                }
            }
        },
        controls = {
            TvAudioSeekBar(
                position = { livePlaybackState.value.positionMs },
                bufferedPosition = { livePlaybackState.value.bufferedPositionMs },
                duration = playbackState.durationMs,
                onSeek = viewModel::seekTo,
                modifier = Modifier.focusProperties { down = playFocus },
                timeRowCenter = {
                    AudioFormatBadge(
                        codec =
                            playbackState.audioCodec?.let { PlaybackStats.friendlyCodecName(it) },
                        isTranscoding = playbackState.isServerTranscode,
                        accentColor = accentColor,
                    )
                },
            )
            MusicButtons(
                playbackState = playbackState,
                showLyrics = showLyrics,
                sleepTimerLabel = sleepTimerLabel,
                viewModel = viewModel,
                panels = panels,
                playFocus = playFocus,
            )
        },
        overlays = {
            MusicPlayerPanelWindows(
                panels = panels,
                viewModel = viewModel,
                addToPlaylistViewModel = addToPlaylistViewModel,
                playbackState = playbackState,
                sleepTimerLabel = sleepTimerLabel,
                onMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
            ) { onDismiss ->
                TvMusicQueue(viewModel = viewModel, onDismiss = onDismiss)
            }
            if (showPlaybackStats) {
                BackHandler(onBack = viewModel::togglePlaybackStats)
                TvPlaybackStats(stats = playbackStats, onClose = viewModel::togglePlaybackStats)
            }
        },
    )
}

@Composable
private fun MusicButtons(
    playbackState: MusicPlaybackState,
    showLyrics: Boolean,
    sleepTimerLabel: String?,
    viewModel: MusicPlayerViewModel,
    panels: MusicPlayerPanels,
    playFocus: FocusRequester,
) {
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    TvAudioButtonRow(
        modifier = Modifier.padding(top = 4.dp),
        start = {
            if (!isOffline) {
                TvFavoriteButton(
                    isFavorite = playbackState.currentTrack?.favorite == true,
                    onClick = viewModel::toggleCurrentTrackFavorite,
                    size = TvActionButtonSize,
                )
            }
            if (sleepTimerLabel != null) {
                TvActionButton(
                    iconRes = R.drawable.ic_moon_filled,
                    label = sleepTimerLabel,
                    onClick = { panels.open(MusicPlayerPanel.SLEEP_TIMER) },
                    size = TvActionButtonSize,
                    description = stringResource(R.string.cd_music_sleep_timer),
                    iconTint = MaterialTheme.colorScheme.primary,
                )
            }
        },
        center = {
            TvTransportButton(
                iconRes = R.drawable.ic_arrows_shuffle,
                label = stringResource(R.string.cd_music_shuffle),
                onClick = viewModel::toggleShuffle,
                isActive = playbackState.shuffled,
            )
            TvTransportButton(
                iconRes = R.drawable.ic_player_skip_back,
                label = stringResource(R.string.cd_previous),
                onClick = viewModel::skipPrevious,
            )
            TvAudioPlayButton(
                isPlaying = playbackState.isPlaying,
                isBuffering = playbackState.isBuffering,
                onClick = viewModel::togglePlayPause,
                modifier = Modifier.focusRequester(playFocus),
            )
            TvTransportButton(
                iconRes = R.drawable.ic_player_skip_forward,
                label = stringResource(R.string.cd_next),
                onClick = viewModel::skipNext,
            )
            TvTransportButton(
                iconRes =
                    when (playbackState.repeatMode) {
                        RepeatMode.OFF -> R.drawable.ic_repeat_off
                        RepeatMode.ALL -> R.drawable.ic_repeat
                        RepeatMode.ONE -> R.drawable.ic_repeat_once
                    },
                label = stringResource(R.string.cd_music_repeat),
                onClick = viewModel::cycleRepeatMode,
                isActive = playbackState.repeatMode != RepeatMode.OFF,
            )
        },
        end = {
            TvActionButton(
                iconRes = R.drawable.ic_article,
                label = stringResource(R.string.cd_music_lyrics),
                onClick = viewModel::toggleLyrics,
                size = TvActionButtonSize,
                iconTint =
                    if (showLyrics) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
            )
            TvActionButton(
                iconRes = R.drawable.ic_playlist_alt,
                label = stringResource(R.string.cd_music_queue),
                onClick = { panels.open(MusicPlayerPanel.QUEUE) },
                size = TvActionButtonSize,
            )
            TvActionButton(
                iconRes = R.drawable.ic_options,
                label = stringResource(R.string.cd_music_more_options),
                onClick = { panels.open(MusicPlayerPanel.MORE) },
                size = TvActionButtonSize,
            )
        },
    )
}

@Composable
private fun TrackDetails(
    track: AfinityTrack?,
    accentColor: Color,
    calmness: () -> Float,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (AfinityArtist) -> Unit,
) {
    TvAudioDetails(
        title = track?.name ?: stringResource(R.string.music_player_nothing_playing),
        subtitle = track.artistName(),
        accentLine = track?.album,
        accentColor = accentColor,
        calmness = calmness,
        onSubtitleClick = track?.mainArtist()?.let { artist -> { onNavigateToArtist(artist) } },
        onAccentLineClick = track?.albumId?.let { id -> { onNavigateToAlbum(id.toString()) } },
    ) { modifier ->
        TrackCover(track = track, modifier = modifier)
    }
}

@Composable
private fun LyricsDetails(
    track: AfinityTrack?,
    lyrics: List<AfinityLyricLine>,
    isLoading: Boolean,
    playback: State<MusicPlaybackState>,
    accentColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.width(LyricsCoverWidth)) {
            TrackCover(track = track, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
            Text(
                text = track?.name.orEmpty(),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 14.dp),
            )
            Text(
                text = track.artistName(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (!isLoading && lyrics.isNotEmpty() && !lyrics.isSynced) {
                PlainLyrics(lyrics = lyrics, playback = playback)
            } else {
                MusicLyricsView(
                    lyrics = lyrics,
                    playback = playback,
                    isLoading = isLoading,
                    onSeek = null,
                    accentColor = accentColor,
                    lineStyle =
                        MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Start),
                )
            }
        }
    }
}

@Composable
private fun PlainLyrics(lyrics: List<AfinityLyricLine>, playback: State<MusicPlaybackState>) {
    val scrollState = rememberScrollState()
    val isDark = isDarkSurface()
    val isPlaying by remember(playback) { derivedStateOf { playback.value.isPlaying } }
    KeepScreenOn(keepOn = isPlaying)
    Column(
        modifier =
            Modifier.fillMaxSize()
                .scrollTextOnTv(state = scrollState, shape = RoundedCornerShape(16.dp))
                .verticalScroll(scrollState)
                .padding(vertical = 16.dp),
    ) {
        UnsyncedLabel(isDark = isDark)
        lyrics.forEach { line -> PlainLyricLine(text = line.text, isDark = isDark) }
    }
}

@Composable
private fun TrackCover(track: AfinityTrack?, modifier: Modifier) {
    TvAudioCover(
        imageUrl = track?.images?.primary?.toString(),
        blurHash = track?.images?.primaryImageBlurHash,
        placeholderIcon = painterResource(R.drawable.ic_music),
        modifier = modifier,
    )
}

private fun AfinityTrack?.artistName(): String =
    this?.let { it.artist ?: it.artists.firstOrNull() }.orEmpty()
