package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.theme.CardDimensions

private const val ROWS_AHEAD = 2

private class RowsAheadWindow(private val state: LazyGridState) : LazyLayoutCacheWindow {
    override fun Density.calculateAheadWindow(viewport: Int): Int =
        Snapshot.withoutReadObservation {
            val rowHeight = state.layoutInfo.visibleItemsInfo.maxOfOrNull { it.size.height } ?: 0
            rowHeight * ROWS_AHEAD
        }
}

@Composable
fun PaginatedMediaGrid(
    items: LazyPagingItems<AfinityItem>,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    columns: GridCells = CardDimensions.gridCells(),
    cellWidth: GridCellWidth = rememberGridCellWidth(),
    placeholderContent: (@Composable () -> Unit)? = null,
    itemContent: @Composable (AfinityItem) -> Unit,
) {
    val tvFocus = rememberTvGridFocus(state)
    LazyVerticalGrid(
        columns = cellWidth.track(columns),
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
        modifier = modifier.tvGridFocus(tvFocus),
        cacheWindow = remember(state) { RowsAheadWindow(state) },
    ) {
        items(
            count = items.itemCount,
            key = items.itemKey { it.id },
            contentType = items.itemContentType { "card" },
        ) { index ->
            val item = items[index]
            if (item != null) {
                TvGridCard(tvFocus, index) { itemContent(item) }
            } else {
                placeholderContent?.invoke()
            }
        }

        items.apply {
            when {
                loadState.append is LoadState.Loading -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(80.dp).padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        }
                    }
                }
                loadState.append is LoadState.Error -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(80.dp).padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Button(onClick = { retry() }) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                }
            }
        }
    }
}
