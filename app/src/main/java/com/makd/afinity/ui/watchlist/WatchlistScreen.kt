@file:UnstableApi

package com.makd.afinity.ui.watchlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.common.FavoritesLayout
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.navigation.LocalPlayerOffset
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.MediaRowSection
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.requests.DiscoverSection
import com.makd.afinity.ui.requests.FilterParams
import com.makd.afinity.ui.requests.FilterType
import com.makd.afinity.ui.requests.SeerrImages
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.landscapeWidth
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth

@Composable
fun WatchlistScreen(
    modifier: Modifier = Modifier,
    mainUiState: MainUiState,
    onItemClick: (AfinityItem) -> Unit = {},
    onViewAllClick: (WatchlistCategory) -> Unit = {},
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onBrowseMediaClick: () -> Unit,
    onSeriesClick: (String) -> Unit,
    onPersonClick: (AfinityPerson) -> Unit,
    viewModel: WatchlistViewModel = hiltViewModel(),
    widthSizeClass: WindowWidthSizeClass,
    onMenuClick: (() -> Unit)? = null,
    onNavigateToSeerrMedia: (SearchResultItem) -> Unit = {},
    onNavigateToFilteredMedia: (FilterParams) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val seerrItems by viewModel.seerrItems.collectAsStateWithLifecycle()
    val isSeerrLoading by viewModel.isSeerrLoading.collectAsStateWithLifecycle()
    val layout by viewModel.chips.layout.collectAsStateWithLifecycle()
    val savedChips by viewModel.chips.saved.collectAsStateWithLifecycle()
    val selectedEpisode by viewModel.selectedEpisode.collectAsStateWithLifecycle()
    val selectedEpisodeWatchlistStatus by
        viewModel.selectedEpisodeWatchlistStatus.collectAsStateWithLifecycle()
    val selectedEpisodeDownloadInfo by
        viewModel.selectedEpisodeDownloadInfo.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()
    val playerOffset = LocalPlayerOffset.current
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

    LaunchedEffect(Unit) { viewModel.loadWatchlist() }

    val portraitWidth = widthSizeClass.portraitWidth
    val landscapeWidth = widthSizeClass.landscapeWidth

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(stringResource(R.string.watchlist_title)) },
                backgroundOpacity = backgroundOpacity,
                onMenuClick = onMenuClick,
                onSearchClick = onSearchClick,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = mainUiState.userName,
                        imageUrl = mainUiState.userProfileImageUrl,
                    ),
                isTopLevel = true,
            )
        },
        modifier = modifier,
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val customPadding =
            PaddingValues(
                top = innerPadding.calculateTopPadding(),
                start = innerPadding.calculateStartPadding(layoutDirection),
                end = innerPadding.calculateEndPadding(layoutDirection),
                bottom = max(innerPadding.calculateBottomPadding(), playerOffset),
            )
        when {
            uiState.isLoading -> FullScreenLoading(modifier = Modifier.padding(customPadding))

            uiState.error != null ->
                FullScreenError(
                    message = uiState.error,
                    modifier = Modifier.padding(customPadding),
                    actionText = stringResource(R.string.action_retry),
                    onActionClick = viewModel::retry,
                )

            uiState.boxSets.isEmpty() &&
                uiState.movies.isEmpty() &&
                uiState.shows.isEmpty() &&
                uiState.seasons.isEmpty() &&
                uiState.episodes.isEmpty() &&
                seerrItems.isEmpty() -> {
                FullScreenEmpty(
                    title = stringResource(R.string.watchlist_empty_title),
                    message = stringResource(R.string.watchlists_empty_message),
                    actionText = stringResource(R.string.action_browse_media),
                    onActionClick = onBrowseMediaClick,
                )
            }

            layout == FavoritesLayout.CHIPS ->
                savedChips?.let { saved ->
                    WatchlistChips(
                        uiState = uiState,
                        seerrItems = seerrItems,
                        isSeerrLoading = isSeerrLoading,
                        saved = saved,
                        widthSizeClass = widthSizeClass,
                        viewModel = viewModel,
                        onItemClick = onItemClick,
                        onNavigateToSeerrMedia = onNavigateToSeerrMedia,
                        modifier = Modifier.padding(innerPadding),
                    )
                }

            layout == FavoritesLayout.ROWS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(customPadding),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(CardDimensions.RowSectionGap),
                ) {
                    if (uiState.boxSets.isNotEmpty()) {
                        item {
                            MediaRowSection(
                                title = stringResource(R.string.section_boxset),
                                items = uiState.boxSets,
                                onItemClick = onItemClick,
                                cardWidth = portraitWidth,
                                onViewAllClick = { onViewAllClick(WatchlistCategory.BOXSETS) },
                            )
                        }
                    }

                    if (uiState.movies.isNotEmpty()) {
                        item {
                            MediaRowSection(
                                title = stringResource(R.string.section_movies),
                                items = uiState.movies,
                                onItemClick = onItemClick,
                                cardWidth = portraitWidth,
                                onViewAllClick = { onViewAllClick(WatchlistCategory.MOVIES) },
                            )
                        }
                    }

                    if (uiState.shows.isNotEmpty()) {
                        item {
                            MediaRowSection(
                                title = stringResource(R.string.section_tv_shows),
                                items = uiState.shows,
                                onItemClick = onItemClick,
                                cardWidth = portraitWidth,
                                onViewAllClick = { onViewAllClick(WatchlistCategory.SHOWS) },
                            )
                        }
                    }

                    if (uiState.seasons.isNotEmpty()) {
                        item {
                            MediaRowSection(
                                title = stringResource(R.string.section_seasons),
                                items = uiState.seasons,
                                onItemClick = onItemClick,
                                cardWidth = portraitWidth,
                                onViewAllClick = { onViewAllClick(WatchlistCategory.SEASONS) },
                            )
                        }
                    }

                    if (uiState.episodes.isNotEmpty()) {
                        item {
                            MediaRowSection(
                                title = stringResource(R.string.section_episodes),
                                items = uiState.episodes,
                                onItemClick = { episode ->
                                    viewModel.selectEpisode(
                                        episode
                                            as com.makd.afinity.data.models.media.AfinityEpisode,
                                    )
                                },
                                cardWidth = landscapeWidth,
                                onViewAllClick = { onViewAllClick(WatchlistCategory.EPISODES) },
                            )
                        }
                    }

                    if (seerrItems.isNotEmpty()) {
                        item {
                            val title =
                                stringResource(R.string.section_seerr_watchlist_not_in_library)
                            SeerrImages {
                                DiscoverSection(
                                    title = title,
                                    items = seerrItems,
                                    onItemClick = onNavigateToSeerrMedia,
                                    onItemVisible = viewModel::onSeerrItemVisible,
                                    widthSizeClass = widthSizeClass,
                                    closesGaps = true,
                                    onViewAllClick = {
                                        onNavigateToFilteredMedia(
                                            FilterParams(
                                                type = FilterType.WATCHLIST_NOT_IN_LIBRARY,
                                                id = 0,
                                                name = title,
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }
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
