package com.makd.afinity.ui.music.genre

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.ui.components.AFinitySnackbarHost
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.DetailActionIcon
import com.makd.afinity.ui.components.DetailActionRow
import com.makd.afinity.ui.components.DetailCoverSize
import com.makd.afinity.ui.components.DetailCoverTitle
import com.makd.afinity.ui.components.DetailGutter
import com.makd.afinity.ui.components.DetailStateScreen
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.PortraitDetailLayout
import com.makd.afinity.ui.components.PortraitHero
import com.makd.afinity.ui.components.SeeMoreButton
import com.makd.afinity.ui.components.backdropChainOf
import com.makd.afinity.ui.components.detailListBottomPadding
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.home.components.HomeSectionHeader
import com.makd.afinity.ui.music.album.AlbumRelatedSection
import com.makd.afinity.ui.music.components.AddToPlaylistViewModel
import com.makd.afinity.ui.music.components.MusicAdminDialogs
import com.makd.afinity.ui.music.components.MusicAdminRequest
import com.makd.afinity.ui.music.components.MusicAdminViewModel
import com.makd.afinity.ui.music.components.MusicArtistCard
import com.makd.afinity.ui.music.components.MusicTrackRow
import com.makd.afinity.ui.music.components.TrackSheetsHost
import com.makd.afinity.ui.music.components.musicAdminMenuActions
import com.makd.afinity.ui.music.components.musicArtistRowHeight
import com.makd.afinity.ui.music.components.rememberTrackActions
import com.makd.afinity.ui.music.components.rememberTrackAdminActions
import com.makd.afinity.ui.music.components.rememberTrackSheets
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import kotlinx.coroutines.launch

