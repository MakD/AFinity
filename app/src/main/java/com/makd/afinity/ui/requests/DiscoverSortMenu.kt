package com.makd.afinity.ui.requests

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.MovieSortField
import com.makd.afinity.data.models.jellyseerr.TvSortField
import com.makd.afinity.ui.components.SortOptionsDialog

@Composable
private fun movieSortFieldLabel(field: MovieSortField): String =
    when (field) {
        MovieSortField.POPULARITY -> stringResource(R.string.sort_option_popularity)
        MovieSortField.RELEASE_DATE -> stringResource(R.string.sort_option_release_date)
        MovieSortField.RATING -> stringResource(R.string.sort_option_rating)
        MovieSortField.TITLE -> stringResource(R.string.sort_option_title)
    }

@Composable
private fun tvSortFieldLabel(field: TvSortField): String =
    when (field) {
        TvSortField.POPULARITY -> stringResource(R.string.sort_option_popularity)
        TvSortField.FIRST_AIR_DATE -> stringResource(R.string.sort_option_release_date)
        TvSortField.RATING -> stringResource(R.string.sort_option_rating)
        TvSortField.TITLE -> stringResource(R.string.sort_option_title)
    }

@Composable
fun MovieDiscoverSortDialog(
    currentField: MovieSortField,
    currentDescending: Boolean,
    onDismiss: () -> Unit,
    onSortSelected: (MovieSortField, Boolean) -> Unit,
) {
    SortOptionsDialog(
        options = MovieSortField.entries,
        current = currentField,
        currentDescending = currentDescending,
        optionLabel = { movieSortFieldLabel(it) },
        onDismiss = onDismiss,
        onSortSelected = onSortSelected,
    )
}

@Composable
fun TvDiscoverSortDialog(
    currentField: TvSortField,
    currentDescending: Boolean,
    onDismiss: () -> Unit,
    onSortSelected: (TvSortField, Boolean) -> Unit,
) {
    SortOptionsDialog(
        options = TvSortField.entries,
        current = currentField,
        currentDescending = currentDescending,
        optionLabel = { tvSortFieldLabel(it) },
        onDismiss = onDismiss,
        onSortSelected = onSortSelected,
    )
}
