package com.makd.afinity.ui.player.components

import android.content.Context
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.logoImageUrlWithTransparency
import com.makd.afinity.data.models.extensions.withLogoFormat
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMediaStream
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.data.models.media.hdrLabel
import com.makd.afinity.data.models.media.isDolbyVision
import com.makd.afinity.data.models.media.runtimeTicksFor
import com.makd.afinity.data.models.player.PlayerEvent
import com.makd.afinity.data.models.player.VideoQuality
import com.makd.afinity.data.models.syncplay.SyncPlayMemberInfo
import com.makd.afinity.navigation.LocalShowAwards
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.player.common.TrackMapping
import com.makd.afinity.ui.components.AfinityBadge
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.IconSwap
import com.makd.afinity.ui.components.PlayPauseIcon
import com.makd.afinity.ui.components.formatClock
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.ratings.communityRatingOf
import com.makd.afinity.ui.components.ratings.criticRatingOf
import com.makd.afinity.ui.components.ratings.displayPriority
import com.makd.afinity.ui.components.ratings.excludingSupersededBy
import com.makd.afinity.ui.components.ratings.toDisplay
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.item.components.shared.omdbAwardsHeadline
import com.makd.afinity.ui.livetv.components.LiveBadge
import com.makd.afinity.ui.player.LocalSubtitleOrigin
import com.makd.afinity.ui.player.PlayerViewModel
import com.makd.afinity.ui.player.SubtitleSearchViewModel
import com.makd.afinity.ui.player.toLocalizedLanguageName
import com.makd.afinity.ui.utils.episodeDesignator
import com.makd.afinity.ui.utils.episodeDesignatorWithTitle
import java.util.Date
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PersonKind
import org.jellyfin.sdk.model.api.PlayMethod
import org.jellyfin.sdk.model.api.TranscodeReason

internal val PlayerControlsClearance = 100.dp
private const val CENTER_CONTROLS_SCALE = 0.85f

data class AudioStreamOption(
    val stream: AfinityMediaStream,
    val displayName: String,
    val isDefault: Boolean,
    val position: Int = 0,
    val secondaryName: String? = null,
)

data class SubtitleStreamOption(
    val stream: AfinityMediaStream?,
    val displayName: String,
    val isDefault: Boolean,
    val index: Int,
    val isNone: Boolean = false,
    val secondaryName: String? = null,
)

@Stable
internal class PlayerPanelState {
    var tracks by mutableStateOf(false)
    var quality by mutableStateOf(false)
    var speed by mutableStateOf(false)
    var episodes by mutableStateOf(false)
    var chapters by mutableStateOf(false)
    var members by mutableStateOf(false)
    var sleepTimer by mutableStateOf(false)
    var subtitleSearch by mutableStateOf(false)

    // Same conditions the panels render under, so a panel that vanished doesn't stay "open".
    fun isAnyOpen(hasQueue: Boolean, hasChapters: Boolean, isSyncPlay: Boolean): Boolean =
        tracks ||
            quality ||
            speed ||
            (episodes && hasQueue) ||
            (chapters && hasChapters) ||
            (members && isSyncPlay) ||
            sleepTimer ||
            subtitleSearch

    fun closeAll() {
        tracks = false
        quality = false
        speed = false
        episodes = false
        chapters = false
        members = false
        sleepTimer = false
        subtitleSearch = false
    }
}

private class PlayerTrackOptions(
    val audio: List<AudioStreamOption>,
    val subtitles: List<SubtitleStreamOption>,
)

@OptIn(UnstableApi::class)
@Composable
private fun rememberPlayerTrackOptions(
    uiState: PlayerViewModel.PlayerUiState,
    player: Player,
): PlayerTrackOptions {
    val currentItem = uiState.currentItem

    val unknownLang = stringResource(R.string.track_unknown)
    val trackTags =
        TrackTagLabels(
            forced = stringResource(R.string.track_tag_forced),
            hearingImpaired = stringResource(R.string.track_tag_sdh),
            external = stringResource(R.string.track_tag_external),
            original = stringResource(R.string.track_tag_original),
        )

    val isServerTranscoding = uiState.playMethod == PlayMethod.TRANSCODE
    val context = LocalContext.current

    val audioStreamOptions =
        remember(
            currentItem,
            uiState.currentMediaSourceId,
            player.currentTracks,
            isServerTranscoding,
            unknownLang,
            trackTags,
            context,
        ) {
            val currentSource =
                currentItem?.sources?.firstOrNull { it.id == uiState.currentMediaSourceId }
                    ?: currentItem?.sources?.firstOrNull()

            val embeddedAudioStreams =
                currentSource
                    ?.mediaStreams
                    ?.filter { it.type == MediaStreamType.AUDIO && !it.isExternal }
                    .orEmpty()

            val selectableStreams =
                if (isServerTranscoding) {
                    embeddedAudioStreams
                } else {
                    player.currentTracks.groups
                        .filter { it.type == C.TRACK_TYPE_AUDIO }
                        .sortedBy { group ->
                            TrackMapping.audioSortKey(group.mediaTrackGroup.getFormat(0).id)
                        }
                        .mapIndexedNotNull { ordinal, group ->
                            if (!group.isSupported) return@mapIndexedNotNull null
                            embeddedAudioStreams.getOrNull(ordinal)
                        }
                }

            val streams = selectableStreams.map { stream ->
                val localizedLang =
                    stream.localizedLanguage?.takeIf { it.isNotBlank() }
                        ?: if (stream.language.isNotEmpty() && stream.language != "und") {
                            stream.language.toLocalizedLanguageName() ?: stream.language.uppercase()
                        } else {
                            unknownLang
                        }
                val channelStr = formatAudioChannels(context, stream)
                val profileStr = prettyAudioProfile(stream.profile, stream.codec)
                val displayName = buildString {
                    append(localizedLang)
                    if (stream.isOriginal) {
                        append(" [${stream.localizedOriginal ?: trackTags.original}]")
                    }
                    if (stream.codec.isNotBlank()) append(" • ${stream.codec.uppercase()}")
                    if (channelStr != null) append(" $channelStr")
                    if (profileStr != null) append(" • $profileStr")
                }
                AudioStreamOption(
                    stream = stream,
                    displayName = displayName,
                    isDefault = stream.isDefault,
                    position = stream.index,
                    secondaryName = trackTitle(stream, null, localizedLang),
                )
            }
            assertAudioOptions(streams)
        }

    val noneText = stringResource(R.string.track_none)
    val trackFmt = stringResource(R.string.track_number_fmt)
    val onDeviceText = stringResource(R.string.player_subtitle_on_device)
    val outOfSyncText = stringResource(R.string.player_subtitle_out_of_sync)
    val onServerText = stringResource(R.string.player_subtitle_on_server)

    val subtitleStreamOptions =
        remember(
            currentItem,
            uiState.currentMediaSourceId,
            uiState.sideLoadedSubtitleUris,
            uiState.localSubtitleTracks,
            player.currentTracks,
            noneText,
            trackFmt,
            trackTags,
            onDeviceText,
            outOfSyncText,
            onServerText,
        ) {
            val currentSource =
                currentItem?.sources?.firstOrNull { it.id == uiState.currentMediaSourceId }
                    ?: currentItem?.sources?.firstOrNull()
            val serverSubtitleStreams =
                currentSource?.mediaStreams?.filter { it.type == MediaStreamType.SUBTITLE }
                    ?: emptyList()
            val embeddedSubtitleStreams = serverSubtitleStreams.filter { !it.isExternal }

            val options = mutableListOf<SubtitleStreamOption>()
            options.add(
                SubtitleStreamOption(
                    stream = null,
                    displayName = noneText,
                    isDefault = false,
                    index = -1,
                    isNone = true,
                ),
            )
            var embeddedOrdinal = 0
            val textTrackGroups =
                player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
            val externalUris = textTrackGroups.mapNotNull {
                it.mediaTrackGroup.getFormat(0).customData as? String
            }
            textTrackGroups.forEachIndexed { index, trackGroup ->
                val format = trackGroup.mediaTrackGroup.getFormat(0)
                val sideLoadedIndex =
                    TrackMapping.streamIndexFromSideLoadedId(format.id)
                        ?: TrackMapping.streamIndexFromExternalUri(
                            format.customData as? String,
                            uiState.sideLoadedSubtitleUris,
                            externalUris,
                        )
                val serverStream =
                    if (sideLoadedIndex != null) {
                        serverSubtitleStreams.firstOrNull { it.index == sideLoadedIndex }
                    } else if (format.customData == null) {
                        embeddedSubtitleStreams.getOrNull(embeddedOrdinal++)
                    } else {
                        null
                    }
                if (!trackGroup.isSupported) return@forEachIndexed
                val streamIndex = serverStream?.index ?: sideLoadedIndex ?: return@forEachIndexed

                val displayName =
                    if (serverStream != null) {
                        val langCode = serverStream.language.ifEmpty { format.language.orEmpty() }
                        val localizedLang =
                            serverStream.localizedLanguage?.takeIf {
                                it.isNotBlank() && !isPlaceholderLanguage(it)
                            }
                                ?: if (!isPlaceholderLanguage(langCode)) {
                                    langCode.toLocalizedLanguageName() ?: langCode.uppercase()
                                } else {
                                    cleanTrackTitle(
                                        serverStream.title,
                                        serverStream,
                                        format.sampleMimeType,
                                    ) ?: String.format(trackFmt, index + 1)
                                }
                        buildString {
                            append(localizedLang)
                            if (serverStream.isOriginal) {
                                append(
                                    " [${serverStream.localizedOriginal ?: trackTags.original}]",
                                )
                            }
                            if (serverStream.isForced) {
                                append(" [${serverStream.localizedForced ?: trackTags.forced}]")
                            }
                            if (serverStream.isHearingImpaired) {
                                append(
                                    " [${serverStream.localizedHearingImpaired ?: trackTags.hearingImpaired}]",
                                )
                            }
                        }
                    } else {
                        val langCode = format.language.orEmpty()
                        cleanTrackTitle(format.label, null, format.sampleMimeType, langCode)
                            ?: if (!isPlaceholderLanguage(langCode)) {
                                langCode.toLocalizedLanguageName() ?: langCode.uppercase()
                            } else {
                                String.format(trackFmt, index + 1)
                            }
                    }

                val localTrack = uiState.localSubtitleTracks[streamIndex]
                options.add(
                    SubtitleStreamOption(
                        stream = serverStream,
                        displayName = localTrack?.label ?: displayName,
                        isDefault = trackGroup.isSelected,
                        index = streamIndex,
                        isNone = false,
                        secondaryName =
                            when (localTrack?.origin) {
                                LocalSubtitleOrigin.DEVICE -> onDeviceText
                                LocalSubtitleOrigin.DEVICE_OUT_OF_SYNC -> outOfSyncText
                                LocalSubtitleOrigin.SERVER_ADDED -> onServerText
                                null ->
                                    subtitleSecondaryLabel(
                                        stream = serverStream,
                                        formatLabel = format.label,
                                        formatMimeType = format.sampleMimeType,
                                        primaryLabel = displayName,
                                        externalTag =
                                            if (
                                                serverStream?.isExternal == true ||
                                                    (serverStream == null &&
                                                        format.customData != null)
                                            ) {
                                                serverStream?.localizedExternal
                                                    ?: trackTags.external
                                            } else {
                                                null
                                            },
                                    )
                            },
                    ),
                )
            }
            val ordered = options.sortedBy { option ->
                when {
                    option.isNone -> Int.MIN_VALUE
                    option.stream != null -> option.stream.index
                    else -> Int.MAX_VALUE
                }
            }
            assertSubtitleOptions(ordered, trackFmt)
        }

    return PlayerTrackOptions(audioStreamOptions, subtitleStreamOptions)
}

