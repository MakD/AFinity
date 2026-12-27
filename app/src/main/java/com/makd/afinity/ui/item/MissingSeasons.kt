package com.makd.afinity.ui.item

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.jellyseerr.SeerrSeasonEntry
import com.makd.afinity.data.models.jellyseerr.SeerrSeasonStatus
import com.makd.afinity.data.models.jellyseerr.seerrMissingSeasons
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.ui.requests.SeerrRequestDialogViewModel
import com.makd.afinity.ui.requests.canRequest

@Immutable
class MissingSeasons(
    val seasons: List<SeerrSeasonEntry>,
    val showPosterUrl: String?,
    val onClick: (SeerrSeasonEntry) -> Unit,
)

@Composable
internal fun rememberMissingSeasons(
    uiState: ItemDetailUiState,
    onNavigateToSeerrMedia: (SearchResultItem) -> Unit,
): MissingSeasons? {
    val show = uiState.seerrShow ?: return null
    val requestDialogViewModel: SeerrRequestDialogViewModel = hiltViewModel()
    val currentUser by requestDialogViewModel.currentUser.collectAsStateWithLifecycle()
    val openInSeerr by rememberUpdatedState(onNavigateToSeerrMedia)
    val canRequest = currentUser.canRequest(MediaType.TV)

    return remember(show, uiState.seasons, canRequest, requestDialogViewModel) {
        val owned = uiState.seasons.filterNot { it.missing }.mapTo(HashSet()) { it.indexNumber }
        val missing = seerrMissingSeasons(show, owned, canRequest)
        if (missing.isEmpty()) return@remember null
        MissingSeasons(
            seasons = missing,
            showPosterUrl = show.getPosterUrl(),
            onClick = { season ->
                if (season.status == SeerrSeasonStatus.REQUESTABLE) {
                    requestDialogViewModel.showSeasonRequest(show, season.seasonNumber)
                } else {
                    openInSeerr(
                        SearchResultItem(
                            id = show.id,
                            mediaType = MediaType.TV.toApiString(),
                            name = show.title ?: show.name,
                            posterPath = show.posterPath,
                            backdropPath = show.backdropPath,
                        ),
                    )
                }
            },
        )
    }
}

internal sealed interface SeasonRowEntry {
    val key: String
    val number: Int

    data class Library(val season: AfinitySeason) : SeasonRowEntry {
        override val key = season.id.toString()
        override val number = season.indexNumber
    }

    data class Seerr(val season: SeerrSeasonEntry) : SeasonRowEntry {
        override val key = "seerr_season_${season.seasonNumber}"
        override val number = season.seasonNumber
    }
}

internal fun seasonRowEntries(
    seasons: List<AfinitySeason>,
    missing: List<SeerrSeasonEntry>,
): List<SeasonRowEntry> {
    val missingNumbers = missing.mapTo(HashSet()) { it.seasonNumber }
    val row = mutableListOf<SeasonRowEntry>()
    seasons
        .filterNot { it.missing && it.indexNumber in missingNumbers }
        .mapTo(row) { SeasonRowEntry.Library(it) }
    missing.forEach { season ->
        val previous = row.indexOfLast { it.number in 1 until season.seasonNumber }
        val next = row.indexOfFirst { it.number > season.seasonNumber }
        val position =
            when {
                previous >= 0 -> previous + 1
                next >= 0 -> next
                else -> row.size
            }
        row.add(position, SeasonRowEntry.Seerr(season))
    }
    return row
}
