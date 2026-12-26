package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.scaledLandscapeWidth

@Composable
fun MediaCategoryGrid(
    items: List<AfinityItem>,
    landscape: Boolean,
    widthSizeClass: WindowWidthSizeClass,
    playerClearance: Dp,
    onItemClick: (AfinityItem) -> Unit,
    modifier: Modifier = Modifier,
    initialSortBy: SortBy = SortBy.NAME,
) {
    var showSortDialog by remember { mutableStateOf(false) }
    var sortBy by remember { mutableStateOf(initialSortBy) }
    var descending by remember { mutableStateOf(false) }

    val sortedItems =
        remember(items, sortBy, descending) { items.sortedForCategory(sortBy, descending) }
    val toolbarScroll = rememberFilterSortToolbarScrollBehavior()

    Box(modifier = modifier.fillMaxSize().nestedScroll(toolbarScroll)) {
        MediaItemsGrid(
            items = sortedItems,
            landscape = landscape,
            widthSizeClass = widthSizeClass,
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    top = 16.dp,
                    end = 16.dp,
                    bottom = FAB_CONTENT_BOTTOM_PADDING + playerClearance,
                ),
            onItemClick = onItemClick,
        )

        FilterSortToolbar(
            modifier =
                Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp + playerClearance),
            onSortClick = { showSortDialog = true },
            scrollBehavior = toolbarScroll,
            sortLabel = stringResource(categorySortLabel(sortBy)),
        )
    }

    if (showSortDialog) {
        SortOptionsDialog(
            options = CategorySortOptions,
            current = sortBy,
            currentDescending = descending,
            optionLabel = { stringResource(categorySortLabel(it)) },
            onDismiss = { showSortDialog = false },
            onSortSelected = { selected, isDescending ->
                sortBy = selected
                descending = isDescending
                showSortDialog = false
            },
        )
    }
}

@Composable
internal fun MediaItemsGrid(
    items: List<AfinityItem>,
    landscape: Boolean,
    widthSizeClass: WindowWidthSizeClass,
    contentPadding: PaddingValues,
    onItemClick: (AfinityItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cellWidth = rememberGridCellWidth()
    val gridState = rememberLazyGridState()
    val tvFocus = rememberTvGridFocus(gridState)

    LazyVerticalGrid(
        columns =
            cellWidth.track(
                if (landscape) CardDimensions.landscapeGridCells() else CardDimensions.gridCells(),
            ),
        modifier = modifier.fillMaxSize().tvGridFocus(tvFocus),
        state = gridState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
    ) {
        itemsIndexed(items = items, key = { _, item -> item.id }) { index, item ->
            TvGridCard(tvFocus, index, closesGap()) {
                if (landscape) {
                    ContinueWatchingCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        cardWidth = widthSizeClass.scaledLandscapeWidth,
                        fillWidth = true,
                    )
                } else {
                    MediaItemGridCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        artworkWidth = cellWidth.orElse(GridCardArtworkFallbackWidth),
                    )
                }
            }
        }
    }
}

private fun List<AfinityItem>.sortedForCategory(
    sortBy: SortBy,
    descending: Boolean,
): List<AfinityItem> {
    val comparator: Comparator<AfinityItem> =
        when (sortBy) {
            SortBy.IMDB_RATING -> compareBy { ratingKey(it) }
            SortBy.DATE_ADDED -> compareBy { dateAddedKey(it) }
            SortBy.RELEASE_DATE -> compareBy { releaseYearKey(it) }
            else -> compareBy { it.name.lowercase() }
        }
    return if (descending) sortedWith(comparator.reversed()) else sortedWith(comparator)
}

private fun ratingKey(item: AfinityItem): Float? =
    when (item) {
        is AfinityMovie -> item.communityRating
        is AfinityShow -> item.communityRating
        is AfinityBoxSet -> item.communityRating
        is AfinityEpisode -> item.communityRating
        else -> null
    }

private fun dateAddedKey(item: AfinityItem): java.time.LocalDateTime? =
    when (item) {
        is AfinityMovie -> item.dateCreated
        is AfinityShow -> item.dateCreated
        else -> null
    }

private fun releaseYearKey(item: AfinityItem): Int? =
    when (item) {
        is AfinityMovie -> item.productionYear
        is AfinityShow -> item.productionYear
        is AfinitySeason -> item.productionYear
        is AfinityBoxSet -> item.productionYear
        else -> null
    }

private val CategorySortOptions =
    listOf(SortBy.NAME, SortBy.IMDB_RATING, SortBy.DATE_ADDED, SortBy.RELEASE_DATE)

private fun categorySortLabel(sortBy: SortBy): Int =
    when (sortBy) {
        SortBy.IMDB_RATING -> R.string.sort_option_imdb
        SortBy.DATE_ADDED -> R.string.sort_option_date_added
        SortBy.RELEASE_DATE -> R.string.sort_option_release_date
        else -> R.string.sort_option_title
    }
