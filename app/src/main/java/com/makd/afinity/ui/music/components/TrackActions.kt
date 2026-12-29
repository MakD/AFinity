package com.makd.afinity.ui.music.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.RadioSeed
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import java.util.UUID

@Immutable
class TrackActions(
    val onFavorite: ((AfinityTrack) -> Unit)? = null,
    val onInstantMix: ((AfinityTrack) -> Unit)? = null,
    val onStartRadio: ((AfinityTrack) -> Unit)? = null,
    val onAddNext: ((AfinityTrack) -> Unit)? = null,
    val onAddLast: ((AfinityTrack) -> Unit)? = null,
    val onAddToPlaylist: ((AfinityTrack) -> Unit)? = null,
    val onDownload: ((track: AfinityTrack, volumeId: String?) -> Unit)? = null,
    val onCancelDownload: ((AfinityTrack) -> Unit)? = null,
    val isDownloadEnabled: Boolean = true,
)

@Stable
class TrackSheets(internal val addToPlaylistViewModel: AddToPlaylistViewModel) {
    internal var radioSeed by mutableStateOf<RadioSeed?>(null)
    internal var playlistTrackIds by mutableStateOf<List<UUID>?>(null)

    fun openRadio(
        track: AfinityTrack,
        sourceTracks: List<AfinityTrack>,
        albumId: UUID? = track.albumId,
    ) {
        radioSeed = RadioSeed(trackId = track.id, albumId = albumId, sourceTracks = sourceTracks)
    }

    fun openAddToPlaylist(track: AfinityTrack) {
        addToPlaylistViewModel.reset()
        playlistTrackIds = listOf(track.id)
    }
}

@Composable
fun rememberTrackSheets(addToPlaylistViewModel: AddToPlaylistViewModel): TrackSheets =
    remember(addToPlaylistViewModel) { TrackSheets(addToPlaylistViewModel) }

@Composable
fun rememberTrackActions(
    sheets: TrackSheets,
    playerViewModel: MusicPlayerViewModel,
    isOffline: Boolean,
    isDownloadAllowed: Boolean,
    isDownloadEnabled: Boolean,
    radioSource: (AfinityTrack) -> List<AfinityTrack>,
    onFavorite: (AfinityTrack) -> Unit,
    onDownload: (track: AfinityTrack, volumeId: String?) -> Unit,
    onCancelDownload: (AfinityTrack) -> Unit,
    onInstantMixStarted: () -> Unit = {},
): TrackActions {
    val context = LocalContext.current
    val currentRadioSource by rememberUpdatedState(radioSource)
    val currentOnFavorite by rememberUpdatedState(onFavorite)
    val currentOnDownload by rememberUpdatedState(onDownload)
    val currentOnCancelDownload by rememberUpdatedState(onCancelDownload)
    val currentOnInstantMixStarted by rememberUpdatedState(onInstantMixStarted)
    return remember(
        context,
        sheets,
        playerViewModel,
        isOffline,
        isDownloadAllowed,
        isDownloadEnabled,
    ) {
        TrackActions(
            onFavorite = if (isOffline) null else ({ track -> currentOnFavorite(track) }),
            onInstantMix =
                if (isOffline) null
                else
                    ({ track ->
                        startMusicService(context)
                        playerViewModel.playInstantMix(track.id)
                        currentOnInstantMixStarted()
                    }),
            onStartRadio =
                if (isOffline) null
                else ({ track -> sheets.openRadio(track, currentRadioSource(track)) }),
            onAddNext = { track -> playerViewModel.addNext(listOf(track)) },
            onAddLast = { track -> playerViewModel.addLast(listOf(track)) },
            onAddToPlaylist =
                if (isOffline) null else ({ track -> sheets.openAddToPlaylist(track) }),
            onDownload =
                if (isDownloadAllowed) {
                    { track, volumeId -> currentOnDownload(track, volumeId) }
                } else null,
            onCancelDownload = { track -> currentOnCancelDownload(track) },
            isDownloadEnabled = isDownloadEnabled,
        )
    }
}

@Composable
fun TrackSheetsHost(
    sheets: TrackSheets,
    playerViewModel: MusicPlayerViewModel,
    onMessage: (String) -> Unit,
    onPlaylistResult: (AddToPlaylistResult) -> Unit = {},
) {
    val context = LocalContext.current

    sheets.radioSeed?.let { seed ->
        RadioModeBottomSheet(
            seed = seed,
            onDismiss = { sheets.radioSeed = null },
            onSelectMode = { selectedSeed, mode ->
                startMusicService(context)
                playerViewModel.startRadio(selectedSeed, mode)
            },
        )
    }

    sheets.playlistTrackIds?.let { trackIds ->
        val showMessage = addToPlaylistResultHandler(onMessage)
        AddToPlaylistDialog(
            trackIds = trackIds,
            viewModel = sheets.addToPlaylistViewModel,
            onDismiss = { sheets.playlistTrackIds = null },
            onResult = { result ->
                onPlaylistResult(result)
                showMessage(result)
            },
        )
    }
}
