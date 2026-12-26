package com.makd.afinity.ui.watchlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.MediaItemsGrid
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.closesGap
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.favorites.chips.MediaTypeChip
import com.makd.afinity.ui.favorites.chips.MediaTypeChipsLayout
import com.makd.afinity.ui.favorites.chips.MediaTypeChipsView
import com.makd.afinity.ui.favorites.chips.MediaTypeFactsEntry
import com.makd.afinity.ui.favorites.chips.SavedMediaTypeChips
import com.makd.afinity.ui.favorites.chips.arrangedBy
import com.makd.afinity.ui.favorites.chips.mediaTypeChipsView
import com.makd.afinity.ui.requests.DiscoverMediaCard
import com.makd.afinity.ui.requests.SeerrImages
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.scaledPortraitWidth

private const val SEERR_LOAD_AHEAD = 5

private val WatchlistTypes =
    listOf(
        MediaTypeChip.BOXSETS,
        MediaTypeChip.MOVIES,
        MediaTypeChip.SHOWS,
        MediaTypeChip.SEASONS,
        MediaTypeChip.EPISODES,
    )

@Composable
internal fun WatchlistChips(
    seerrItems: List<SearchResultItem>,
    isSeerrLoading: Boolean,
    widthSizeClass: WindowWidthSizeClass,
    viewModel: WatchlistViewModel,
    onItemClick: (AfinityItem) -> Unit,
    onNavigateToSeerrMedia: (SearchResultItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(isSeerrLoading) {
        if (!isSeerrLoading && seerrItems.isEmpty()) viewModel.loadMoreSeerrItems()
    }

    val view = viewModel.chipsView.collectAsStateWithLifecycle().value ?: return
    val selected = view.selected
    val arranged = view.content
    val showsSeerrGrid = selected == MediaTypeChip.NOT_IN_LIBRARY

    MediaTypeChipsLayout(
        view = view,
        capabilities = selected.filters?.copy(watchlist = false),
        isEmpty = !showsSeerrGrid && arranged.isEmpty(),
        playerClearance = playerClearance(),
        chips = viewModel.chips,
        chipFacts = viewModel.chipFacts,
        modifier = modifier,
    ) { contentPadding ->
        when {
            !showsSeerrGrid -> {
                val isEpisodes = selected == MediaTypeChip.EPISODES
                MediaItemsGrid(
                    items = arranged,
                    landscape = isEpisodes,
                    widthSizeClass = widthSizeClass,
                    contentPadding = contentPadding,
                    onItemClick = { item ->
                        if (isEpisodes) viewModel.selectEpisode(item as AfinityEpisode)
                        else onItemClick(item)
                    },
                )
            }

            else ->
                Box(modifier = Modifier.fillMaxSize().loadingFade()) {
                    if (seerrItems.isEmpty()) {
                        FullScreenLoading()
                    } else {
                        SeerrImages {
                            SeerrWatchlistGrid(
                                items = seerrItems,
                                widthSizeClass = widthSizeClass,
                                contentPadding = contentPadding,
                                onItemClick = onNavigateToSeerrMedia,
                                onItemVisible = viewModel::onSeerrItemVisible,
                                onEndReached = viewModel::loadMoreSeerrItems,
                            )
                        }
                    }
                }
        }
    }
}

@Composable
private fun SeerrWatchlistGrid(
    items: List<SearchResultItem>,
    widthSizeClass: WindowWidthSizeClass,
    contentPadding: PaddingValues,
    onItemClick: (SearchResultItem) -> Unit,
    onItemVisible: (SearchResultItem) -> Unit,
    onEndReached: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    val tvFocus = rememberTvGridFocus(gridState)
    LazyVerticalGrid(
        columns = CardDimensions.gridCells(),
        modifier = Modifier.fillMaxSize().tvGridFocus(tvFocus),
        state = gridState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
    ) {
        itemsIndexed(items = items, key = { _, item -> "${item.mediaType}_${item.id}" }) {
            index,
            item ->
            LaunchedEffect(item.mediaType, item.id) { onItemVisible(item) }
            if (index >= items.size - SEERR_LOAD_AHEAD) {
                LaunchedEffect(items.size) { onEndReached() }
            }
            TvGridCard(tvFocus, index, closesGap()) {
                DiscoverMediaCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    cardWidth = widthSizeClass.scaledPortraitWidth,
                    fillWidth = true,
                )
            }
        }
    }
}

internal fun WatchlistUiState.chipsView(
    saved: SavedMediaTypeChips,
    entries: Map<MediaTypeChip, MediaTypeFactsEntry>,
    showsSeerr: Boolean,
): MediaTypeChipsView<List<AfinityItem>>? =
    mediaTypeChipsView(
        types =
            buildList {
                addAll(WatchlistTypes.filter { itemsFor(it).isNotEmpty() })
                if (showsSeerr) add(MediaTypeChip.NOT_IN_LIBRARY)
            },
        saved = saved,
        entries = entries,
        itemsFor = { itemsFor(it) },
        arrange = { type, options, facts -> itemsFor(type).arrangedBy(options, facts) },
    )

private fun WatchlistUiState.itemsFor(type: MediaTypeChip): List<AfinityItem> =
    when (type) {
        MediaTypeChip.BOXSETS -> boxSets
        MediaTypeChip.MOVIES -> movies
        MediaTypeChip.SHOWS -> shows
        MediaTypeChip.SEASONS -> seasons
        MediaTypeChip.EPISODES -> episodes
        else -> emptyList()
    }
