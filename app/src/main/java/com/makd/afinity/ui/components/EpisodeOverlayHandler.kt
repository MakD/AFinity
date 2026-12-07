@file:UnstableApi

package com.makd.afinity.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.data.models.player.VideoQuality
import com.makd.afinity.data.storage.StorageVolumeInfo
import com.makd.afinity.ui.item.components.EpisodeDetailOverlay
import com.makd.afinity.ui.item.components.QualitySelectionDialog
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.util.rememberItemDownloadDelegate
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

@Composable
fun EpisodeOverlayHandler(
    selectedEpisode: AfinityEpisode?,
    watchlistStatus: Boolean,
    downloadInfo: DownloadInfo?,
    isDownloadAllowedByServer: Boolean = true,
    canDownloadOnNetwork: Boolean = true,
    onClearSelection: () -> Unit,
    onToggleFavorite: (AfinityEpisode) -> Unit,
    onToggleWatchlist: (AfinityEpisode) -> Unit,
    onToggleWatched: (AfinityEpisode) -> Unit,
    onNavigateToSeries: (seriesId: String) -> Unit,
    onNavigateToPerson: ((personId: String) -> Unit)? = null,
    isOffline: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloadDelegate = rememberItemDownloadDelegate()
    var pendingNavigationSeriesId by remember { mutableStateOf<String?>(null) }
    var pendingNavigationPersonId by remember { mutableStateOf<String?>(null) }

    var showQualityDialog by remember { mutableStateOf(false) }
    var volumes by remember { mutableStateOf<List<StorageVolumeInfo>>(emptyList()) }
    var selectedVolumeId by remember { mutableStateOf<String?>(null) }
    var defaultQualityBitrate by remember { mutableIntStateOf(VideoQuality.ORIGINAL_BITRATE) }
    var pendingDownloadConfirm by remember { mutableStateOf<DownloadConfirm?>(null) }

    pendingDownloadConfirm?.let { confirm ->
        DownloadConfirmDialog(
            confirm = confirm,
            onConfirm = {
                pendingDownloadConfirm = null
                if (downloadInfo?.matches(confirm) == true) {
                    downloadDelegate.cancelDownload(scope, downloadInfo)
                }
            },
            onDismiss = { pendingDownloadConfirm = null },
        )
    }

    val dismissWhenPlayerShown = rememberDismissWhenCovered(onClearSelection)

    selectedEpisode?.let { episode ->
        val openDownloadPicker = {
            downloadDelegate.onDownloadLongClick(scope, episode) {
                loadedVolumes,
                defaultVolumeId,
                defaultBitrate ->
                volumes = loadedVolumes
                selectedVolumeId = defaultVolumeId
                defaultQualityBitrate = defaultBitrate
                showQualityDialog = true
            }
        }

        EpisodeDetailOverlay(
            episode = episode,
            isInWatchlist = watchlistStatus,
            downloadInfo = downloadInfo,
            isDownloadAllowedByServer = isDownloadAllowedByServer,
            canDownloadOnNetwork = canDownloadOnNetwork,
            onDismiss = {
                onClearSelection()
                pendingNavigationSeriesId = null
            },
            onPlayClick = { episodeToPlay, selection ->
                dismissWhenPlayerShown()
                PlayerLauncher.launch(
                    context = context,
                    itemId = episodeToPlay.id,
                    mediaSourceId = selection.mediaSourceId,
                    audioStreamIndex = selection.audioStreamIndex,
                    subtitleStreamIndex = selection.subtitleStreamIndex,
                    startPositionMs = selection.startPositionMs,
                    explicitStart = selection.explicitStart,
                )
            },
            onToggleFavorite = { onToggleFavorite(episode) },
            onToggleWatchlist = { onToggleWatchlist(episode) },
            onToggleWatched = { onToggleWatched(episode) },
            onDownloadClick = {
                downloadDelegate.onDownloadClick(scope, episode) { openDownloadPicker() }
            },
            onPauseDownload = { downloadDelegate.pauseDownload(scope, downloadInfo) },
            onResumeDownload = { downloadDelegate.resumeDownload(scope, downloadInfo) },
            onCancelDownload = {
                val confirm = downloadInfo?.singleDownloadConfirm(episode.name)
                if (confirm == null) downloadDelegate.cancelDownload(scope, downloadInfo)
                else pendingDownloadConfirm = confirm
            },
            onDownloadLongClick = openDownloadPicker,
            onGoToSeries = {
                onClearSelection()
                pendingNavigationSeriesId = episode.seriesId.toString()
            },
            showUserDataToggles = !isOffline,
            onPersonClick =
                onNavigateToPerson
                    ?.takeIf { !isOffline }
                    ?.let {
                        { personId: UUID ->
                            onClearSelection()
                            pendingNavigationPersonId = personId.toString()
                        }
                    },
        )
    }

    if (showQualityDialog) {
        val remoteSources =
            selectedEpisode?.sources?.filter { it.type == AfinitySourceType.REMOTE } ?: emptyList()
        if (remoteSources.isNotEmpty()) {
            QualitySelectionDialog(
                sources = remoteSources,
                onSourceSelected = {},
                onDismiss = { showQualityDialog = false },
                volumes = volumes,
                selectedVolumeId = selectedVolumeId,
                onVolumeSelected = { selectedVolumeId = it },
                initialQualityBitrate = defaultQualityBitrate,
                onConfirm = { source, volumeId, quality ->
                    downloadDelegate.onQualitySelected(
                        scope = scope,
                        item = selectedEpisode,
                        sourceId = source.id,
                        volumeId = volumeId,
                        quality = quality,
                        hideQualityDialog = { showQualityDialog = false },
                    )
                },
            )
        }
    }

    LaunchedEffect(selectedEpisode, pendingNavigationSeriesId) {
        if (selectedEpisode == null && pendingNavigationSeriesId != null) {
            delay(300.milliseconds)
            onNavigateToSeries(pendingNavigationSeriesId!!)
            pendingNavigationSeriesId = null
        }
    }

    LaunchedEffect(selectedEpisode, pendingNavigationPersonId) {
        if (selectedEpisode == null && pendingNavigationPersonId != null) {
            delay(300.milliseconds)
            onNavigateToPerson?.invoke(pendingNavigationPersonId!!)
            pendingNavigationPersonId = null
        }
    }
}
