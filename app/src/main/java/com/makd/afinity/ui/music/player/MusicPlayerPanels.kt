package com.makd.afinity.ui.music.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.music.MusicPlaybackState
import com.makd.afinity.data.models.music.RadioSeed
import com.makd.afinity.data.models.player.MusicQuality
import com.makd.afinity.ui.music.components.AddToPlaylistDialog
import com.makd.afinity.ui.music.components.AddToPlaylistResult
import com.makd.afinity.ui.music.components.AddToPlaylistViewModel
import com.makd.afinity.ui.music.components.RadioModeBottomSheet
import com.makd.afinity.ui.player.components.EqualizerBottomSheet
import com.makd.afinity.ui.player.components.PlayerMoreDivider
import com.makd.afinity.ui.player.components.PlayerMoreRow
import com.makd.afinity.ui.player.components.PlayerMoreSectionHeader
import com.makd.afinity.ui.player.components.PlayerMoreSheet
import com.makd.afinity.ui.player.components.musicQualityShortLabel

internal enum class MusicPlayerPanel {
    QUEUE,
    MORE,
    SLEEP_TIMER,
    EQUALIZER,
    QUALITY,
    ADD_TO_PLAYLIST,
}

@Stable
internal class MusicPlayerPanels(private val openPanel: MutableState<MusicPlayerPanel?>) {
    var radioSeed: RadioSeed? by mutableStateOf(null)

    val isAnyOpen: Boolean
        get() = openPanel.value != null || radioSeed != null

    fun isOpen(panel: MusicPlayerPanel): Boolean = openPanel.value == panel

    fun open(panel: MusicPlayerPanel) {
        openPanel.value = panel
    }

    fun close(panel: MusicPlayerPanel) {
        if (openPanel.value == panel) openPanel.value = null
    }
}

@Composable
internal fun rememberMusicPlayerPanels(): MusicPlayerPanels {
    val openPanel = rememberSaveable { mutableStateOf<MusicPlayerPanel?>(null) }
    return remember(openPanel) { MusicPlayerPanels(openPanel) }
}

@Composable
internal fun MusicPlayerPanelWindows(
    panels: MusicPlayerPanels,
    viewModel: MusicPlayerViewModel,
    addToPlaylistViewModel: AddToPlaylistViewModel,
    playbackState: MusicPlaybackState,
    sleepTimerLabel: String?,
    onMessage: (String) -> Unit,
    queueWindow: @Composable (onDismiss: () -> Unit) -> Unit,
) {
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val musicQuality by viewModel.musicQuality.collectAsStateWithLifecycle()

    if (panels.isOpen(MusicPlayerPanel.QUEUE)) {
        queueWindow { panels.close(MusicPlayerPanel.QUEUE) }
    }

    if (panels.isOpen(MusicPlayerPanel.MORE)) {
        MusicPlayerMoreWindow(
            panels = panels,
            viewModel = viewModel,
            addToPlaylistViewModel = addToPlaylistViewModel,
            playbackState = playbackState,
            sleepTimerLabel = sleepTimerLabel,
        )
    }

    if (panels.isOpen(MusicPlayerPanel.EQUALIZER)) {
        EqualizerBottomSheet(
            state = equalizerState,
            onEnabled = viewModel::setEqEnabled,
            onPresetSelected = viewModel::applyEqPreset,
            onBandChanged = viewModel::setEqBandGain,
            onVolumeBoostChanged = viewModel::setVolumeBoost,
            onDismiss = { panels.close(MusicPlayerPanel.EQUALIZER) },
            presets = viewModel.equalizerPresets,
        )
    }

    if (panels.isOpen(MusicPlayerPanel.QUALITY)) {
        MusicQualitySheet(
            currentQuality = musicQuality,
            onSelect = viewModel::setMusicQuality,
            onDismiss = { panels.close(MusicPlayerPanel.QUALITY) },
        )
    }

    if (panels.isOpen(MusicPlayerPanel.SLEEP_TIMER)) {
        MusicSleepTimerSheet(
            activeTimerEndMs = playbackState.sleepTimerEndMs,
            endOfTrackActive = playbackState.sleepTimerEndOfTrack,
            onSetEndOfTrack = viewModel::setSleepTimerEndOfTrack,
            onSetTimer = viewModel::setSleepTimer,
            onCancel = viewModel::cancelSleepTimer,
            onDismiss = { panels.close(MusicPlayerPanel.SLEEP_TIMER) },
        )
    }

    panels.radioSeed?.let { seed ->
        RadioModeBottomSheet(
            seed = seed,
            onDismiss = { panels.radioSeed = null },
            onSelectMode = { s, mode ->
                viewModel.startRadio(s, mode)
                panels.radioSeed = null
            },
        )
    }

    val currentTrackId = playbackState.currentTrack?.id
    if (panels.isOpen(MusicPlayerPanel.ADD_TO_PLAYLIST) && currentTrackId != null) {
        val addedToPlaylistFmt = stringResource(R.string.music_snackbar_added_to_playlist_fmt)
        val createdPlaylistFmt = stringResource(R.string.music_snackbar_created_playlist_fmt)
        AddToPlaylistDialog(
            trackIds = listOf(currentTrackId),
            viewModel = addToPlaylistViewModel,
            onDismiss = { panels.close(MusicPlayerPanel.ADD_TO_PLAYLIST) },
            onResult = { result ->
                panels.close(MusicPlayerPanel.ADD_TO_PLAYLIST)
                onMessage(
                    when (result) {
                        is AddToPlaylistResult.Added ->
                            addedToPlaylistFmt.format(result.playlistName)
                        is AddToPlaylistResult.Created ->
                            createdPlaylistFmt.format(result.playlistName)
                        is AddToPlaylistResult.Error -> result.message
                    },
                )
            },
        )
    }
}

