package com.makd.afinity.ui.tv.player

import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.player.PlayerEvent
import com.makd.afinity.data.models.player.VideoZoomMode
import com.makd.afinity.ui.components.PlayPauseIcon
import com.makd.afinity.ui.components.formatClock
import com.makd.afinity.ui.player.PlayerViewModel
import com.makd.afinity.ui.player.components.PlaybackBadges
import com.makd.afinity.ui.player.components.PlayerPanelState
import com.makd.afinity.ui.player.components.SkipNudge
import com.makd.afinity.ui.player.components.rememberSkipNudge
import com.makd.afinity.ui.utils.requestFocusWhenReady
import com.makd.afinity.ui.utils.tvFocusFillIndication
import kotlin.math.abs
import kotlin.math.roundToInt

internal val TvPlayerBarNameSpace = 18.dp

private val ButtonSize = 44.dp
private val ButtonSpacing = 6.dp
private val IconSize = 22.dp
private val TransportIconSize = 26.dp
private val NameGap = 4.dp
private val SecondaryTint = Color.White.copy(alpha = 0.72f)
private val FocusFill = Color.White.copy(alpha = 0.28f)
private val RowEntryDirections = setOf(FocusDirection.Up, FocusDirection.Down)
private const val SAME_SHAPE_TOLERANCE = 0.01f

