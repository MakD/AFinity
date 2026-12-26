package com.makd.afinity.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.download.PlaylistDownloadFilter
import com.makd.afinity.data.models.media.PlaylistEntry
import com.makd.afinity.data.models.music.RadioSeed
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.DetailActionRow
import com.makd.afinity.ui.components.DetailCoverImage
import com.makd.afinity.ui.components.DetailCoverTitle
import com.makd.afinity.ui.components.DetailGutter
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.DownloadConfirm
import com.makd.afinity.ui.components.DownloadConfirmDialog
import com.makd.afinity.ui.components.DownloadConfirmKind
import com.makd.afinity.ui.components.DownloadStatusLine
import com.makd.afinity.ui.components.EmptyState
import com.makd.afinity.ui.components.FavoriteToggleButton
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.LoadingArea
import com.makd.afinity.ui.components.PortraitDetailLayout
import com.makd.afinity.ui.components.PortraitHero
import com.makd.afinity.ui.components.TvListFocusArea
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.backdropChainOf
import com.makd.afinity.ui.components.detailListBottomPadding
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.loadingPlaceholder
import com.makd.afinity.ui.components.rememberDownloadVolumes
import com.makd.afinity.ui.components.rememberTvListFocus
import com.makd.afinity.ui.components.tvListFocus
import com.makd.afinity.ui.components.tvListRow
import com.makd.afinity.ui.item.components.DownloadProgressIndicator
import com.makd.afinity.ui.item.components.MusicDownloadQualityDialog
import com.makd.afinity.ui.music.components.AddToPlaylistDialog
import com.makd.afinity.ui.music.components.AddToPlaylistResult
import com.makd.afinity.ui.music.components.AddToPlaylistViewModel
import com.makd.afinity.ui.music.components.MusicAdminDialogs
import com.makd.afinity.ui.music.components.MusicAdminRequest
import com.makd.afinity.ui.music.components.MusicAdminViewModel
import com.makd.afinity.ui.music.components.MusicTrackRow
import com.makd.afinity.ui.music.components.RadioModeBottomSheet
import com.makd.afinity.ui.music.components.rememberTrackAdminActions
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.utils.bringIntoViewFromTopOnTv
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import java.util.UUID
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@UnstableApi
@Composable
fun PlaylistScreen(
    onPlaylistDeleted: () -> Unit,
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    onEditMetadataClick: (String) -> Unit,
    onEditImagesClick: (String) -> Unit,
    onEditLyricsClick: (String) -> Unit,
    viewModel: PlaylistViewModel,
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
    addToPlaylistViewModel: AddToPlaylistViewModel = hiltViewModel(),
    adminViewModel: MusicAdminViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentTrackId by playerViewModel.currentTrackId.collectAsStateWithLifecycle()
    val isOffline by playerViewModel.isOffline.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    val topBarOpacity by rememberTopBarOpacity(lazyListState)
    val isLandscape = isLandscapeWindow()
    val playFocus = remember { FocusRequester() }

    var addToPlaylistTrackIds by remember { mutableStateOf<List<UUID>>(emptyList()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var radioSeed by remember { mutableStateOf<RadioSeed?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var adminRequest by remember { mutableStateOf<MusicAdminRequest?>(null) }
    val trackAdminActions =
        rememberTrackAdminActions(
            adminViewModel = adminViewModel,
            onEditMetadata = onEditMetadataClick,
            onEditImages = onEditImagesClick,
            onEditLyrics = onEditLyricsClick,
            onRequest = { adminRequest = it },
        )

    MusicAdminDialogs(
        request = adminRequest,
        onDismiss = { adminRequest = null },
        onMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
        onDeleted = { viewModel.reload() },
        viewModel = adminViewModel,
    )

    var playChoiceShuffle by remember { mutableStateOf<Boolean?>(null) }
    var showDownloadChoice by remember { mutableStateOf(false) }
    var showMusicQualityDialog by remember { mutableStateOf(false) }
    var pendingDownloadConfirm by remember { mutableStateOf<DownloadConfirm?>(null) }
    val defaultMusicDownloadQuality by
        viewModel.defaultMusicDownloadQuality.collectAsStateWithLifecycle()

    pendingDownloadConfirm?.let { confirm ->
        DownloadConfirmDialog(
            confirm = confirm,
            onConfirm = {
                pendingDownloadConfirm = null
                viewModel.cancelPlaylistDownload(
                    deleteCompleted = confirm.kind == DownloadConfirmKind.DELETE,
                )
            },
            onDismiss = { pendingDownloadConfirm = null },
        )
    }
    var draggedKey by remember { mutableStateOf<String?>(null) }
    val reorderState =
        rememberReorderableLazyListState(lazyListState) { from, to ->
            val fromKey = from.key as? String
            val toKey = to.key as? String
            if (fromKey != null && toKey != null) {
                draggedKey = fromKey
                viewModel.moveEntry(fromKey, toKey)
            }
        }

    LaunchedEffect(uiState.deleted) { if (uiState.deleted) onPlaylistDeleted() }

    LaunchedEffect(Unit) {
        viewModel.videoPlaybackRequests.collect { request ->
            PlayerLauncher.launch(
                context = context,
                itemId = request.itemId,
                mediaSourceId = request.mediaSourceId,
                startPositionMs = request.startPositionMs,
                playlistId = request.playlistId,
                shuffle = request.shuffle,
            )
        }
    }

    val resources = LocalResources.current

    LaunchedEffect(Unit) {
        viewModel.downloadMessages.collect { message ->
            val text =
                when (message) {
                    is PlaylistDownloadMessage.PartiallyStarted ->
                        resources.getQuantityString(
                            R.plurals.playlist_download_partial_fmt,
                            message.expected,
                            message.started,
                            message.expected,
                        )
                    is PlaylistDownloadMessage.Failed ->
                        message.reason?.let {
                            resources.getString(R.string.playlist_download_failed_fmt, it)
                        } ?: resources.getString(R.string.playlist_download_failed)
                }
            snackbarHostState.showSnackbar(text)
        }
    }

    fun playMusic(shuffle: Boolean) {
        val tracks = uiState.tracks
        if (tracks.isEmpty()) return
        startMusicService(context)
        playerViewModel.playQueue(tracks, 0, shuffle = shuffle)
    }

    fun playVideos(shuffle: Boolean) {
        val videos = uiState.entries.filterIsInstance<PlaylistEntry.Video>()
        if (videos.isEmpty()) return
        viewModel.playVideoEntry(videos.first().item, shuffle = shuffle)
    }

    val onPlayRequest: (Boolean) -> Unit = { shuffle ->
        when {
            uiState.isMixed -> playChoiceShuffle = shuffle
            uiState.tracks.isNotEmpty() -> playMusic(shuffle)
            else -> playVideos(shuffle)
        }
    }

    if (uiState.isLoading) {
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .loadingPlaceholder(LoadingArea.PAGE)
                    .background(MaterialTheme.colorScheme.background),
        ) {
            FullScreenLoading()
        }
        return
    }

    if (uiState.error != null) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            FullScreenError(
                message = uiState.error,
                actionText = stringResource(R.string.action_retry),
                onActionClick = viewModel::retry,
            )
        }
        return
    }

    val coverUrl = uiState.playlist?.images?.primary?.toString()

    val playlistActionRow: @Composable () -> Unit = {
        DetailActionRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            playbackEnabled = uiState.entries.isNotEmpty(),
            onShuffle = { onPlayRequest(true) },
            onPlay = { onPlayRequest(false) },
            playFocusRequester = playFocus,
            status = {
                if (isDownloadAllowedByServer) DownloadStatusLine(uiState.playlistDownloadInfo)
            },
            moreActions =
                listOfNotNull(
                    uiState.playlist
                        ?.takeIf { uiState.audioCount > 0 }
                        ?.let { playlist ->
                            DetailMenuAction(
                                label = stringResource(R.string.cd_music_instant_mix),
                                iconRes = R.drawable.ic_compass,
                                enabled = !isOffline,
                                onClick = {
                                    startMusicService(context)
                                    val firstTrackId = uiState.tracks.firstOrNull()?.id
                                    playerViewModel.playInstantMix(
                                        playlist.id,
                                        onEmpty = {
                                            firstTrackId?.let { playerViewModel.playInstantMix(it) }
                                        },
                                    )
                                },
                            )
                        },
                    uiState.playlist
                        ?.takeIf { uiState.audioCount > 0 }
                        ?.let {
                            DetailMenuAction(
                                label = stringResource(R.string.cd_music_start_radio),
                                iconRes = R.drawable.ic_radio,
                                enabled = !isOffline && uiState.tracks.isNotEmpty(),
                                onClick = {
                                    uiState.tracks.firstOrNull()?.let { firstTrack ->
                                        radioSeed =
                                            RadioSeed(
                                                trackId = firstTrack.id,
                                                albumId = firstTrack.albumId,
                                                sourceTracks = uiState.tracks,
                                            )
                                    }
                                },
                            )
                        },
                    DetailMenuAction(
                        label = stringResource(R.string.cd_music_delete_playlist),
                        iconRes = R.drawable.ic_delete,
                        destructive = true,
                        onClick = { showDeleteConfirm = true },
                    ),
                ),
        ) {
            FavoriteToggleButton(
                isFavorite = uiState.playlist?.favorite == true,
                onClick = { viewModel.toggleFavorite() },
                favoriteColor = Color.Red,
                iconSize = 26.dp,
            )
            if (isDownloadAllowedByServer) {
                DownloadProgressIndicator(
                    downloadInfo = uiState.playlistDownloadInfo,
                    onDownloadClick = {
                        if (uiState.isMixed) showDownloadChoice = true
                        else viewModel.downloadPlaylist()
                    },
                    onPauseClick = {},
                    onResumeClick = { viewModel.downloadPlaylist() },
                    onDownloadLongClick =
                        if (uiState.audioCount > 0) {
                            { showMusicQualityDialog = true }
                        } else null,
                    onCancelClick = {
                        pendingDownloadConfirm = viewModel.playlistDownloadConfirm()
                    },
                    canDownload = canDownloadOnNetwork,
                    iconSize = 26.dp,
                )
            }
        }
    }

    val playlistHeader: @Composable ColumnScope.() -> Unit = {
        DetailCoverImage(
            imageUrl = coverUrl,
            contentDescription = uiState.playlist?.name,
            blurHash = uiState.playlist?.images?.primaryImageBlurHash,
        )

        DetailCoverTitle(
            title = uiState.playlist?.name ?: stringResource(R.string.music_fallback_playlist),
        )

        PlaylistCountLabel(
            count = uiState.playlist?.songCount ?: uiState.entries.size,
            hiddenItemCount = uiState.hiddenItemCount,
            audioOnly = uiState.audioOnly,
        )

        if (uiState.artistEntries.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            PlaylistArtistsRow(entries = uiState.artistEntries)
        }

        if (!isLandscape) playlistActionRow()
    }

    val playlistItems: LazyListScope.() -> Unit = {
        if (isLandscape) {
            item(key = "actions") {
                Box(
                    modifier =
                        Modifier.padding(horizontal = DetailGutter)
                            .bringIntoViewFromTopOnTv()
                            .tvListRow("actions"),
                ) {
                    playlistActionRow()
                }
            }
        }

        if (uiState.entries.isEmpty()) {
            item {
                PlaylistEmptyState(
                    hiddenItemCount = uiState.hiddenItemCount,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                )
            }
        }

        val entryKeys = uiState.entryKeys
        itemsIndexed(uiState.entries, key = { index, _ -> entryKeys[index] }) { index, entry ->
            val entryKey = entryKeys[index]
            ReorderableItem(reorderState, key = entryKey) { isDragging ->
                val dragModifier =
                    Modifier.tvListRow(entryKey)
                        .longPressDraggableHandle(
                            enabled = uiState.canReorder,
                            onDragStopped = {
                                draggedKey?.let { viewModel.commitEntryMove(it) }
                                draggedKey = null
                            },
                        )
                val onMoveUp =
                    if (uiState.canReorder && index > 0) {
                        { viewModel.moveEntryBy(entryKey, -1) }
                    } else null
                val onMoveDown =
                    if (uiState.canReorder && index < uiState.entries.lastIndex) {
                        { viewModel.moveEntryBy(entryKey, 1) }
                    } else null
                when (entry) {
                    is PlaylistEntry.Video ->
                        PlaylistVideoRow(
                            item = entry.item,
                            onClick = { viewModel.playVideoEntry(entry.item) },
                            onRemoveFromPlaylist = { viewModel.removeEntry(entry, index) },
                            modifier = dragModifier,
                            onMoveUp = onMoveUp,
                            onMoveDown = onMoveDown,
                        )
                    is PlaylistEntry.Audio -> {
                        val track = entry.track
                        MusicTrackRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            showAlbumArt = true,
                            onClick = {
                                startMusicService(context)
                                playerViewModel.playQueue(
                                    uiState.tracks,
                                    uiState.entries.take(index).count { it is PlaylistEntry.Audio },
                                )
                            },
                            onInstantMix = {
                                startMusicService(context)
                                playerViewModel.playInstantMix(track.id)
                            },
                            onStartRadio =
                                if (isOffline) null
                                else
                                    ({
                                        radioSeed =
                                            RadioSeed(
                                                trackId = track.id,
                                                albumId = track.albumId,
                                                sourceTracks = uiState.tracks,
                                            )
                                    }),
                            onAddNext = { playerViewModel.addNext(listOf(track)) },
                            onAddLast = { playerViewModel.addLast(listOf(track)) },
                            onFavorite = { viewModel.toggleTrackFavorite(track.id) },
                            onAddToPlaylist = {
                                addToPlaylistTrackIds = listOf(track.id)
                                addToPlaylistViewModel.reset()
                                showAddToPlaylist = true
                            },
                            onRemoveFromPlaylist = { viewModel.removeEntry(entry, index) },
                            onDownload =
                                if (isDownloadAllowedByServer)
                                    ({ viewModel.downloadTrack(track.id) })
                                else null,
                            onDownloadTo =
                                if (isDownloadAllowedByServer) {
                                    { volumeId -> viewModel.downloadTrack(track.id, volumeId) }
                                } else null,
                            isDownloadEnabled = canDownloadOnNetwork,
                            onCancelDownload = { viewModel.cancelTrackDownload(track.id) },
                            downloadInfo = uiState.trackDownloadInfos[track.id],
                            adminActions = trackAdminActions,
                            modifier = dragModifier,
                            onMoveUp = onMoveUp,
                            onMoveDown = onMoveDown,
                        )
                    }
                }
            }
        }
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = {},
                onBackClick = onBackClick,
                onHomeClick = onHomeClick,
                backgroundOpacity = backgroundOpacity,
            )
        },
        mode = AfinityScreenMode.Hero,
        scrollOpacity = { topBarOpacity },
        preferredFocus = {
            val startsOnPlay =
                uiState.entries.isNotEmpty() && lazyListState.firstVisibleItemIndex == 0
            if (startsOnPlay) playFocus else null
        },
    ) {
        if (isLandscape) {
            val listFocus = rememberTvListFocus()
            TvListFocusArea(listFocus) {
                LandscapeDetailLayout(
                    backdropStyle = BackdropStyle.BlurredCover,
                    backdrop = backdropChainOf(coverUrl),
                    listState = lazyListState,
                    arrangement = LandscapeDetailArrangement.Split,
                    pane = playlistHeader,
                    items = playlistItems,
                    modifier = Modifier.tvListFocus(listFocus),
                )
            }
        } else {
            PortraitDetailLayout(
                hero = PortraitHero.Cover(backdropChainOf(coverUrl)),
                listState = lazyListState,
                header = playlistHeader,
                items = playlistItems,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            snackbar = { AFinitySnackbar(it) },
            modifier =
                Modifier.align(Alignment.BottomCenter).padding(bottom = detailListBottomPadding()),
        )
    }

    radioSeed?.let { seed ->
        RadioModeBottomSheet(
            seed = seed,
            onDismiss = { radioSeed = null },
            onSelectMode = { s, mode ->
                startMusicService(context)
                playerViewModel.startRadio(s, mode)
                radioSeed = null
            },
        )
    }

    if (showAddToPlaylist) {
        val addedToPlaylistFmt = stringResource(R.string.music_snackbar_added_to_playlist_fmt)
        val createdPlaylistFmt = stringResource(R.string.music_snackbar_created_playlist_fmt)
        AddToPlaylistDialog(
            trackIds = addToPlaylistTrackIds,
            viewModel = addToPlaylistViewModel,
            onDismiss = { showAddToPlaylist = false },
            onResult = { result ->
                showAddToPlaylist = false
                if (
                    result is AddToPlaylistResult.Added &&
                        result.playlistName == uiState.playlist?.name
                ) {
                    viewModel.reload()
                }
                val message =
                    when (result) {
                        is AddToPlaylistResult.Added ->
                            addedToPlaylistFmt.format(result.playlistName)
                        is AddToPlaylistResult.Created ->
                            createdPlaylistFmt.format(result.playlistName)
                        is AddToPlaylistResult.Error -> result.message
                    }
                scope.launch { snackbarHostState.showSnackbar(message) }
            },
        )
    }

    playChoiceShuffle?.let { shuffle ->
        AlertDialog(
            properties = afinityDialogProperties(),
            onDismissRequest = { playChoiceShuffle = null },
            title = {
                AfinityDialogTitle(text = stringResource(R.string.playlist_play_choice_title))
            },
            text = {
                Text(
                    stringResource(
                        R.string.playlist_play_choice_message,
                        pluralStringResource(
                            R.plurals.playlist_choice_songs,
                            uiState.audioCount,
                            uiState.audioCount,
                        ),
                        pluralStringResource(
                            R.plurals.playlist_choice_videos,
                            uiState.videoCount,
                            uiState.videoCount,
                        ),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        playChoiceShuffle = null
                        playMusic(shuffle)
                    },
                ) {
                    Text(stringResource(R.string.playlist_play_music))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        playChoiceShuffle = null
                        playVideos(shuffle)
                    },
                ) {
                    Text(stringResource(R.string.playlist_play_videos))
                }
            },
        )
    }

    if (showMusicQualityDialog) {
        val downloadVolumes = rememberDownloadVolumes()
        MusicDownloadQualityDialog(
            initialBitrate = defaultMusicDownloadQuality,
            onConfirm = { quality, volumeId ->
                viewModel.downloadPlaylist(quality = quality, volumeId = volumeId)
            },
            onDismiss = { showMusicQualityDialog = false },
            volumes = downloadVolumes.volumes,
            initialVolumeId = downloadVolumes.defaultSelection,
        )
    }

    if (showDownloadChoice) {
        AlertDialog(
            properties = afinityDialogProperties(),
            onDismissRequest = { showDownloadChoice = false },
            title = {
                AfinityDialogTitle(text = stringResource(R.string.playlist_download_choice_title))
            },
            text = {
                Column {
                    Text(
                        stringResource(
                            R.string.playlist_play_choice_message,
                            pluralStringResource(
                                R.plurals.playlist_choice_songs,
                                uiState.audioCount,
                                uiState.audioCount,
                            ),
                            pluralStringResource(
                                R.plurals.playlist_choice_videos,
                                uiState.videoCount,
                                uiState.videoCount,
                            ),
                        ),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DownloadChoiceRow(
                        iconRes = R.drawable.ic_music,
                        label = stringResource(R.string.playlist_download_songs_only),
                        count = uiState.audioCount,
                        onClick = {
                            showDownloadChoice = false
                            viewModel.downloadPlaylist(PlaylistDownloadFilter.AUDIO)
                        },
                    )
                    DownloadChoiceRow(
                        iconRes = R.drawable.ic_music_video,
                        label = stringResource(R.string.playlist_download_videos_only),
                        count = uiState.videoCount,
                        onClick = {
                            showDownloadChoice = false
                            viewModel.downloadPlaylist(PlaylistDownloadFilter.VIDEO)
                        },
                    )
                    DownloadChoiceRow(
                        iconRes = R.drawable.ic_download,
                        label = stringResource(R.string.playlist_download_everything),
                        count = uiState.audioCount + uiState.videoCount,
                        onClick = {
                            showDownloadChoice = false
                            viewModel.downloadPlaylist(PlaylistDownloadFilter.ALL)
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showDownloadChoice = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showDeleteConfirm) {

        AlertDialog(
            properties = afinityDialogProperties(),
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                AfinityDialogTitle(text = stringResource(R.string.music_delete_playlist_title))
            },
            text = {
                val deleteMessage =
                    uiState.playlist?.name?.let {
                        stringResource(R.string.music_delete_playlist_message, it)
                    } ?: stringResource(R.string.music_delete_playlist_message_fallback)
                Text(deleteMessage)
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePlaylist()
                    },
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PlaylistArtistsRow(
    entries: List<PlaylistArtistEntry>,
    modifier: Modifier = Modifier,
) {
    val display = entries.take(3)
    val overflow = entries.size - display.size
    val containerSize = 32.dp
    val gapWidth = 2.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy((-12).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            display.forEachIndexed { index, entry ->
                Box(
                    modifier =
                        Modifier.zIndex((display.size - index).toFloat())
                            .size(containerSize)
                            .background(
                                color = MaterialTheme.colorScheme.background,
                                shape = CircleShape,
                            )
                            .padding(gapWidth)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    AsyncImage(
                        imageUrl = entry.imageUrl,
                        contentDescription = entry.name,
                        blurHash = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        targetWidth = containerSize,
                        targetHeight = containerSize,
                    )
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        val label =
            when {
                entries.size == 1 -> entries[0].name
                entries.size == 2 ->
                    stringResource(
                        R.string.playlist_artists_two_fmt,
                        entries[0].name,
                        entries[1].name,
                    )
                overflow == 0 ->
                    stringResource(
                        R.string.playlist_artists_three_fmt,
                        entries[0].name,
                        entries[1].name,
                        entries[2].name,
                    )
                else ->
                    pluralStringResource(
                        R.plurals.playlist_artists_more_fmt,
                        overflow,
                        entries[0].name,
                        entries[1].name,
                        overflow,
                    )
            }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DownloadChoiceRow(iconRes: Int, label: String, count: Int, onClick: () -> Unit) {
    if (count <= 0) return
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlaylistCountLabel(count: Int, hiddenItemCount: Int, audioOnly: Boolean) {
    if (count <= 0 && hiddenItemCount <= 0) return
    val songs =
        if (audioOnly) pluralStringResource(R.plurals.music_playlist_song_count, count, count)
        else pluralStringResource(R.plurals.playlist_item_count, count, count)
    val label =
        if (hiddenItemCount > 0) {
            val hidden =
                pluralStringResource(
                    R.plurals.music_playlist_hidden_videos,
                    hiddenItemCount,
                    hiddenItemCount,
                )
            "$songs · $hidden"
        } else {
            songs
        }
    Spacer(Modifier.height(4.dp))
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PlaylistEmptyState(hiddenItemCount: Int, modifier: Modifier = Modifier) {
    val videoOnly = hiddenItemCount > 0
    EmptyState(
        icon =
            painterResource(
                if (videoOnly) R.drawable.ic_music_video else R.drawable.ic_music_playlist,
            ),
        title =
            stringResource(
                if (videoOnly) R.string.music_playlist_video_only_title
                else R.string.music_playlist_empty_title,
            ),
        message =
            if (videoOnly)
                pluralStringResource(
                    R.plurals.music_playlist_video_only_message,
                    hiddenItemCount,
                    hiddenItemCount,
                )
            else stringResource(R.string.music_playlist_empty_message),
        modifier = modifier,
        badgeSize = 96.dp,
        iconSize = 44.dp,
    )
}