@Composable
fun MusicGenreScreen(
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (AfinityArtist) -> Unit,
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    onEditMetadataClick: (String) -> Unit,
    onEditImagesClick: (String) -> Unit,
    onEditLyricsClick: (String) -> Unit,
    viewModel: MusicGenreViewModel,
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
    val mixEmptyMessage = stringResource(R.string.music_genre_mix_empty)
    val isLandscape = isLandscapeWindow()
    val relatedCardWidth = CardDimensions.posterCardWidth
    val artistRowHeight = musicArtistRowHeight(relatedCardWidth)
    val listState = rememberLazyListState()
    val playFocus = remember { FocusRequester() }
    val topBarOpacity by rememberTopBarOpacity(listState)
    var showAllTracks by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val trackSheets = rememberTrackSheets(addToPlaylistViewModel)
    val trackActions =
        rememberTrackActions(
            sheets = trackSheets,
            playerViewModel = playerViewModel,
            isOffline = isOffline,
            isDownloadAllowed = isDownloadAllowedByServer,
            isDownloadEnabled = canDownloadOnNetwork,
            radioSource = { uiState.tracks },
            onFavorite = { track -> viewModel.toggleTrackFavorite(track.id) },
            onDownload = { track, volumeId -> viewModel.downloadTrack(track.id, volumeId) },
            onCancelDownload = { track -> viewModel.cancelTrackDownload(track.id) },
        )
    val isAdmin by adminViewModel.isAdmin.collectAsStateWithLifecycle()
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
        onDeleted = { deleted -> viewModel.removeTrack(deleted.itemId) },
        viewModel = adminViewModel,
    )

    if (uiState.isLoading) {
        DetailStateScreen(onHomeClick = onHomeClick, onBackClick = onBackClick) {
            FullScreenLoading()
        }
        return
    }

    if (
        uiState.albums.isEmpty() &&
            uiState.artists.isEmpty() &&
            uiState.tracks.isEmpty() &&
            uiState.recentlyAdded.isEmpty()
    ) {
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

    val actionRow: @Composable () -> Unit = {
        DetailActionRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            playbackEnabled = uiState.tracks.isNotEmpty(),
            playFocusRequester = playFocus,
            onShuffle = {
                startMusicService(context)
                playerViewModel.playQueue(uiState.tracks, 0, shuffle = true)
            },
            onPlay = {
                startMusicService(context)
                playerViewModel.playQueue(uiState.tracks, 0)
            },
            moreActions =
                viewModel.genreId?.let { id ->
                    musicAdminMenuActions(
                        isAdmin = isAdmin && !isOffline,
                        canDelete = false,
                        deleteLabel = null,
                        onEditMetadata = { onEditMetadataClick(id.toString()) },
                        onEditImages = { onEditImagesClick(id.toString()) },
                        onRefresh = {
                            adminRequest = MusicAdminRequest.Refresh(id, viewModel.genreName, false)
                        },
                        onDelete = {},
                    )
                } ?: emptyList(),
        ) {
            val genreId = viewModel.genreId
            if (genreId != null) {
                DetailActionIcon(
                    iconRes = R.drawable.ic_compass,
                    contentDescription = stringResource(R.string.cd_music_instant_mix),
                    enabled = !isOffline,
                    onClick = {
                        startMusicService(context)
                        playerViewModel.playInstantMix(genreId) {
                            scope.launch { snackbarHostState.showSnackbar(mixEmptyMessage) }
                        }
                    },
                )
                val firstTrack = uiState.tracks.firstOrNull()
                if (firstTrack != null) {
                    DetailActionIcon(
                        iconRes = R.drawable.ic_radio,
                        contentDescription = stringResource(R.string.cd_music_start_radio),
                        enabled = !isOffline,
                        onClick = { trackSheets.openRadio(firstTrack, uiState.tracks) },
                    )
                }
            }
        }
    }

    val genreHeader: @Composable ColumnScope.() -> Unit = {
        GenreHeroImage(
            imageUrl = viewModel.genreImageUrl,
            contentDescription = viewModel.genreName,
            size = DetailCoverSize,
        )

        DetailCoverTitle(title = viewModel.genreName)

        if (!isLandscape) actionRow()
    }

    val genreItems: LazyListScope.() -> Unit = {
        if (isLandscape) {
            item(key = "actions") {
                Box(modifier = Modifier.padding(horizontal = DetailGutter)) { actionRow() }
            }
        }

        if (uiState.artists.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = DetailGutter)) {
                    HomeSectionHeader(
                        title = stringResource(R.string.music_tab_artists),
                        modifier = Modifier.padding(top = CardDimensions.RowSectionGap),
                    )
                    CardRow(modifier = Modifier.fillMaxWidth().height(artistRowHeight)) {
                        items(uiState.artists, key = { it.id }) { artist ->
                            MusicArtistCard(
                                name = artist.name,
                                imageUrl = artist.images.primary?.toString(),
                                blurHash = artist.images.primaryImageBlurHash,
                                size = relatedCardWidth,
                                onClick = { onMusicArtistClick(artist) },
                            )
                        }
                    }
                }
            }
        }

        if (uiState.albums.isNotEmpty()) {
            item {
                AlbumRelatedSection(
                    title = stringResource(R.string.music_section_albums),
                    albums = uiState.albums,
                    onAlbumClick = { onMusicAlbumClick(it.id.toString()) },
                    coverPlace = "genre/albums",
                )
            }
        }

        if (uiState.recentlyAdded.isNotEmpty()) {
            item {
                AlbumRelatedSection(
                    title = stringResource(R.string.music_section_recently_added),
                    albums = uiState.recentlyAdded,
                    onAlbumClick = { onMusicAlbumClick(it.id.toString()) },
                    coverPlace = "genre/recently_added",
                )
            }
        }

        if (uiState.tracks.isNotEmpty()) {
            val fixedTracks = uiState.tracks.take(5)
            val extraTracks = uiState.tracks.drop(5)
            val hasMore = extraTracks.isNotEmpty()

            item(key = "popular_header") {
                HomeSectionHeader(
                    title = stringResource(R.string.music_section_popular),
                    modifier = Modifier.padding(top = CardDimensions.RowSectionGap),
                    startPadding = DetailGutter,
                )
            }

            itemsIndexed(fixedTracks, key = { _, track -> "fixed_${track.id}" }) { index, track ->
                val isLastFixedTrack = index == fixedTracks.lastIndex
                val rowModifier =
                    if (isLastFixedTrack && hasMore && !showAllTracks) {
                        Modifier.graphicsLayer { alpha = 0.99f }
                            .drawWithCache {
                                val gradient =
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Black, Color.Transparent),
                                        startY = size.height * 0.2f,
                                        endY = size.height,
                                    )
                                onDrawWithContent {
                                    drawContent()
                                    drawRect(gradient, blendMode = BlendMode.DstIn)
                                }
                            }
                    } else Modifier

                Box(modifier = Modifier.animateItem().then(rowModifier)) {
                    MusicTrackRow(
                        track = track,
                        isPlaying = track.id == currentTrackId,
                        trackNumber = index + 1,
                        showAlbumArt = true,
                        onClick = {
                            startMusicService(context)
                            playerViewModel.playQueue(uiState.tracks, index)
                        },
                        actions = trackActions,
                        downloadInfo = uiState.trackDownloadInfos[track.id],
                        adminActions = if (isOffline) null else trackAdminActions,
                    )
                }
            }

            if (showAllTracks) {
                itemsIndexed(extraTracks, key = { _, track -> "extra_${track.id}" }) { i, track ->
                    Box(modifier = Modifier.animateItem()) {
                        MusicTrackRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            trackNumber = fixedTracks.size + i + 1,
                            showAlbumArt = true,
                            onClick = {
                                startMusicService(context)
                                playerViewModel.playQueue(uiState.tracks, fixedTracks.size + i)
                            },
                            actions = trackActions,
                            downloadInfo = uiState.trackDownloadInfos[track.id],
                            adminActions = if (isOffline) null else trackAdminActions,
                        )
                    }
                }
            }

            if (hasMore) {
                item(key = "see_more") {
                    SeeMoreButton(
                        expanded = showAllTracks,
                        onToggle = { showAllTracks = !showAllTracks },
                    )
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
        preferredFocus = { playFocus },
    ) {
        if (isLandscape) {
            LandscapeDetailLayout(
                backdropStyle = BackdropStyle.BlurredCover,
                backdrop = backdropChainOf(viewModel.genreImageUrl),
                listState = listState,
                arrangement = LandscapeDetailArrangement.Split,
                pane = genreHeader,
                items = genreItems,
            )
        } else {
            PortraitDetailLayout(
                hero = PortraitHero.Cover(backdropChainOf(viewModel.genreImageUrl)),
                listState = listState,
                header = genreHeader,
                items = genreItems,
            )
        }

        AFinitySnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier.align(Alignment.BottomCenter).padding(bottom = detailListBottomPadding()),
        )
    }

    TrackSheetsHost(
        sheets = trackSheets,
        playerViewModel = playerViewModel,
        onMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
    )
}

@Composable
private fun GenreHeroImage(
    imageUrl: String?,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    if (imageUrl != null) {
        AsyncImage(
            imageUrl = imageUrl,
            contentDescription = contentDescription,
            blurHash = null,
            targetWidth = size,
            targetHeight = size,
            modifier =
                modifier
                    .size(size)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(12.dp),
                        spotColor = Color.Black,
                    )
                    .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            modifier =
                modifier
                    .size(size)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(12.dp),
                        spotColor = Color.Black,
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_music),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(size * 0.4f),
            )
        }
    }
}
