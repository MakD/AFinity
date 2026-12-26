@file:androidx.annotation.OptIn(UnstableApi::class)

package com.makd.afinity.ui.search

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.Library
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
import com.makd.afinity.data.models.media.AfinityCollection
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
import com.makd.afinity.ui.components.AfinitySelectableChip
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.MetadataOverflowRow
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.components.afinityTopAppBarHeight
import com.makd.afinity.ui.components.episodeBlur
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberRatingMetadataScale
import com.makd.afinity.ui.components.rememberSyncedTextFieldState
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.shouldBlurEpisode
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.music.components.MusicAdminDialogs
import com.makd.afinity.ui.music.components.MusicAdminRequest
import com.makd.afinity.ui.music.components.MusicAdminViewModel
import com.makd.afinity.ui.music.components.MusicTrackRow
import com.makd.afinity.ui.music.components.TrackAdminActions
import com.makd.afinity.ui.music.components.rememberTrackAdminActions
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.requests.SeerrImages
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.episodeDesignator
import com.makd.afinity.ui.utils.rememberHideKeyboard
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.launch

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
    val lifecycleOwner = LocalLifecycleOwner.current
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

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (refreshOnResume.value) {
                    refreshOnResume.value = false
                    viewModel.refreshResults()
                } else {
                    viewModel.onScreenResumed()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
    val isFetchingRandomItem by viewModel.isFetchingRandomItem.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val onSurpriseClick: () -> Unit = {
        if (!isFetchingRandomItem) {
            keyboardController?.hide()
            scope.launch {
                val item = viewModel.getRandomUnwatchedItem()
                if (item != null) {
                    actions.onItemClick(item)
                } else {
                    Toast.makeText(context, R.string.random_item_none, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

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
                viewModel.runSearchNow()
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
                        uiState.isJellyseerrSearchMode -> {}
                        uiState.isAudiobookshelfSearchMode -> {
                            SearchHomeContent(
                                genres = uiState.audiobookshelfGenres,
                                onGenreClick = actions.onAudiobookshelfGenreClick,
                                isAudiobookshelf = true,
                            )
                        }
                        else -> {
                            val canSurprise = !isOffline && uiState.randomItemTypes.isNotEmpty()
                            SearchHomeContent(
                                genres = uiState.genres,
                                onGenreClick = actions.onGenreClick,
                                headerAction = {
                                    if (canSurprise) {
                                        SurpriseMeButton(
                                            isLoading = isFetchingRandomItem,
                                            onClick = onSurpriseClick,
                                        )
                                    }
                                },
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
                        onRequestClick = actions.onSeerrMediaClick,
                    )
                }

                uiState.isAudiobookshelfSearchMode &&
                    uiState.audiobookshelfSearchResults.isNotEmpty() -> {
                    AudiobookshelfSearchResultsContent(
                        results = uiState.audiobookshelfSearchResults,
                        imageBase = uiState.audiobookshelfImageBase,
                        onItemClick = actions.onAudiobookshelfItemClick,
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
                            startMusicService(context)
                            musicPlayerViewModel.playQueue(tracks, tracks.indexOf(track))
                        },
                        onAlbumClick = actions.onMusicAlbumClick,
                        onArtistClick = actions.onMusicArtistClick,
                        onPlaylistClick = actions.onMusicPlaylistClick,
                        onInstantMix = musicPlayerViewModel::playInstantMix,
                        onAddNext = { track -> musicPlayerViewModel.addNext(listOf(track)) },
                        onAddLast = { track -> musicPlayerViewModel.addLast(listOf(track)) },
                        onFavorite = { trackId -> viewModel.toggleTrackFavorite(trackId) },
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
                        onItemClick = actions.onItemClick,
                        onEpisodeClick = { episode -> viewModel.selectEpisode(episode) },
                        onAudiobookshelfItemClick = actions.onAudiobookshelfItemClick,
                        onMusicTrackClick = { track, tracks ->
                            startMusicService(context)
                            musicPlayerViewModel.playQueue(tracks, tracks.indexOf(track))
                        },
                        onMusicAlbumClick = actions.onMusicAlbumClick,
                        onMusicArtistClick = actions.onMusicArtistClick,
                        onMusicInstantMix = musicPlayerViewModel::playInstantMix,
                        onMusicTrackFavorite = { trackId ->
                            viewModel.toggleTrackFavorite(trackId)
                        },
                        onRequestClick = actions.onSeerrMediaClick,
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
                        onItemClick = actions.onItemClick,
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
    var isFocused by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor by
        animateColorAsState(
            targetValue = if (isFocused) primary.copy(alpha = 0.5f) else Color.Transparent,
            animationSpec = tween(200),
            label = "searchBorder",
        )
    val iconColor by
        animateColorAsState(
            targetValue = if (isFocused) primary else onSurfaceVariant,
            animationSpec = tween(200),
            label = "searchIcon",
        )

    val queryState = rememberSyncedTextFieldState(searchQuery, onSearchQueryChange)
    val hasText = queryState.text.isNotEmpty()
    val fieldShape = RoundedCornerShape(24.dp)
    val textStyle = MaterialTheme.typography.bodyLarge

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

        BasicTextField(
            state = queryState,
            modifier =
                Modifier.weight(1f).fillMaxHeight().focusRequester(focusRequester).onFocusChanged {
                    isFocused = it.isFocused
                },
            textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(primary),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { onSearch() },
            decorator = { innerTextField ->
                Row(
                    modifier =
                        Modifier.fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant, fieldShape)
                            .border(1.5.dp, borderColor, fieldShape)
                            .padding(start = 16.dp, end = if (hasText) 4.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_search),
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (!hasText) {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                style = textStyle,
                                color = onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                    if (hasText) {
                        IconButton(onClick = { queryState.clearText() }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_clear),
                                contentDescription = stringResource(R.string.cd_clear),
                                tint = onSurfaceVariant,
                            )
                        }
                    }
                }
            },
        )
    }
}

private data class ScopeOption(val id: String, val name: String)

@Composable
internal fun SearchFilterRow(
    libraries: List<AfinityCollection>,
    selectedLibrary: AfinityCollection?,
    selectedFilter: SearchFilter,
    audiobookshelfLibraries: List<Library>,
    selectedAudiobookshelfLibraryId: String?,
    isJellyseerrAuthenticated: Boolean,
    isAudiobookshelfAuthenticated: Boolean,
    onLibrarySelected: (AfinityCollection?) -> Unit,
    onAudiobookshelfLibrarySelected: (String?) -> Unit,
    onFilterSelected: (SearchFilter) -> Unit,
) {
    val hasMusicLibrary = remember(libraries) { libraries.any { it.type == CollectionType.Music } }
    val hasBooksLibrary = remember(libraries) { libraries.any { it.type == CollectionType.Books } }
    val hasVideosLibrary =
        remember(libraries) {
            libraries.any {
                it.type == CollectionType.MusicVideos ||
                    it.type == CollectionType.HomeVideos ||
                    it.type == CollectionType.Photos
            }
        }

    val isAudiobooksScope = selectedFilter == SearchFilter.AUDIOBOOKS

    val scopeOptions =
        remember(libraries, audiobookshelfLibraries, isAudiobooksScope, selectedFilter) {
            when {
                selectedFilter == SearchFilter.REQUEST -> emptyList()
                isAudiobooksScope -> audiobookshelfLibraries.map { ScopeOption(it.id, it.name) }
                else -> libraries.map { ScopeOption(it.id.toString(), it.name) }
            }
        }

    val scopeAllLabel =
        if (isAudiobooksScope) R.string.filter_all_audiobooks else R.string.filter_all_libraries

    val scopeSelectedId =
        if (isAudiobooksScope) selectedAudiobookshelfLibraryId else selectedLibrary?.id?.toString()

    val onScopeSelected: (String?) -> Unit = { id ->
        if (isAudiobooksScope) {
            onAudiobookshelfLibrarySelected(id)
        } else {
            onLibrarySelected(libraries.firstOrNull { it.id.toString() == id })
        }
    }

    val chips =
        remember(
            selectedLibrary,
            hasMusicLibrary,
            hasBooksLibrary,
            hasVideosLibrary,
            isJellyseerrAuthenticated,
            isAudiobookshelfAuthenticated,
        ) {
            buildList {
                add(SearchFilter.ALL to R.string.filter_all)
                when (selectedLibrary?.type) {
                    CollectionType.Movies -> {
                        add(SearchFilter.MOVIES to R.string.section_movies)
                        add(SearchFilter.BOX_SETS to R.string.section_boxset)
                    }
                    CollectionType.TvShows -> {
                        add(SearchFilter.TV_SHOWS to R.string.section_tv_shows)
                        add(SearchFilter.EPISODES to R.string.section_episodes)
                    }
                    CollectionType.BoxSets -> add(SearchFilter.BOX_SETS to R.string.section_boxset)
                    CollectionType.Books -> add(SearchFilter.BOOKS to R.string.section_books)
                    CollectionType.MusicVideos,
                    CollectionType.HomeVideos,
                    CollectionType.Photos -> add(SearchFilter.VIDEOS to R.string.section_videos)
                    CollectionType.Music -> add(SearchFilter.MUSIC to R.string.section_music)
                    CollectionType.Mixed -> {
                        add(SearchFilter.MOVIES to R.string.section_movies)
                        add(SearchFilter.TV_SHOWS to R.string.section_tv_shows)
                        add(SearchFilter.EPISODES to R.string.section_episodes)
                    }
                    else -> {
                        if (isJellyseerrAuthenticated) {
                            add(SearchFilter.REQUEST to R.string.filter_request)
                        }
                        if (isAudiobookshelfAuthenticated) {
                            add(SearchFilter.AUDIOBOOKS to R.string.filter_audiobooks)
                        }
                        add(SearchFilter.MOVIES to R.string.section_movies)
                        add(SearchFilter.TV_SHOWS to R.string.section_tv_shows)
                        add(SearchFilter.EPISODES to R.string.section_episodes)
                        add(SearchFilter.BOX_SETS to R.string.section_boxset)
                        if (hasBooksLibrary) add(SearchFilter.BOOKS to R.string.section_books)
                        if (hasVideosLibrary) add(SearchFilter.VIDEOS to R.string.section_videos)
                        if (hasMusicLibrary) add(SearchFilter.MUSIC to R.string.section_music)
                    }
                }
            }
        }

    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp),
    ) {
        if (scopeOptions.size > 1) {
            item(key = "library_scope") {
                ScopeChip(
                    allLabel = stringResource(scopeAllLabel),
                    options = scopeOptions,
                    selectedId = scopeSelectedId,
                    onSelect = onScopeSelected,
                )
            }
        }

        items(chips, key = { it.first.name }) { (filter, labelRes) ->
            AfinitySelectableChip(
                text = stringResource(labelRes),
                isSelected = selectedFilter == filter,
                onClick = { onFilterSelected(filter) },
            )
        }
    }
}

@Composable
private fun ScopeChip(
    allLabel: String,
    options: List<ScopeOption>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = options.firstOrNull { it.id == selectedId }?.name

    Box {
        FilterChip(
            onClick = { expanded = true },
            label = {
                Text(
                    text = selectedName ?: allLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                )
            },
            selected = selectedName != null,
            trailingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            shape = RoundedCornerShape(20.dp),
            colors =
                FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTrailingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            border =
                FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedName != null,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = Color.Transparent,
                ),
        )

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(allLabel) },
                onClick = {
                    expanded = false
                    onSelect(null)
                },
                trailingIcon = {
                    if (selectedId == null) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
            )

            HorizontalDivider()

            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.name) },
                    onClick = {
                        expanded = false
                        onSelect(option.id)
                    },
                    trailingIcon = {
                        if (selectedId == option.id) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SurpriseMeButton(isLoading: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.wrapContentHeight(unbounded = true).heightIn(min = 36.dp),
        contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_dice5),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(R.string.random_item_surprise), maxLines = 1)
    }
}

