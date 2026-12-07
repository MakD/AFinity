@file:OptIn(ExperimentalMaterial3Api::class)
@file:UnstableApi

package com.makd.afinity.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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
import com.makd.afinity.ui.components.RadioOptionRow
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.bottomClearance
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.components.rememberGridCellWidth
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.theme.CardDimensions

@Composable
fun LibraryContentScreen(
    onBackClick: () -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onFolderClick: (folder: AfinityItem, gallery: Boolean) -> Unit,
    onSeriesClick: (String) -> Unit,
    onPersonClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryContentViewModel = hiltViewModel(),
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

    AfinityScreen(
        topBar = { backgroundOpacity ->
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
        Box(modifier = Modifier.fillMaxSize().nestedScroll(toolbarScroll)) {
            Column(modifier = Modifier.fillMaxSize()) {
                when {
                    uiState.isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            FullScreenLoading()
                        }
                    }

                    uiState.error != null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            FullScreenError(message = uiState.error)
                        }
                    }

                    lazyPagingItems.itemCount == 0 &&
                        lazyPagingItems.loadState.refresh is LoadState.Error -> {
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

                    lazyPagingItems.itemCount == 0 &&
                        lazyPagingItems.loadState.refresh !is LoadState.Loading -> {
                        val selectedLetter = uiState.selectedLetter
                        if (selectedLetter != null) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier =
                                        Modifier.weight(1f).fillMaxSize().padding(top = 16.dp),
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
                                Box(
                                    modifier = Modifier.fillMaxHeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AlphabetScroller(
                                        onLetterSelected = { viewModel.scrollToLetter(it) },
                                        selectedLetter = uiState.selectedLetter,
                                        modifier =
                                            Modifier.background(
                                                MaterialTheme.colorScheme.surface.copy(
                                                    alpha = 0.8f,
                                                ),
                                            ),
                                    )
                                }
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
                        Row(modifier = Modifier.fillMaxSize()) {
                            val gridCellWidth = rememberGridCellWidth()
                            PaginatedMediaGrid(
                                items = lazyPagingItems,
                                state = gridState,
                                modifier = Modifier.weight(1f),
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
                                    artworkWidth =
                                        gridCellWidth.orElse(GridCardArtworkFallbackWidth),
                                    audiobookFrame =
                                        if (uiState.bookComposition == BookLibraryComposition.MIXED)
                                            AudiobookCardFrame.LETTERBOX
                                        else AudiobookCardFrame.SQUARE,
                                    onClick = {
                                        when (item) {
                                            is AfinityEpisode -> viewModel.selectEpisode(item)
                                            is AfinityVideo -> playVideo(item)
                                            is AfinityFolder -> onFolderClick(item, false)

                                            else -> onItemClick(item)
                                        }
                                    },
                                )
                            }
                            if (uiState.currentSortBy == SortBy.NAME) {
                                Box(
                                    modifier = Modifier.fillMaxHeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AlphabetScroller(
                                        onLetterSelected = { viewModel.scrollToLetter(it) },
                                        selectedLetter = uiState.selectedLetter,
                                        modifier =
                                            Modifier.background(
                                                MaterialTheme.colorScheme.surface.copy(
                                                    alpha = 0.8f,
                                                ),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val activeFilterCount = uiState.currentFilters.activeCount
            if (!showSortDialog && !showFilterSheet) {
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
                )
            }
        }
    }

    if (showSortDialog) {
        SortDialog(
            options =
                if (uiState.isGallery) {
                    gallerySortOptions(uiState.currentFilters.formats)
                } else {
                    librarySortOptions(uiState.libraryType, uiState.bookComposition)
                },
            currentSortBy = uiState.currentSortBy,
            currentSortDescending = uiState.currentSortDescending,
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
                SortBy.PARENTAL_RATING,
                SortBy.DATE_ADDED,
                SortBy.DATE_PLAYED,
                SortBy.RELEASE_DATE,
            )
    }

@Composable
private fun SortDialog(
    options: List<SortBy>,
    currentSortBy: SortBy,
    currentSortDescending: Boolean,
    onDismiss: () -> Unit,
    onSortSelected: (SortBy, Boolean) -> Unit,
) {
    var isAscending by remember { mutableStateOf(!currentSortDescending) }
    var selectedSort by remember { mutableStateOf(currentSortBy) }
    val maxDialogHeight = windowHeightDp() * 0.92f

    Dialog(
        onDismissRequest = {
            onSortSelected(selectedSort, !isAscending)
            onDismiss()
        },
        properties = afinityDialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier =
                Modifier.fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .heightIn(max = maxDialogHeight)
                    .padding(16.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier =
                        Modifier.weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.sort_title),
                        style =
                            MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )

                    Spacer(Modifier.height(16.dp))

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = isAscending,
                            onClick = { isAscending = true },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) {
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.sort_ascending))
                        }

                        SegmentedButton(
                            selected = !isAscending,
                            onClick = { isAscending = false },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) {
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.sort_descending))
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        options.forEach { sortBy ->
                            RadioOptionRow(
                                label = stringResource(sortBy.labelRes),
                                selected = selectedSort == sortBy,
                                onClick = { selectedSort = sortBy },
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = {
                            onSortSelected(selectedSort, !isAscending)
                            onDismiss()
                        },
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
        }
    }
}
