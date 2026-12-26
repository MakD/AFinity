package com.makd.afinity.ui.favorites.chips

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.ui.components.AfinitySelectableChip
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.SortOptionsDialog
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.library.LibraryFilterBottomSheet
import com.makd.afinity.ui.library.LibraryFilterCapabilities
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.forgetRowOnTvFocus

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
            MediaTypeChipRow(types = types, selected = selected, onSelect = onSelect)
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
                            start = 16.dp,
                            top = if (showsChips) 8.dp else 16.dp,
                            end = 16.dp,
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

@Composable
private fun MediaTypeChipRow(
    types: List<MediaTypeChip>,
    selected: MediaTypeChip,
    onSelect: (MediaTypeChip) -> Unit,
) {
    val isTelevision = LocalIsTelevision.current
    val selectedFocus = remember { FocusRequester() }
    val selectedVisibility = remember { BringIntoViewRequester() }

    LaunchedEffect(selected) {
        withFrameNanos {}
        selectedVisibility.bringIntoView()
    }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .forgetRowOnTvFocus()
                .focusProperties {
                    if (isTelevision) onEnter = { selectedFocus.requestFocus() }
                }
                .focusGroup()
                .horizontalScroll(rememberScrollState())
                .padding(start = 12.dp, top = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        types.forEach { type ->
            key(type) {
                val isSelected = type == selected
                AfinitySelectableChip(
                    text = stringResource(type.labelRes),
                    isSelected = isSelected,
                    onClick = { onSelect(type) },
                    modifier =
                        if (isSelected) {
                            Modifier.bringIntoViewRequester(selectedVisibility)
                                .padding(horizontal = 4.dp)
                                .focusRequester(selectedFocus)
                        } else {
                            Modifier.padding(horizontal = 4.dp)
                        },
                )
            }
        }
    }
}