@Composable
internal fun SearchHomeContent(
    genres: List<String>,
    onGenreClick: (String) -> Unit,
    isAudiobookshelf: Boolean = false,
    headerAction: @Composable () -> Unit = {},
) {
    val playerClearance = playerClearance()
    val titleStyle = afinitySectionTitleStyle()
    val titleHeight = with(LocalDensity.current) { titleStyle.lineHeight.toDp() }
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(titleHeight),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.explore_genres),
                style = titleStyle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            headerAction()
        }

        val gridState = rememberLazyGridState()
        val tvFocus = rememberTvGridFocus(gridState)
        LazyVerticalGrid(
            columns = CardDimensions.landscapeGridCells(),
            modifier = Modifier.fillMaxSize().tvGridFocus(tvFocus),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
            verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
            contentPadding = PaddingValues(bottom = 16.dp + playerClearance),
        ) {
            itemsIndexed(genres, key = { _, genre -> genre }) { index, genre ->
                TvGridCard(tvFocus, index) {
                    GenreCard(
                        genre = genre,
                        onClick = { onGenreClick(genre) },
                        isAudiobookshelf = isAudiobookshelf,
                    )
                }
            }
        }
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
private fun GenreCard(genre: String, onClick: () -> Unit, isAudiobookshelf: Boolean = false) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(80.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    painter = getGenreIcon(genre, isAudiobookshelf),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = genre,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SearchResultItem(item: AfinityItem, onClick: () -> Unit) {
    val ratingScale = rememberRatingMetadataScale()
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val (imgTargetW, imgTargetH) =
                when (item) {
                    is AfinityEpisode -> 142.dp to 80.dp
                    is AfinityAudiobook -> 80.dp to 80.dp
                    else -> 80.dp to 120.dp
                }
            val imageModifier = Modifier.width(imgTargetW).height(imgTargetH)
            Box(modifier = imageModifier) {
                Card(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(8.dp)) {
                    val imageUrl = item.images.primaryImageUrl
                    AsyncImage(
                        imageUrl = imageUrl,
                        contentDescription = item.name,
                        blurHash = item.images.primaryBlurHash,
                        modifier =
                            Modifier.fillMaxSize().episodeBlur(shouldBlurEpisode(item, imageUrl)),
                        contentScale = ContentScale.Crop,
                        targetWidth = imgTargetW,
                        targetHeight = imgTargetH,
                    )
                }

                if (item.played) {
                    Box(
                        modifier =
                            Modifier.align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_check),
                            contentDescription = stringResource(R.string.cd_watched),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text =
                        if (item is AfinityEpisode && item.seriesName.isNotEmpty()) {
                            "${item.seriesName} - ${item.name}"
                        } else {
                            item.name
                        },
                    style =
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                val elements = mutableListOf<@Composable () -> Unit>()
                if (item is AfinityBook) {
                    seriesLine(item.seriesName, item.seriesIndex, item.format)?.let { series ->
                        elements.add {
                            Text(
                                text = series,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (item is AfinityAudiobook) {
                    val authors = item.authorLine
                    if (authors.isNotEmpty()) {
                        elements.add {
                            Text(
                                text = authors,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (item is AfinityEpisode) {
                    elements.add {
                        Text(
                            text = episodeDesignator(item),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                val yearOrDate =
                    when (item) {
                        is AfinityMovie -> item.productionYear?.toString()
                        is AfinityShow -> item.productionYear?.toString()
                        is AfinityEpisode ->
                            item.premiereDate?.format(
                                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM),
                            )
                        is AfinityBoxSet -> item.productionYear?.toString()
                        is AfinityBook -> item.productionYear?.toString()
                        is AfinityAudiobook -> item.productionYear?.toString()
                        else -> null
                    }
                yearOrDate?.let { date ->
                    elements.add {
                        Text(
                            text = date,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (LocalShowRatings.current) {
                    val rating =
                        when (item) {
                            is AfinityMovie -> item.communityRating
                            is AfinityShow -> item.communityRating
                            is AfinityEpisode -> item.communityRating
                            else -> null
                        }
                    rating?.let { r ->
                        elements.add {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_community_rating),
                                    contentDescription = stringResource(R.string.cd_imdb),
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(ratingScale.rtIconSize),
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f", r),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (LocalShowRatings.current && item is AfinityMovie) {
                    item.criticRating?.let { rtRating ->
                        elements.add {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    painter =
                                        painterResource(
                                            id =
                                                if (rtRating > 60) R.drawable.ic_rotten_tomato_fresh
                                                else R.drawable.ic_rotten_tomato_rotten,
                                        ),
                                    contentDescription =
                                        stringResource(R.string.cd_rotten_tomatoes),
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(ratingScale.rtIconSize),
                                )
                                Text(
                                    text = "${rtRating.toInt()}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                MetadataOverflowRow(items = elements, spacing = 6.dp)

                Text(
                    text = item.overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (item is AfinityEpisode) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier.width(80.dp).height(120.dp),
                shape = RoundedCornerShape(8.dp),
            ) {
                AsyncImage(
                    imageUrl = item.getPosterUrl(),
                    contentDescription = item.getDisplayTitle(),
                    blurHash = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    targetWidth = 80.dp,
                    targetHeight = 120.dp,
                )
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.getDisplayTitle(),
                    style =
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text =
                            when (item.getMediaType()) {
                                MediaType.MOVIE -> stringResource(R.string.media_type_movie)
                                MediaType.TV -> stringResource(R.string.media_type_tv)
                                else -> stringResource(R.string.media_type_unknown)
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    item.releaseDate?.let { releaseDate ->
                        if (releaseDate.length >= 4) {
                            val year = releaseDate.take(4)
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = year,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item.overview?.let { overview ->
                    if (overview.isNotBlank()) {
                        Text(
                            text = overview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val status = item.getDisplayStatus()
            val canRequest = !item.hasExistingRequest() || status == MediaStatus.PARTIALLY_AVAILABLE

            if (
                item.hasExistingRequest() &&
                    status != null &&
                    status != MediaStatus.PARTIALLY_AVAILABLE
            ) {
                Surface(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    shape = RoundedCornerShape(16.dp),
                    color =
                        when (status) {
                            MediaStatus.UNKNOWN -> MaterialTheme.colorScheme.surfaceVariant
                            MediaStatus.PENDING -> MaterialTheme.colorScheme.tertiary
                            MediaStatus.PROCESSING -> MaterialTheme.colorScheme.primary
                            MediaStatus.AVAILABLE -> MaterialTheme.colorScheme.secondary
                            MediaStatus.DELETED -> MaterialTheme.colorScheme.error
                            MediaStatus.BLOCKLISTED -> MaterialTheme.colorScheme.error
                        },
                ) {
                    val statusText =
                        when (status) {
                            MediaStatus.PENDING -> stringResource(R.string.status_pending)
                            MediaStatus.PROCESSING -> stringResource(R.string.status_processing)
                            MediaStatus.AVAILABLE -> stringResource(R.string.status_available)
                            MediaStatus.DELETED -> stringResource(R.string.status_deleted)
                            MediaStatus.BLOCKLISTED -> stringResource(R.string.status_blocklisted)
                            else -> stringResource(R.string.status_unknown)
                        }

                    Text(
                        text = statusText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color =
                            when (status) {
                                MediaStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                                MediaStatus.PENDING -> MaterialTheme.colorScheme.onTertiary
                                MediaStatus.PROCESSING -> MaterialTheme.colorScheme.onPrimary
                                MediaStatus.AVAILABLE -> MaterialTheme.colorScheme.onSecondary
                                MediaStatus.DELETED -> MaterialTheme.colorScheme.onError
                                MediaStatus.BLOCKLISTED -> MaterialTheme.colorScheme.onError
                            },
                    )
                }
            }

            if (canRequest) {
                IconButton(
                    onClick = onRequestClick,
                    modifier = Modifier.align(Alignment.CenterVertically),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_add),
                        contentDescription = stringResource(R.string.cd_request_add),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun getGenreIcon(genre: String, isAudiobookshelf: Boolean = false): Painter {
    val normalizedGenre = genre.lowercase()
    return when {
        normalizedGenre == "action" || normalizedGenre.startsWith("action") ->
            painterResource(id = R.drawable.ic_boom)
        normalizedGenre == "comedy" || normalizedGenre.contains("humor") ->
            painterResource(id = R.drawable.ic_comedy)
        normalizedGenre == "drama" -> painterResource(id = R.drawable.ic_theater)
        normalizedGenre == "horror" -> painterResource(id = R.drawable.ic_horror)
        normalizedGenre == "thriller" -> painterResource(id = R.drawable.ic_bolt)
        normalizedGenre == "romance" || normalizedGenre.contains("romance") ->
            painterResource(id = R.drawable.ic_favorite)
        normalizedGenre == "sci-fi" ||
            normalizedGenre == "science fiction" ||
            normalizedGenre.contains("sci-fi") -> painterResource(id = R.drawable.ic_alien)
        normalizedGenre == "fantasy" || normalizedGenre.startsWith("fantasy") ->
            painterResource(id = R.drawable.ic_auto_awesome)
        normalizedGenre == "documentary" -> painterResource(id = R.drawable.ic_article)
        normalizedGenre == "animation" -> painterResource(id = R.drawable.ic_animation)
        normalizedGenre == "family" || normalizedGenre.contains("family") ->
            painterResource(id = R.drawable.ic_users_group)
        normalizedGenre == "adventure" || normalizedGenre.contains("adventure") ->
            painterResource(id = R.drawable.ic_adventure)
        normalizedGenre == "crime" -> painterResource(id = R.drawable.ic_security)
        normalizedGenre == "mystery" || normalizedGenre.contains("mystery") ->
            painterResource(id = R.drawable.ic_mystery)
        normalizedGenre == "western" -> painterResource(id = R.drawable.ic_cactus)
        normalizedGenre == "war" || normalizedGenre.contains("military") ->
            painterResource(id = R.drawable.ic_war)
        normalizedGenre == "music" -> painterResource(id = R.drawable.ic_music_heart)
        normalizedGenre == "sport" || normalizedGenre == "sports" ->
            painterResource(id = R.drawable.ic_sports)
        normalizedGenre == "biography" ||
            normalizedGenre.contains("biograph") ||
            normalizedGenre.contains("memoir") -> painterResource(id = R.drawable.ic_person_heart)
        normalizedGenre == "history" || normalizedGenre.startsWith("history") ->
            painterResource(id = R.drawable.ic_history)
        normalizedGenre.contains("fiction") || normalizedGenre.contains("literary") ->
            painterResource(id = R.drawable.ic_book_audio)
        normalizedGenre.contains("children") || normalizedGenre.contains("young adult") ->
            painterResource(id = R.drawable.ic_users_group)
        normalizedGenre.contains("erotica") -> painterResource(id = R.drawable.ic_favorite)
        normalizedGenre.contains("art") -> painterResource(id = R.drawable.ic_auto_awesome)
        normalizedGenre.contains("entertainment") -> painterResource(id = R.drawable.ic_theater)
        else ->
            if (isAudiobookshelf) {
                painterResource(id = R.drawable.ic_book_audio)
            } else {
                painterResource(id = R.drawable.ic_movie)
            }
    }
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
    val progress = item.userMediaProgress?.progress ?: 0.0

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.size(80.dp)) {
                Card(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(8.dp)) {
                    AsyncImage(
                        imageUrl = imageBase?.let { item.coverUrl(it, width = 240) },
                        contentDescription = item.media.metadata.title,
                        blurHash = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }

                if (isFinished) {
                    Box(
                        modifier =
                            Modifier.align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_check),
                            contentDescription = stringResource(R.string.cd_finished),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.media.metadata.title ?: "",
                    style =
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                item.media.metadata.authorName?.let { author ->
                    Text(
                        text = author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text =
                            if (item.mediaType == "podcast") {
                                stringResource(R.string.media_type_podcast)
                            } else {
                                stringResource(R.string.media_type_book)
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    item.media.duration?.let { duration ->
                        Text(
                            text = "\u2022",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatRuntimeSeconds(duration),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (!isFinished && progress > 0.0) {
                    LinearProgressIndicator(
                        progress = { progress.toFloat() },
                        modifier =
                            Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }

                item.media.metadata.description?.let { rawHtml ->
                    val cleanDescription =
                        remember(rawHtml) {
                            HtmlCompat.fromHtml(rawHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
                                .toString()
                                .trim()
                        }
                    Text(
                        text = cleanDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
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
    onMusicInstantMix: (java.util.UUID) -> Unit,
    onMusicTrackFavorite: (java.util.UUID) -> Unit,
    onRequestClick: (SearchResultItem) -> Unit,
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
                    onInstantMix = { onMusicInstantMix(track.id) },
                    onFavorite = { onMusicTrackFavorite(track.id) },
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
    onInstantMix: (java.util.UUID) -> Unit,
    onAddNext: (AfinityTrack) -> Unit,
    onAddLast: (AfinityTrack) -> Unit,
    onFavorite: (java.util.UUID) -> Unit,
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
                    onInstantMix = { onInstantMix(track.id) },
                    onAddNext = { onAddNext(track) },
                    onAddLast = { onAddLast(track) },
                    onFavorite = { onFavorite(track.id) },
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
