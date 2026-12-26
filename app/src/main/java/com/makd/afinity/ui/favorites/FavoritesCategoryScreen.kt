@file:UnstableApi

package com.makd.afinity.ui.favorites

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.MediaCategoryGrid
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.music.player.MusicPlayerViewModel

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
    onPersonClick: (AfinityPerson) -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onSeriesClick: (String) -> Unit,
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (AfinityArtist) -> Unit,
    onMusicPlaylistClick: (String) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    viewModel: FavoritesViewModel = hiltViewModel(),
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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
        if (uiState.itemsFor(category).isEmpty()) {
            FullScreenEmpty(
                title = stringResource(R.string.favorites_empty_title),
                message = stringResource(R.string.favorites_empty_message),
                modifier = Modifier.padding(innerPadding),
            )
        } else {
            val gridModifier = Modifier.padding(innerPadding)
            FavoritesCategoryGrid(
                category = category,
                uiState = uiState,
                contentPadding = contentPadding,
                widthSizeClass = widthSizeClass,
                viewModel = viewModel,
                playerViewModel = playerViewModel,
                onItemClick = onItemClick,
                onPersonClick = onPersonClick,
                onMusicAlbumClick = onMusicAlbumClick,
                onMusicArtistClick = onMusicArtistClick,
                onMusicPlaylistClick = onMusicPlaylistClick,
                modifier = gridModifier,
            ) { items, landscape, onClick ->
                MediaCategoryGrid(
                    items = items,
                    landscape = landscape,
                    widthSizeClass = widthSizeClass,
                    playerClearance = playerClearance,
                    onItemClick = onClick,
                    modifier = gridModifier,
                )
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
