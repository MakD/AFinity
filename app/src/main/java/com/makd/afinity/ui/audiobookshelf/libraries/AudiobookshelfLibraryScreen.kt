package com.makd.afinity.ui.audiobookshelf.libraries

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.admin.abs.AbsLibraryMenu
import com.makd.afinity.ui.admin.abs.AbsLibraryPanels
import com.makd.afinity.ui.admin.abs.AbsSelectionPanel
import com.makd.afinity.ui.admin.abs.AbsSelectionTopBar
import com.makd.afinity.ui.admin.abs.EpisodeSelectionBar
import com.makd.afinity.ui.audiobookshelf.libraries.components.AudiobookCard
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AlphabetScroller
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.SortOptionsDialog
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.surprise.SurpriseScope
import com.makd.afinity.ui.surprise.surpriseSheet
import com.makd.afinity.ui.theme.CardDimensions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudiobookshelfLibraryScreen(
    onBackClick: () -> Unit,
    onNavigateToItem: (String) -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onAddPodcast: () -> Unit,
    onImportPodcasts: (source: String) -> Unit,
    onUpload: () -> Unit,
    onEditItems: (itemIds: List<String>) -> Unit,
    onShowMessage: (String) -> Unit,
    mainUiState: MainUiState,
    viewModel: AudiobookshelfLibraryViewModel,
) {
    val admin = viewModel.admin
    val adminState by admin.state.collectAsStateWithLifecycle()
    val selectedIds = adminState.selectedIds
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val loadFailed by viewModel.loadFailed.collectAsStateWithLifecycle()
    val display by viewModel.display.collectAsStateWithLifecycle()
    val displayItems = display.items
    val selectedLetter by viewModel.selectedLetter.collectAsStateWithLifecycle()
    val config by viewModel.currentConfig.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val filterOptions by viewModel.filterOptions.collectAsStateWithLifecycle()
    val isPodcastLibrary by viewModel.isPodcastLibrary.collectAsStateWithLifecycle()
    val playerClearance = playerClearance()
    val toolbarScroll = rememberFilterSortToolbarScrollBehavior()
    val surprise = surpriseSheet(onAudiobookshelfItemClick = onNavigateToItem)
    var showSortDialog by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()

    ScrollToTopOnOrderChange(display.orderVersion) { gridState.requestScrollToItem(0) }

    if (showSortDialog) {
        SortOptionsDialog(
            options = AbsItemSort.optionsFor(isPodcastLibrary),
            current = sort.sort.takeIf { it.availableFor(isPodcastLibrary) } ?: AbsItemSort.TITLE,
            currentDescending = sort.descending,
            optionLabel = { stringResource(it.labelRes) },
            onDismiss = { showSortDialog = false },
            onSortSelected = viewModel::setSort,
        )
    }

    if (showFilterSheet) {
        AbsFilterSheet(
            filters = filters,
            options = filterOptions,
            onApply = viewModel::setFilters,
            onDismiss = { showFilterSheet = false },
            progressOptions =
                if (isPodcastLibrary) AbsProgressFilter.withoutNotFinished
                else AbsProgressFilter.entries,
        )
    }

    BackHandler(enabled = selectedIds != null) { admin.endSelection() }

    AbsLibraryPanels(state = adminState, controller = admin, onShowMessage = onShowMessage)

    AfinityScreen(
        topBar = { backgroundOpacity ->
            if (selectedIds != null) {
                AbsSelectionTopBar(
                    state = adminState,
                    items = displayItems,
                    onClose = admin::endSelection,
                    onSelectAll = { admin.selectAll(displayItems.map { it.id }) },
                    onEdit = {
                        admin.endSelection()
                        onEditItems(selectedIds.toList())
                    },
                    onScan = admin::scan,
                    onOpen = admin::open,
                )
                return@AfinityScreen
            }
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(viewModel.libraryName) },
                onBackClick = onBackClick,
                backgroundOpacity = backgroundOpacity,
                onSearchClick = onSearchClick,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = mainUiState.userName,
                        imageUrl = mainUiState.userProfileImageUrl,
                    ),
                actions = {
                    AbsLibraryMenu(
                        state = adminState,
                        onAddPodcast = onAddPodcast,
                        onImportPodcasts = onImportPodcasts,
                        onExportPodcasts = admin::exportPodcasts,
                        onUpload = onUpload,
                    )
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding).nestedScroll(toolbarScroll)) {
            when {
                isLoading -> FullScreenLoading()

                loadFailed &&
                    displayItems.isEmpty() &&
                    display.letter == null &&
                    !filters.isActive ->
                    FullScreenError(
                        message = stringResource(R.string.error_load_content_generic),
                        actionText = stringResource(R.string.action_retry),
                        onActionClick = viewModel::retry,
                    )

                displayItems.isEmpty() && display.letter == null && filters.isActive -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        FullScreenEmpty(
                            title = stringResource(R.string.library_empty_title),
                            message = stringResource(R.string.filter_empty_filtered),
                            actionText = stringResource(R.string.action_clear_filter),
                            onActionClick = viewModel::clearFilters,
                        )
                    }
                }

                displayItems.isEmpty() && display.letter == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        FullScreenEmpty(
                            title = stringResource(R.string.library_empty_title),
                            message = stringResource(R.string.abs_no_items_in_library),
                        )
                    }
                }

                else -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (displayItems.isEmpty()) {
                                FullScreenEmpty(
                                    title = stringResource(R.string.library_empty_title),
                                    message =
                                        stringResource(
                                            R.string.library_empty_letter_fmt,
                                            display.letter.orEmpty(),
                                        ),
                                    modifier = Modifier.padding(top = 16.dp),
                                    actionText = stringResource(R.string.action_show_all),
                                    onActionClick = viewModel::clearLetterFilter,
                                )
                            } else {
                                val tvFocus = rememberTvGridFocus(gridState)
                                LazyVerticalGrid(
                                    columns = CardDimensions.gridCells(),
                                    state = gridState,
                                    modifier = Modifier.fillMaxSize().tvGridFocus(tvFocus),
                                    contentPadding =
                                        PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 16.dp,
                                            bottom = FAB_CONTENT_BOTTOM_PADDING + playerClearance,
                                        ),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(CardDimensions.RowGap),
                                    verticalArrangement =
                                        Arrangement.spacedBy(CardDimensions.GridRowGap),
                                ) {
                                    itemsIndexed(
                                        displayItems,
                                        key = { _, item -> item.id },
                                    ) { index, item ->
                                        TvGridCard(tvFocus, index) {
                                            AudiobookCard(
                                                item = item,
                                                imageBase = config?.imageBase,
                                                onClick = {
                                                    if (selectedIds == null) {
                                                        onNavigateToItem(item.id)
                                                    } else {
                                                        admin.toggleSelected(item.id)
                                                    }
                                                },
                                                onLongClick =
                                                    if (adminState.canSelect) {
                                                        {
                                                            if (selectedIds == null) {
                                                                admin.startSelection(item.id)
                                                            } else {
                                                                admin.toggleSelected(item.id)
                                                            }
                                                        }
                                                    } else {
                                                        null
                                                    },
                                                isSelected = selectedIds?.contains(item.id),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (selectedIds == null) {
                            Box(
                                modifier = Modifier.fillMaxHeight(),
                                contentAlignment = Alignment.Center,
                            ) {
                                AlphabetScroller(
                                    selectedLetter = selectedLetter,
                                    onLetterSelected = viewModel::onLetterSelected,
                                    modifier =
                                        Modifier.background(
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                            shape = MaterialTheme.shapes.small,
                                        ),
                                )
                            }
                        }
                    }
                }
            }

            if (selectedIds != null) {
                val canSetFinished = !adminState.isPodcast
                val canDelete = adminState.rights.canDelete
                val selectedItems = displayItems.filter { it.id in selectedIds }
                if (canSetFinished || canDelete) {
                    EpisodeSelectionBar(
                        count = selectedIds.size,
                        areAllFinished =
                            selectedItems.isNotEmpty() &&
                                selectedItems.all { it.userMediaProgress?.isFinished == true },
                        canSetFinished = selectedItems.any { it.id != admin.playingItemId() },
                        canDelete = canDelete,
                        onSetFinished = { admin.setFinished(displayItems, it) },
                        onDelete = { admin.open(AbsSelectionPanel.DELETE) },
                        modifier =
                            Modifier.align(Alignment.BottomEnd)
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                                )
                                .fillMaxWidth(if (isLandscapeWindow()) 0.5f else 1f)
                                .padding(bottom = playerClearance),
                        showsFinished = canSetFinished,
                    )
                }
            } else if (!isLoading && (displayItems.isNotEmpty() || filters.isActive)) {
                FilterSortToolbar(
                    modifier =
                        Modifier.align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp + playerClearance),
                    onFilterClick = { showFilterSheet = true },
                    filterActive = filters.isActive,
                    filterCount = filters.activeCount,
                    onSortClick = { showSortDialog = true },
                    scrollBehavior = toolbarScroll,
                    onSurpriseClick =
                        if (surprise.isAvailable) {
                            {
                                surprise.open(
                                    SurpriseScope.AudiobookshelfLibrary(
                                        id = viewModel.libraryId,
                                        name = viewModel.libraryName,
                                        isPodcast = isPodcastLibrary,
                                    ),
                                )
                            }
                        } else {
                            null
                        },
                )
            }
        }
    }
}

@Composable
internal fun ScrollToTopOnOrderChange(orderVersion: Int, scrollToTop: () -> Unit) {
    var seenVersion by rememberSaveable { mutableIntStateOf(orderVersion) }
    SideEffect {
        if (orderVersion != seenVersion) {
            seenVersion = orderVersion
            scrollToTop()
        }
    }
}
