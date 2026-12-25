package com.makd.afinity.ui.calendar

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
import com.makd.afinity.data.models.calendar.CalendarFilters
import com.makd.afinity.ui.components.AfinityToggleChip
import com.makd.afinity.ui.components.filter.FilterDialog

@Composable
internal fun CalendarFilterDialog(
    filters: CalendarFilters,
    showsRequested: Boolean,
    onApply: (CalendarFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    var working by remember { mutableStateOf(filters) }

    FilterDialog(
        onClearAll = { working = CalendarFilters() },
        onApply = {
            onApply(working)
            onDismiss()
        },
        clearAllEnabled = working.activeCount > 0,
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AfinityToggleChip(
                label = stringResource(R.string.section_episodes),
                selected = working.episodes,
                onSelectedChange = { working = working.copy(episodes = it) },
            )
            AfinityToggleChip(
                label = stringResource(R.string.section_movies),
                selected = working.movies,
                onSelectedChange = { working = working.copy(movies = it) },
            )
            AfinityToggleChip(
                label = stringResource(R.string.filter_favorites),
                selected = working.favorites,
                onSelectedChange = { working = working.copy(favorites = it) },
            )
            if (showsRequested || working.requested) {
                AfinityToggleChip(
                    label = stringResource(R.string.calendar_filter_requested),
                    selected = working.requested,
                    onSelectedChange = { working = working.copy(requested = it) },
                )
            }
        }
    }
}