@Composable
private fun MusicPlayerMoreWindow(
    panels: MusicPlayerPanels,
    viewModel: MusicPlayerViewModel,
    addToPlaylistViewModel: AddToPlaylistViewModel,
    playbackState: MusicPlaybackState,
    sleepTimerLabel: String?,
) {
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val musicQuality by viewModel.musicQuality.collectAsStateWithLifecycle()
    val neverTranscode by viewModel.neverTranscode.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val sleepTimerActive =
        playbackState.sleepTimerEndMs != null || playbackState.sleepTimerEndOfTrack
    val close = { panels.close(MusicPlayerPanel.MORE) }

    PlayerMoreSheet(onDismiss = close) {
        PlayerMoreSectionHeader(stringResource(R.string.music_more_section_audio))
        PlayerMoreRow(
            painter = painterResource(R.drawable.ic_equalizer),
            title = stringResource(R.string.cd_equalizer),
            value =
                stringResource(
                    if (equalizerState.isEnabled) R.string.state_toggle_on
                    else R.string.state_toggle_off,
                ),
            onClick = { panels.open(MusicPlayerPanel.EQUALIZER) },
        )
        PlayerMoreRow(
            painter = painterResource(R.drawable.ic_speed),
            title = stringResource(R.string.music_player_quality_title),
            value =
                musicQualityShortLabel(
                    if (neverTranscode) MusicQuality.ORIGINAL else musicQuality,
                ),
            onClick = { panels.open(MusicPlayerPanel.QUALITY) },
            enabled = !neverTranscode,
        )
        PlayerMoreRow(
            painter =
                painterResource(
                    if (sleepTimerActive) R.drawable.ic_moon_filled else R.drawable.ic_moon,
                ),
            title = stringResource(R.string.cd_music_sleep_timer),
            value = sleepTimerLabel ?: stringResource(R.string.state_toggle_off),
            onClick = { panels.open(MusicPlayerPanel.SLEEP_TIMER) },
        )

        PlayerMoreDivider()
        PlayerMoreSectionHeader(stringResource(R.string.music_more_section_track))
        PlayerMoreRow(
            painter = painterResource(R.drawable.ic_playlist_add),
            title = stringResource(R.string.cd_music_add_to_playlist),
            enabled = !isOffline && playbackState.currentTrack != null,
            onClick = {
                addToPlaylistViewModel.reset()
                panels.open(MusicPlayerPanel.ADD_TO_PLAYLIST)
            },
        )
        PlayerMoreRow(
            painter = painterResource(R.drawable.ic_compass),
            title = stringResource(R.string.cd_music_instant_mix),
            enabled = !isOffline && playbackState.currentTrack != null,
            onClick = {
                close()
                playbackState.currentTrack?.id?.let(viewModel::playInstantMix)
            },
        )
        PlayerMoreRow(
            painter = painterResource(R.drawable.ic_radio),
            title = stringResource(R.string.cd_start_radio),
            enabled = !isOffline && playbackState.currentTrack != null,
            onClick = {
                close()
                playbackState.currentTrack?.let { track ->
                    panels.radioSeed =
                        RadioSeed(
                            trackId = track.id,
                            albumId = track.albumId,
                            sourceTracks = queue,
                        )
                }
            },
        )

        PlayerMoreDivider()
        PlayerMoreRow(
            painter = painterResource(R.drawable.ic_info),
            title = stringResource(R.string.cd_playback_info),
            onClick = {
                close()
                viewModel.togglePlaybackStats()
            },
        )
    }
}
