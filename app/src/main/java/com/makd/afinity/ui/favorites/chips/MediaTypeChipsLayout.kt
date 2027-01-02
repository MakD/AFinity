package com.makd.afinity.ui.favorites.chips

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.SelectableChipRow
import com.makd.afinity.ui.components.SortOptionsDialog
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.library.LibraryFilterBottomSheet
import com.makd.afinity.ui.library.LibraryFilterCapabilities
import com.makd.afinity.ui.theme.CardDimensions

@Composable
internal fun MediaTypeChipsLayout(
    view: MediaTypeChipsView<*>,
    capabilities: LibraryFilterCapabilities?,
    isEmpty: Boolean,
    playerClearance: Dp,
    chips: MediaTypeChipsState,
    chipFacts: MediaTypeFactsState,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val types = view.types
    val selected = view.selected
    val options = view.options
    val facts = view.facts
    val onSelect = chips::select
    val onOptionsChange = { changed: MediaTypeOptions -> chips.setOptions(selected, changed) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    val toolbarScroll = rememberFilterSortToolbarScrollBehavior()
    val gridKey =
        "${selected.name} ${options.sort.name} ${options.descending} ${options.filters.hashCode()}"
    val showsChips = types.size > 1
    val hasToolbar = selected.sorts.isNotEmpty()
    val neededFacts = remember(selected, options.filters) { options.filters.factTasks(selected) }
    val missingFacts = neededFacts - facts.facts.loaded
    val waitsForFacts = missingFacts.isNotEmpty()

    LaunchedEffect(selected, view.ids, options.filters) {
        chipFacts.loadFor(selected, view.ids, options.filters)
    }

    LaunchedEffect(gridKey) {
        toolbarScroll.state.offset = 0f
        toolbarScroll.state.contentOffset = 0f
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (showsChips) {
            SelectableChipRow(
                options = types,
                selected = selected,
                label = { stringResource(it.labelRes) },
                onSelect = onSelect,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f).nestedScroll(toolbarScroll)) {
            if (missingFacts.any { it in facts.failed }) {
                FullScreenError(
                    message = stringResource(R.string.error_content_unavailable_server),
                    actionText = stringResource(R.string.action_retry),
                    onActionClick = {
                        chipFacts.loadFor(selected, view.ids, options.filters)
                    },
                )
            } else if (waitsForFacts) {
                FullScreenLoading()
            } else if (isEmpty) {
                FullScreenEmpty(
                    title = stringResource(R.string.library_empty_title),
                    message = stringResource(R.string.filter_empty_filtered),
                    actionText = stringResource(R.string.action_clear_filter),
                    onActionClick = { onOptionsChange(options.copy(filters = LibraryFilters())) },
                )
            } else {
                key(gridKey) {
                    content(
                        PaddingValues(
                            start = CardDimensions.RowGutter,
                            top = if (showsChips) 8.dp else 16.dp,
                            end = CardDimensions.RowGutter,
                            bottom =
                                (if (hasToolbar) FAB_CONTENT_BOTTOM_PADDING else 16.dp) +
                                    playerClearance,
                        ),
                    )
                }
            }
            if (hasToolbar) {
                val filterCount = options.filters.activeCount
                FilterSortToolbar(
                    modifier =
                        Modifier.align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp + playerClearance),
                    onFilterClick =
                        if (capabilities != null) {
                            {
                                chipFacts.loadForSheet(selected, view.ids, options.filters)
                                showFilterDialog = true
                            }
                        } else {
                            null
                        },
                    filterActive = filterCount > 0,
                    filterCount = filterCount,
                    onSortClick = { showSortDialog = true },
                    scrollBehavior = toolbarScroll,
                    sortLabel = stringResource(options.sort.labelRes),
                )
            }
        }
    }

    if (showSortDialog) {
        SortOptionsDialog(
            options = selected.sorts,
            current = options.sort,
            currentDescending = options.descending,
            optionLabel = { stringResource(it.labelRes) },
            onDismiss = { showSortDialog = false },
            onSortSelected = { sort, descending ->
                onOptionsChange(options.copy(sort = sort, descending = descending))
            },
        )
    }

    if (showFilterDialog && capabilities != null) {
        LibraryFilterBottomSheet(
            filters = options.filters,
            options = view.available,
            capabilities = capabilities,
            isLoadingOptions = facts.isLoading,
            onApply = { onOptionsChange(options.copy(filters = it)) },
            onDismiss = { showFilterDialog = false },
        )
    }
}
