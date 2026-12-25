package com.makd.afinity.ui.favorites.chips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.ui.components.AfinityToggleChip
import com.makd.afinity.ui.components.filter.FilterAccordionSection
import com.makd.afinity.ui.components.filter.FilterDialog

@Composable
internal fun MediaTypeFilterDialog(
    filters: LibraryFilters,
    genres: List<String>,
    onApply: (LibraryFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    var working by remember { mutableStateOf(filters) }
    var statusExpanded by remember { mutableStateOf(true) }
    var genresExpanded by remember { mutableStateOf(filters.genres.isNotEmpty()) }
    val anyLabel = stringResource(R.string.discover_filter_any)
    val playedLabel = stringResource(R.string.filter_played)
    val unplayedLabel = stringResource(R.string.filter_unplayed)
    val resumableLabel = stringResource(R.string.filter_resumable)

    FilterDialog(
        onClearAll = { working = LibraryFilters() },
        onApply = {
            onApply(working)
            onDismiss()
        },
        clearAllEnabled = !working.isEmpty,
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        FilterAccordionSection(
            title = stringResource(R.string.library_filter_status),
            summary =
                listOfNotNull(
                        playedLabel.takeIf { working.played },
                        unplayedLabel.takeIf { working.unplayed },
                        resumableLabel.takeIf { working.resumable },
                    )
                    .joinToString(", ")
                    .ifEmpty { anyLabel },
            expanded = statusExpanded,
            onToggle = { statusExpanded = !statusExpanded },
        ) {
            FilterChips {
                AfinityToggleChip(
                    label = playedLabel,
                    selected = working.played,
                    onSelectedChange = { working = working.copy(played = it, unplayed = false) },
                )
                AfinityToggleChip(
                    label = unplayedLabel,
                    selected = working.unplayed,
                    onSelectedChange = { working = working.copy(unplayed = it, played = false) },
                )
                AfinityToggleChip(
                    label = resumableLabel,
                    selected = working.resumable,
                    onSelectedChange = { working = working.copy(resumable = it) },
                )
            }
        }

        if (genres.isNotEmpty()) {
            FilterAccordionSection(
                title = stringResource(R.string.library_filter_genres),
                summary =
                    genres.filter { it in working.genres }.joinToString(", ").ifEmpty { anyLabel },
                expanded = genresExpanded,
                onToggle = { genresExpanded = !genresExpanded },
            ) {
                FilterChips {
                    genres.forEach { genre ->
                        AfinityToggleChip(
                            label = genre,
                            selected = genre in working.genres,
                            onSelectedChange = { selected ->
                                working =
                                    working.copy(
                                        genres =
                                            if (selected) working.genres + genre
                                            else working.genres - genre,
                                    )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChips(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}
