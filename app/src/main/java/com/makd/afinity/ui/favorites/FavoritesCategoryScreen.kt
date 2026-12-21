@file:UnstableApi

package com.makd.afinity.ui.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.MasonryItemGrid
import com.makd.afinity.ui.components.MediaCategoryGrid
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.music.components.MusicAlbumCard
import com.makd.afinity.ui.music.components.MusicArtistCard
import com.makd.afinity.ui.music.components.MusicPlaylistCard
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.scaledLandscapeWidth
import com.makd.afinity.ui.theme.CardDimensions.scaledPortraitWidth

enum class FavoritesCategory {
    BOXSETS,
    MOVIES,
    SHOWS,
    SEASONS,
    EPISODES,
    BOOKS,
    AUDIOBOOKS,
    VIDEOS,
    PHOTOS,
    CHANNELS,
    PEOPLE,
    ALBUMS,
    ARTISTS,
    TRACKS,
    PLAYLISTS,
}

@Composable
fun FavoritesCategoryScreen(
    onBackClick: () -> Unit,
    category: FavoritesCategory,
    mainUiState: MainUiState,
    onItemClick: (AfinityItem) -> Unit,
    onPersonClick: (String) -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onSeriesClick: (String) -> Unit,
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (String) -> Unit,
    onMusicPlaylistClick: (String) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    viewModel: FavoritesViewModel = hiltViewModel(),
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentTrackId by playerViewModel.currentTrackId.collectAsStateWithLifecycle()
    val selectedEpisode by viewModel.selectedEpisode.collectAsStateWithLifecycle()
    val selectedEpisodeWatchlistStatus by
        viewModel.selectedEpisodeWatchlistStatus.collectAsStateWithLifecycle()
    val selectedEpisodeDownloadInfo by
        viewModel.selectedEpisodeDownloadInfo.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()

    val playerClearance = playerClearance()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onScreenResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) { viewModel.loadFavorites() }

    val contentPadding =
        PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + playerClearance)

    val isEmpty =
        when (category) {
            FavoritesCategory.BOXSETS -> uiState.boxSets.isEmpty()
            FavoritesCategory.MOVIES -> uiState.movies.isEmpty()
            FavoritesCategory.SHOWS -> uiState.shows.isEmpty()
            FavoritesCategory.SEASONS -> uiState.seasons.isEmpty()
            FavoritesCategory.EPISODES -> uiState.episodes.isEmpty()
            FavoritesCategory.BOOKS -> uiState.books.isEmpty()
            FavoritesCategory.AUDIOBOOKS -> uiState.audiobooks.isEmpty()
            FavoritesCategory.VIDEOS -> uiState.videos.isEmpty()
            FavoritesCategory.PHOTOS -> uiState.photos.isEmpty()
            FavoritesCategory.CHANNELS -> uiState.channels.isEmpty()
            FavoritesCategory.PEOPLE -> uiState.people.isEmpty()
            FavoritesCategory.ALBUMS -> uiState.favoriteAlbums.isEmpty()
            FavoritesCategory.ARTISTS -> uiState.favoriteArtists.isEmpty()
            FavoritesCategory.TRACKS -> uiState.favoriteTracks.isEmpty()
            FavoritesCategory.PLAYLISTS -> uiState.favoritePlaylists.isEmpty()
        }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(stringResource(category.titleRes())) },
                onBackClick = onBackClick,
                backgroundOpacity = backgroundOpacity,
                onSearchClick = onSearchClick,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = mainUiState.userName,
                        imageUrl = mainUiState.userProfileImageUrl,
                    ),
            )
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        if (isEmpty) {
            FullScreenEmpty(
                title = stringResource(R.string.favorites_empty_title),
                message = stringResource(R.string.favorites_empty_message),
                modifier = Modifier.padding(innerPadding),
            )
        } else {
            val gridModifier = Modifier.padding(innerPadding)
            when (category) {
                FavoritesCategory.BOXSETS,
                FavoritesCategory.MOVIES,
                FavoritesCategory.SHOWS,
                FavoritesCategory.SEASONS,
                FavoritesCategory.BOOKS,
                FavoritesCategory.AUDIOBOOKS -> {
                    val items: List<AfinityItem> =
                        when (category) {
                            FavoritesCategory.BOXSETS -> uiState.boxSets
                            FavoritesCategory.MOVIES -> uiState.movies
                            FavoritesCategory.SHOWS -> uiState.shows
                            FavoritesCategory.BOOKS -> uiState.books
                            FavoritesCategory.AUDIOBOOKS -> uiState.audiobooks
                            else -> uiState.seasons
                        }
                    MediaCategoryGrid(
                        items = items,
                        landscape = false,
                        widthSizeClass = widthSizeClass,
                        playerClearance = playerClearance,
                        onItemClick = onItemClick,
                        modifier = gridModifier,
                    )
                }

                FavoritesCategory.EPISODES ->
                    MediaCategoryGrid(
                        items = uiState.episodes,
                        landscape = true,
                        widthSizeClass = widthSizeClass,
                        playerClearance = playerClearance,
                        onItemClick = { item -> viewModel.selectEpisode(item as AfinityEpisode) },
                        modifier = gridModifier,
                    )

                FavoritesCategory.VIDEOS ->
                    MediaCategoryGrid(
                        items = uiState.videos,
                        landscape = true,
                        widthSizeClass = widthSizeClass,
                        playerClearance = playerClearance,
                        onItemClick = onItemClick,
                        modifier = gridModifier,
                    )

                FavoritesCategory.PHOTOS ->
                    MasonryItemGrid(
                        items = uiState.photos,
                        onItemClick = onItemClick,
                        contentPadding = contentPadding,
                        modifier = gridModifier.fillMaxSize(),
                    )

                FavoritesCategory.CHANNELS ->
                    FavoritesGrid(
                        columns = CardDimensions.landscapeGridCells(),
                        contentPadding = contentPadding,
                        modifier = gridModifier,
                        items = uiState.channels,
                        key = { it.id.toString() },
                    ) { channel ->
                        FavoriteChannelCard(
                            channel = channel,
                            onClick = {
                                PlayerLauncher.launchLiveChannel(
                                    context,
                                    channel.id,
                                    channel.name,
                                )
                            },
                            cardWidth = widthSizeClass.scaledLandscapeWidth,
                        )
                    }

                FavoritesCategory.PEOPLE ->
                    FavoritesGrid(
                        columns = CardDimensions.gridCells(),
                        contentPadding = contentPadding,
                        modifier = gridModifier,
                        items = uiState.people,
                        key = { it.id.toString() },
                    ) { person ->
                        FavoritePersonCard(
                            person = person,
                            onClick = { onPersonClick(person.id.toString()) },
                            cardWidth = widthSizeClass.scaledPortraitWidth,
                        )
                    }

                FavoritesCategory.ALBUMS ->
                    FavoritesGrid(
                        columns = CardDimensions.gridCells(),
                        contentPadding = contentPadding,
                        modifier = gridModifier,
                        items = uiState.favoriteAlbums,
                        key = { it.id },
                    ) { album ->
                        MusicAlbumCard(
                            album = album,
                            onClick = { onMusicAlbumClick(album.id.toString()) },
                        )
                    }

                FavoritesCategory.ARTISTS ->
                    FavoritesGrid(
                        columns = CardDimensions.gridCells(),
                        contentPadding = contentPadding,
                        modifier = gridModifier,
                        items = uiState.favoriteArtists,
                        key = { it.id },
                    ) { artist ->
                        MusicArtistCard(
                            name = artist.name,
                            imageUrl = artist.images.primary?.toString(),
                            blurHash = artist.images.primaryImageBlurHash,
                            onClick = { onMusicArtistClick(artist.id.toString()) },
                            size = widthSizeClass.scaledPortraitWidth,
                        )
                    }

                FavoritesCategory.TRACKS ->
                    FavoritesGrid(
                        columns = CardDimensions.gridCells(),
                        contentPadding = contentPadding,
                        modifier = gridModifier,
                        items = uiState.favoriteTracks,
                        key = { it.id },
                    ) { track ->
                        FavoriteTrackCard(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            onClick = {
                                startMusicService(context)
                                playerViewModel.playQueue(
                                    uiState.favoriteTracks,
                                    uiState.favoriteTracks.indexOf(track),
                                )
                            },
                            onInstantMix = {
                                startMusicService(context)
                                playerViewModel.playInstantMix(track.id)
                            },
                            onAddNext = { playerViewModel.addNext(listOf(track)) },
                            onAddLast = { playerViewModel.addLast(listOf(track)) },
                            onFavorite = { viewModel.toggleTrackFavorite(track) },
                        )
                    }

                FavoritesCategory.PLAYLISTS ->
                    FavoritesGrid(
                        columns = CardDimensions.gridCells(),
                        contentPadding = contentPadding,
                        modifier = gridModifier,
                        items = uiState.favoritePlaylists,
                        key = { it.id },
                    ) { playlist ->
                        MusicPlaylistCard(
                            playlist = playlist,
                            onClick = { onMusicPlaylistClick(playlist.id.toString()) },
                        )
                    }
            }
        }
    }

    EpisodeOverlayHandler(
        selectedEpisode = selectedEpisode,
        watchlistStatus = selectedEpisodeWatchlistStatus,
        downloadInfo = selectedEpisodeDownloadInfo,
        isDownloadAllowedByServer = isDownloadAllowedByServer,
        canDownloadOnNetwork = canDownloadOnNetwork,
        onClearSelection = { viewModel.clearSelectedEpisode() },
        onToggleFavorite = { episode -> viewModel.toggleEpisodeFavorite(episode) },
        onToggleWatchlist = { episode -> viewModel.toggleEpisodeWatchlist(episode) },
        onToggleWatched = { episode -> viewModel.toggleEpisodeWatched(episode) },
        onNavigateToSeries = onSeriesClick,
        onNavigateToPerson = onPersonClick,
    )
}