@OptIn(UnstableApi::class)
@Composable
internal fun TvPlayerBar(
    uiState: PlayerViewModel.PlayerUiState,
    onPlayerEvent: (PlayerEvent) -> Unit,
    panels: PlayerPanelState,
    panelButtons: PanelButtonFocus,
    playFocusRequester: FocusRequester,
    hasQueueNeighbors: Boolean,
    hasEpisodes: Boolean,
    onNextClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onVersionToggleRequest: () -> Unit,
    isSyncPlay: Boolean,
    onSyncPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPlayingIntro = uiState.isPlayingIntro
    val rowFocus = remember { FocusRequester() }

    CompositionLocalProvider(LocalIndication provides tvFocusFillIndication(FocusFill)) {
        Row(
            modifier =
                modifier
                    .fillMaxWidth()
                    .focusRequester(rowFocus)
                    .focusProperties {
                        onExit = { rowFocus.saveFocusedChild() }
                        onEnter = {
                            if (requestedFocusDirection in RowEntryDirections) {
                                if (!rowFocus.restoreFocusedChild()) {
                                    playFocusRequester.requestFocus()
                                }
                            }
                        }
                    }
                    .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayPauseButton(
                uiState = uiState,
                onPlayerEvent = onPlayerEvent,
                modifier = Modifier.focusRequester(playFocusRequester),
            )
            if (!isPlayingIntro) {
                PanelBarButton(
                    button = PanelButton.TRACKS,
                    panelButtons = panelButtons,
                    iconRes = R.drawable.ic_subtitles,
                    nameRes = R.string.player_tracks_label,
                    open = { panels.tracks = true },
                )
                if (hasQueueNeighbors) {
                    BarButton(
                        painter = painterResource(id = R.drawable.ic_player_skip_back),
                        name = stringResource(R.string.cd_previous),
                        onClick = onPreviousClick,
                        tint = Color.White,
                        iconSize = TransportIconSize,
                        nudge = rememberSkipNudge(isForward = false),
                    )
                    BarButton(
                        painter = painterResource(id = R.drawable.ic_player_skip_forward),
                        name = stringResource(R.string.cd_next),
                        onClick = onNextClick,
                        tint = Color.White,
                        iconSize = TransportIconSize,
                        nudge = rememberSkipNudge(isForward = true),
                    )
                }
                if (hasEpisodes) {
                    PanelBarButton(
                        button = PanelButton.EPISODES,
                        panelButtons = panelButtons,
                        iconRes = R.drawable.ic_episodes_list,
                        nameRes = R.string.cd_episodes,
                        open = { panels.episodes = true },
                    )
                }
                if (uiState.chapters.isNotEmpty()) {
                    PanelBarButton(
                        button = PanelButton.CHAPTERS,
                        panelButtons = panelButtons,
                        iconRes = R.drawable.ic_bookmarks,
                        nameRes = R.string.chapters_title,
                        open = { panels.chapters = true },
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (!isPlayingIntro) {
                QualityControl(uiState = uiState, panels = panels, panelButtons = panelButtons)
                if (uiState.availableSources.size > 1) {
                    PanelBarButton(
                        button = PanelButton.VERSIONS,
                        panelButtons = panelButtons,
                        iconRes = R.drawable.ic_versions,
                        nameRes = R.string.cd_version_selector,
                        open = onVersionToggleRequest,
                    )
                }
                OptionalControl(
                    isUseful = !uiState.isLiveChannel && !uiState.isAudioPassthrough,
                    playFocusRequester = playFocusRequester,
                ) {
                    PanelBarButton(
                        button = PanelButton.SPEED,
                        panelButtons = panelButtons,
                        iconRes = R.drawable.ic_speed,
                        nameRes = R.string.cd_speed,
                        open = { panels.speed = true },
                    )
                }
                SleepTimerButton(uiState = uiState, panels = panels, panelButtons = panelButtons)
            }
            OptionalControl(
                isUseful = !fillsScreen(uiState.videoAspectRatio),
                playFocusRequester = playFocusRequester,
            ) {
                BarButton(
                    painter = uiState.videoZoomMode.getIconPainter(),
                    name =
                        stringResource(
                            R.string.player_picture_mode_fmt,
                            stringResource(uiState.videoZoomMode.nameRes),
                        ),
                    onClick = { onPlayerEvent(PlayerEvent.CycleVideoZoomMode) },
                )
            }
            BarButton(
                painter = painterResource(id = R.drawable.ic_users_group),
                name = stringResource(R.string.cd_watch_party),
                onClick = onSyncPlayClick,
                modifier = Modifier.focusRequester(panelButtons.requesterFor(PanelButton.MEMBERS)),
                tint = if (isSyncPlay) MaterialTheme.colorScheme.primary else SecondaryTint,
            )
            if (!isPlayingIntro) {
                PanelBarButton(
                    button = PanelButton.PLAYBACK_INFO,
                    panelButtons = panelButtons,
                    iconRes = R.drawable.ic_info,
                    nameRes = R.string.cd_playback_info,
                    open = { onPlayerEvent(PlayerEvent.TogglePlaybackStats) },
                )
            }
        }
    }
}

@Composable
private fun OptionalControl(
    isUseful: Boolean,
    playFocusRequester: FocusRequester,
    content: @Composable () -> Unit,
) {
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(isUseful, hasFocus) {
        if (!isUseful && hasFocus) playFocusRequester.requestFocusWhenReady()
    }
    if (isUseful || hasFocus) {
        Box(modifier = Modifier.onFocusChanged { hasFocus = it.hasFocus }) { content() }
    }
}

@Composable
private fun fillsScreen(videoAspectRatio: Float): Boolean {
    if (videoAspectRatio <= 0f) return true
    val screen = LocalWindowInfo.current.containerSize
    if (screen.width <= 0 || screen.height <= 0) return true
    val screenAspectRatio = screen.width.toFloat() / screen.height
    return abs(videoAspectRatio / screenAspectRatio - 1f) <= SAME_SHAPE_TOLERANCE
}

@get:StringRes
private val VideoZoomMode.nameRes: Int
    get() =
        when (this) {
            VideoZoomMode.FIT -> R.string.zoom_fit
            VideoZoomMode.ZOOM -> R.string.zoom_zoom
            VideoZoomMode.STRETCH -> R.string.zoom_stretch
        }

@OptIn(UnstableApi::class)
@Composable
private fun PlayPauseButton(
    uiState: PlayerViewModel.PlayerUiState,
    onPlayerEvent: (PlayerEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLoading = uiState.isBuffering && uiState.playWhenReady
    val pauses = uiState.isPlaying || isLoading
    BarControl(
        name = stringResource(if (pauses) R.string.cd_pause else R.string.cd_play),
        onClick = { onPlayerEvent(if (pauses) PlayerEvent.Pause else PlayerEvent.Play) },
        modifier = modifier,
    ) {
        PlayPauseIcon(
            isPlaying = pauses,
            size = TransportIconSize,
            tint = Color.White,
            playDescription = null,
            pauseDescription = null,
            isBuffering = isLoading,
            bufferingIndicator = {
                CircularProgressIndicator(
                    modifier = Modifier.size(TransportIconSize),
                    color = Color.White,
                    strokeWidth = 3.dp,
                )
            },
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun QualityControl(
    uiState: PlayerViewModel.PlayerUiState,
    panels: PlayerPanelState,
    panelButtons: PanelButtonFocus,
) {
    val canChangeQuality =
        uiState.availableQualities.size > 1 && !uiState.isLiveChannel && !uiState.isQualityLocked
    NamedControl(name = stringResource(R.string.cd_quality)) {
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
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun SleepTimerButton(
    uiState: PlayerViewModel.PlayerUiState,
    panels: PlayerPanelState,
    panelButtons: PanelButtonFocus,
) {
    val isArmed = uiState.isSleepTimerArmed
    BarButton(
        painter =
            painterResource(id = if (isArmed) R.drawable.ic_moon_filled else R.drawable.ic_moon),
        name = stringResource(R.string.player_sleep_timer_title),
        onClick = { panelButtons.openFrom(PanelButton.SLEEP_TIMER) { panels.sleepTimer = true } },
        modifier = Modifier.focusRequester(panelButtons.requesterFor(PanelButton.SLEEP_TIMER)),
        tint = if (isArmed) MaterialTheme.colorScheme.primary else SecondaryTint,
        value = if (isArmed) formatClock(uiState.sleepTimerRemainingMs) else null,
    )
}

@Composable
private fun PanelBarButton(
    button: PanelButton,
    panelButtons: PanelButtonFocus,
    @DrawableRes iconRes: Int,
    @StringRes nameRes: Int,
    open: () -> Unit,
) {
    BarButton(
        painter = painterResource(id = iconRes),
        name = stringResource(nameRes),
        onClick = { panelButtons.openFrom(button, open) },
        modifier = Modifier.focusRequester(panelButtons.requesterFor(button)),
    )
}

@Composable
private fun BarButton(
    painter: Painter,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = SecondaryTint,
    iconSize: Dp = IconSize,
    value: String? = null,
    nudge: SkipNudge? = null,
) {
    BarControl(
        name = name,
        onClick = {
            nudge?.play()
            onClick()
        },
        modifier = modifier,
    ) {
        Icon(
            painter = painter,
            contentDescription = null,
            tint = tint,
            modifier = (nudge?.modifier ?: Modifier).size(iconSize),
        )
        if (value != null) {
            Text(
                text = value,
                color = tint,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BarControl(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    NamedControl(name = name) {
        Row(
            modifier =
                modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = name }
                    .sizeIn(minWidth = ButtonSize, minHeight = ButtonSize)
                    .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun NamedControl(name: String, content: @Composable () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    Layout(
        content = {
            Box { content() }
            if (isFocused) {
                Text(
                    text = name,
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        },
        modifier = Modifier.onFocusChanged { isFocused = it.hasFocus },
    ) { measurables, constraints ->
        val control = measurables.first().measure(constraints)
        val label = measurables.getOrNull(1)?.measure(Constraints())
        layout(control.width, control.height) {
            control.place(0, 0)
            label?.place(
                x = centredWithinScreen(control.width, label.width, TvPlayerInset.roundToPx()),
                y = control.height + NameGap.roundToPx(),
            )
        }
    }
}

private fun Placeable.PlacementScope.centredWithinScreen(
    controlWidth: Int,
    labelWidth: Int,
    inset: Int,
): Int {
    val centred = (controlWidth - labelWidth) / 2
    val control = coordinates ?: return centred
    val left = control.positionInRoot().x.roundToInt()
    val screenWidth = control.findRootCoordinates().size.width
    return centred.coerceAtMost(screenWidth - inset - labelWidth - left).coerceAtLeast(inset - left)
}
