package com.makd.afinity.ui.settings.servers.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.navigation.LocalSideSheetEnabled
import com.makd.afinity.ui.admin.devices.DeviceLogo
import com.makd.afinity.ui.admin.devices.webDeviceLogoUrl
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.AfinitySlider
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.CardMetadataLine
import com.makd.afinity.ui.components.ModalSideSheet
import com.makd.afinity.ui.components.PlayPauseIcon
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.formatClockTicks
import com.makd.afinity.ui.components.isCompactHeightWindow
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.utils.episodeDesignator
import com.makd.afinity.ui.utils.formatEpisodeDesignatorWithTitle
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.GeneralCommandType
import org.jellyfin.sdk.model.api.PlaystateCommand
import org.jellyfin.sdk.model.api.SessionInfoDto

private const val TICKS_PER_SECOND = 10_000_000L
private const val MESSAGE_MAX_LENGTH = 200

@Composable
private fun SessionMessageDialog(onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                painter = painterResource(id = R.drawable.ic_message_outgoing),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            AfinityDialogTitle(text = stringResource(R.string.dialog_session_message_title))
        },
        text = {
            AfinityTextField(
                value = text,
                onValueChange = { if (it.length <= MESSAGE_MAX_LENGTH) text = it },
                placeholder = stringResource(R.string.dialog_session_message_placeholder),
                singleLine = false,
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onSend(text.trim()) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.action_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
fun SessionRemoteSheet(
    session: SessionInfoDto,
    imageBase: String,
    isOwnSession: Boolean,
    pendingPause: Boolean?,
    onDismiss: () -> Unit,
    onTogglePause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlaystate: (PlaystateCommand) -> Unit,
    onSetVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onSendMessage: (String) -> Unit,
) {
    val sheetState = rememberAfinitySheetState()
    val item = session.nowPlayingItem

    val supported = session.capabilities?.supportedCommands.orEmpty()
    val canSetVolume = GeneralCommandType.SET_VOLUME in supported
    val canMute =
        GeneralCommandType.TOGGLE_MUTE in supported ||
            (GeneralCommandType.MUTE in supported && GeneralCommandType.UNMUTE in supported)
    val canMessage = GeneralCommandType.DISPLAY_MESSAGE in supported

    var showMessageDialog by remember { mutableStateOf(false) }

    if (showMessageDialog) {
        SessionMessageDialog(
            onDismiss = { showMessageDialog = false },
            onSend = {
                onSendMessage(it)
                showMessageDialog = false
            },
        )
    }

    val body =
        @Composable { modifier: Modifier ->
            Column(
                modifier =
                    modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!isOwnSession) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_info),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.session_remote_other_user_warning,
                                        session.userName ?: stringResource(R.string.unknown_user),
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                val seriesName = item?.seriesName?.takeIf { item.type == BaseItemKind.EPISODE }
                SessionArtwork(
                    item = item,
                    imageBase = imageBase,
                    name =
                        seriesName ?: item?.name ?: stringResource(R.string.session_remote_stopped),
                    maxHeight = if (isCompactHeightWindow()) 170.dp else 220.dp,
                )

                if (item != null) {
                    SessionItemFacts(item = item, isEpisode = seriesName != null)
                }

                SessionOwnerRow(session = session, imageBase = imageBase)

                if (item == null) {
                    Text(
                        text = stringResource(R.string.session_remote_stopped_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    SessionPlaybackDetails(session = session)
                }

                val basePositionTicks = session.playState?.positionTicks ?: 0L
                val serverPaused = session.playState?.isPaused ?: true
                val isPaused = pendingPause ?: serverPaused
                val runtimeTicks = item?.runTimeTicks

                var localPositionTicks by
                    remember(basePositionTicks) { mutableLongStateOf(basePositionTicks) }
                var scrubbing by remember { mutableStateOf(false) }
                var scrubValue by remember { mutableFloatStateOf(0f) }

                LaunchedEffect(basePositionTicks, serverPaused, item?.id) {
                    if (!serverPaused && item != null) {
                        while (true) {
                            delay(1.seconds)
                            localPositionTicks += TICKS_PER_SECOND
                        }
                    }
                }

                val canSeek = session.playState?.canSeek ?: false

                if (runtimeTicks != null && runtimeTicks > 0) {
                    val fraction =
                        if (scrubbing) scrubValue
                        else
                            (localPositionTicks.toDouble() / runtimeTicks.toDouble())
                                .toFloat()
                                .coerceIn(0f, 1f)

                    AfinitySlider(
                        value = fraction,
                        onValueChange = {
                            scrubbing = true
                            scrubValue = it
                        },
                        onValueChangeFinished = {
                            scrubbing = false
                            onSeekTo((scrubValue * runtimeTicks).toLong())
                        },
                        enabled = canSeek,
                        modifier = Modifier.fillMaxWidth().height(24.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatClockTicks((fraction * runtimeTicks).toLong()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatClockTicks(runtimeTicks),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (item != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { onPlaystate(PlaystateCommand.PREVIOUS_TRACK) }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_player_skip_back),
                                contentDescription = stringResource(R.string.cd_session_previous),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        if (canSeek) {
                            IconButton(onClick = { onSeekBy(-10L) }) {
                                Icon(
                                    painter =
                                        painterResource(id = R.drawable.ic_rewind_backward_10),
                                    contentDescription = stringResource(R.string.cd_session_rewind),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        FilledIconButton(onClick = onTogglePause, modifier = Modifier.size(56.dp)) {
                            PlayPauseIcon(
                                isPlaying = !isPaused,
                                size = 28.dp,
                                playDescription = stringResource(R.string.cd_session_play),
                                pauseDescription = stringResource(R.string.cd_session_pause),
                            )
                        }
                        if (canSeek) {
                            IconButton(onClick = { onSeekBy(30L) }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_rewind_forward_30),
                                    contentDescription =
                                        stringResource(R.string.cd_session_forward),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        IconButton(onClick = { onPlaystate(PlaystateCommand.NEXT_TRACK) }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_player_skip_forward),
                                contentDescription = stringResource(R.string.cd_session_next),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                if (item != null && (canMute || canSetVolume)) {
                    val isMuted = session.playState?.isMuted == true
                    val volumeLevel = session.playState?.volumeLevel
                    var localVolume by
                        remember(volumeLevel) {
                            mutableFloatStateOf((volumeLevel ?: 100).toFloat())
                        }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (canMute) {
                            IconButton(onClick = onToggleMute) {
                                Icon(
                                    painter =
                                        painterResource(
                                            id =
                                                if (isMuted) R.drawable.ic_volume_off
                                                else R.drawable.ic_volume_up,
                                        ),
                                    contentDescription = stringResource(R.string.cd_session_mute),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        if (canSetVolume) {
                            AfinitySlider(
                                value = localVolume,
                                onValueChange = { localVolume = it },
                                onValueChangeFinished = { onSetVolume(localVolume.toInt()) },
                                valueRange = 0f..100f,
                                modifier = Modifier.weight(1f).height(24.dp),
                            )
                        }
                    }
                }

                if (canMessage || item != null)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (canMessage) {
                            FilledTonalButton(
                                onClick = { showMessageDialog = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_message_outgoing),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Box(modifier = Modifier.size(8.dp))
                                Text(text = stringResource(R.string.action_session_message))
                            }
                        }
                        if (item != null) {
                            FilledTonalButton(
                                onClick = {
                                    onPlaystate(PlaystateCommand.STOP)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Box(modifier = Modifier.size(8.dp))
                                Text(text = stringResource(R.string.action_session_stop))
                            }
                        }
                    }
            }
        }

    if (LocalSideSheetEnabled.current && isLandscapeWindow()) {
        ModalSideSheet(
            onDismissRequest = onDismiss,
            title = item?.name ?: stringResource(R.string.session_remote_stopped),
        ) {
            body(
                Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.End,
                        ),
                    )
                    .padding(top = 20.dp),
            )
        }
    } else {
        AfinityModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
            body(Modifier)
        }
    }
}

@Composable
private fun SessionItemFacts(item: BaseItemDto, isEpisode: Boolean) {
    val showRatings = LocalShowRatings.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (isEpisode) {
            Text(
                text = sessionEpisodeTitle(item),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CardMetadataLine(
            year = item.productionYear,
            communityRating = item.communityRating.takeIf { showRatings },
            criticRating = item.criticRating.takeIf { showRatings },
            officialRating = item.officialRating,
        )
    }
}

@Composable
private fun sessionEpisodeTitle(item: BaseItemDto): String {
    val name = item.name ?: stringResource(R.string.unknown_title)
    val season = item.parentIndexNumber ?: return name
    val episode = item.indexNumber ?: return name
    return formatEpisodeDesignatorWithTitle(
        LocalContext.current,
        episodeDesignator(season, episode, item.indexNumberEnd),
        name,
    )
}

@Composable
private fun SessionOwnerRow(session: SessionInfoDto, imageBase: String) {
    val clientName = session.client.orEmpty()
    val deviceName = session.deviceName.orEmpty()
    val app = listOfNotNull(session.client, session.applicationVersion).joinToString(" ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SessionUserAvatar(
            session = session,
            imageBase = imageBase,
            size = 40.dp,
            textStyle = MaterialTheme.typography.titleMedium,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = session.userName ?: stringResource(R.string.unknown_user),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DeviceLogo(
                    appName = clientName,
                    deviceName = deviceName,
                    iconUrl = session.capabilities?.iconUrl,
                    logoUrl =
                        imageBase
                            .takeIf { it.isNotEmpty() }
                            ?.let { webDeviceLogoUrl(it, clientName, deviceName) },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    logoSize = 16.dp,
                    iconSize = 18.dp,
                    iconCorner = 4.dp,
                )
                Text(
                    text =
                        listOfNotNull(
                                session.deviceName ?: stringResource(R.string.unknown_device),
                                app.takeIf { it.isNotBlank() },
                            )
                            .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
