@file:androidx.annotation.OptIn(UnstableApi::class)

package com.makd.afinity.ui.search

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.coverUrl
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPhoto
import com.makd.afinity.data.models.media.AfinityPhotoAlbum
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.MusicSearchResults
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.book.seriesLine
import com.makd.afinity.ui.components.AfinityBackButton
import com.makd.afinity.ui.components.AfinityIconButton
import com.makd.afinity.ui.components.AfinitySearchField
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.afinityTopAppBarHeight
import com.makd.afinity.ui.components.episodeBlur
import com.makd.afinity.ui.components.episodeSoftwareBlur
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberRatingMetadataScale
import com.makd.afinity.ui.components.shouldBlurEpisode
import com.makd.afinity.ui.music.components.MusicAdminDialogs
import com.makd.afinity.ui.music.components.MusicAdminRequest
import com.makd.afinity.ui.music.components.MusicAdminViewModel
import com.makd.afinity.ui.music.components.MusicTrackRow
import com.makd.afinity.ui.music.components.TrackActions
import com.makd.afinity.ui.music.components.TrackAdminActions
import com.makd.afinity.ui.music.components.rememberTrackAdminActions
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.requests.SeerrImages
import com.makd.afinity.ui.requests.StatusChip
import com.makd.afinity.ui.requests.mediaStatusAttributes
import com.makd.afinity.ui.surprise.SurpriseScope
import com.makd.afinity.ui.surprise.surpriseSheet
import com.makd.afinity.ui.utils.episodeDesignator
import com.makd.afinity.ui.utils.rememberHideKeyboard
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    actions: SearchActions,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
    musicPlayerViewModel: MusicPlayerViewModel = hiltViewModel(),
    adminViewModel: MusicAdminViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val refreshOnResume = remember { mutableStateOf(false) }
    var adminRequest by remember { mutableStateOf<MusicAdminRequest?>(null) }
    val trackAdminActions =
        rememberTrackAdminActions(
            adminViewModel = adminViewModel,
            onEditMetadata = { id ->
                refreshOnResume.value = true
                actions.onEditMetadataClick(id)
            },
            onEditImages = { id ->
                refreshOnResume.value = true
                actions.onEditImagesClick(id)
            },
            onEditLyrics = actions.onEditLyricsClick,
            onRequest = { adminRequest = it },
        )

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (refreshOnResume.value) {
            refreshOnResume.value = false
            viewModel.refreshResults()
        } else {
            viewModel.onScreenResumed()
        }
    }

    val isJellyseerrAuthenticated by
        viewModel.isJellyseerrAuthenticated.collectAsStateWithLifecycle()
    val isAudiobookshelfAuthenticated by
        viewModel.isAudiobookshelfAuthenticated.collectAsStateWithLifecycle()
    val selectedEpisode by viewModel.selectedEpisode.collectAsStateWithLifecycle()
    val selectedEpisodeWatchlistStatus by
        viewModel.selectedEpisodeWatchlistStatus.collectAsStateWithLifecycle()
    val selectedEpisodeDownloadInfo by
        viewModel.selectedEpisodeDownloadInfo.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val combinedTrackActions =
        remember(context, viewModel, musicPlayerViewModel) {
            TrackActions(
                onFavorite = { track -> viewModel.toggleTrackFavorite(track.id) },
                onInstantMix = { track ->
                    startMusicService(context)
                    musicPlayerViewModel.playInstantMix(track.id)
                },
            )
        }
    val musicTrackActions =
        remember(combinedTrackActions, musicPlayerViewModel) {
            TrackActions(
                onFavorite = combinedTrackActions.onFavorite,
                onInstantMix = combinedTrackActions.onInstantMix,
                onAddNext = { track -> musicPlayerViewModel.addNext(listOf(track)) },
                onAddLast = { track -> musicPlayerViewModel.addLast(listOf(track)) },
            )
        }

    MusicAdminDialogs(
        request = adminRequest,
        onDismiss = { adminRequest = null },
        onMessage = { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() },
        onDeleted = { viewModel.refreshResults() },
        viewModel = adminViewModel,
    )

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val surprise =
        surpriseSheet(
            onItemClick = actions.onItemClick,
            onAlbumClick = actions.onMusicAlbumClick,
            onAudiobookshelfItemClick = actions.onAudiobookshelfItemClick,
        )
    val surpriseButton: (@Composable () -> Unit)? =
        if (isOffline) {
            null
        } else {
            {
                SurpriseMeButton(
                    onClick = {
                        keyboardController?.hide()
                        surprise.open(SurpriseScope.Everything)
                    },
                )
            }
        }

    val recentQueries by viewModel.recentSearches.collectAsStateWithLifecycle()
    val recentSearches =
        remember(recentQueries, viewModel, keyboardController) {
            RecentSearches(
                queries = recentQueries,
                onOpen = { query ->
                    keyboardController?.hide()
                    viewModel.openRecentSearch(query)
                },
                onRemove = viewModel::removeRecentSearch,
                onClear = viewModel::clearRecentSearches,
            )
        }
    val resultActions =
        remember(actions, viewModel) { actions.rememberingSearch(viewModel::rememberSearch) }

    var autoFocusDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!autoFocusDone && uiState.searchQuery.isEmpty()) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
        autoFocusDone = true
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding(),
    ) {
        SearchTopBar(
            searchQuery = uiState.searchQuery,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onBackClick = actions.onBackClick,
            focusRequester = focusRequester,
            onSearch = {
                keyboardController?.hide()
                viewModel.submitSearch()
            },
        )

        if (
            uiState.libraries.isNotEmpty() ||
                isJellyseerrAuthenticated ||
                isAudiobookshelfAuthenticated
        ) {
            SearchFilterRow(
                libraries = uiState.libraries,
                selectedLibrary = uiState.selectedLibrary,
                selectedFilter = uiState.selectedFilter,
                audiobookshelfLibraries = uiState.audiobookshelfLibraries,
                selectedAudiobookshelfLibraryId = uiState.selectedAudiobookshelfLibraryId,
                isJellyseerrAuthenticated = isJellyseerrAuthenticated,
                isAudiobookshelfAuthenticated = isAudiobookshelfAuthenticated,
                onLibrarySelected = viewModel::selectLibrary,
                onAudiobookshelfLibrarySelected = viewModel::selectAudiobookshelfLibrary,
                onFilterSelected = viewModel::selectFilter,
            )
        }

        Box(modifier = Modifier.fillMaxSize().hideKeyboardOnTouch().loadingFade()) {
            val isAllMode =
                !uiState.isJellyseerrSearchMode &&
                    !uiState.isAudiobookshelfSearchMode &&
                    uiState.selectedLibrary == null
            val allLoading =
                if (isAllMode) {
                    (uiState.isSearching ||
                        uiState.isEpisodeSearching ||
                        uiState.isAudiobookshelfSearching ||
                        uiState.isJellyseerrSearching ||
                        uiState.isMusicSearching) &&
                        uiState.searchResults.isEmpty() &&
                        uiState.episodeResults.isEmpty() &&
                        uiState.audiobookshelfSearchResults.isEmpty() &&
                        uiState.jellyseerrSearchResults.isEmpty() &&
                        uiState.musicSearchResults == null
                } else {
                    uiState.isSearching ||
                        uiState.isEpisodeSearching ||
                        uiState.isJellyseerrSearching ||
                        uiState.isAudiobookshelfSearching
                }

            val musicResults = uiState.musicSearchResults
            val hasMusicResults =
                musicResults != null &&
                    (musicResults.tracks.isNotEmpty() ||
                        musicResults.albums.isNotEmpty() ||
                        musicResults.artists.isNotEmpty())
            val hasAllModeContent =
                uiState.searchResults.isNotEmpty() ||
                    uiState.episodeResults.isNotEmpty() ||
                    uiState.audiobookshelfSearchResults.isNotEmpty() ||
                    uiState.jellyseerrSearchResults.isNotEmpty() ||
                    hasMusicResults ||
                    uiState.isSearching ||
                    uiState.isEpisodeSearching ||
                    uiState.isAudiobookshelfSearching ||
                    uiState.isJellyseerrSearching ||
                    uiState.isMusicSearching

            when {
                uiState.searchQuery.isEmpty() &&
                    !uiState.isSearching &&
                    !uiState.isJellyseerrSearching &&
                    !uiState.isAudiobookshelfSearching -> {
                    when {
                        uiState.isJellyseerrSearchMode -> {
                            SearchHomeContent(
                                recentSearches = recentSearches,
                                genres = emptyList(),
                                onGenreClick = actions.onGenreClick,
                                headerAction = surpriseButton,
                            )
                        }
                        uiState.isAudiobookshelfSearchMode -> {
                            SearchHomeContent(
                                recentSearches = recentSearches,
                                genres = uiState.audiobookshelfGenres,
                                onGenreClick = actions.onAudiobookshelfGenreClick,
                                isAudiobookshelf = true,
                                headerAction = surpriseButton,
                            )
                        }
                        else -> {
                            SearchHomeContent(
                                recentSearches = recentSearches,
                                genres = uiState.genres,
                                onGenreClick = actions.onGenreClick,
                                headerAction = surpriseButton,
                            )
                        }
                    }
                }

                allLoading -> {
                    FullScreenLoading()
                }

                uiState.isJellyseerrSearchMode && uiState.jellyseerrSearchResults.isNotEmpty() -> {
                    JellyseerrSearchResultsContent(
                        results = uiState.jellyseerrSearchResults,
                        onRequestClick = resultActions.onSeerrMediaClick,
                    )
                }

                uiState.isAudiobookshelfSearchMode &&
                    uiState.audiobookshelfSearchResults.isNotEmpty() -> {
                    AudiobookshelfSearchResultsContent(
                        results = uiState.audiobookshelfSearchResults,
                        imageBase = uiState.audiobookshelfImageBase,
                        onItemClick = resultActions.onAudiobookshelfItemClick,
                    )
                }

                uiState.selectedLibrary?.type == CollectionType.Music &&
                    musicResults != null &&
                    (hasMusicResults ||
                        musicResults.playlists.isNotEmpty() ||
                        uiState.isMusicSearching) -> {
                    val musicResults =
                        uiState.musicSearchResults
                            ?: MusicSearchResults(
                                emptyList(),
                                emptyList(),
                                emptyList(),
                                emptyList(),
                            )
                    MusicSearchResultsContent(
                        results = musicResults,
                        isMusicSearching = uiState.isMusicSearching,
                        onTrackClick = { track, tracks ->
                            viewModel.rememberSearch()
                            startMusicService(context)
                            musicPlayerViewModel.playQueue(tracks, tracks.indexOf(track))
                        },
                        onAlbumClick = resultActions.onMusicAlbumClick,
                        onArtistClick = resultActions.onMusicArtistClick,
                        onPlaylistClick = resultActions.onMusicPlaylistClick,
                        trackActions = musicTrackActions,
                        trackAdminActions = trackAdminActions,
                    )
                }

                isAllMode && hasAllModeContent -> {
                    CombinedSearchResultsContent(
                        jellyfinResults = uiState.searchResults,
                        episodeResults = uiState.episodeResults,
                        isEpisodeSearching = uiState.isEpisodeSearching,
                        audiobookshelfResults = uiState.audiobookshelfSearchResults,
                        jellyseerrResults = uiState.jellyseerrSearchResults,
                        musicResults = uiState.musicSearchResults,
                        isAudiobookshelfSearching = uiState.isAudiobookshelfSearching,
                        isJellyseerrSearching = uiState.isJellyseerrSearching,
                        isMusicSearching = uiState.isMusicSearching,
                        imageBase = uiState.audiobookshelfImageBase,
                        onItemClick = resultActions.onItemClick,
                        onEpisodeClick = { episode -> viewModel.selectEpisode(episode) },
                        onAudiobookshelfItemClick = resultActions.onAudiobookshelfItemClick,
                        onMusicTrackClick = { track, tracks ->
                            viewModel.rememberSearch()
                            startMusicService(context)
                            musicPlayerViewModel.playQueue(tracks, tracks.indexOf(track))
                        },
                        onMusicAlbumClick = resultActions.onMusicAlbumClick,
                        onMusicArtistClick = resultActions.onMusicArtistClick,
                        onRequestClick = resultActions.onSeerrMediaClick,
                        trackActions = combinedTrackActions,
                        trackAdminActions = trackAdminActions,
                    )
                }

                uiState.searchResults.isNotEmpty() || uiState.episodeResults.isNotEmpty() -> {
                    val scopedResults =
                        remember(uiState.searchResults, uiState.episodeResults) {
                            uiState.searchResults + uiState.episodeResults
                        }
                    SearchResultsContent(
                        results = scopedResults,
                        onItemClick = resultActions.onItemClick,
                        onEpisodeClick = { episode -> viewModel.selectEpisode(episode) },
                    )
                }

                uiState.searchError != null -> {
                    FullScreenError(
                        message = uiState.searchError,
                        actionText = stringResource(R.string.action_retry),
                        onActionClick = viewModel::performSearch,
                    )
                }

                else -> {
                    FullScreenEmpty(
                        message =
                            stringResource(
                                R.string.search_no_results_body_fmt,
                                uiState.searchQuery,
                            ),
                        title = stringResource(R.string.search_no_results),
                        icon = painterResource(id = R.drawable.ic_search),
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
            onNavigateToSeries = actions.onSeriesClick,
            onNavigateToPerson = actions.onPersonClick,
        )
    }
}

@Composable
private fun Modifier.hideKeyboardOnTouch(): Modifier {
    val hideKeyboard = rememberHideKeyboard()
    val hideOnScroll =
        remember(hideKeyboard) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source == NestedScrollSource.UserInput) hideKeyboard()
                    return Offset.Zero
                }
            }
        }
    return nestedScroll(hideOnScroll).pointerInput(hideKeyboard) {
        detectTapGestures { hideKeyboard() }
    }
}

