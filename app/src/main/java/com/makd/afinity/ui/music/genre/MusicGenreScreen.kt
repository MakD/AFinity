package com.makd.afinity.ui.music.genre

import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.music.RadioSeed
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.CardRow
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
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.components.backdropChainOf
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.music.components.MusicAdminDialogs
import com.makd.afinity.ui.music.components.MusicAdminRequest
import com.makd.afinity.ui.music.components.MusicAdminViewModel
import com.makd.afinity.ui.music.components.MusicAlbumCard
import com.makd.afinity.ui.music.components.MusicArtistCard
import com.makd.afinity.ui.music.components.MusicTrackRow
import com.makd.afinity.ui.music.components.RadioModeBottomSheet
import com.makd.afinity.ui.music.components.musicAdminMenuActions
import com.makd.afinity.ui.music.components.rememberTrackAdminActions
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.rememberTopBarOpacity

@Composable
fun MusicGenreScreen(
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (String) -> Unit,
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    onEditMetadataClick: (String) -> Unit,
    onEditImagesClick: (String) -> Unit,
    onEditLyricsClick: (String) -> Unit,
    viewModel: MusicGenreViewModel = hiltViewModel(),
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
    adminViewModel: MusicAdminViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentTrackId by playerViewModel.currentTrackId.collectAsStateWithLifecycle()
    val isOffline by playerViewModel.isOffline.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val isLandscape = isLandscapeWindow()
    val relatedCardWidth = CardDimensions.posterCardWidth
    val artistRowHeight =
        CardDimensions.rowHeight(
            relatedCardWidth * 0.86f,
            CardDimensions.ASPECT_RATIO_SQUARE,
            titleHeight = CardDimensions.titleLine,
            metadataHeight = 0.dp,
        )
    val albumRowHeight =
        CardDimensions.rowHeight(relatedCardWidth, CardDimensions.ASPECT_RATIO_SQUARE)
    val listState = rememberLazyListState()
    val topBarOpacity by rememberTopBarOpacity(listState)
    var showAllTracks by remember { mutableStateOf(false) }
    var radioSeed by remember { mutableStateOf<RadioSeed?>(null) }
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
        onMessage = { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() },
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
                        isAdmin = isAdmin,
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
                IconButton(
                    enabled = !isOffline,
                    onClick = {
                        startMusicService(context)
                        playerViewModel.playInstantMix(genreId) {
                            Toast.makeText(
                                    context,
                                    resources.getString(R.string.music_genre_mix_empty),
                                    Toast.LENGTH_SHORT,
                                )
                                .show()
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_compass),
                        contentDescription = stringResource(R.string.cd_music_instant_mix),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp),
                    )
                }
                val firstTrack = uiState.tracks.firstOrNull()
                if (firstTrack != null) {
                    IconButton(
                        enabled = !isOffline,
                        onClick = {
                            radioSeed =
                                RadioSeed(
                                    trackId = firstTrack.id,
                                    albumId = firstTrack.albumId,
                                    sourceTracks = uiState.tracks,
                                )
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_radio),
                            contentDescription = stringResource(R.string.cd_music_start_radio),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp),
                        )
                    }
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
                    Text(
                        text = stringResource(R.string.music_tab_artists),
                        style = afinitySectionTitleStyle(),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 24.dp, bottom = 12.dp),
                    )
                    CardRow(modifier = Modifier.fillMaxWidth().height(artistRowHeight)) {
                        items(uiState.artists, key = { it.id }) { artist ->
                            MusicArtistCard(
                                name = artist.name,
                                imageUrl = artist.images.primary?.toString(),
                                blurHash = artist.images.primaryImageBlurHash,
                                size = relatedCardWidth,
                                onClick = { onMusicArtistClick(artist.id.toString()) },
                            )
                        }
                    }
                }
            }
        }

        if (uiState.albums.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = DetailGutter)) {
                    Text(
                        text = stringResource(R.string.music_section_albums),
                        style = afinitySectionTitleStyle(),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 32.dp, bottom = 16.dp),
                    )
                    CardRow(modifier = Modifier.fillMaxWidth().height(albumRowHeight)) {
                        items(uiState.albums, key = { it.id }) { album ->
                            Box(modifier = Modifier.width(relatedCardWidth)) {
                                MusicAlbumCard(
                                    album = album,
                                    onClick = { onMusicAlbumClick(album.id.toString()) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.recentlyAdded.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = DetailGutter)) {
                    Text(
                        text = stringResource(R.string.music_section_recently_added),
                        style = afinitySectionTitleStyle(),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 32.dp, bottom = 16.dp),
                    )
                    CardRow(modifier = Modifier.fillMaxWidth().height(albumRowHeight)) {
                        items(uiState.recentlyAdded, key = { it.id }) { album ->
                            Box(modifier = Modifier.width(relatedCardWidth)) {
                                MusicAlbumCard(
                                    album = album,
                                    onClick = { onMusicAlbumClick(album.id.toString()) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.tracks.isNotEmpty()) {
            val fixedTracks = uiState.tracks.take(5)
            val extraTracks = uiState.tracks.drop(5)
            val hasMore = extraTracks.isNotEmpty()

            item(key = "popular_header") {
                Text(
                    text = stringResource(R.string.music_section_popular),
                    style = afinitySectionTitleStyle(),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = DetailGutter, top = 24.dp, bottom = 12.dp),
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
                        onDownload =
                            if (isDownloadAllowedByServer) ({ viewModel.downloadTrack(track.id) })
                            else null,
                        onDownloadTo =
                            if (isDownloadAllowedByServer) {
                                { volumeId -> viewModel.downloadTrack(track.id, volumeId) }
                            } else null,
                        onCancelDownload = { viewModel.cancelTrackDownload(track.id) },
                        isDownloadEnabled = canDownloadOnNetwork,
                        downloadInfo = uiState.trackDownloadInfos[track.id],
                        adminActions = trackAdminActions,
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
                            onDownload =
                                if (isDownloadAllowedByServer)
                                    ({ viewModel.downloadTrack(track.id) })
                                else null,
                            onDownloadTo =
                                if (isDownloadAllowedByServer) {
                                    { volumeId -> viewModel.downloadTrack(track.id, volumeId) }
                                } else null,
                            onCancelDownload = { viewModel.cancelTrackDownload(track.id) },
                            isDownloadEnabled = canDownloadOnNetwork,
                            downloadInfo = uiState.trackDownloadInfos[track.id],
                            adminActions = trackAdminActions,
                        )
                    }
                }
            }

            if (hasMore) {
                item(key = "see_more") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        OutlinedButton(
                            onClick = { showAllTracks = !showAllTracks },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 10.dp),
                        ) {
                            Crossfade(targetState = showAllTracks, label = "see_more_label") {
                                expanded ->
                                Text(
                                    text =
                                        stringResource(
                                            if (expanded) R.string.action_see_less
                                            else R.string.action_see_more,
                                        ),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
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
