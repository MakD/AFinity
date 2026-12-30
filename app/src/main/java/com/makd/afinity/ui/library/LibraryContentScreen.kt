@file:OptIn(ExperimentalMaterial3Api::class)
@file:UnstableApi

package com.makd.afinity.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.makd.afinity.R
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityFolder
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityPhoto
import com.makd.afinity.data.models.media.AfinityPhotoAlbum
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.BookLibraryComposition
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.LibraryFormatFilter
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AlphabetScroller
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.AudiobookCardFrame
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.GridCardArtworkFallbackWidth
import com.makd.afinity.ui.components.MasonryMediaGrid
import com.makd.afinity.ui.components.MediaItemGridCard
import com.makd.afinity.ui.components.MediaItemGridCardPlaceholder
import com.makd.afinity.ui.components.PaginatedMediaGrid
import com.makd.afinity.ui.components.SortOptionsDialog
import com.makd.afinity.ui.components.bottomClearance
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.components.rememberGridCellWidth
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.surprise.SurpriseScope
import com.makd.afinity.ui.surprise.SurpriseType
import com.makd.afinity.ui.surprise.surpriseSheet
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.LocalIsTelevision

@Composable
fun LibraryContentScreen(
    onBackClick: () -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onFolderClick: (folder: AfinityItem, gallery: Boolean) -> Unit,
    onSeriesClick: (String) -> Unit,
    onPersonClick: (AfinityPerson) -> Unit,
    onShowMessage: (String) -> Unit,
    onCollectionCreated: (collectionId: String, message: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryContentViewModel,
    onMenuClick: (() -> Unit)? = null,
    onHomeClick: (() -> Unit)? = null,
    onPhotoClick: (photo: AfinityPhoto, sortBy: SortBy, descending: Boolean) -> Unit = { _, _, _ ->
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pagingDataFlow by viewModel.pagingData.collectAsStateWithLifecycle()
    val lazyPagingItems = pagingDataFlow.collectAsLazyPagingItems()
    val gridState = rememberLazyGridState()
    var pendingGridRestore by remember { mutableStateOf(viewModel.savedGridIndex > 0) }
    LaunchedEffect(pendingGridRestore, lazyPagingItems.itemCount) {
        if (!pendingGridRestore) return@LaunchedEffect
        val index = viewModel.savedGridIndex
        if (lazyPagingItems.itemCount > index) {
            gridState.scrollToItem(index, viewModel.savedGridOffset)
            pendingGridRestore = false
        } else if (
            lazyPagingItems.itemCount > 0 && lazyPagingItems.loadState.refresh !is LoadState.Loading
        ) {
            pendingGridRestore = false
        }
    }
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                if (!pendingGridRestore) {
                    viewModel.savedGridIndex = index
                    viewModel.savedGridOffset = offset
                }
            }
    }
    val galleryState = rememberLazyStaggeredGridState()
    var showSortDialog by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val selectedEpisode by viewModel.selectedEpisode.collectAsStateWithLifecycle()
    val selectedEpisodeWatchlistStatus by
        viewModel.selectedEpisodeWatchlistStatus.collectAsStateWithLifecycle()
    val selectedEpisodeDownloadInfo by
        viewModel.selectedEpisodeDownloadInfo.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()
    val bottomClearance = bottomClearance()
    val toolbarScroll = rememberFilterSortToolbarScrollBehavior()
    val context = LocalContext.current
    val isTelevision = LocalIsTelevision.current
    val surprise = surpriseSheet(onItemClick = onItemClick)
    val surpriseScope = uiState.surpriseScope().takeIf { surprise.isAvailable }
    val playVideo: (AfinityVideo) -> Unit = { video ->
        viewModel.resolveVideoPlayback(video) { mediaSourceId, startPositionMs ->
            PlayerLauncher.launch(
                context = context,
                itemId = video.id,
                mediaSourceId = mediaSourceId,
                startPositionMs = startPositionMs,
            )
        }
    }

    val selection = viewModel.selection
    val selectionState by selection.state.collectAsStateWithLifecycle()
    val selected = selectionState.selected
    val isSelecting = selected != null
    val loadedItems = if (isSelecting) lazyPagingItems.itemSnapshotList else null
    val selectedItems =
        remember(selected, loadedItems) {
            val current = loadedItems?.items.orEmpty().associateBy { it.id }
            selected?.values.orEmpty().map { current[it.id] ?: it }
        }

    BackHandler(enabled = isSelecting) { selection.end() }

    LibrarySelectionPanels(
        state = selectionState,
        items = selectedItems,
        controller = selection,
        onShowMessage = onShowMessage,
        onCollectionCreated = onCollectionCreated,
    )

    AfinityScreen(
        topBar = { backgroundOpacity ->
            if (isSelecting) {
                LibrarySelectionTopBar(
                    state = selectionState,
                    items = selectedItems,
                    controller = selection,
                    onSelectAll = { selection.selectAll(lazyPagingItems.itemSnapshotList.items) },
                )
                return@AfinityScreen
            }
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(uiState.libraryName) },
                backgroundOpacity = backgroundOpacity,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = uiState.userName,
                        imageUrl = uiState.userProfileImageUrl,
                    ),
                onSearchClick = onSearchClick,
                onMenuClick = onMenuClick,
                onBackClick = onBackClick,
                onHomeClick = onHomeClick,
            )
        },
        modifier =
            modifier.windowInsetsPadding(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
            ),
    ) {
        val selectedLetter = uiState.selectedLetter
        val isEmpty = lazyPagingItems.itemCount == 0
        val refreshState = lazyPagingItems.loadState.refresh
        val isWaitingForItems =
            isEmpty &&
                refreshState is LoadState.Loading &&
                uiState.error == null &&
                !uiState.booksUnsupported
        val listUnavailable =
            uiState.isLoading ||
                uiState.error != null ||
                uiState.booksUnsupported ||
                (isEmpty && refreshState is LoadState.Error)
        var isChangingLetter by remember { mutableStateOf(false) }
        LaunchedEffect(isEmpty) { if (!isEmpty) isChangingLetter = false }
        val keepsLettersWhileLoading =
            isTelevision &&
                isChangingLetter &&
                refreshState is LoadState.Loading &&
                uiState.currentSortBy == SortBy.NAME
        val showLetters =
            when {
                listUnavailable -> false
                isEmpty && (isTelevision || refreshState !is LoadState.Loading) ->
                    selectedLetter != null || keepsLettersWhileLoading
                else -> !uiState.isGallery && uiState.currentSortBy == SortBy.NAME
            }

        Row(modifier = Modifier.fillMaxSize().nestedScroll(toolbarScroll)) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight().loadingFade()) {
                when {
                    uiState.isLoading -> Unit

                    uiState.error != null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            FullScreenError(message = uiState.error)
                        }
                    }

                    uiState.booksUnsupported -> {
                        FullScreenEmpty(
                            title = stringResource(R.string.library_books_unsupported_title),
                            message = stringResource(R.string.library_books_unsupported_message),
                        )
                    }

                    isEmpty && refreshState is LoadState.Error -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            FullScreenError(
                                message = stringResource(R.string.library_load_failed),
                                actionText = stringResource(R.string.action_retry),
                                onActionClick = { lazyPagingItems.retry() },
                            )
                        }
                    }

                    isEmpty && refreshState !is LoadState.Loading -> {
                        if (selectedLetter != null) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(top = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                FullScreenEmpty(
                                    title = stringResource(R.string.library_empty_title),
                                    message =
                                        stringResource(
                                            R.string.library_empty_letter_fmt,
                                            selectedLetter,
                                        ),
                                    actionText = stringResource(R.string.action_show_all),
                                    onActionClick = { viewModel.clearLetterFilter() },
                                )
                            }
                        } else if (!uiState.currentFilters.isEmpty) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                FullScreenEmpty(
                                    title = stringResource(R.string.library_empty_title),
                                    message = stringResource(R.string.filter_empty_filtered),
                                    actionText = stringResource(R.string.action_clear_filter),
                                    onActionClick = { viewModel.updateFilters(LibraryFilters()) },
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                FullScreenEmpty(
                                    title = stringResource(R.string.library_empty_title),
                                    message = stringResource(R.string.library_empty_message),
                                )
                            }
                        }
                    }

                    uiState.isGallery -> {
                        MasonryMediaGrid(
                            items = lazyPagingItems,
                            state = galleryState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 16.dp,
                                    bottom = FAB_CONTENT_BOTTOM_PADDING + bottomClearance,
                                ),
                            onItemClick = { item ->
                                when (item) {
                                    is AfinityPhoto ->
                                        onPhotoClick(
                                            item,
                                            uiState.currentSortBy,
                                            uiState.currentSortDescending,
                                        )
                                    is AfinityVideo -> playVideo(item)
                                    is AfinityPhotoAlbum,
                                    is AfinityFolder -> onFolderClick(item, true)
                                    else -> onItemClick(item)
                                }
                            },
                        )
                    }

                    else -> {
                        val gridCellWidth = rememberGridCellWidth()
                        PaginatedMediaGrid(
                            items = lazyPagingItems,
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            cellWidth = gridCellWidth,
                            columns =
                                if (uiState.libraryType == CollectionType.MusicVideos) {
                                    CardDimensions.landscapeGridCells()
                                } else {
                                    CardDimensions.gridCells()
                                },
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 16.dp,
                                    bottom = FAB_CONTENT_BOTTOM_PADDING + bottomClearance,
                                ),
                            placeholderContent = {
                                MediaItemGridCardPlaceholder(
                                    aspectRatio =
                                        if (uiState.libraryType == CollectionType.MusicVideos) {
                                            CardDimensions.ASPECT_RATIO_LANDSCAPE
                                        } else {
                                            CardDimensions.ASPECT_RATIO_PORTRAIT
                                        },
                                )
                            },
                        ) { item ->
                            MediaItemGridCard(
                                item = item,
                                artworkWidth = gridCellWidth.orElse(GridCardArtworkFallbackWidth),
                                audiobookFrame =
                                    if (uiState.bookComposition == BookLibraryComposition.MIXED)
                                        AudiobookCardFrame.LETTERBOX
                                    else AudiobookCardFrame.SQUARE,
                                onClick = {
                                    when {
                                        isSelecting -> selection.toggle(item)
                                        item is AfinityEpisode -> viewModel.selectEpisode(item)
                                        item is AfinityVideo -> playVideo(item)
                                        item is AfinityFolder -> onFolderClick(item, false)

                                        else -> onItemClick(item)
                                    }
                                },
                                onLongClick =
                                    if (selectionState.canSelect) {
                                        {
                                            if (isSelecting) selection.toggle(item)
                                            else selection.start(item)
                                        }
                                    } else {
                                        null
                                    },
                                isSelected = selected?.containsKey(item.id),
                            )
                        }
                    }
                }
                if (uiState.isLoading || isWaitingForItems) FullScreenLoading()
            }
            if (showLetters) {
                Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                    AlphabetScroller(
                        onLetterSelected = {
                            isChangingLetter = true
                            viewModel.scrollToLetter(it)
                        },
                        selectedLetter = selectedLetter,
                        modifier =
                            Modifier.background(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                            ),
                        enabled = !isSelecting,
                    )
                }
            }
        }

        val activeFilterCount = uiState.currentFilters.activeCount
        if (isSelecting) {
            LibrarySelectionBar(
                state = selectionState,
                items = selectedItems,
                controller = selection,
                modifier =
                    Modifier.align(Alignment.BottomEnd)
                        .fillMaxWidth(if (isLandscapeWindow()) 0.5f else 1f)
                        .padding(bottom = playerClearance()),
            )
        } else if (!uiState.booksUnsupported) {
            FilterSortToolbar(
                modifier =
                    Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp + bottomClearance),
                onFilterClick =
                    if (uiState.filtersLocked) null
                    else {
                        {
                            viewModel.ensureFilterOptionsLoaded()
                            showFilterSheet = true
                        }
                    },
                filterActive = !uiState.filtersLocked && activeFilterCount > 0,
                filterCount = activeFilterCount,
                onSortClick = { showSortDialog = true },
                scrollBehavior = toolbarScroll,
                visible = !showSortDialog && !showFilterSheet,
                sortLabel = stringResource(uiState.currentSortBy.labelRes),
                onSurpriseClick = surpriseScope?.let { { surprise.open(it) } },
            )
        }
    }

    if (showSortDialog) {
        SortOptionsDialog(
            options =
                if (uiState.isGallery) {
                    gallerySortOptions(uiState.currentFilters.formats)
                } else {
                    librarySortOptions(uiState.libraryType, uiState.bookComposition)
                },
            current = uiState.currentSortBy,
            currentDescending = uiState.currentSortDescending,
            optionLabel = { stringResource(it.labelRes) },
            onDismiss = { showSortDialog = false },
            onSortSelected = { sortBy, descending ->
                viewModel.updateSort(sortBy, descending)
                showSortDialog = false
            },
        )
    }

    if (showFilterSheet) {
        LibraryFilterBottomSheet(
            filters = uiState.currentFilters,
            options = uiState.filterOptions,
            capabilities = libraryFilterCapabilities(uiState.libraryType, uiState.bookComposition),
            isLoadingOptions = uiState.isLoadingFilterOptions,
            onApply = { viewModel.updateFilters(it) },
            onDismiss = { showFilterSheet = false },
        )
    }

    EpisodeOverlayHandler(
        selectedEpisode = selectedEpisode,
        watchlistStatus = selectedEpisodeWatchlistStatus,
        downloadInfo = selectedEpisodeDownloadInfo,
        isDownloadAllowedByServer = isDownloadAllowedByServer,
        canDownloadOnNetwork = canDownloadOnNetwork,
        onClearSelection = { viewModel.clearSelectedEpisode() },
        onToggleFavorite = { viewModel.toggleEpisodeFavorite(it) },
        onToggleWatchlist = { viewModel.toggleEpisodeWatchlist(it) },
        onToggleWatched = { viewModel.toggleEpisodeWatched(it) },
        onNavigateToSeries = onSeriesClick,
        onNavigateToPerson = onPersonClick,
    )
}