@Composable
private fun SearchTopBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    focusRequester: FocusRequester,
    onSearch: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(bottom = 16.dp)
                .height(afinityTopAppBarHeight())
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AfinityBackButton(onClick = onBackClick)

        AfinitySearchField(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = stringResource(R.string.search_placeholder),
            modifier = Modifier.weight(1f),
            focusRequester = focusRequester,
            onSearch = onSearch,
        )
    }
}

@Composable
private fun SearchResultsContent(
    results: List<AfinityItem>,
    onItemClick: (AfinityItem) -> Unit,
    onEpisodeClick: (AfinityEpisode) -> Unit,
) {
    LocalSoftwareKeyboardController.current
    val playerClearance = playerClearance()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = 16.dp + playerClearance,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.search_results_count_fmt,
                        results.size,
                        results.size,
                    ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(results, key = { it.id }) { item ->
            SearchResultItem(
                item = item,
                onClick = {
                    if (item is AfinityEpisode) {
                        onEpisodeClick(item)
                    } else {
                        onItemClick(item)
                    }
                },
            )
        }
    }
}

@Composable
private fun SearchResultItem(item: AfinityItem, onClick: () -> Unit) {
    val yearOrDate =
        when (item) {
            is AfinityMovie -> item.productionYear?.toString()
            is AfinityShow -> item.productionYear?.toString()
            is AfinityEpisode ->
                item.premiereDate?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            is AfinityBoxSet -> item.productionYear?.toString()
            is AfinityBook -> item.productionYear?.toString()
            is AfinityAudiobook -> item.productionYear?.toString()
            else -> null
        }
    val leadingFact =
        when (item) {
            is AfinityBook -> seriesLine(item.seriesName, item.seriesIndex, item.format)
            is AfinityAudiobook -> item.authorLine.ifEmpty { null }
            is AfinityEpisode -> episodeDesignator(item)
            else -> null
        }
    val showRatings = LocalShowRatings.current
    val communityRating =
        when (item) {
            is AfinityMovie -> item.communityRating
            is AfinityShow -> item.communityRating
            is AfinityEpisode -> item.communityRating
            else -> null
        }
    val facts =
        buildList<@Composable () -> Unit> {
            leadingFact?.let { fact -> add { SearchResultFact(fact) } }
            yearOrDate?.let { date -> add { SearchResultFact(date) } }
            if (showRatings) {
                communityRating?.let { rating ->
                    add {
                        RatingFact(
                            iconRes = R.drawable.ic_community_rating,
                            iconDescription = stringResource(R.string.cd_imdb),
                            text = String.format(Locale.US, "%.1f", rating),
                        )
                    }
                }
                (item as? AfinityMovie)?.criticRating?.let { rating ->
                    add {
                        RatingFact(
                            iconRes =
                                if (rating > 60) R.drawable.ic_rotten_tomato_fresh
                                else R.drawable.ic_rotten_tomato_rotten,
                            iconDescription = stringResource(R.string.cd_rotten_tomatoes),
                            text = "${rating.toInt()}%",
                        )
                    }
                }
            }
        }
    val imageUrl = item.images.primaryImageUrl

    val imageSize =
        when (item) {
            is AfinityEpisode -> DpSize(142.dp, 80.dp)
            is AfinityAudiobook -> DpSize(80.dp, 80.dp)
            else -> DpSize(80.dp, 120.dp)
        }
    val shouldBlur = shouldBlurEpisode(item, imageUrl)

    SearchResultCard(
        title =
            if (item is AfinityEpisode && item.seriesName.isNotEmpty()) {
                "${item.seriesName} - ${item.name}"
            } else {
                item.name
            },
        imageUrl = imageUrl,
        imageSize = imageSize,
        facts = facts,
        description = item.overview,
        onClick = onClick,
        blurHash = item.images.primaryBlurHash,
        imageModifier = Modifier.episodeBlur(shouldBlur),
        softwareBlurFraction = episodeSoftwareBlur(shouldBlur, imageSize.width),
        descriptionLines = if (item is AfinityEpisode) 2 else 3,
        isFinished = item.played,
    )
}

