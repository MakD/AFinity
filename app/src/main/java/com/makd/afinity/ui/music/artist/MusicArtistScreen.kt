package com.makd.afinity.ui.music.artist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.music.RadioSeed
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.DetailActionRow
import com.makd.afinity.ui.components.DetailContentLoading
import com.makd.afinity.ui.components.DetailGutter
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.DetailStateScreen
import com.makd.afinity.ui.components.FavoriteToggleButton
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.ImageHeroKind
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.LocalDetailReveal
import com.makd.afinity.ui.components.MusicVideoCardRow
import com.makd.afinity.ui.components.PortraitDetailLayout
import com.makd.afinity.ui.components.PortraitHero
import com.makd.afinity.ui.components.SeeMoreButton
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.components.backdropChainOf
import com.makd.afinity.ui.components.detailListBottomPadding
import com.makd.afinity.ui.components.detailReveal
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.rememberDetailReveal
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.item.components.shared.ExternalLinksSection
import com.makd.afinity.ui.item.components.shared.OverviewSection
import com.makd.afinity.ui.music.components.AddToPlaylistDialog
import com.makd.afinity.ui.music.components.AddToPlaylistResult
import com.makd.afinity.ui.music.components.AddToPlaylistViewModel
import com.makd.afinity.ui.music.components.MusicAdminDialogs
import com.makd.afinity.ui.music.components.MusicAdminRequest
import com.makd.afinity.ui.music.components.MusicAdminViewModel
import com.makd.afinity.ui.music.components.MusicAlbumCard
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
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun MusicArtistScreen(
    onMusicAlbumClick: (String) -> Unit,
    onMusicVideoClick: (String) -> Unit,
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    onEditMetadataClick: (String) -> Unit,
    onEditImagesClick: (String) -> Unit,
    onEditLyricsClick: (String) -> Unit,
    onNavigateUp: () -> Unit,
    viewModel: MusicArtistViewModel,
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
    var addToPlaylistTrackIds by remember { mutableStateOf<List<UUID>>(emptyList()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var radioSeed by remember { mutableStateOf<RadioSeed?>(null) }
    var showAllTracks by remember { mutableStateOf(false) }
    val isLandscape = isLandscapeWindow()
    val relatedCardWidth = CardDimensions.posterCardWidth
    val albumRowHeight =
        CardDimensions.rowHeight(relatedCardWidth, CardDimensions.ASPECT_RATIO_SQUARE)
    val portraitListState = rememberLazyListState()
    val landscapeListState = rememberLazyListState()
    val lazyListState = if (isLandscape) landscapeListState else portraitListState
    val playFocus = remember { FocusRequester() }
    val topBarOpacity by rememberTopBarOpacity(lazyListState)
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

    LaunchedEffect(isAdmin, viewModel.artistId) {
        if (isAdmin) adminViewModel.checkCanDelete(viewModel.artistId)
    }

    MusicAdminDialogs(
        request = adminRequest,
        onDismiss = { adminRequest = null },
        onMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
        onDeleted = { deleted ->
            when (deleted.kind) {
                MusicDeleteKind.TRACK -> viewModel.removeTrack(deleted.itemId)
                else -> onNavigateUp()
            }
        },
        viewModel = adminViewModel,
    )

    val shownArtist = uiState.artist ?: uiState.preview
    val reveal = rememberDetailReveal(isLoaded = !uiState.isLoading)
    val revealModifier = Modifier.detailReveal(reveal)

    if (uiState.isLoading && shownArtist == null) {
        DetailStateScreen(onHomeClick = onHomeClick, onBackClick = onBackClick) {
            FullScreenLoading()
        }
        return
    }

    if (
        !uiState.isLoading &&
            uiState.artist == null &&
            uiState.topTracks.isEmpty() &&
            uiState.albums.isEmpty()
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

    val artistActionRow: @Composable () -> Unit = {
        DetailActionRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            playbackEnabled = uiState.topTracks.isNotEmpty(),
            playFocusRequester = playFocus,
            onShuffle = {
                startMusicService(context)
                scope.launch { playerViewModel.playQueue(viewModel.allTracks(), 0, shuffle = true) }
            },
            onPlay = {
                startMusicService(context)
                scope.launch { playerViewModel.playQueue(viewModel.allTracks(), 0) }
            },
            moreActions =
                uiState.artist?.let { artist ->
                    listOf(
                        DetailMenuAction(
                            label = stringResource(R.string.cd_music_instant_mix),
                            iconRes = R.drawable.ic_compass,
                            enabled = !isOffline,
                            onClick = {
                                startMusicService(context)
                                playerViewModel.playInstantMix(artist.id)
                            },
                        ),
                        DetailMenuAction(
                            label = stringResource(R.string.cd_music_start_radio),
                            iconRes = R.drawable.ic_radio,
                            enabled = !isOffline && uiState.topTracks.isNotEmpty(),
                            onClick = {
                                uiState.topTracks.firstOrNull()?.let { firstTrack ->
                                    radioSeed =
                                        RadioSeed(
                                            trackId = firstTrack.id,
                                            albumId = firstTrack.albumId,
                                            sourceTracks = uiState.topTracks,
                                        )
                                }
                            },
                        ),
                    ) +
                        musicAdminMenuActions(
                            isAdmin = isAdmin && !isOffline,
                            canDelete = !isOffline && artist.id in deletableIds,
                            deleteLabel = R.string.music_admin_delete_artist,
                            onEditMetadata = { onEditMetadataClick(artist.id.toString()) },
                            onEditImages = { onEditImagesClick(artist.id.toString()) },
                            onRefresh = {
                                adminRequest =
                                    MusicAdminRequest.Refresh(artist.id, artist.name, true)
                            },
                            onDelete = {
                                adminRequest =
                                    MusicAdminRequest.Delete(
                                        artist.id,
                                        artist.name,
                                        MusicDeleteKind.ARTIST,
                                    )
                            },
                        )
                } ?: emptyList(),
        ) {
            if (!isOffline) {
                FavoriteToggleButton(
                    isFavorite = uiState.artist?.favorite == true,
                    onClick = { viewModel.toggleFavorite() },
                    favoriteColor = Color.Red,
                    iconSize = 26.dp,
                )
            }
        }
    }

    val artistTitle: @Composable ColumnScope.() -> Unit = {
        val logoUrl = shownArtist?.images?.logo?.toString()
        if (logoUrl != null) {
            val logoWidth = minOf(400.dp, windowWidthDp() * 0.8f)
            AsyncImage(
                imageUrl = logoUrl,
                contentDescription = shownArtist.name,
                blurHash = null,
                modifier =
                    Modifier.fillMaxWidth(0.8f)
                        .widthIn(max = 400.dp)
                        .height(120.dp)
                        .align(Alignment.CenterHorizontally),
                contentScale = ContentScale.Fit,
                alignment = Alignment.Center,
                targetWidth = logoWidth,
                targetHeight = 120.dp,
            )
        } else {
            Text(
                text = shownArtist?.name ?: "",
                style =
                    MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                    ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    val artistDetails: @Composable ColumnScope.() -> Unit = {
        if (!isLandscape) artistActionRow()

        val overview = uiState.artist?.overview
        if (!overview.isNullOrBlank()) {
            OverviewSection(overview = overview)
        }

        val externalUrls = uiState.artist?.externalUrls
        if (!externalUrls.isNullOrEmpty()) {
            ExternalLinksSection(externalUrls = externalUrls)
        }

        val genres = uiState.artist?.genres.orEmpty()
        if (genres.isNotEmpty()) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.genres_prefix,
                        genres.size,
                        genres.joinToString(", "),
                    ),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val artistItems: LazyListScope.() -> Unit = items@{
        if (uiState.isLoading) {
            if (isLandscape) item(key = "loading") { DetailContentLoading() }
            return@items
        }

        if (isLandscape) {
            item(key = "actions") {
                Box(modifier = Modifier.padding(horizontal = DetailGutter).then(revealModifier)) {
                    artistActionRow()
                }
            }
        }

        if (uiState.topTracks.isNotEmpty()) {
            val fixedTracks = uiState.topTracks.take(5)
            val extraTracks = uiState.topTracks.drop(5)
            val hasMore = extraTracks.isNotEmpty()

            item(key = "popular_header") {
                Text(
                    text = stringResource(R.string.music_section_popular),
                    style = afinitySectionTitleStyle(),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier =
                        Modifier.padding(
                                start = DetailGutter,
                                top = CardDimensions.RowSectionGap,
                                bottom = CardDimensions.RowTitleGap,
                            )
                            .then(revealModifier),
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

                Box(modifier = Modifier.animateItem().then(revealModifier).then(rowModifier)) {
                    MusicTrackRow(
                        track = track,
                        isPlaying = track.id == currentTrackId,
                        isHot = track.id in uiState.hotTrackIds,
                        showAlbumArt = true,
                        onClick = {
                            startMusicService(context)
                            playerViewModel.playQueue(uiState.topTracks, index)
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
                                            sourceTracks = uiState.topTracks,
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

            if (hasMore) {
                item(key = "extra_tracks") {
                    AnimatedVisibility(
                        visible = showAllTracks,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        Column {
                            extraTracks.forEachIndexed { i, track ->
                                MusicTrackRow(
                                    track = track,
                                    isPlaying = track.id == currentTrackId,
                                    isHot = track.id in uiState.hotTrackIds,
                                    showAlbumArt = true,
                                    onClick = {
                                        startMusicService(context)
                                        playerViewModel.playQueue(
                                            uiState.topTracks,
                                            fixedTracks.size + i,
                                        )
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
                                                        sourceTracks = uiState.topTracks,
                                                    )
                                            }),
                                    onAddNext = { playerViewModel.addNext(listOf(track)) },
                                    onAddLast = { playerViewModel.addLast(listOf(track)) },
                                    onFavorite =
                                        if (isOffline) null
                                        else ({ viewModel.toggleTrackFavorite(track.id) }),
                                    onAddToPlaylist =
                                        if (isOffline) null
                                        else
                                            ({
                                                addToPlaylistTrackIds = listOf(track.id)
                                                addToPlaylistViewModel.reset()
                                                showAddToPlaylist = true
                                            }),
                                    onDownload =
                                        if (isDownloadAllowedByServer)
                                            ({ viewModel.downloadTrack(track.id) })
                                        else null,
                                    onDownloadTo =
                                        if (isDownloadAllowedByServer) {
                                            { volumeId ->
                                                viewModel.downloadTrack(track.id, volumeId)
                                            }
                                        } else null,
                                    isDownloadEnabled = canDownloadOnNetwork,
                                    onCancelDownload = { viewModel.cancelTrackDownload(track.id) },
                                    downloadInfo = uiState.trackDownloadInfos[track.id],
                                    adminActions = if (isOffline) null else trackAdminActions,
                                )
                            }
                        }
                    }
                }

                item(key = "see_more") {
                    SeeMoreButton(
                        expanded = showAllTracks,
                        onToggle = { showAllTracks = !showAllTracks },
                        modifier = revealModifier,
                    )
                }
            }

            val popularitySource = uiState.popularitySource
            if (
                popularitySource != null &&
                    (uiState.isPopularRanked || uiState.hotTrackIds.isNotEmpty())
            ) {
                item(key = "popularity_attribution") {
                    PopularityAttribution(
                        source = popularitySource,
                        artistName = uiState.artist?.name,
                        musicBrainzId = uiState.artist?.musicBrainzId,
                        modifier = revealModifier,
                    )
                }
            }
        }

        if (uiState.albums.isNotEmpty()) {
            item(key = "albums_section") {
                Column(modifier = revealModifier.padding(horizontal = DetailGutter)) {
                    Text(
                        text = stringResource(R.string.music_section_albums),
                        style = afinitySectionTitleStyle(),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier =
                            Modifier.padding(
                                top = CardDimensions.RowSectionGap,
                                bottom = CardDimensions.RowTitleGap,
                            ),
                    )
                    CardRow(modifier = Modifier.fillMaxWidth().height(albumRowHeight)) {
                        items(uiState.albums, key = { it.id }) { album ->
                            Box(modifier = Modifier.width(relatedCardWidth)) {
                                MusicAlbumCard(
                                    album = album,
                                    onClick = { onMusicAlbumClick(album.id.toString()) },
                                    coverPlace = "artist/${viewModel.artistId}/albums",
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.appearsOn.isNotEmpty()) {
            item(key = "appears_on_section") {
                Column(modifier = revealModifier.padding(horizontal = DetailGutter)) {
                    Text(
                        text = stringResource(R.string.music_section_appears_on),
                        style = afinitySectionTitleStyle(),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier =
                            Modifier.padding(
                                top = CardDimensions.RowSectionGap,
                                bottom = CardDimensions.RowTitleGap,
                            ),
                    )
                    CardRow(modifier = Modifier.fillMaxWidth().height(albumRowHeight)) {
                        items(uiState.appearsOn, key = { it.id }) { album ->
                            Box(modifier = Modifier.width(relatedCardWidth)) {
                                MusicAlbumCard(
                                    album = album,
                                    onClick = { onMusicAlbumClick(album.id.toString()) },
                                    coverPlace = "artist/${viewModel.artistId}/appears_on",
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.musicVideos.isNotEmpty()) {
            item(key = "music_videos_section") {
                Column(modifier = revealModifier.padding(horizontal = DetailGutter)) {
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
                backdrop =
                    backdropChainOf(
                        (shownArtist?.images?.backdrop ?: shownArtist?.images?.primary)?.toString(),
                    ),
                listState = lazyListState,
                arrangement = LandscapeDetailArrangement.Split,
                pane = {
                    AsyncImage(
                        imageUrl = shownArtist?.images?.primary?.toString(),
                        contentDescription = shownArtist?.name,
                        blurHash = shownArtist?.images?.primaryImageBlurHash,
                        targetWidth = 180.dp,
                        targetHeight = 180.dp,
                        modifier = Modifier.size(180.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(R.drawable.ic_person_placeholder),
                        error = painterResource(R.drawable.ic_person_placeholder),
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        artistTitle()
                        if (!uiState.isLoading) {
                            Column(
                                modifier = Modifier.fillMaxWidth().then(revealModifier),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                content = artistDetails,
                            )
                        }
                    }
                },
                items = artistItems,
            )
        } else {
            CompositionLocalProvider(LocalDetailReveal provides reveal) {
                PortraitDetailLayout(
                    hero =
                        PortraitHero.Image(
                            kind = ImageHeroKind.Photo,
                            backdrop =
                                listOfNotNull(
                                    shownArtist?.images?.backdrop?.let {
                                        it.toString() to shownArtist.images.backdropImageBlurHash
                                    },
                                    shownArtist?.images?.primary?.let {
                                        it.toString() to shownArtist.images.primaryImageBlurHash
                                    },
                                ),
                            contentDescription = shownArtist?.name,
                        ),
                    listState = portraitListState,
                    isLoaded = !uiState.isLoading,
                    title = artistTitle,
                    header = artistDetails,
                    items = artistItems,
                )
            }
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