private fun gallerySortOptions(formats: Set<LibraryFormatFilter>): List<SortBy> =
    if (LibraryFormatFilter.VIDEOS in formats) {
        listOf(
            SortBy.NAME,
            SortBy.RANDOM,
            SortBy.IMDB_RATING,
            SortBy.DATE_ADDED,
            SortBy.DATE_PLAYED,
            SortBy.PARENTAL_RATING,
            SortBy.PLAY_COUNT,
            SortBy.RELEASE_DATE,
            SortBy.RUNTIME,
        )
    } else {
        listOf(SortBy.NAME, SortBy.RANDOM, SortBy.DATE_ADDED)
    }

private fun librarySortOptions(
    type: CollectionType?,
    composition: BookLibraryComposition?,
): List<SortBy> =
    when {
        composition == BookLibraryComposition.AUDIOBOOKS ->
            listOf(
                SortBy.NAME,
                SortBy.RANDOM,
                SortBy.RELEASE_DATE,
                SortBy.DATE_ADDED,
                SortBy.DATE_PLAYED,
            )
        type == CollectionType.Books ->
            listOf(
                SortBy.NAME,
                SortBy.RANDOM,
                SortBy.RELEASE_DATE,
                SortBy.DATE_ADDED,
                SortBy.DATE_PLAYED,
                SortBy.SERIES_NUMBER,
            )
        type == CollectionType.MusicVideos ->
            listOf(
                SortBy.NAME,
                SortBy.RANDOM,
                SortBy.IMDB_RATING,
                SortBy.DATE_ADDED,
                SortBy.DATE_PLAYED,
                SortBy.PARENTAL_RATING,
                SortBy.PLAY_COUNT,
                SortBy.RELEASE_DATE,
                SortBy.RUNTIME,
            )
        else ->
            listOf(
                SortBy.NAME,
                SortBy.IMDB_RATING,
                SortBy.CRITIC_RATING,
                SortBy.PARENTAL_RATING,
                SortBy.DATE_ADDED,
                SortBy.DATE_PLAYED,
                SortBy.RELEASE_DATE,
            )
    }

private fun LibraryContentUiState.surpriseScope(): SurpriseScope? {
    val id = libraryId ?: return null
    if (filtersLocked || isStudioMode) return null
    val types =
        when (libraryType) {
            CollectionType.Movies -> setOf(SurpriseType.MOVIE)
            CollectionType.TvShows -> setOf(SurpriseType.SHOW)
            CollectionType.Mixed -> setOf(SurpriseType.MOVIE, SurpriseType.SHOW)
            CollectionType.HomeVideos,
            CollectionType.Photos,
            CollectionType.MusicVideos -> setOf(SurpriseType.VIDEO)
            CollectionType.Books ->
                when (bookComposition) {
                    BookLibraryComposition.AUDIOBOOKS -> setOf(SurpriseType.AUDIOBOOK)
                    BookLibraryComposition.MIXED -> setOf(SurpriseType.BOOK, SurpriseType.AUDIOBOOK)
                    else -> setOf(SurpriseType.BOOK)
                }
            else -> return null
        }
    return SurpriseScope.JellyfinLibrary(id, libraryName, types)
}