@Composable
private fun RatingFact(@DrawableRes iconRes: Int, iconDescription: String, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = iconDescription,
            tint = Color.Unspecified,
            modifier = Modifier.size(rememberRatingMetadataScale().rtIconSize),
        )
        SearchResultFact(text)
    }
}

@Composable
private fun JellyseerrSearchResultsContent(
    results: List<SearchResultItem>,
    onRequestClick: (SearchResultItem) -> Unit,
) {
    val playerClearance = playerClearance()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = 16.dp + playerClearance,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.search_results_count_fmt,
                        results.size,
                        results.size,
                    ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(results, key = { "${it.mediaType}_${it.id}" }) { item ->
            JellyseerrSearchResultItem(item = item, onRequestClick = { onRequestClick(item) })
        }
    }
}

@Composable
private fun JellyseerrSearchResultItem(item: SearchResultItem, onRequestClick: () -> Unit) {
    val status = item.getDisplayStatus()
    val canRequest = !item.hasExistingRequest() || status == MediaStatus.PARTIALLY_AVAILABLE
    val mediaType =
        when (item.getMediaType()) {
            MediaType.MOVIE -> stringResource(R.string.media_type_movie)
            MediaType.TV -> stringResource(R.string.media_type_tv)
            else -> stringResource(R.string.media_type_unknown)
        }
    val facts =
        buildList<@Composable () -> Unit> {
            add { SearchResultFact(mediaType) }
            item.releaseDate
                ?.takeIf { it.length >= 4 }
                ?.let { releaseDate -> add { SearchResultFact(releaseDate.take(4)) } }
        }

    SearchResultCard(
        title = item.getDisplayTitle(),
        imageUrl = item.getPosterUrl(),
        imageSize = DpSize(80.dp, 120.dp),
        facts = facts,
        description = item.overview,
        badge =
            if (canRequest || status == null) {
                null
            } else {
                { StatusChip(mediaStatusAttributes(status)) }
            },
        action =
            if (canRequest) {
                {
                    AfinityIconButton(onClick = onRequestClick) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_add),
                            contentDescription = stringResource(R.string.cd_request_add),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            } else {
                null
            },
    )
}

