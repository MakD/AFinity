package com.makd.afinity.ui.music.album

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.RadioSeed
import com.makd.afinity.ui.components.AFinitySnackbar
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
import com.makd.afinity.ui.components.DetailStateScreen
import com.makd.afinity.ui.components.DownloadConfirm
import com.makd.afinity.ui.components.DownloadConfirmDialog
import com.makd.afinity.ui.components.DownloadConfirmKind
import com.makd.afinity.ui.components.DownloadStatusLine
import com.makd.afinity.ui.components.FavoriteToggleButton
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.LocalCoverMotion
import com.makd.afinity.ui.components.MusicVideoCardRow
import com.makd.afinity.ui.components.PortraitDetailLayout
import com.makd.afinity.ui.components.PortraitHero
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.components.backdropChainOf
import com.makd.afinity.ui.components.detailListBottomPadding
import com.makd.afinity.ui.components.flyingCover
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.rememberDownloadVolumes
import com.makd.afinity.ui.item.components.DownloadProgressIndicator
import com.makd.afinity.ui.item.components.MusicDownloadQualityDialog
import com.makd.afinity.ui.item.components.shared.ExternalLinksSection
import com.makd.afinity.ui.item.components.shared.OverviewSection
import com.makd.afinity.ui.music.components.AddToPlaylistDialog
import com.makd.afinity.ui.music.components.AddToPlaylistResult
import com.makd.afinity.ui.music.components.AddToPlaylistViewModel
import com.makd.afinity.ui.music.components.MusicAdminDialogs
import com.makd.afinity.ui.music.components.MusicAdminRequest
import com.makd.afinity.ui.music.components.MusicAdminViewModel
import com.makd.afinity.ui.music.components.MusicDeleteKind
import com.makd.afinity.ui.music.components.MusicTrackRow
import com.makd.afinity.ui.music.components.PopularityAttribution
import com.makd.afinity.ui.music.components.RadioModeBottomSheet
import com.makd.afinity.ui.music.components.musicAdminMenuActions
import com.makd.afinity.ui.music.components.rememberTrackAdminActions
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import com.makd.afinity.ui.utils.tvFocusIndication
import java.util.UUID
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun MusicAlbumScreen(
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (String) -> Unit,
    onMusicVideoClick: (String) -> Unit,
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    onEditMetadataClick: (String) -> Unit,
    onEditImagesClick: (String) -> Unit,
    onEditLyricsClick: (String) -> Unit,
    onIdentifyClick: (String) -> Unit,
    onNavigateUp: () -> Unit,
    viewModel: MusicAlbumViewModel,
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
    addToPlaylistViewModel: AddToPlaylistViewModel = hiltViewModel(),
    adminViewModel: MusicAdminViewModel = hiltViewModel(),
) {
    val loadedState by viewModel.uiState.collectAsStateWithLifecycle()
    val coverMotion = LocalCoverMotion.current
    val tappedAlbum =
        remember(viewModel) { coverMotion?.tappedItem(viewModel.albumId) as? AfinityAlbum }
    val coverKey by rememberSaveable {
        mutableStateOf(coverMotion?.tappedCoverKey(viewModel.albumId))
    }
    LaunchedEffect(coverMotion, viewModel) { coverMotion?.onPageOpened(viewModel.albumId) }
    val uiState =
        if (loadedState.isLoading && loadedState.album == null && tappedAlbum != null) {
            loadedState.copy(album = tappedAlbum)
        } else {
            loadedState
        }
    val reveal =
        animateFloatAsState(
            targetValue = if (uiState.isLoading) 0f else 1f,
            animationSpec = tween(REVEAL_MILLIS),
            label = "albumReveal",
        )
    val isRevealing by remember { derivedStateOf { reveal.value < 1f } }
    val revealModifier =
        if (isRevealing) Modifier.graphicsLayer { alpha = reveal.value } else Modifier
    val currentTrackId by playerViewModel.currentTrackId.collectAsStateWithLifecycle()
    val isPlayerPlaying by remember {
        playerViewModel.playbackState.map { it.isPlaying }.distinctUntilChanged()
    }
        .collectAsStateWithLifecycle(false)
    val isOffline by playerViewModel.isOffline.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var addToPlaylistTrackIds by remember { mutableStateOf<List<UUID>>(emptyList()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var radioSeed by remember { mutableStateOf<RadioSeed?>(null) }
    val lazyListState = rememberLazyListState()
    val playFocus = remember { FocusRequester() }
    val topBarOpacity by rememberTopBarOpacity(lazyListState)
    val isLandscape = isLandscapeWindow()
    val isAdmin by adminViewModel.isAdmin.collectAsStateWithLifecycle()
    val deletableIds by adminViewModel.deletableIds.collectAsStateWithLifecycle()
    var adminRequest by remember { mutableStateOf<MusicAdminRequest?>(null) }
    val trackAdminActions =
        rememberTrackAdminActions(
            adminViewModel = adminViewModel,
            onEditMetadata = onEditMetadataClick,
            onEditImages = onEditImagesClick,
            onEditLyrics = onEditLyricsClick,
            onRequest = { adminRequest = it },
        )

    LaunchedEffect(isAdmin, viewModel.albumId) {
        if (isAdmin) adminViewModel.checkCanDelete(viewModel.albumId)
    }

    MusicAdminDialogs(
        request = adminRequest,
        onDismiss = { adminRequest = null },
        onMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
        onDeleted = { deleted ->
            when (deleted.kind) {
                MusicDeleteKind.TRACK ->
                    if (viewModel.removeTrack(deleted.itemId) == 0) onNavigateUp()
                else -> onNavigateUp()
            }
        },
        viewModel = adminViewModel,
    )

    if (uiState.isLoading && uiState.album == null) {
        DetailStateScreen(onHomeClick = onHomeClick, onBackClick = onBackClick) {
            FullScreenLoading()
        }
        return
    }

    if (uiState.album == null && uiState.tracks.isEmpty()) {
        DetailStateScreen(onHomeClick = onHomeClick, onBackClick = onBackClick) {
            if (uiState.loadFailed) {
                FullScreenError(
                    message = stringResource(R.string.error_load_content_generic),
                    actionText = stringResource(R.string.action_retry),
                    onActionClick = viewModel::refresh,
                )
            } else {
                FullScreenEmpty(
                    title = stringResource(R.string.error_no_content),
                    message = stringResource(R.string.empty_content_message),
                )
            }
        }
        return
    }

    val coverUrl =
        uiState.album?.images?.primary?.toString()
            ?: uiState.tracks.firstOrNull()?.images?.primary?.toString()

    val actionButtonsContent: @Composable () -> Unit = {
        DetailActionRow(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .then(revealModifier)
                    .then(if (uiState.isLoading) Modifier.unavailable() else Modifier),
            playbackEnabled = uiState.tracks.isNotEmpty(),
            isPlaying = isPlayerPlaying && uiState.tracks.any { it.id == currentTrackId },
            onPause = playerViewModel::pause,
            playFocusRequester = playFocus,
            status = {
                if (isDownloadAllowedByServer) DownloadStatusLine(uiState.albumDownloadInfo)
            },
            onShuffle = {
                startMusicService(context)
                playerViewModel.playQueue(uiState.tracks, 0, shuffle = true)
            },
            onPlay = {
                startMusicService(context)
                playerViewModel.playQueue(uiState.tracks, 0)
            },
            moreActions =
                uiState.album?.let { album ->
                    listOf(
                        DetailMenuAction(
                            label = stringResource(R.string.cd_music_instant_mix),
                            iconRes = R.drawable.ic_compass,
                            enabled = !isOffline,
                            onClick = {
                                startMusicService(context)
                                playerViewModel.playInstantMix(album.id)
                            },
                        ),
                        DetailMenuAction(
                            label = stringResource(R.string.cd_music_start_radio),
                            iconRes = R.drawable.ic_radio,
                            enabled = !isOffline,
                            onClick = {
                                uiState.tracks.firstOrNull()?.let { firstTrack ->
                                    radioSeed =
                                        RadioSeed(
                                            trackId = firstTrack.id,
                                            albumId = album.id,
                                            sourceTracks = uiState.tracks,
                                        )
                                }
                            },
                        ),
                    ) +
                        musicAdminMenuActions(
                            isAdmin = isAdmin && !isOffline,
                            canDelete = !isOffline && album.id in deletableIds,
                            deleteLabel = R.string.music_admin_delete_album,
                            onEditMetadata = { onEditMetadataClick(album.id.toString()) },
                            onEditImages = { onEditImagesClick(album.id.toString()) },
                            onRefresh = {
                                adminRequest = MusicAdminRequest.Refresh(album.id, album.name, true)
                            },
                            onDelete = {
                                adminRequest =
                                    MusicAdminRequest.Delete(
                                        album.id,
                                        album.name,
                                        MusicDeleteKind.ALBUM,
                                    )
                            },
                            onIdentify = { onIdentifyClick(album.id.toString()) },
                        )
                } ?: emptyList(),
        ) {
            if (!isOffline) {
                FavoriteToggleButton(
                    isFavorite = uiState.album?.favorite == true,
                    onClick = { viewModel.toggleFavorite() },
                    favoriteColor = Color.Red,
                    iconSize = 26.dp,
                )
            }
            if (isDownloadAllowedByServer) {
                var showDownloadQualityDialog by remember { mutableStateOf(false) }
                var pendingDownloadConfirm by remember { mutableStateOf<DownloadConfirm?>(null) }
                val defaultDownloadQuality by
                    viewModel.defaultMusicDownloadQuality.collectAsStateWithLifecycle()
                pendingDownloadConfirm?.let { confirm ->
                    DownloadConfirmDialog(
                        confirm = confirm,
                        onConfirm = {
                            pendingDownloadConfirm = null
                            viewModel.cancelAlbumDownload(
                                deleteCompleted = confirm.kind == DownloadConfirmKind.DELETE,
                            )
                        },
                        onDismiss = { pendingDownloadConfirm = null },
                    )
                }
                DownloadProgressIndicator(
                    downloadInfo = uiState.albumDownloadInfo,
                    onDownloadClick = { viewModel.downloadAlbum() },
                    onPauseClick = {},
                    onResumeClick = { viewModel.downloadAlbum() },
                    onCancelClick = { pendingDownloadConfirm = viewModel.albumDownloadConfirm() },
                    canDownload = canDownloadOnNetwork,
                    onDownloadLongClick = { showDownloadQualityDialog = true },
                    iconSize = 26.dp,
                )
                if (showDownloadQualityDialog) {
                    val downloadVolumes = rememberDownloadVolumes()
                    MusicDownloadQualityDialog(
                        initialBitrate = defaultDownloadQuality,
                        onConfirm = { quality, volumeId ->
                            viewModel.downloadAlbum(quality, volumeId)
                        },
                        onDismiss = { showDownloadQualityDialog = false },
                        volumes = downloadVolumes.volumes,
                        initialVolumeId = downloadVolumes.defaultSelection,
                    )
                }
            }
        }
    }

    val albumInfoContent: @Composable () -> Unit = {
        val album = uiState.album
        val overview = album?.overview.orEmpty()
        val externalUrls = album?.externalUrls?.takeIf { !isOffline || uiState.hasInternet }
        if (overview.isNotEmpty() || !externalUrls.isNullOrEmpty()) {
            Column(
                modifier = revealModifier.padding(horizontal = DetailGutter, vertical = 4.dp),
            ) {
                OverviewSection(overview = overview)
                ExternalLinksSection(externalUrls = externalUrls)
            }
        }
    }

    val relatedSectionsContent: @Composable () -> Unit = {
        Column {
            val artist = uiState.album?.artist ?: uiState.album?.artists?.firstOrNull()
            val artistId = uiState.album?.artistId

            if (uiState.musicVideos.isNotEmpty()) {
                Column(modifier = Modifier.padding(horizontal = DetailGutter)) {
                    Text(
                        text = stringResource(R.string.music_section_music_videos),
                        style = afinitySectionTitleStyle(),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier =
                            Modifier.padding(
                                top = CardDimensions.RowSectionGap,
                                bottom = CardDimensions.RowTitleGap,
                            ),
                    )
                    MusicVideoCardRow(
                        videos = uiState.musicVideos,
                        onVideoClick = { onMusicVideoClick(it.id.toString()) },
                    )
                }
            }

            if (artist != null) {
                AlbumRelatedSection(
                    title = stringResource(R.string.music_section_more_from_fmt, artist),
                    albums = uiState.moreFromArtist,
                    showArtist = false,
                    onViewAllClick = artistId?.let { { onMusicArtistClick(it.toString()) } },
                    onAlbumClick = { album -> onMusicAlbumClick(album.id.toString()) },
                    coverPlace = "album/${viewModel.albumId}/artist",
                )
            }

            AlbumRelatedSection(
                title = stringResource(R.string.music_section_more_like_this),
                albums = uiState.similarAlbums,
                onAlbumClick = { album -> onMusicAlbumClick(album.id.toString()) },
                coverPlace = "album/${viewModel.albumId}/similar",
            )
        }
    }

    val albumHeader: @Composable ColumnScope.() -> Unit = {
        DetailCoverImage(
            imageUrl = coverUrl,
            contentDescription = uiState.album?.name,
            blurHash = uiState.album?.images?.primaryImageBlurHash,
            modifier = Modifier.flyingCover(coverKey.takeIf { coverUrl != null }),
        )

        DetailCoverTitle(
            title =
                uiState.album?.name
                    ?: uiState.tracks.firstOrNull()?.album
                    ?: stringResource(R.string.music_fallback_album),
        )

        val artist = uiState.album?.artist ?: uiState.tracks.firstOrNull()?.artist
        val artistId = uiState.album?.artistId
        if (artist != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier =
                    Modifier.padding(top = 10.dp)
                        .then(
                            if (artistId != null)
                                Modifier.clickable(
                                    indication =
                                        tvFocusIndication(
                                            horizontalOutset = 8.dp,
                                            verticalOutset = 6.dp,
                                        ),
                                    interactionSource = remember { MutableInteractionSource() },
                                    enabled = !uiState.isLoading,
                                ) {
                                    onMusicArtistClick(artistId.toString())
                                }
                            else Modifier,
                        ),
            ) {
                ArtistPhotoCard(imageUrl = uiState.artistImageUrl, fallbackUrl = coverUrl)
                Column {
                    Text(
                        text = artist,
                        style =
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    val year = uiState.album?.productionYear
                    if (year != null) {
                        Text(
                            text = year.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (!isLandscape) actionButtonsContent()
    }

    val albumItems: LazyListScope.() -> Unit = items@{
        if (uiState.isLoading) {
            item(key = "loading") { AlbumTracksLoading() }
            return@items
        }

        if (isLandscape) {
            item(key = "actions") {
                Box(modifier = Modifier.padding(horizontal = DetailGutter)) {
                    actionButtonsContent()
                }
            }
        }

        item { albumInfoContent() }

        val discGroups = uiState.tracks.groupBy { it.discNumber ?: 1 }.toSortedMap()
        val isMultiDisc = discGroups.size > 1

        discGroups.forEach { (disc, tracks) ->
            if (isMultiDisc) {
                item(key = "disc_$disc") {
                    Text(
                        text = stringResource(R.string.music_disc_number_fmt, disc),
                        style =
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier =
                            revealModifier.padding(
                                start = DetailGutter,
                                top = 24.dp,
                                bottom = 8.dp,
                            ),
                    )
                }
            }

            itemsIndexed(tracks, key = { _, track -> track.id }) { _, track ->
                MusicTrackRow(
                    track = track,
                    modifier = revealModifier,
                    isPlaying = track.id == currentTrackId,
                    trackNumber = track.indexNumber,
                    isHot = track.id in uiState.hotTrackIds,
                    showAlbumArt = false,
                    onClick = {
                        val index = uiState.tracks.indexOf(track)
                        startMusicService(context)
                        playerViewModel.playQueue(uiState.tracks, index)
                    },
                    onInstantMix =
                        if (isOffline) null
                        else
                            ({
                                startMusicService(context)
                                playerViewModel.playInstantMix(track.id)
                            }),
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
                    onFavorite =
                        if (isOffline) null else ({ viewModel.toggleTrackFavorite(track.id) }),
                    onAddToPlaylist =
                        if (isOffline) null
                        else
                            ({
                                addToPlaylistTrackIds = listOf(track.id)
                                addToPlaylistViewModel.reset()
                                showAddToPlaylist = true
                            }),
                    onDownload =
                        if (isDownloadAllowedByServer) ({ viewModel.downloadTrack(track.id) })
                        else null,
                    onDownloadTo =
                        if (isDownloadAllowedByServer) {
                            { volumeId -> viewModel.downloadTrack(track.id, volumeId) }
                        } else null,
                    isDownloadEnabled = canDownloadOnNetwork,
                    onCancelDownload = { viewModel.cancelTrackDownload(track.id) },
                    downloadInfo = uiState.trackDownloadInfos[track.id],
                    adminActions = if (isOffline) null else trackAdminActions,
                )
            }
        }

        val popularitySource = uiState.popularitySource
        if (popularitySource != null && uiState.hotTrackIds.isNotEmpty()) {
            item(key = "popularity_attribution") {
                PopularityAttribution(
                    source = popularitySource,
                    artistName = uiState.album?.artist,
                    musicBrainzId = uiState.album?.artistMusicBrainzId,
                )
            }
        }

        item { relatedSectionsContent() }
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
        preferredFocus = { playFocus },
    ) {
        if (isLandscape) {
            LandscapeDetailLayout(
                backdropStyle = BackdropStyle.BlurredCover,
                backdrop = backdropChainOf(coverUrl),
                listState = lazyListState,
                arrangement = LandscapeDetailArrangement.Split,
                pane = albumHeader,
                items = albumItems,
            )
        } else {
            PortraitDetailLayout(
                hero = PortraitHero.Cover(backdropChainOf(coverUrl)),
                listState = lazyListState,
                header = albumHeader,
                items = albumItems,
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
}

private const val REVEAL_MILLIS = 260
private const val SPINNER_FADE_MILLIS = 200
private const val SPINNER_DELAY_MILLIS = 700

private fun Modifier.unavailable(): Modifier =
    pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
        .clearAndSetSemantics {}

@Composable
private fun AlbumTracksLoading() {
    val spinnerAlpha = remember { Animatable(0f) }
    LaunchedEffect(spinnerAlpha) {
        spinnerAlpha.animateTo(
            targetValue = 1f,
            animationSpec =
                tween(
                    durationMillis = SPINNER_FADE_MILLIS,
                    delayMillis = SPINNER_DELAY_MILLIS,
                ),
        )
    }
    FullScreenLoading(
        modifier = Modifier.padding(vertical = 48.dp).graphicsLayer { alpha = spinnerAlpha.value },
    )
}

@Composable
private fun ArtistPhotoCard(
    modifier: Modifier = Modifier,
    imageUrl: String?,
    fallbackUrl: String? = null,
) {
    var currentUrl by remember(imageUrl) { mutableStateOf(imageUrl) }

    Box(
        modifier = modifier.size(width = 44.dp, height = 44.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier.size(width = 28.dp, height = 36.dp)
                    .offset(x = 10.dp, y = (-2).dp)
                    .rotate(12f)
                    .background(
                        color = Color(0xFF757575),
                        shape = RoundedCornerShape(4.dp),
                    ),
        )

        Box(
            modifier =
                Modifier.size(width = 34.dp, height = 44.dp)
                    .border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .padding(2.dp)
                    .background(
                        color = Color(0xFFC4C4C4),
                        shape = RoundedCornerShape(6.dp),
                    )
                    .padding(2.dp)
                    .clip(RoundedCornerShape(4.dp)),
        ) {
            AsyncImage(
                imageUrl = currentUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                targetWidth = 34.dp,
                targetHeight = 44.dp,
                onError = { if (currentUrl != fallbackUrl) currentUrl = fallbackUrl },
            )
        }
    }
}