@OptIn(UnstableApi::class)
@Composable
internal fun rememberPauseDetailsVisible(
    uiState: PlayerViewModel.PlayerUiState,
    isSuspended: Boolean = false,
): MutableState<Boolean> {
    val visible = remember { mutableStateOf(false) }
    val eligible =
        !isSuspended &&
            uiState.pauseScreenEnabled &&
            !uiState.isPlaying &&
            !uiState.playWhenReady &&
            !uiState.isControlsLocked &&
            !uiState.isInPictureInPictureMode &&
            !uiState.sleepTimerExpired &&
            uiState.currentItem != null &&
            !uiState.isLiveChannel &&
            !uiState.isPlayingIntro

    LaunchedEffect(eligible, uiState.pauseScreenDelaySeconds) {
        if (eligible) {
            delay(uiState.pauseScreenDelaySeconds.seconds)
            visible.value = true
        } else {
            visible.value = false
        }
    }
    return visible
}

@OptIn(UnstableApi::class)
@Composable
internal fun PlayerTitle(
    uiState: PlayerViewModel.PlayerUiState,
    playlistQueue: List<AfinityItem>,
    currentPlaylistIndex: Int,
    modifier: Modifier = Modifier,
) {
    val displayItem =
        if (uiState.isPlayingIntro) {
            playlistQueue.getOrNull(currentPlaylistIndex + 1) ?: uiState.currentItem
        } else {
            uiState.currentItem
        }

    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        if (displayItem is AfinityMovie) {
            if (displayItem.images.logo != null) {
                AsyncImage(
                    imageUrl = displayItem.images.logoImageUrlWithTransparency(),
                    contentDescription = stringResource(R.string.cd_logo),
                    modifier = Modifier.height(60.dp).widthIn(max = 200.dp),
                    contentScale = ContentScale.Fit,
                    blurHash = null,
                    targetWidth = 200.dp,
                    targetHeight = 60.dp,
                )
            } else {
                Text(
                    text = displayItem.name,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (displayItem is AfinityEpisode) {
            Column(
                horizontalAlignment = Alignment.Start,
                modifier = Modifier.wrapContentWidth(),
            ) {
                val seriesLogoUri = displayItem.seriesLogo ?: displayItem.images.showLogo
                if (seriesLogoUri != null) {
                    AsyncImage(
                        imageUrl = seriesLogoUri.toString().withLogoFormat(),
                        contentDescription = stringResource(R.string.cd_series_logo),
                        modifier = Modifier.height(60.dp).widthIn(max = 200.dp),
                        contentScale = ContentScale.Fit,
                        targetWidth = 200.dp,
                        targetHeight = 60.dp,
                    )
                } else {
                    Text(
                        text = displayItem.seriesName,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = episodeDesignatorWithTitle(displayItem, displayItem.name),
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerControls(
    uiState: PlayerViewModel.PlayerUiState,
    playbackProgress: State<PlayerViewModel.PlaybackProgress>,
    player: Player,
    onPlayerEvent: (PlayerEvent) -> Unit,
    onBackClick: () -> Unit,
    onNextClick: () -> Unit = {},
    onPreviousClick: () -> Unit = {},
    onPipToggle: () -> Unit = {},
    playlistQueue: List<AfinityItem> = emptyList(),
    currentPlaylistIndex: Int = -1,
    playlistContentStartIndex: Int = 0,
    playlistCollectionName: String? = null,
    onJumpToEpisode: (java.util.UUID) -> Unit = {},
    onVersionToggleRequest: () -> Unit = {},
    isSyncPlay: Boolean = false,
    onSyncPlayClick: () -> Unit = {},
    syncPlayMembers: List<String> = emptyList(),
    syncPlayGroupName: String = "",
    syncPlayMemberInfo: Map<String, SyncPlayMemberInfo> = emptyMap(),
    onPanelOpenChange: (Boolean) -> Unit = {},
    seekBarAnchor: SeekBarAnchor? = null,
) {
    val panels = remember { PlayerPanelState() }
    val showPauseDetails by rememberPauseDetailsVisible(uiState)
    val shouldShowControls = uiState.showControls && !uiState.isInPictureInPictureMode
    val logoStartPadding =
        animateDpAsState(
            targetValue = if (shouldShowControls) 60.dp else 0.dp,
            animationSpec = tween(300),
            label = "logoStartPadding",
        )
    val overlayBottomPadding =
        animateDpAsState(
            targetValue = if (shouldShowControls) PlayerControlsClearance else 24.dp,
            animationSpec = tween(300),
            label = "overlayBottomPadding",
        )

    val controlsMotion = rememberControlsMotion()

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = shouldShowControls,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(200)),
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.46f)))
        }

        AnimatedVisibility(
            visible = showPauseDetails,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(180)),
        ) {
            PauseDetailsOverlay(
                uiState = uiState,
                playbackProgress = playbackProgress,
                onPlayerEvent = onPlayerEvent,
            )
        }
        AnimatedVisibility(
            visible =
                !uiState.isInPictureInPictureMode &&
                    !showPauseDetails &&
                    (!uiState.logoAutoHide || uiState.showControls),
            enter = fadeIn(animationSpec = tween(CONTROLS_MILLIS)) + controlsMotion.topEnter,
            exit = fadeOut(animationSpec = tween(CONTROLS_MILLIS)) + controlsMotion.topExit,
        ) {
            Box(
                modifier =
                    Modifier.align(Alignment.TopStart)
                        .fillMaxWidth()
                        .playerOverlayInsets(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            ) {
                PlayerTitle(
                    uiState = uiState,
                    playlistQueue = playlistQueue,
                    currentPlaylistIndex = currentPlaylistIndex,
                    modifier = Modifier.deferredPadding(start = { logoStartPadding.value }),
                )
            }
        }
        AnimatedVisibility(
            visible = shouldShowControls,
            enter = fadeIn(animationSpec = tween(CONTROLS_MILLIS)),
            exit = fadeOut(animationSpec = tween(CONTROLS_MILLIS)),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                TopControls(
                    modifier =
                        Modifier.align(Alignment.TopCenter)
                            .animateEnterExit(
                                enter = controlsMotion.topEnter,
                                exit = controlsMotion.topExit,
                            ),
                    uiState = uiState,
                    onPlayerEvent = onPlayerEvent,
                    onBackClick = onBackClick,
                    onLockToggle = { onPlayerEvent(PlayerEvent.ToggleLock) },
                    onPipToggle = onPipToggle,
                    isSyncPlay = isSyncPlay,
                    onSyncPlayClick = {
                        if (isSyncPlay) panels.members = !panels.members else onSyncPlayClick()
                    },
                )

                if (!uiState.isInPictureInPictureMode) {
                    val showsPlaybackControls = !uiState.isControlsLocked && !showPauseDetails
                    CenterPlayButton(
                        uiState = uiState,
                        isPlaying = uiState.isPlaying,
                        visible = uiState.showControls && showsPlaybackControls,
                        isBuffering = uiState.isBuffering && uiState.playWhenReady,
                        hasQueueNeighbors = playlistQueue.size > 1,
                        onPlayPauseClick = {
                            if (uiState.isPlaying) onPlayerEvent(PlayerEvent.Pause)
                            else onPlayerEvent(PlayerEvent.Play)
                        },
                        onSeekBackward = {
                            onPlayerEvent(PlayerEvent.SeekRelative(-uiState.seekBackStep.millis))
                        },
                        onSeekForward = {
                            onPlayerEvent(PlayerEvent.SeekRelative(uiState.seekForwardStep.millis))
                        },
                        onNextClick = onNextClick,
                        onPreviousClick = onPreviousClick,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    AnimatedVisibility(
                        visible = showsPlaybackControls,
                        modifier =
                            Modifier.align(Alignment.BottomCenter)
                                .animateEnterExit(
                                    enter = controlsMotion.bottomEnter,
                                    exit = controlsMotion.bottomExit,
                                ),
                        enter = fadeIn(tween(200)) + controlsMotion.bottomEnter,
                        exit = fadeOut(tween(200)) + controlsMotion.bottomExit,
                    ) {
                        BottomControls(
                            uiState = uiState,
                            playbackProgress = playbackProgress,
                            onPlayerEvent = onPlayerEvent,
                            onSpeedToggle = { panels.speed = !panels.speed },
                            onTrackPanelToggle = { panels.tracks = !panels.tracks },
                            onQualityToggle =
                                if (
                                    uiState.availableQualities.size > 1 &&
                                        !uiState.isLiveChannel &&
                                        !uiState.isQualityLocked
                                ) {
                                    { panels.quality = !panels.quality }
                                } else {
                                    null
                                },
                            onSleepTimerToggle = { panels.sleepTimer = !panels.sleepTimer },
                            onEpisodeSwitcherToggle = { panels.episodes = !panels.episodes },
                            showEpisodeSwitcherButton =
                                (playlistQueue.size - playlistContentStartIndex) > 1 &&
                                    !uiState.isPlayingIntro,
                            onChapterSwitcherToggle = { panels.chapters = !panels.chapters },
                            showChapterSwitcherButton =
                                uiState.chapters.isNotEmpty() && !uiState.isPlayingIntro,
                            onVersionToggle = onVersionToggleRequest,
                            seekBarAnchor = seekBarAnchor,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible =
                uiState.isSeeking && !uiState.showControls && !uiState.isInPictureInPictureMode,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Column(
                    modifier =
                        Modifier.fillMaxWidth()
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                                ),
                            )
                            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                ) {
                    SeekBar(
                        uiState = uiState,
                        playbackProgress = playbackProgress,
                        onPlayerEvent = onPlayerEvent,
                        seekBarAnchor = seekBarAnchor,
                    )
                    Spacer(modifier = Modifier.height(48.dp))
                }
            }
        }
        PlayerPrompts(
            uiState = uiState,
            playlistQueue = playlistQueue,
            currentPlaylistIndex = currentPlaylistIndex,
            bottomPadding = { overlayBottomPadding.value },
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
            onPanelOpenChange = onPanelOpenChange,
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun BoxScope.PlayerPrompts(
    uiState: PlayerViewModel.PlayerUiState,
    playlistQueue: List<AfinityItem>,
    currentPlaylistIndex: Int,
    bottomPadding: () -> Dp,
    onPlayerEvent: (PlayerEvent) -> Unit,
) {
    val currentSegment = uiState.currentSegment
    PlayerPrompt(
        visible = uiState.showSkipButton && currentSegment != null && !uiState.sleepTimerExpired,
        bottomPadding = bottomPadding,
    ) {
        if (currentSegment != null) {
            NextUpSkipOverlay(
                nextItem = playlistQueue.getOrNull(currentPlaylistIndex + 1),
                segment = currentSegment,
                skipButtonText = uiState.skipButtonText,
                onSkipClick = { onPlayerEvent(PlayerEvent.SkipPromptPressed) },
                countdownMs = uiState.skipCountdownMs,
                isAutoSkip = uiState.skipPromptIsAuto,
            )
        }
    }
    PlayerPrompt(
        visible =
            uiState.undoSkipPositionMs != null &&
                !uiState.showSkipButton &&
                !uiState.sleepTimerExpired,
        bottomPadding = bottomPadding,
    ) {
        UndoSkipChip(onClick = { onPlayerEvent(PlayerEvent.UndoSkip) })
    }
    PlayerPrompt(
        visible =
            uiState.showSleepTimerExtendPrompt &&
                uiState.isPlaying &&
                !uiState.showSkipButton &&
                uiState.undoSkipPositionMs == null &&
                !uiState.isControlsLocked &&
                !uiState.isInPictureInPictureMode,
        bottomPadding = bottomPadding,
    ) {
        SleepTimerExtendPrompt(
            remainingMs = uiState.sleepTimerRemainingMs,
            onExtend = { onPlayerEvent(PlayerEvent.ExtendSleepTimer) },
        )
    }
}

@Composable
private fun BoxScope.PlayerPrompt(
    visible: Boolean,
    bottomPadding: () -> Dp,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier =
            Modifier.align(Alignment.BottomEnd)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                )
                .deferredPadding(end = 16.dp, bottom = bottomPadding),
        enter =
            fadeIn(tween(300)) +
                scaleIn(
                    initialScale = 0.8f,
                    animationSpec = tween(300),
                    transformOrigin = TransformOrigin(1f, 1f),
                ),
        exit =
            fadeOut(tween(300)) +
                scaleOut(
                    targetScale = 0.8f,
                    animationSpec = tween(300),
                    transformOrigin = TransformOrigin(1f, 1f),
                ),
    ) {
        content()
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun BoxScope.PlayerPanels(
    panels: PlayerPanelState,
    uiState: PlayerViewModel.PlayerUiState,
    playbackProgress: State<PlayerViewModel.PlaybackProgress>,
    player: Player,
    onPlayerEvent: (PlayerEvent) -> Unit,
    playlistQueue: List<AfinityItem>,
    currentPlaylistIndex: Int,
    playlistContentStartIndex: Int,
    playlistCollectionName: String?,
    onJumpToEpisode: (java.util.UUID) -> Unit,
    isSyncPlay: Boolean,
    onSyncPlayClick: () -> Unit,
    syncPlayMembers: List<String>,
    syncPlayGroupName: String,
    syncPlayMemberInfo: Map<String, SyncPlayMemberInfo>,
    onPanelOpenChange: (Boolean) -> Unit,
) {
    val subtitleSearchViewModel: SubtitleSearchViewModel = hiltViewModel()
    val subtitleSearchAvailable by subtitleSearchViewModel.available.collectAsStateWithLifecycle()
    val subtitleSearchState by subtitleSearchViewModel.uiState.collectAsStateWithLifecycle()
    val canSearchSubtitles =
        subtitleSearchAvailable &&
            !uiState.isCasting &&
            !uiState.isLiveChannel &&
            uiState.currentItem != null

    LaunchedEffect(uiState.sleepTimerExpired) {
        if (uiState.sleepTimerExpired) panels.sleepTimer = false
    }

    LaunchedEffect(uiState.currentItem?.id) { panels.subtitleSearch = false }

    LaunchedEffect(canSearchSubtitles) { if (!canSearchSubtitles) panels.subtitleSearch = false }

    LaunchedEffect(subtitleSearchViewModel) {
        subtitleSearchViewModel.added.collect { added ->
            panels.subtitleSearch = false
            onPlayerEvent(PlayerEvent.SubtitleAdded(added))
        }
    }

    val isPanelOpen =
        panels.isAnyOpen(
            hasQueue = playlistQueue.isNotEmpty(),
            hasChapters = uiState.chapters.isNotEmpty(),
            isSyncPlay = isSyncPlay,
        )
    DisposableEffect(isPanelOpen) {
        onPanelOpenChange(isPanelOpen)
        onDispose { onPanelOpenChange(false) }
    }

    BackHandler(enabled = isPanelOpen) { panels.closeAll() }

    val sleepTimerEndOfItemRemainingMs: () -> Long = {
        if (uiState.isLiveChannel || uiState.duration <= 0L) {
            0L
        } else {
            ((uiState.duration - playbackProgress.value.currentPosition).coerceAtLeast(0L) /
                    uiState.playbackSpeed.coerceAtLeast(0.1f))
                .toLong()
        }
    }

    val isServerTranscoding = uiState.playMethod == PlayMethod.TRANSCODE
    val trackOptions = rememberPlayerTrackOptions(uiState, player)
    val audioStreamOptions = trackOptions.audio
    val subtitleStreamOptions = trackOptions.subtitles

    PlayerDrawerVisibility(visible = panels.chapters && uiState.chapters.isNotEmpty()) {
        val chapterItemId = uiState.currentItem?.id
        if (chapterItemId != null) {
            ChapterSwitcher(
                chapters = uiState.chapters,
                currentPosition = {
                    if (uiState.isSeeking) uiState.seekPosition
                    else playbackProgress.value.currentPosition
                },
                itemId = chapterItemId,
                imageBase = uiState.imageBase,
                onChapterClick = { startPosition ->
                    onPlayerEvent(PlayerEvent.Seek(startPosition))
                    panels.chapters = false
                },
                onDismiss = { panels.chapters = false },
            )
        }
    }

    PlayerPanelVisibility(visible = panels.sleepTimer) {
        SleepTimerPanel(
            uiState = heldWhileLeaving(uiState),
            endOfItemRemainingMs = sleepTimerEndOfItemRemainingMs,
            onSelectMode = { mode -> onPlayerEvent(PlayerEvent.SetSleepTimer(mode)) },
            onCancel = { onPlayerEvent(PlayerEvent.CancelSleepTimer) },
            onDismiss = { panels.sleepTimer = false },
        )
    }

    PlayerPanelVisibility(visible = panels.tracks) {
        TrackPanel(
            uiState = uiState,
            audioOptions = audioStreamOptions,
            subtitleOptions = subtitleStreamOptions,
            currentAudioIndex = uiState.audioStreamIndex ?: -1,
            currentSubtitleIndex = uiState.subtitleStreamIndex ?: -1,
            onSelectTrack = { trackType, index ->
                val subtitleOption = subtitleStreamOptions.firstOrNull { it.index == index }
                val needsServer =
                    isServerTranscoding &&
                        when {
                            trackType == C.TRACK_TYPE_AUDIO -> true
                            trackType != C.TRACK_TYPE_TEXT -> false
                            TrackMapping.isDeviceSubtitleIndex(index) ->
                                uiState.burnedInSubtitleIndex != null
                            subtitleOption?.stream?.index?.let {
                                it in uiState.clientRenderedSubtitles
                            } == true -> false
                            subtitleOption?.stream?.isExternal == true -> false
                            subtitleOption?.isNone == true -> uiState.burnedInSubtitleIndex != null
                            else -> true
                        }
                if (needsServer) {
                    onPlayerEvent(
                        if (trackType == C.TRACK_TYPE_AUDIO) {
                            PlayerEvent.RenegotiateTracks(audioStreamIndex = index)
                        } else {
                            PlayerEvent.RenegotiateTracks(subtitleStreamIndex = index)
                        },
                    )
                } else {
                    onPlayerEvent(PlayerEvent.SwitchToTrack(trackType, index))
                }
            },
            onDismiss = { panels.tracks = false },
            onSearchOnline =
                if (canSearchSubtitles) {
                    {
                        val item = uiState.currentItem
                        val source =
                            item.sources.firstOrNull { it.id == uiState.currentMediaSourceId }
                                ?: item.sources.firstOrNull()
                        val audioLanguages =
                            source
                                ?.mediaStreams
                                ?.filter { it.type == MediaStreamType.AUDIO }
                                ?.map { it.language }
                                .orEmpty()
                        subtitleSearchViewModel.open(
                            item = item,
                            audioLanguages = audioLanguages,
                            playingDownload = source?.type == AfinitySourceType.LOCAL,
                            runtimeTicks = item.runtimeTicksFor(uiState.currentMediaSourceId),
                        )
                        panels.tracks = false
                        panels.subtitleSearch = true
                    }
                } else {
                    null
                },
        )
    }

    PlayerPanelVisibility(visible = panels.subtitleSearch) {
        SubtitleSearchPanel(
            state = subtitleSearchState,
            onBack = {
                panels.subtitleSearch = false
                panels.tracks = true
            },
            onDismiss = { panels.subtitleSearch = false },
            onEnableSubtitleDb = subtitleSearchViewModel::enableSubtitleDb,
            onSelectLanguage = subtitleSearchViewModel::selectLanguage,
            onLoadAllLanguages = subtitleSearchViewModel::loadAllLanguages,
            onAdd = subtitleSearchViewModel::add,
            onRemove = subtitleSearchViewModel::remove,
            onRetry = subtitleSearchViewModel::retry,
        )
    }

    PlayerPanelVisibility(visible = panels.quality) {
        val qualitySource =
            uiState.currentItem?.sources?.firstOrNull { it.id == uiState.currentMediaSourceId }
        val qualitySourceVideo =
            qualitySource?.mediaStreams?.firstOrNull { it.type == MediaStreamType.VIDEO }
        QualityPanel(
            options = uiState.availableQualities,
            selected = uiState.videoQuality,
            playMethod = uiState.playMethod,
            transcodeReasons = uiState.transcodeReasons,
            outputWidth = uiState.outputVideoWidth,
            outputHeight = uiState.outputVideoHeight,
            sourceWidth = qualitySourceVideo?.width,
            sourceHeight = qualitySourceVideo?.height,
            sourceBitrate = qualitySource?.bitrate?.toInt(),
            onSelectQuality = { quality ->
                onPlayerEvent(PlayerEvent.SelectVideoQuality(quality))
            },
            onDismiss = { panels.quality = false },
        )
    }

    PlayerPanelVisibility(visible = panels.speed) {
        PlayerPanelFrame(onDismiss = { panels.speed = false }, maxWidth = 560.dp) { modifier ->
            PlaybackSpeedPanel(
                currentSpeed = uiState.playbackSpeed,
                onSpeedChange = { speed -> onPlayerEvent(PlayerEvent.SetPlaybackSpeed(speed)) },
                onDismiss = { panels.speed = false },
                modifier = modifier,
                enabled = !uiState.isAudioPassthrough,
            )
        }
    }

    PlayerDrawerVisibility(visible = panels.episodes && playlistQueue.isNotEmpty()) {
        val switcherQueue = playlistQueue.drop(playlistContentStartIndex)
        val switcherIndex =
            heldWhileLeaving((currentPlaylistIndex - playlistContentStartIndex).coerceAtLeast(0))
        EpisodeSwitcher(
            episodes = switcherQueue,
            currentIndex = switcherIndex,
            isPlaying = uiState.isPlaying,
            collectionName = playlistCollectionName,
            currentPositionMs = { playbackProgress.value.currentPosition },
            currentDurationMs = uiState.duration,
            onEpisodeClick = { episodeId ->
                onJumpToEpisode(episodeId)
                panels.episodes = false
            },
            onDismiss = { panels.episodes = false },
        )
    }

    PlayerPanelVisibility(
        visible = panels.members && isSyncPlay,
        transformOrigin = TransformOrigin(1f, 0f),
    ) {
        Box(modifier = Modifier.fillMaxSize().panelBackdrop { panels.members = false }) {
            Box(
                modifier =
                    Modifier.align(Alignment.TopEnd)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                            ),
                        )
                        .padding(top = 60.dp, end = 16.dp)
                        .panelSurface(),
            ) {
                Column(
                    modifier =
                        Modifier.background(
                                color = Color(0xEB000000),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .padding(16.dp)
                            .widthIn(min = 220.dp, max = 280.dp)
                            .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_users_group),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text =
                                    syncPlayGroupName.ifBlank {
                                        stringResource(R.string.syncplay_title)
                                    },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        AfinityBadge(
                            text = stringResource(R.string.syncplay_synced_badge),
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        syncPlayMembers.forEach { member ->
                            val memberInfo = syncPlayMemberInfo[member]

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Box(modifier = Modifier.size(32.dp)) {
                                    if (memberInfo?.profileImageUrl != null) {
                                        AsyncImage(
                                            imageUrl = memberInfo.profileImageUrl,
                                            contentDescription = null,
                                            modifier =
                                                Modifier.fillMaxSize()
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.1f)),
                                            contentScale = ContentScale.Crop,
                                            blurHash = null,
                                            targetWidth = 32.dp,
                                            targetHeight = 32.dp,
                                        )
                                    } else {
                                        Box(
                                            modifier =
                                                Modifier.fillMaxSize()
                                                    .clip(CircleShape)
                                                    .background(
                                                        MaterialTheme.colorScheme.primary.copy(
                                                            alpha = 0.2f,
                                                        ),
                                                    ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = member.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }

                                    Box(
                                        modifier =
                                            Modifier.size(10.dp)
                                                .align(Alignment.BottomEnd)
                                                .offset(x = 2.dp, y = 2.dp)
                                                .background(Color(0xFF4CAF50), CircleShape)
                                                .border(2.dp, Color(0xEB000000), CircleShape),
                                    )
                                }

                                Column {
                                    Text(
                                        text = member,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.95f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )

                                    if (memberInfo != null) {
                                        val deviceDetails =
                                            listOfNotNull(
                                                    memberInfo.deviceName?.takeIf {
                                                        it.isNotBlank()
                                                    },
                                                    memberInfo.clientName?.takeIf {
                                                        it.isNotBlank()
                                                    },
                                                )
                                                .joinToString(" • ")

                                        if (deviceDetails.isNotEmpty()) {
                                            Text(
                                                text = deviceDetails,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.5f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    TextButton(
                        onClick = {
                            panels.members = false
                            onSyncPlayClick()
                        },
                        modifier = Modifier.align(Alignment.End).height(32.dp),
                        contentPadding =
                            androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.syncplay_manage_group),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }

    if (uiState.sleepTimerExpired && !uiState.isInPictureInPictureMode) {
        SleepTimerEndedOverlay(
            uiState = uiState,
            currentPositionMs = { playbackProgress.value.currentPosition },
            onResume = { onPlayerEvent(PlayerEvent.ResumeFromSleepTimer) },
        )
    }
}

private fun Modifier.deferredPadding(
    start: () -> Dp = { 0.dp },
    end: Dp = 0.dp,
    bottom: () -> Dp = { 0.dp },
): Modifier = layout { measurable, constraints ->
    val startPx = start().roundToPx()
    val horizontal = startPx + end.roundToPx()
    val vertical = bottom().roundToPx()
    val placeable = measurable.measure(constraints.offset(-horizontal, -vertical))
    layout(
        constraints.constrainWidth(placeable.width + horizontal),
        constraints.constrainHeight(placeable.height + vertical),
    ) {
        placeable.placeRelative(startPx, 0)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TopControls(
    modifier: Modifier = Modifier,
    uiState: PlayerViewModel.PlayerUiState,
    onPlayerEvent: (PlayerEvent) -> Unit,
    onBackClick: () -> Unit,
    onLockToggle: () -> Unit,
    onPipToggle: () -> Unit = {},
    isSyncPlay: Boolean = false,
    onSyncPlayClick: () -> Unit = {},
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                    ),
                )
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 8.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            IconButton(onClick = onBackClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_left),
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onLockToggle, modifier = Modifier.size(40.dp)) {
                    IconSwap(target = uiState.isControlsLocked) { isLocked ->
                        Icon(
                            painter =
                                painterResource(
                                    id =
                                        if (isLocked) R.drawable.ic_unlock_player
                                        else R.drawable.ic_lock_player,
                                ),
                            contentDescription =
                                if (isLocked) stringResource(R.string.cd_unlock)
                                else stringResource(R.string.cd_lock),
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (!uiState.isInPictureInPictureMode) {
                    AnimatedVisibility(
                        visible = !uiState.isControlsLocked,
                        enter = fadeIn(tween(200)) + expandHorizontally(expandFrom = Alignment.End),
                        exit =
                            fadeOut(tween(200)) + shrinkHorizontally(shrinkTowards = Alignment.End),
                    ) {
                        TopActions(
                            uiState = uiState,
                            onPlayerEvent = onPlayerEvent,
                            onPipToggle = onPipToggle,
                            isSyncPlay = isSyncPlay,
                            onSyncPlayClick = onSyncPlayClick,
                            modifier = Modifier.padding(start = 14.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TopActions(
    uiState: PlayerViewModel.PlayerUiState,
    onPlayerEvent: (PlayerEvent) -> Unit,
    onPipToggle: () -> Unit,
    isSyncPlay: Boolean,
    onSyncPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onSyncPlayClick, modifier = Modifier.size(40.dp)) {
            Icon(
                painter = painterResource(id = R.drawable.ic_users_group),
                contentDescription = stringResource(R.string.cd_watch_party),
                tint =
                    if (isSyncPlay) MaterialTheme.colorScheme.primary
                    else Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp),
            )
        }

        IconButton(
            onClick = { onPlayerEvent(PlayerEvent.RequestCastDeviceSelection) },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                painter =
                    painterResource(
                        id =
                            if (uiState.isCasting) R.drawable.ic_cast_connected
                            else R.drawable.ic_cast,
                    ),
                contentDescription = stringResource(R.string.cd_cast),
                tint =
                    if (uiState.isCasting) MaterialTheme.colorScheme.primary
                    else Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp),
            )
        }

        IconButton(onClick = onPipToggle, modifier = Modifier.size(40.dp)) {
            Icon(
                painter = painterResource(id = R.drawable.ic_pip),
                contentDescription = stringResource(R.string.cd_enter_pip),
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp),
            )
        }

        IconButton(
            onClick = { onPlayerEvent(PlayerEvent.CycleVideoZoomMode) },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                painter = uiState.videoZoomMode.getIconPainter(),
                contentDescription = stringResource(R.string.cd_aspect_ratio),
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun CenterPlayButton(
    modifier: Modifier = Modifier,
    uiState: PlayerViewModel.PlayerUiState,
    isPlaying: Boolean,
    visible: Boolean,
    isBuffering: Boolean,
    hasQueueNeighbors: Boolean = false,
    onPlayPauseClick: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    onNextClick: () -> Unit,
    onPreviousClick: () -> Unit,
) {
    val showSkipButtons = hasQueueNeighbors && !uiState.isPlayingIntro
    val isCompact = windowWidthDp() < 420.dp
    val buttonSize = if (isCompact) 48.dp else 60.dp
    val iconSize = if (isCompact) 26.dp else 32.dp
    val playIconSize = if (isCompact) 32.dp else 40.dp
    val spacing = if (isCompact) 8.dp else 16.dp

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(tween(200), CENTER_CONTROLS_SCALE) + fadeIn(tween(200)),
        exit = scaleOut(tween(200), CENTER_CONTROLS_SCALE) + fadeOut(tween(200)),
        modifier = modifier,
    ) {
        val previousNudge = rememberSkipNudge(isForward = false)
        val backNudge = rememberSkipNudge(isForward = false)
        val forwardNudge = rememberSkipNudge(isForward = true)
        val nextNudge = rememberSkipNudge(isForward = true)

        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showSkipButtons) {
                IconButton(
                    onClick = {
                        previousNudge.play()
                        onPreviousClick()
                    },
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_player_skip_back),
                        contentDescription = stringResource(R.string.cd_previous),
                        tint = Color.White,
                        modifier = previousNudge.modifier.size(iconSize),
                    )
                }
            }

            if (!uiState.isPlayingIntro) {
                IconButton(
                    onClick = {
                        backNudge.play()
                        onSeekBackward()
                    },
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        painter = painterResource(id = uiState.seekBackStep.backIcon),
                        contentDescription =
                            stringResource(
                                R.string.cd_rewind_seconds_fmt,
                                uiState.seekBackStep.seconds,
                            ),
                        tint = Color.White,
                        modifier = backNudge.modifier.size(iconSize),
                    )
                }
            }

            IconButton(onClick = onPlayPauseClick, modifier = Modifier.size(buttonSize)) {
                PlayPauseIcon(
                    isPlaying = isPlaying,
                    size = playIconSize,
                    tint = Color.White,
                    isBuffering = isBuffering,
                    bufferingIndicator = {
                        CircularProgressIndicator(
                            modifier = Modifier.size(playIconSize),
                            color = Color.White,
                            strokeWidth = if (isCompact) 3.dp else 4.dp,
                        )
                    },
                )
            }

            if (!uiState.isPlayingIntro) {
                IconButton(
                    onClick = {
                        forwardNudge.play()
                        onSeekForward()
                    },
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        painter = painterResource(id = uiState.seekForwardStep.forwardIcon),
                        contentDescription =
                            stringResource(
                                R.string.cd_forward_seconds_fmt,
                                uiState.seekForwardStep.seconds,
                            ),
                        tint = Color.White,
                        modifier = forwardNudge.modifier.size(iconSize),
                    )
                }
            }

            if (showSkipButtons) {
                IconButton(
                    onClick = {
                        nextNudge.play()
                        onNextClick()
                    },
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_player_skip_forward),
                        contentDescription = stringResource(R.string.cd_next),
                        tint = Color.White,
                        modifier = nextNudge.modifier.size(iconSize),
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun BottomControls(
    modifier: Modifier = Modifier,
    uiState: PlayerViewModel.PlayerUiState,
    playbackProgress: State<PlayerViewModel.PlaybackProgress>,
    onPlayerEvent: (PlayerEvent) -> Unit,
    onSpeedToggle: () -> Unit,
    onTrackPanelToggle: () -> Unit,
    onQualityToggle: (() -> Unit)? = null,
    onSleepTimerToggle: () -> Unit = {},
    onEpisodeSwitcherToggle: () -> Unit = {},
    showEpisodeSwitcherButton: Boolean = false,
    onChapterSwitcherToggle: () -> Unit = {},
    showChapterSwitcherButton: Boolean = false,
    onVersionToggle: () -> Unit = {},
    seekBarAnchor: SeekBarAnchor? = null,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                )
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
    ) {
        Column {
            if (!uiState.isPlayingIntro) {
                SeekBar(
                    uiState = uiState,
                    playbackProgress = playbackProgress,
                    onPlayerEvent = onPlayerEvent,
                    seekBarAnchor = seekBarAnchor,
                )
            } else {
                Text(
                    text = stringResource(R.string.playing_intro_text),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
                )
            }
            if (!uiState.isPlayingIntro) {
                val isCompact = windowWidthDp() < 540.dp
                if (isCompact) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlaybackBadges(uiState = uiState, onClick = onQualityToggle)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (uiState.availableSources.size > 1) {
                                LabeledControl(
                                    painter = painterResource(id = R.drawable.ic_versions),
                                    label = stringResource(R.string.cd_version_selector),
                                    showLabel = false,
                                    onClick = onVersionToggle,
                                )
                            }
                            if (showChapterSwitcherButton) {
                                LabeledControl(
                                    painter = painterResource(id = R.drawable.ic_bookmarks),
                                    label = stringResource(R.string.chapters_title),
                                    showLabel = false,
                                    onClick = onChapterSwitcherToggle,
                                )
                            }
                            if (showEpisodeSwitcherButton) {
                                LabeledControl(
                                    painter = painterResource(id = R.drawable.ic_episodes_list),
                                    label = stringResource(R.string.cd_episodes),
                                    showLabel = false,
                                    onClick = onEpisodeSwitcherToggle,
                                )
                            }
                            LabeledControl(
                                painter = painterResource(id = R.drawable.ic_info),
                                label = stringResource(R.string.cd_playback_info),
                                showLabel = false,
                                onClick = { onPlayerEvent(PlayerEvent.TogglePlaybackStats) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LabeledControl(
                                painter = painterResource(id = R.drawable.ic_subtitles),
                                label = stringResource(R.string.player_tracks_label),
                                showLabel = false,
                                onClick = onTrackPanelToggle,
                            )
                            if (!uiState.isLiveChannel) {
                                LabeledControl(
                                    painter = painterResource(id = R.drawable.ic_speed),
                                    label = stringResource(R.string.cd_speed),
                                    showLabel = false,
                                    onClick = onSpeedToggle,
                                )
                            }
                            val sleepTimerArmed = uiState.isSleepTimerArmed
                            LabeledControl(
                                painter =
                                    painterResource(
                                        id =
                                            if (sleepTimerArmed) R.drawable.ic_moon_filled
                                            else R.drawable.ic_moon,
                                    ),
                                label =
                                    if (sleepTimerArmed) formatClock(uiState.sleepTimerRemainingMs)
                                    else stringResource(R.string.player_sleep_timer_title),
                                tint =
                                    if (sleepTimerArmed) MaterialTheme.colorScheme.primary
                                    else Color.White.copy(alpha = 0.72f),
                                showLabel = sleepTimerArmed,
                                onClick = onSleepTimerToggle,
                            )
                        }
                        LabeledControl(
                            painter = painterResource(id = R.drawable.ic_screen_rotation),
                            label = stringResource(R.string.cd_screen_rotation),
                            showLabel = false,
                            onClick = { onPlayerEvent(PlayerEvent.CycleScreenRotation) },
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LabeledControl(
                                painter = painterResource(id = R.drawable.ic_subtitles),
                                label = stringResource(R.string.player_tracks_label),
                                showLabel = false,
                                onClick = onTrackPanelToggle,
                            )
                            if (!uiState.isLiveChannel) {
                                LabeledControl(
                                    painter = painterResource(id = R.drawable.ic_speed),
                                    label = stringResource(R.string.cd_speed),
                                    showLabel = false,
                                    onClick = onSpeedToggle,
                                )
                            }
                            val sleepTimerArmed = uiState.isSleepTimerArmed
                            LabeledControl(
                                painter =
                                    painterResource(
                                        id =
                                            if (sleepTimerArmed) R.drawable.ic_moon_filled
                                            else R.drawable.ic_moon,
                                    ),
                                label =
                                    if (sleepTimerArmed) formatClock(uiState.sleepTimerRemainingMs)
                                    else stringResource(R.string.player_sleep_timer_title),
                                tint =
                                    if (sleepTimerArmed) MaterialTheme.colorScheme.primary
                                    else Color.White.copy(alpha = 0.72f),
                                showLabel = sleepTimerArmed,
                                onClick = onSleepTimerToggle,
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlaybackBadges(uiState = uiState, onClick = onQualityToggle)

                            if (uiState.availableSources.size > 1) {
                                LabeledControl(
                                    painter = painterResource(id = R.drawable.ic_versions),
                                    label = stringResource(R.string.cd_version_selector),
                                    showLabel = false,
                                    onClick = onVersionToggle,
                                )
                            }
                            if (showChapterSwitcherButton) {
                                LabeledControl(
                                    painter = painterResource(id = R.drawable.ic_bookmarks),
                                    label = stringResource(R.string.chapters_title),
                                    showLabel = false,
                                    onClick = onChapterSwitcherToggle,
                                )
                            }
                            if (showEpisodeSwitcherButton) {
                                LabeledControl(
                                    painter = painterResource(id = R.drawable.ic_episodes_list),
                                    label = stringResource(R.string.cd_episodes),
                                    showLabel = false,
                                    onClick = onEpisodeSwitcherToggle,
                                )
                            }
                            LabeledControl(
                                painter = painterResource(id = R.drawable.ic_screen_rotation),
                                label = stringResource(R.string.cd_screen_rotation),
                                showLabel = false,
                                onClick = { onPlayerEvent(PlayerEvent.CycleScreenRotation) },
                            )
                            LabeledControl(
                                painter = painterResource(id = R.drawable.ic_info),
                                label = stringResource(R.string.cd_playback_info),
                                showLabel = false,
                                onClick = { onPlayerEvent(PlayerEvent.TogglePlaybackStats) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun PlaybackBadges(
    uiState: PlayerViewModel.PlayerUiState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val resolution = resolutionLabelFor(uiState.outputVideoWidth, uiState.outputVideoHeight)
    val playMethod = uiState.playMethod
    if (resolution == null && playMethod == null) return

    val showPlayMethod = playMethod != null && !uiState.isLiveChannel

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            if (onClick != null) {
                modifier
                    .padding(end = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        onClickLabel = stringResource(R.string.cd_quality),
                        role = Role.Button,
                        onClick = onClick,
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            } else {
                modifier.padding(end = 10.dp)
            },
    ) {
        resolution?.let { ResolutionLabel(label = it) }
        if (uiState.isPlayingInHdr) ResolutionLabel(label = HDR_LABEL)
        if ((resolution != null || uiState.isPlayingInHdr) && showPlayMethod) {
            Box(
                modifier =
                    Modifier.size(width = 1.dp, height = 10.dp)
                        .background(Color.White.copy(alpha = 0.22f)),
            )
        }
        if (showPlayMethod) {
            PlayMethodBadge(isTranscoding = playMethod == PlayMethod.TRANSCODE)
        }
        if (onClick != null) {
            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun LabeledControl(
    painter: Painter,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = Color.White.copy(alpha = 0.72f),
    showLabel: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Icon(
            painter = painter,
            contentDescription = if (showLabel) null else label,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        if (showLabel) {
            Text(
                text = label,
                color = tint,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun SeekBar(
    uiState: PlayerViewModel.PlayerUiState,
    playbackProgress: State<PlayerViewModel.PlaybackProgress>,
    onPlayerEvent: (PlayerEvent) -> Unit,
    seekBarAnchor: SeekBarAnchor?,
    modifier: Modifier = Modifier,
) {
    val anchorOwner = remember { Any() }
    DisposableEffect(seekBarAnchor) { onDispose { seekBarAnchor?.release(anchorOwner) } }
    var draggedPosition by remember { mutableStateOf<Float?>(null) }
    val duration = uiState.duration
    val position: () -> Long = {
        if (uiState.isSeeking) uiState.seekPosition else playbackProgress.value.currentPosition
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (uiState.isLiveChannel) {
            Box(
                modifier =
                    Modifier.weight(1f)
                        .height(6.dp)
                        .padding(start = 8.dp)
                        .background(Color.Red.copy(alpha = 0.8f), RoundedCornerShape(3.dp)),
            )
        } else {
            val seekRange = 0f..duration.toFloat().coerceAtLeast(0f)
            val seekState = remember(seekRange) { SliderState(trackRange = seekRange) }
            SyncSliderValue(seekState) { draggedPosition ?: position().toFloat() }
            Slider(
                state = seekState,
                onValueChange = { newPosition ->
                    if (!uiState.isSeeking) {
                        onPlayerEvent(PlayerEvent.OnSeekBarDragStart)
                    }
                    draggedPosition = newPosition
                    onPlayerEvent(PlayerEvent.OnSeekBarValueChange(newPosition.toLong()))
                },
                onValueChangeFinished = {
                    onPlayerEvent(
                        PlayerEvent.OnSeekBarDragFinished(draggedPosition?.toLong() ?: position()),
                    )
                    draggedPosition = null
                },
                colors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                    ),
                track = { sliderState ->
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
                    Box(
                        modifier = Modifier.fillMaxWidth().height(18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SliderDefaults.Track(
                            sliderState = sliderState,
                            modifier = Modifier.height(6.dp),
                            thumbTrackGapSize = 6.dp,
                            colors =
                                SliderDefaults.colors(
                                    activeTrackColor = primaryColor,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                                ),
                            drawStopIndicator = null,
                        )
                        Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                            if (duration > 0) {
                                val rangeSpan =
                                    (sliderState.trackRange.endInclusive -
                                            sliderState.trackRange.start)
                                        .coerceAtLeast(1f)
                                val progress =
                                    (sliderState.value - sliderState.trackRange.start) / rangeSpan
                                val thumbTrackGapPx = 6.dp.toPx()
                                val thumbCenterX = progress * size.width
                                val bufferStartX =
                                    (thumbCenterX + thumbTrackGapPx).coerceAtMost(size.width)
                                val bufferedFraction =
                                    (playbackProgress.value.bufferedPosition.toFloat() /
                                            duration.toFloat())
                                        .coerceIn(0f, 1f)
                                val bufferedEndX =
                                    (bufferedFraction * size.width).coerceAtMost(size.width)
                                val h = size.height
                                val cornerR = CornerRadius(h / 2f, h / 2f)
                                if (bufferedEndX > bufferStartX) {
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.55f),
                                        topLeft = Offset(bufferStartX, 0f),
                                        size = Size(bufferedEndX - bufferStartX, h),
                                        cornerRadius = cornerR,
                                    )
                                }
                                val markerRadius = 2.dp.toPx()
                                uiState.chapters.forEach { chapter ->
                                    val x =
                                        (chapter.startPosition.toFloat() / duration.toFloat()) *
                                            size.width
                                    val cx = x.coerceIn(markerRadius, size.width - markerRadius)
                                    val markerColor =
                                        if (cx < thumbCenterX) onPrimaryColor.copy(alpha = 0.85f)
                                        else Color.White.copy(alpha = 0.8f)
                                    drawCircle(
                                        color = markerColor,
                                        radius = markerRadius,
                                        center = Offset(cx, h / 2),
                                    )
                                }
                            }
                        }
                    }
                },
                modifier =
                    Modifier.weight(1f).height(18.dp).padding(start = 8.dp).onGloballyPositioned {
                        seekBarAnchor?.report(anchorOwner, it.boundsInWindow())
                    },
            )
        }

        if (uiState.isLiveChannel) {
            LiveBadge()
        } else {
            val timeLabelStyle =
                LocalTextStyle.current.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                    textDirection = TextDirection.Ltr,
                )
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val timeLabelWidth =
                remember(duration, timeLabelStyle, textMeasurer, density) {
                    val widest = "-" + formatClock(duration).replace(Regex("\\d"), "0")
                    with(density) { textMeasurer.measure(widest, timeLabelStyle).size.width.toDp() }
                }
            Box(
                modifier =
                    Modifier.width(maxOf(50.dp, timeLabelWidth)).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                    ) {
                        onPlayerEvent(PlayerEvent.ToggleRemainingTime)
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                SeekTimeLabel(
                    position = position,
                    duration = duration,
                    showRemainingTime = uiState.showRemainingTime,
                    style = timeLabelStyle,
                )
            }
        }
    }
}

@Composable
private fun SyncSliderValue(state: SliderState, value: () -> Float) {
    state.value = value()
}

@Composable
internal fun SeekTimeLabel(
    position: () -> Long,
    duration: Long,
    showRemainingTime: Boolean,
    style: TextStyle,
) {
    val currentPosition by rememberUpdatedState(position)
    val text by
        remember(duration, showRemainingTime) {
            derivedStateOf {
                val p = currentPosition()
                if (showRemainingTime) "-${formatClock((duration - p).coerceAtLeast(0L))}"
                else formatClock(p)
            }
        }
    Text(text = text, color = Color.White, style = style, maxLines = 1)
}

@OptIn(UnstableApi::class)
@Composable
private fun TrackPanel(
    uiState: PlayerViewModel.PlayerUiState,
    audioOptions: List<AudioStreamOption>,
    subtitleOptions: List<SubtitleStreamOption>,
    currentAudioIndex: Int,
    currentSubtitleIndex: Int,
    onSelectTrack: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
    onSearchOnline: (() -> Unit)? = null,
) {
    val qualityAvailable = uiState.availableQualities.size > 1 && !uiState.isLiveChannel
    val reasonText =
        if (uiState.playMethod == PlayMethod.TRANSCODE && !qualityAvailable) {
            transcodeReasonText(uiState.transcodeReasons)
        } else {
            null
        }
    val selectedAudio = audioOptions.indexOfFirst { it.position == currentAudioIndex }
    val selectedSubtitle = subtitleOptions.indexOfFirst { it.index == currentSubtitleIndex }
    val selectedFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val headingHeight = if (onSearchOnline != null) TrackSearchHeight else Dp.Unspecified
    PlayerPanel(
        onDismiss = onDismiss,
        maxWidth = 560.dp,
        maxHeight = 440.dp,
        startFocus = selectedFocus.takeIf { selectedSubtitle >= 0 },
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            PlayerPanelHeader(
                title = stringResource(R.string.player_tracks_label),
                onClose = onDismiss,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                TrackColumn(
                    title = stringResource(R.string.player_audio_title),
                    selectedPosition = selectedAudio,
                    headingHeight = headingHeight,
                    modifier = Modifier.weight(1f),
                ) {
                    items(audioOptions) { option ->
                        TrackRow(
                            label = option.displayName,
                            selected = currentAudioIndex == option.position,
                            onClick = {
                                onSelectTrack(C.TRACK_TYPE_AUDIO, option.position)
                                onDismiss()
                            },
                            secondaryLabel = option.secondaryName,
                        )
                    }
                }
                TrackColumn(
                    title = stringResource(R.string.player_subtitle_title),
                    selectedPosition = selectedSubtitle,
                    headingHeight = headingHeight,
                    action =
                        onSearchOnline?.let { search ->
                            {
                                TrackSearchButton(
                                    onClick = search,
                                    modifier = Modifier.focusRequester(searchFocus),
                                )
                            }
                        },
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(subtitleOptions) { position, option ->
                        val burnedIn =
                            uiState.burnedInSubtitleIndex != null &&
                                uiState.burnedInSubtitleIndex == option.index
                        TrackRow(
                            label = option.displayName,
                            selected = currentSubtitleIndex == option.index,
                            onClick = {
                                onSelectTrack(C.TRACK_TYPE_TEXT, option.index)
                                onDismiss()
                            },
                            secondaryLabel =
                                if (burnedIn) {
                                    stringResource(R.string.player_subtitle_burned_in)
                                } else {
                                    option.secondaryName
                                },
                            modifier =
                                Modifier.then(
                                        if (position == selectedSubtitle) {
                                            Modifier.focusRequester(selectedFocus)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .focusProperties {
                                        if (onSearchOnline != null) end = searchFocus
                                    },
                        )
                    }
                }
            }
            if (reasonText != null) {
                TranscodeReasonLine(
                    text = reasonText,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}

@Composable
internal fun TranscodeReasonLine(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_info),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun QualityPanel(
    options: List<VideoQuality>,
    selected: VideoQuality,
    playMethod: PlayMethod?,
    transcodeReasons: List<TranscodeReason>,
    outputWidth: Int,
    outputHeight: Int,
    sourceWidth: Int?,
    sourceHeight: Int?,
    sourceBitrate: Int?,
    onSelectQuality: (VideoQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    val reasonText =
        if (playMethod == PlayMethod.TRANSCODE) transcodeReasonText(transcodeReasons) else null
    val listState =
        rememberLazyListState(
            initialFirstVisibleItemIndex = (options.indexOf(selected) - 2).coerceAtLeast(0),
        )
    val playingText =
        when {
            playMethod == PlayMethod.TRANSCODE &&
                outputWidth > 0 &&
                outputHeight > 0 &&
                sourceWidth != null &&
                sourceHeight != null &&
                sourceWidth > 0 ->
                stringResource(
                    R.string.player_quality_playing_transcoded_fmt,
                    outputWidth,
                    outputHeight,
                    sourceWidth,
                    sourceHeight,
                )

            playMethod != null && playMethod != PlayMethod.TRANSCODE ->
                stringResource(R.string.player_quality_playing_original)

            else -> null
        }

    val selectedFocus = remember { FocusRequester() }
    PlayerPanel(
        onDismiss = onDismiss,
        maxWidth = 420.dp,
        maxHeight = 440.dp,
        startFocus = selectedFocus.takeIf { selected in options },
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            PlayerPanelHeader(
                title = stringResource(R.string.player_quality_title),
                onClose = onDismiss,
            )
            if (playingText != null) {
                Text(
                    text = playingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                items(options, key = { it.maxBitrate }) { option ->
                    QualityOptionRow(
                        label = qualityLabel(option),
                        detail =
                            qualitySecondaryLabel(
                                quality = option,
                                sourceWidth = sourceWidth,
                                sourceHeight = sourceHeight,
                                sourceBitrate = sourceBitrate,
                            ),
                        selected = option == selected,
                        onClick = {
                            onSelectQuality(option)
                            onDismiss()
                        },
                        modifier =
                            if (option == selected) Modifier.focusRequester(selectedFocus)
                            else Modifier,
                    )
                }
            }
            if (reasonText != null) {
                TranscodeReasonLine(
                    text = reasonText,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun QualityOptionRow(
    label: String,
    detail: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else Color.Transparent,
                )
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (!detail.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (selected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                painter = painterResource(id = R.drawable.ic_check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun TrackColumn(
    title: String,
    selectedPosition: Int,
    headingHeight: Dp,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val listState =
        rememberLazyListState(
            initialFirstVisibleItemIndex = (selectedPosition - 1).coerceAtLeast(0),
        )
    Column(modifier = modifier) {
        Row(
            modifier =
                if (headingHeight.isSpecified) Modifier.height(headingHeight)
                else Modifier.padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            action?.invoke()
        }
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

@Composable
private fun TrackRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else Color.Transparent,
                )
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (!secondaryLabel.isNullOrBlank()) {
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = painterResource(id = R.drawable.ic_check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private val TrackSearchHeight = 40.dp

@Composable
private fun TrackSearchButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    Box(
        modifier =
            modifier
                .height(TrackSearchHeight)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClickLabel = stringResource(R.string.subtitle_search_entry_summary),
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier.heightIn(min = 26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .indication(interactionSource, LocalIndication.current)
                    .padding(start = 8.dp, end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_search),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.subtitle_search_entry),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@OptIn(UnstableApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun PauseDetailsOverlay(
    uiState: PlayerViewModel.PlayerUiState,
    playbackProgress: State<PlayerViewModel.PlaybackProgress>,
    onPlayerEvent: (PlayerEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = uiState.currentItem ?: return
    val context = LocalContext.current

    val source =
        item.sources.firstOrNull { it.id == uiState.currentMediaSourceId }
            ?: item.sources.firstOrNull()
    val videoStream = source?.mediaStreams?.firstOrNull { it.type == MediaStreamType.VIDEO }
    val audioStream =
        source?.mediaStreams?.firstOrNull { it.type == MediaStreamType.AUDIO && it.isDefault }
            ?: source?.mediaStreams?.firstOrNull { it.type == MediaStreamType.AUDIO }

    val resolution = videoStream?.let { vs ->
        val w = vs.width ?: 0
        val h = vs.height ?: 0
        when {
            w >= 3800 || h >= 2000 -> "4K"
            w >= 1900 || h >= 1000 -> "1080p"
            w >= 1200 || h >= 700 -> "720p"
            w > 0 || h > 0 -> "SD"
            else -> null
        }
    }
    val hdr =
        when {
            videoStream == null -> null
            videoStream.isDolbyVision() -> "Dolby Vision"
            else -> videoStream.hdrLabel()
        }
    val audioLabel = formatAudioChannels(context, audioStream)

    val genres =
        when (item) {
            is AfinityMovie -> item.genres
            is AfinityShow -> item.genres
            else -> emptyList()
        }
    val year =
        when (item) {
            is AfinityMovie -> item.productionYear
            is AfinityShow -> item.productionYear
            else -> null
        }
    val officialRating =
        when (item) {
            is AfinityMovie -> item.officialRating
            is AfinityShow -> item.officialRating
            else -> null
        }
    val runtimeText =
        item
            .runtimeTicksFor(uiState.currentMediaSourceId)
            .takeIf { it > 0L }
            ?.let { formatRuntimeTicks(it) }
    val overview = item.overview.takeIf { it.isNotBlank() }
    val people =
        when (item) {
            is AfinityMovie -> item.people
            is AfinityEpisode -> item.people
            is AfinityShow -> item.people
            else -> emptyList()
        }
    val cast = people.filter { it.type == PersonKind.ACTOR }.take(3)
    val directors = people.filter { it.type == PersonKind.DIRECTOR }.map { it.name }

    val speed = uiState.playbackSpeed.coerceAtLeast(0.1f)
    val remainingMs =
        ((uiState.duration - playbackProgress.value.currentPosition).coerceAtLeast(0L) / speed)
            .toLong()
    val endsAt =
        remember(remainingMs / 60000L) {
            DateFormat.getTimeFormat(context).format(Date(System.currentTimeMillis() + remainingMs))
        }

    val logoUrl =
        when (item) {
            is AfinityEpisode ->
                (item.seriesLogo ?: item.images.showLogo)?.toString()?.withLogoFormat()

            is AfinityMovie -> item.images.logoImageUrlWithTransparency()
            is AfinityShow -> item.images.logoImageUrlWithTransparency()
            else -> null
        }
    val primaryTitle = if (item is AfinityEpisode) item.seriesName else item.name
    val episodeSubtitle =
        (item as? AfinityEpisode)?.let { ep ->
            if (ep.name.isNotBlank()) {
                episodeDesignatorWithTitle(ep, ep.name)
            } else {
                episodeDesignator(ep)
            }
        }
    val communityRating =
        when (item) {
            is AfinityMovie -> item.communityRating
            is AfinityEpisode -> item.communityRating
            is AfinityShow -> item.communityRating
            else -> null
        }
    val criticRating = (item as? AfinityMovie)?.criticRating

    val showRatings = LocalShowRatings.current
    val ratingChips =
        remember(uiState.mdbRatings, communityRating, criticRating, showRatings) {
            if (!showRatings) {
                emptyList()
            } else {
                (listOfNotNull(communityRatingOf(communityRating), criticRatingOf(criticRating)) +
                        uiState.mdbRatings.excludingSupersededBy(criticRating).sortedBy {
                            it.displayPriority()
                        })
                    .mapNotNull { it.toDisplay() }
            }
        }
    val awardsHighlight =
        if (LocalShowAwards.current) omdbAwardsHeadline(uiState.omdbAwards) else null

    BoxWithConstraints(
        modifier =
            modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).pointerInput(Unit) {
                detectTapGestures {}
            },
    ) {
        val compact = maxHeight < PauseCompactHeight
        val isWide = maxWidth >= 600.dp
        val shownCast = if (compact) cast.take(2) else cast
        val compactAwards = compact && awardsHighlight != null && ratingChips.isNotEmpty()
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
                    )
                    .padding(
                        start = 32.dp,
                        end = 32.dp,
                        top = 56.dp,
                        bottom = if (compact) 16.dp else 28.dp,
                    ),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (logoUrl != null) {
                        AsyncImage(
                            imageUrl = logoUrl,
                            contentDescription = primaryTitle,
                            modifier =
                                Modifier.heightIn(max = if (compact) 40.dp else 52.dp)
                                    .widthIn(max = 300.dp),
                            contentScale = ContentScale.Fit,
                            blurHash = null,
                            targetWidth = 300.dp,
                            targetHeight = 52.dp,
                        )
                    } else {
                        Text(
                            text = primaryTitle,
                            color = Color.White,
                            fontSize = if (compact) 24.sp else 30.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = if (compact) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!episodeSubtitle.isNullOrBlank()) {
                        Text(
                            text = episodeSubtitle,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = if (compact) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = if (compact) 4.dp else 8.dp),
                        )
                    }

                    val metaColor = Color.White.copy(alpha = 0.8f)
                    val metadataItems = mutableListOf<@Composable () -> Unit>()
                    genres
                        .take(2)
                        .joinToString(" · ")
                        .takeIf { it.isNotBlank() && item !is AfinityEpisode }
                        ?.let { g -> metadataItems.add { PauseMetaText(g, metaColor) } }
                    year?.let { metadataItems.add { PauseMetaText(it.toString(), metaColor) } }
                    officialRating
                        ?.takeIf { it.isNotBlank() }
                        ?.let { metadataItems.add { PauseMetaText(it, metaColor) } }
                    runtimeText?.let { metadataItems.add { PauseMetaText(it, metaColor) } }
                    resolution?.let { r -> metadataItems.add { PauseMetaText(r, metaColor) } }
                    hdr?.let { h -> metadataItems.add { PauseMetaText(h, metaColor) } }
                    audioLabel?.let { a -> metadataItems.add { PauseMetaText(a, metaColor) } }
                    if (metadataItems.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.padding(top = if (compact) 8.dp else 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            metadataItems.forEachIndexed { index, mItem ->
                                mItem()
                                if (index < metadataItems.size - 1) {
                                    PauseMetaText("•", Color.White.copy(alpha = 0.4f))
                                }
                            }
                        }
                    }
                    if (ratingChips.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.padding(top = if (compact) 6.dp else 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            ratingChips.forEach { display ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (display.iconRes != null) {
                                        Icon(
                                            painter = painterResource(id = display.iconRes),
                                            contentDescription = display.sourceName,
                                            tint = Color.Unspecified,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    } else {
                                        PauseMetaText(
                                            display.sourceName,
                                            Color.White.copy(alpha = 0.5f),
                                        )
                                    }
                                    PauseMetaText(display.score, metaColor)
                                }
                            }
                            if (compactAwards) {
                                PauseAwardsHighlight(awardsHighlight)
                            }
                        }
                    }
                    if (awardsHighlight != null && !compactAwards) {
                        PauseAwardsHighlight(
                            text = awardsHighlight,
                            modifier = Modifier.padding(top = if (compact) 6.dp else 10.dp),
                        )
                    }
                    if (directors.isNotEmpty()) {
                        Text(
                            text =
                                stringResource(
                                    R.string.home_person_directed_by,
                                    directors.joinToString(", "),
                                ),
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = if (compact) 8.dp else 12.dp),
                        )
                    }
                    overview?.let {
                        Text(
                            text = it,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            maxLines = if (compact) 2 else 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier.padding(top = if (compact) 8.dp else 14.dp)
                                    .widthIn(max = 540.dp),
                        )
                    }
                }

                if (isWide && shownCast.isNotEmpty()) {
                    Column(
                        modifier = Modifier.widthIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.player_cast_heading).uppercase(),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.5.sp,
                        )
                        shownCast.forEach { person ->
                            CastRow(person, avatarSize = if (compact) 44.dp else 54.dp)
                        }
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = if (compact) 12.dp else 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { onPlayerEvent(PlayerEvent.Play) },
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                            ),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_player_play_filled),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.player_resume),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            onPlayerEvent(PlayerEvent.Seek(0))
                            onPlayerEvent(PlayerEvent.Play)
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_player_skip_back),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.player_restart))
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text =
                            stringResource(R.string.player_time_left, formatClock(remainingMs)) +
                                "  ·  " +
                                stringResource(R.string.player_ends_at, endsAt),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = if (compact) 12.dp else 20.dp),
                ) {
                    Text(
                        text =
                            stringResource(R.string.player_time_left, formatClock(remainingMs)) +
                                "  ·  " +
                                stringResource(R.string.player_ends_at, endsAt),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { onPlayerEvent(PlayerEvent.Play) },
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black,
                                ),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_player_play_filled),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.player_resume),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        TextButton(
                            onClick = {
                                onPlayerEvent(PlayerEvent.Seek(0))
                                onPlayerEvent(PlayerEvent.Play)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_player_skip_back),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.player_restart))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseMetaText(
    text: String,
    color: Color,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    Text(text = text, color = color, fontSize = 13.sp, fontWeight = fontWeight, maxLines = 1)
}

@Composable
private fun PauseAwardsHighlight(text: String, modifier: Modifier = Modifier) {
    val goldAccent = Color(0xFFD4AF37)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_laurel),
            contentDescription = null,
            tint = goldAccent,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = text.uppercase(),
            color = goldAccent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            painter = painterResource(id = R.drawable.ic_laurel),
            contentDescription = null,
            tint = goldAccent,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CastRow(person: AfinityPerson, avatarSize: Dp) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier =
                Modifier.size(avatarSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val uri = person.image.uri?.toString()
            if (uri != null) {
                AsyncImage(
                    imageUrl = uri,
                    contentDescription = person.name,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop,
                    blurHash = person.image.blurHash,
                    targetWidth = avatarSize,
                    targetHeight = avatarSize,
                )
            } else {
                Text(
                    text = person.name.take(1).uppercase(),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
            }
        }
        Column {
            Text(
                text = person.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (person.role.isNotBlank()) {
                Text(
                    text = person.role,
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun formatAudioChannels(context: Context, stream: AfinityMediaStream?): String? {
    val channels = stream?.channels
    when (channels) {
        1 -> return context.getString(R.string.audio_channels_mono)
        2 -> return context.getString(R.string.audio_channels_stereo)
    }
    stream?.channelLayout?.let { layout ->
        val base = layout.substringBefore('(').trim()
        if (base.isNotBlank()) {
            return when (base.lowercase()) {
                "mono" -> context.getString(R.string.audio_channels_mono)
                "stereo",
                "downmix" -> context.getString(R.string.audio_channels_stereo)
                else -> base
            }
        }
    }
    return channels?.let { context.getString(R.string.audio_channels_fmt, it) }
}

private fun rawAudioChannels(stream: AfinityMediaStream?): String? {
    val channels = stream?.channels
    when (channels) {
        1 -> return "mono"
        2 -> return "stereo"
    }
    return channels?.let { "${it}ch" }
}

private val parentheticalRegex = Regex("""\(([^)]+)\)""")

private val PauseCompactHeight = 420.dp

private fun extractRegionalHint(displayTitle: String?): String? = displayTitle?.let {
    parentheticalRegex.find(it)?.groupValues?.get(1)?.trim()
}

private fun assertAudioOptions(options: List<AudioStreamOption>): List<AudioStreamOption> {
    val duplicates = options.groupBy { it.displayName }.filter { it.value.size > 1 }.keys
    return options.map { opt ->
        if (opt.displayName !in duplicates) return@map opt
        val hint = extractRegionalHint(opt.stream.displayTitle) ?: return@map opt
        opt.copy(displayName = "${opt.displayName} ($hint)")
    }
}

private fun prettySubtitleCodec(codec: String?): String? =
    when (val value = codec?.lowercase()) {
        null,
        "" -> null
        "subrip",
        "srt",
        "application/x-subrip" -> "SRT"
        "ass",
        "ssa",
        "text/x-ssa",
        "text/x-ass" -> "ASS"
        "webvtt",
        "vtt",
        "text/vtt" -> "VTT"
        "pgssub",
        "pgs",
        "hdmv_pgs_subtitle",
        "application/pgs" -> "PGS"
        "dvdsub",
        "vobsub",
        "dvd_subtitle",
        "application/vobsub" -> "VOBSUB"
        "dvbsub",
        "dvb_subtitle",
        "application/dvbsubs" -> "DVBSUB"
        "mov_text",
        "tx3g",
        "application/x-quicktime-tx3g" -> "TX3G"
        "application/cea-608",
        "application/cea-708" -> "CEA"
        else ->
            value.substringAfterLast('/').removePrefix("x-").takeIf { it.isNotBlank() }?.uppercase()
    }

private data class TrackTagLabels(
    val forced: String,
    val hearingImpaired: String,
    val external: String,
    val original: String,
)

private fun strippedDisplayTitle(stream: AfinityMediaStream?): String? {
    val raw = stream?.displayTitle?.takeIf { it.isNotBlank() } ?: return null
    val noise = buildSet {
        add(stream.language.lowercase())
        stream.language.toLocalizedLanguageName()?.let { add(it.lowercase()) }
        add(stream.codec.lowercase())
        stream.channelLayout?.let { add(it.lowercase()) }
        rawAudioChannels(stream)?.let { add(it.lowercase()) }
        prettySubtitleCodec(stream.codec)?.let { add(it.lowercase()) }
        addAll(listOf("default", "forced", "external", "undefined", "und"))
    }
    return raw.split(" - ")
        .map { it.trim() }
        .filter { it.isNotBlank() && it.lowercase() !in noise }
        .joinToString(" - ")
        .takeIf { it.isNotBlank() }
}

private fun prettyAudioProfile(profile: String?, codec: String): String? {
    val value = profile?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val lower = value.lowercase()
    return when {
        lower.contains("atmos") -> "Atmos"
        lower.contains("dts:x") || lower.contains("dts-x") -> "DTS:X"
        lower == "ma" || lower.contains("dts-hd ma") -> "DTS-HD MA"
        lower == "hra" || lower.contains("dts-hd hra") -> "DTS-HD HR"
        lower == "lc" -> null
        lower == codec.lowercase() -> null
        else -> value
    }
}

private fun trackTitle(
    stream: AfinityMediaStream?,
    formatLabel: String?,
    primaryLabel: String,
): String? {
    val candidate =
        stream?.title?.takeIf { it.isNotBlank() }
            ?: formatLabel?.takeIf { it.isNotBlank() }
            ?: strippedDisplayTitle(stream)
            ?: return null
    val isRedundant =
        candidate.equals(primaryLabel, ignoreCase = true) ||
            candidate.equals(stream?.language, ignoreCase = true) ||
            candidate.equals(primaryLabel.substringBefore(" ["), ignoreCase = true)
    return candidate.takeIf { !isRedundant }
}

private fun subtitleSecondaryLabel(
    stream: AfinityMediaStream?,
    formatLabel: String?,
    formatMimeType: String?,
    primaryLabel: String,
    externalTag: String? = null,
): String? {
    val codec = prettySubtitleCodec(stream?.codec?.takeIf { it.isNotBlank() } ?: formatMimeType)
    val title =
        listOf(stream?.title, formatLabel, stream?.displayTitle)
            .firstNotNullOfOrNull {
                cleanTrackTitle(it, stream, formatMimeType, primaryLabel.substringBefore(" ["))
            }
            ?.takeIf { !it.equals(primaryLabel, ignoreCase = true) }
    return listOfNotNull(title, codec, externalTag?.takeIf { it.isNotBlank() })
        .distinctBy { it.lowercase() }
        .joinToString(" · ")
        .takeIf { it.isNotBlank() }
}

private fun cleanTrackTitle(
    raw: String?,
    stream: AfinityMediaStream?,
    formatMimeType: String?,
    vararg extraNoise: String?,
): String? {
    val value = raw?.replace(placeholderTagRegex, "")?.trim()?.takeIf { it.isNotBlank() }
    if (value == null) return null
    val codec = prettySubtitleCodec(stream?.codec?.takeIf { it.isNotBlank() } ?: formatMimeType)
    val noise = buildSet {
        stream?.let {
            add(it.language.lowercase())
            it.language.toLocalizedLanguageName()?.let { name -> add(name.lowercase()) }
            add(it.codec.lowercase())
            listOfNotNull(
                    it.localizedLanguage,
                    it.localizedExternal,
                    it.localizedForced,
                    it.localizedHearingImpaired,
                    it.localizedOriginal,
                )
                .forEach { tag -> add(tag.lowercase()) }
        }
        extraNoise.filterNotNull().forEach { extra ->
            add(extra.lowercase())
            extra.toLocalizedLanguageName()?.let { add(it.lowercase()) }
        }
        addAll(listOf("default", "forced", "external", "undefined", "und", "unknown"))
    }
    return value
        .split(" - ")
        .map { it.trim() }
        .filter { part ->
            part.isNotBlank() &&
                part.lowercase() !in noise &&
                !isPlaceholderLanguage(part) &&
                (codec == null || prettySubtitleCodec(part) != codec)
        }
        .joinToString(" - ")
        .takeIf { it.isNotBlank() }
}

private val placeholderTagRegex =
    Regex("""\s*\[(?:unk\w*|und|undefined|unknown|n/?a|none)]""", RegexOption.IGNORE_CASE)

private fun isPlaceholderLanguage(code: String): Boolean {
    val value = code.trim().lowercase()
    return value.isEmpty() ||
        value == "und" ||
        value == "undefined" ||
        value == "unknown" ||
        value == "zxx" ||
        value == "mis" ||
        value.startsWith("unk")
}

private fun assertSubtitleOptions(
    options: List<SubtitleStreamOption>,
    trackFmt: String,
): List<SubtitleStreamOption> {
    val duplicates =
        options.filter { !it.isNone }.groupBy { it.displayName }.filter { it.value.size > 1 }.keys

    val disambiguated = options.map { opt ->
        if (opt.isNone || opt.displayName !in duplicates) return@map opt
        if (!opt.secondaryName.isNullOrBlank()) return@map opt
        val fallback = opt.stream?.fileName ?: String.format(trackFmt, opt.index + 1)
        opt.copy(secondaryName = fallback)
    }

    val stillColliding =
        disambiguated
            .filter { !it.isNone }
            .groupBy { it.displayName to it.secondaryName }
            .filter { it.value.size > 1 }
            .keys

    return disambiguated.map { opt ->
        if (opt.isNone || (opt.displayName to opt.secondaryName) !in stillColliding) return@map opt
        val track = String.format(trackFmt, opt.index + 1)
        val secondary =
            listOfNotNull(opt.secondaryName?.takeIf { it.isNotBlank() }, track).joinToString(" · ")
        opt.copy(secondaryName = secondary)
    }
}