@Composable
private fun AudiobookshelfSearchResultItem(
    item: LibraryItem,
    imageBase: String?,
    onClick: () -> Unit,
) {
    val isFinished =
        if (item.mediaType.equals("podcast", ignoreCase = true)) {
            item.numEpisodesIncomplete == 0
        } else {
            item.userMediaProgress?.isFinished == true
        }
    val mediaType =
        if (item.mediaType == "podcast") {
            stringResource(R.string.media_type_podcast)
        } else {
            stringResource(R.string.media_type_book)
        }
    val facts =
        buildList<@Composable () -> Unit> {
            add { SearchResultFact(mediaType) }
            item.media.duration?.let { duration ->
                add { SearchResultFact(formatRuntimeSeconds(duration)) }
            }
        }
    val rawDescription = item.media.metadata.description
    val description =
        remember(rawDescription) {
            rawDescription?.let { rawHtml ->
                HtmlCompat.fromHtml(rawHtml, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
            }
        }

    SearchResultCard(
        title = item.media.metadata.title ?: "",
        imageUrl = imageBase?.let { item.coverUrl(it, width = 240) },
        imageSize = DpSize(80.dp, 80.dp),
        facts = facts,
        description = description,
        onClick = onClick,
        subtitle = item.media.metadata.authorName,
        descriptionLines = 2,
        isFinished = isFinished,
        finishedDescription = stringResource(R.string.cd_finished),
        progress = (item.userMediaProgress?.progress ?: 0.0).toFloat(),
    )
}

@Composable
private fun AudiobookshelfSearchResultsContent(
    results: List<LibraryItem>,
    imageBase: String?,
    onItemClick: (String) -> Unit,
) {
    val playerClearance = playerClearance()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = 16.dp + playerClearance,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.search_results_count_fmt,
                        results.size,
                        results.size,
                    ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(results, key = { it.id }) { item ->
            AudiobookshelfSearchResultItem(
                item = item,
                imageBase = imageBase,
                onClick = { onItemClick(item.id) },
            )
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String, isLoading: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun CombinedSearchResultsContent(
    jellyfinResults: List<AfinityItem>,
    episodeResults: List<AfinityEpisode>,
    isEpisodeSearching: Boolean,
    audiobookshelfResults: List<LibraryItem>,
    jellyseerrResults: List<SearchResultItem>,
    musicResults: MusicSearchResults?,
    isAudiobookshelfSearching: Boolean,
    isJellyseerrSearching: Boolean,
    isMusicSearching: Boolean,
    imageBase: String?,
    onItemClick: (AfinityItem) -> Unit,
    onEpisodeClick: (AfinityEpisode) -> Unit,
    onAudiobookshelfItemClick: (String) -> Unit,
    onMusicTrackClick: (AfinityTrack, List<AfinityTrack>) -> Unit,
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (AfinityArtist) -> Unit,
    onRequestClick: (SearchResultItem) -> Unit,
    trackActions: TrackActions,
    trackAdminActions: TrackAdminActions? = null,
) {
    val collections =
        remember(jellyfinResults) { jellyfinResults.filterIsInstance<AfinityBoxSet>() }
    val movies = remember(jellyfinResults) { jellyfinResults.filterIsInstance<AfinityMovie>() }
    val shows = remember(jellyfinResults) { jellyfinResults.filterIsInstance<AfinityShow>() }
    val books = remember(jellyfinResults) { jellyfinResults.filterIsInstance<AfinityBook>() }
    val audiobooks =
        remember(jellyfinResults) { jellyfinResults.filterIsInstance<AfinityAudiobook>() }
    val videos =
        remember(jellyfinResults) {
            jellyfinResults.filter { it is AfinityVideo || it is AfinityMusicVideo }
        }
    val photoAlbums =
        remember(jellyfinResults) { jellyfinResults.filterIsInstance<AfinityPhotoAlbum>() }
    val photos = remember(jellyfinResults) { jellyfinResults.filterIsInstance<AfinityPhoto>() }
    val playerClearance = playerClearance()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = 16.dp + playerClearance,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val groupedCount =
            movies.size +
                shows.size +
                episodeResults.size +
                collections.size +
                books.size +
                audiobooks.size +
                videos.size +
                photoAlbums.size +
                photos.size +
                musicResults?.tracks.orEmpty().take(COMBINED_MUSIC_LIMIT).size +
                musicResults?.albums.orEmpty().take(COMBINED_MUSIC_LIMIT).size +
                musicResults?.artists.orEmpty().take(COMBINED_MUSIC_LIMIT).size
        val groupedCapped =
            jellyfinResults.size >= SEARCH_RESULT_LIMIT ||
                episodeResults.size >= EPISODE_SEARCH_LIMIT ||
                musicResults?.tracks.orEmpty().size > COMBINED_MUSIC_LIMIT ||
                musicResults?.albums.orEmpty().size > COMBINED_MUSIC_LIMIT ||
                musicResults?.artists.orEmpty().size > COMBINED_MUSIC_LIMIT
        if (groupedCount > 0 || isEpisodeSearching || isMusicSearching) {
            item(key = "grouped_header", contentType = "section_header") {
                SearchSectionHeader(
                    pluralStringResource(
                        if (groupedCapped) R.plurals.search_results_count_capped_fmt
                        else R.plurals.search_results_count_fmt,
                        groupedCount,
                        groupedCount,
                    ),
                    isLoading = isEpisodeSearching || isMusicSearching,
                )
            }
        }

        if (movies.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.section_movies)) }
            items(movies, key = { "movie_${it.id}" }) { item ->
                SearchResultItem(item = item, onClick = { onItemClick(item) })
            }
        }

        if (shows.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.section_tv_shows)) }
            items(shows, key = { "show_${it.id}" }) { item ->
                SearchResultItem(item = item, onClick = { onItemClick(item) })
            }
        }

        if (episodeResults.isNotEmpty() || isEpisodeSearching) {
            item {
                SearchSectionHeader(
                    stringResource(R.string.section_episodes),
                    isLoading = isEpisodeSearching,
                )
            }
            items(episodeResults, key = { "episode_${it.id}" }) { item ->
                SearchResultItem(item = item, onClick = { onEpisodeClick(item) })
            }
        }

        if (collections.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.section_boxset)) }
            items(collections, key = { "collection_${it.id}" }) { item ->
                SearchResultItem(item = item, onClick = { onItemClick(item) })
            }
        }

        if (books.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.section_books)) }
            items(books, key = { "book_${it.id}" }) { item ->
                SearchResultItem(item = item, onClick = { onItemClick(item) })
            }
        }

        if (audiobooks.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.section_audiobooks)) }
            items(audiobooks, key = { "audiobook_${it.id}" }) { item ->
                SearchResultItem(item = item, onClick = { onItemClick(item) })
            }
        }

        if (videos.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.section_videos)) }
            items(videos, key = { "video_${it.id}" }) { item ->
                SearchResultItem(item = item, onClick = { onItemClick(item) })
            }
        }

        if (photoAlbums.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.filter_format_albums)) }
            items(photoAlbums, key = { "photo_album_${it.id}" }) { item ->
                SearchResultItem(item = item, onClick = { onItemClick(item) })
            }
        }

        if (photos.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.filter_format_photos)) }
            items(photos, key = { "photo_${it.id}" }) { item ->
                SearchResultItem(item = item, onClick = { onItemClick(item) })
            }
        }

        if (jellyseerrResults.isNotEmpty() || isJellyseerrSearching) {
            item {
                SearchSectionHeader(
                    stringResource(R.string.section_discover_request),
                    isLoading = isJellyseerrSearching,
                )
            }
            items(jellyseerrResults, key = { "jellyseerr_${it.mediaType}_${it.id}" }) { item ->
                SeerrImages {
                    JellyseerrSearchResultItem(
                        item = item,
                        onRequestClick = { onRequestClick(item) },
                    )
                }
            }
        }

        if (audiobookshelfResults.isNotEmpty() || isAudiobookshelfSearching) {
            item {
                SearchSectionHeader(
                    stringResource(R.string.section_audiobooks_podcasts),
                    isLoading = isAudiobookshelfSearching,
                )
            }
            items(audiobookshelfResults, key = { it.id }) { item ->
                AudiobookshelfSearchResultItem(
                    item = item,
                    imageBase = imageBase,
                    onClick = { onAudiobookshelfItemClick(item.id) },
                )
            }
        }

        val musicTracks = musicResults?.tracks.orEmpty()
        val musicAlbums = musicResults?.albums.orEmpty()
        val musicArtists = musicResults?.artists.orEmpty()

        if (
            isMusicSearching ||
                musicTracks.isNotEmpty() ||
                musicAlbums.isNotEmpty() ||
                musicArtists.isNotEmpty()
        ) {
            item {
                SearchSectionHeader(
                    stringResource(R.string.section_music),
                    isLoading = isMusicSearching,
                )
            }
        }

        if (musicTracks.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.music_tab_tracks),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            items(musicTracks.take(COMBINED_MUSIC_LIMIT), key = { "mtrack_${it.id}" }) { track ->
                MusicTrackRow(
                    track = track,
                    showAlbumArt = true,
                    onClick = { onMusicTrackClick(track, musicTracks) },
                    actions = trackActions,
                    adminActions = trackAdminActions,
                )
            }
        }

        if (musicAlbums.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.music_tab_albums),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            items(musicAlbums.take(COMBINED_MUSIC_LIMIT), key = { "malbum_${it.id}" }) { album ->
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable { onMusicAlbumClick(album.id.toString()) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        imageUrl = album.images.primary?.toString(),
                        contentDescription = album.name,
                        targetWidth = 40.dp,
                        targetHeight = 40.dp,
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(4.dp)),
                    )
                    Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(
                            album.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            album.artist ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_music),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (musicArtists.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.music_tab_artists),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            items(musicArtists.take(COMBINED_MUSIC_LIMIT), key = { "martist_${it.id}" }) { artist ->
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable { onMusicArtistClick(artist) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        imageUrl = artist.images.primary?.toString(),
                        contentDescription = artist.name,
                        targetWidth = 40.dp,
                        targetHeight = 40.dp,
                        modifier = Modifier.size(40.dp).clip(CircleShape),
                    )
                    Text(
                        artist.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 12.dp).weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicSearchResultsContent(
    results: MusicSearchResults,
    isMusicSearching: Boolean,
    onTrackClick: (AfinityTrack, List<AfinityTrack>) -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (AfinityArtist) -> Unit,
    onPlaylistClick: (String) -> Unit,
    trackActions: TrackActions,
    trackAdminActions: TrackAdminActions? = null,
) {
    val playerClearance = playerClearance()

    if (
        isMusicSearching &&
            results.tracks.isEmpty() &&
            results.albums.isEmpty() &&
            results.artists.isEmpty()
    ) {
        FullScreenLoading()
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp + playerClearance),
    ) {
        if (results.tracks.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.music_tab_tracks)) }
            itemsIndexed(results.tracks, key = { _, t -> "search_track_${t.id}" }) { _, track ->
                MusicTrackRow(
                    track = track,
                    showAlbumArt = true,
                    onClick = { onTrackClick(track, results.tracks) },
                    actions = trackActions,
                    adminActions = trackAdminActions,
                )
            }
        }

        if (results.albums.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.music_tab_albums)) }
            items(results.albums, key = { "search_album_${it.id}" }) { album ->
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable { onAlbumClick(album.id.toString()) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        imageUrl = album.images.primary?.toString(),
                        contentDescription = album.name,
                        targetWidth = 48.dp,
                        targetHeight = 48.dp,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(
                            album.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull(album.artist, album.productionYear?.toString())
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (results.artists.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.music_tab_artists)) }
            items(results.artists, key = { "search_artist_${it.id}" }) { artist ->
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable { onArtistClick(artist) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        imageUrl = artist.images.primary?.toString(),
                        contentDescription = artist.name,
                        targetWidth = 48.dp,
                        targetHeight = 48.dp,
                        modifier = Modifier.size(48.dp).clip(CircleShape),
                    )
                    Text(
                        artist.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 12.dp).weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (results.playlists.isNotEmpty()) {
            item { SearchSectionHeader(stringResource(R.string.music_tab_playlists)) }
            items(results.playlists, key = { "search_playlist_${it.id}" }) { playlist ->
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable { onPlaylistClick(playlist.id.toString()) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        imageUrl = playlist.images.primary?.toString(),
                        contentDescription = playlist.name,
                        targetWidth = 48.dp,
                        targetHeight = 48.dp,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(
                            playlist.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val count = playlist.songCount ?: 0
                        Text(
                            text =
                                pluralStringResource(
                                    R.plurals.music_track_count_fmt,
                                    count,
                                    count,
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