@Composable
private fun <T> FavoritesGrid(
    columns: GridCells,
    contentPadding: PaddingValues,
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val gridState = rememberLazyGridState()
    val tvFocus = rememberTvGridFocus(gridState)
    LazyVerticalGrid(
        columns = columns,
        modifier = modifier.fillMaxSize().tvGridFocus(tvFocus),
        state = gridState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
    ) {
        itemsIndexed(items = items, key = { _, item -> key(item) }) { index, item ->
            TvGridCard(tvFocus, index) { itemContent(item) }
        }
    }
}

private fun FavoritesCategory.titleRes(): Int =
    when (this) {
        FavoritesCategory.BOXSETS -> R.string.section_boxset
        FavoritesCategory.MOVIES -> R.string.section_movies
        FavoritesCategory.SHOWS -> R.string.section_tv_shows
        FavoritesCategory.SEASONS -> R.string.section_seasons
        FavoritesCategory.EPISODES -> R.string.section_episodes
        FavoritesCategory.BOOKS -> R.string.section_books
        FavoritesCategory.AUDIOBOOKS -> R.string.section_audiobooks
        FavoritesCategory.VIDEOS -> R.string.section_videos
        FavoritesCategory.PHOTOS -> R.string.filter_format_photos
        FavoritesCategory.CHANNELS -> R.string.section_tv_channels
        FavoritesCategory.PEOPLE -> R.string.section_people
        FavoritesCategory.ALBUMS -> R.string.section_favorite_albums
        FavoritesCategory.ARTISTS -> R.string.section_favorite_artists
        FavoritesCategory.TRACKS -> R.string.section_favorite_songs
        FavoritesCategory.PLAYLISTS -> R.string.section_favorite_playlists
    }
