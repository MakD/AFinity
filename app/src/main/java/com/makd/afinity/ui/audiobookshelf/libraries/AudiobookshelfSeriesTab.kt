package com.makd.afinity.ui.audiobookshelf.libraries

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AudiobookshelfSeries
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.ui.audiobookshelf.libraries.components.AudiobookCard
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth

@Composable
fun AudiobookshelfSeriesTab(
    seriesList: List<AudiobookshelfSeries>,
    serverUrl: String?,
    onItemClick: (LibraryItem) -> Unit,
    isLoading: Boolean,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    filtersActive: Boolean = false,
    onClearFilters: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    hasError: Boolean = false,
    onRetry: () -> Unit = {},
) {
    when {
        isLoading -> {
            FullScreenLoading(modifier = modifier)
        }

        seriesList.isEmpty() && hasError -> {
            FullScreenError(
                message = stringResource(R.string.error_load_content_generic),
                actionText = stringResource(R.string.action_retry),
                onActionClick = onRetry,
                modifier = modifier,
            )
        }

        seriesList.isEmpty() && filtersActive -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                FullScreenEmpty(
                    title = stringResource(R.string.abs_no_series_found),
                    message = stringResource(R.string.filter_empty_filtered),
                    actionText = stringResource(R.string.action_clear_filter),
                    onActionClick = onClearFilters,
                )
            }
        }

        seriesList.isEmpty() -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.abs_no_series_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        else -> {
            val cardWidth = widthSizeClass.portraitWidth
            val fixedRowHeight =
                CardDimensions.rowHeight(
                    cardWidth,
                    CardDimensions.ASPECT_RATIO_SQUARE,
                    metadataHeight = CardDimensions.subtitleLine,
                )
            val playerClearance = playerClearance()

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                state = listState,
                contentPadding =
                    PaddingValues(bottom = FAB_CONTENT_BOTTOM_PADDING + playerClearance),
            ) {
                items(items = seriesList, key = { it.id }) { series ->
                    Column {
                        Spacer(modifier = Modifier.height(24.dp))
                        Column(modifier = Modifier.padding(horizontal = CardDimensions.RowGutter)) {
                            Text(
                                text = series.name,
                                style = afinitySectionTitleStyle(),
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(bottom = 16.dp),
                            )

                            CardRow(modifier = Modifier.height(fixedRowHeight)) {
                                items(
                                    items = series.books,
                                    key = { item -> "${series.id}_${item.id}" },
                                ) { item ->
                                    AudiobookCard(
                                        item = item,
                                        serverUrl = serverUrl,
                                        onClick = { onItemClick(item) },
                                        modifier = Modifier.width(cardWidth),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
