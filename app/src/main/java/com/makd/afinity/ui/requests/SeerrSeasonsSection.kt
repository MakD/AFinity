package com.makd.afinity.ui.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.SeerrSeasonEntry
import com.makd.afinity.data.models.jellyseerr.SeerrSeasonStatus
import com.makd.afinity.ui.components.CardPill
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.formatRuntimeMinutes
import com.makd.afinity.ui.item.components.shared.DetailSectionTitle
import com.makd.afinity.ui.item.components.shared.SeasonPosterCard
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth

private const val SEASON_POSTER_BASE = "https://image.tmdb.org/t/p/w342"

@Composable
fun SeerrSeasonsSection(
    seasons: List<SeerrSeasonEntry>,
    showPosterUrl: String?,
    widthSizeClass: WindowWidthSizeClass,
    onSeasonClick: (SeerrSeasonEntry) -> Unit,
    isClickable: (SeerrSeasonEntry) -> Boolean,
) {
    if (seasons.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
        DetailSectionTitle(text = stringResource(R.string.seasons_title))

        val cardWidth = widthSizeClass.portraitWidth
        val fixedRowHeight =
            CardDimensions.rowHeight(
                cardWidth,
                CardDimensions.ASPECT_RATIO_PORTRAIT,
                titleHeight =
                    CardDimensions.textHeight(MaterialTheme.typography.bodySmall, lines = 2),
                metadataHeight = 0.dp,
            )

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(seasons, key = { "seerr_season_${it.seasonNumber}" }) { season ->
                SeerrSeasonCard(
                    season = season,
                    showPosterUrl = showPosterUrl,
                    cardWidth = cardWidth,
                    onClick = if (isClickable(season)) ({ onSeasonClick(season) }) else null,
                )
            }
        }
    }
}

@Composable
private fun SeerrSeasonCard(
    season: SeerrSeasonEntry,
    showPosterUrl: String?,
    cardWidth: Dp,
    onClick: (() -> Unit)?,
) {
    val name =
        season.name?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.seerr_season_fmt, season.seasonNumber)
    val download = season.download
    val minutes = download?.summary?.minutesLeft
    val subtitle =
        when {
            download != null && minutes != null ->
                stringResource(R.string.seerr_download_ready_in_fmt, formatRuntimeMinutes(minutes))
            download != null -> seerrDownloadStateName(download.summary.state)
            season.episodeCount != null && season.episodeCount > 0 ->
                pluralStringResource(
                    R.plurals.seerr_season_episodes_fmt,
                    season.episodeCount,
                    season.episodeCount,
                )
            else -> null
        }

    SeasonPosterCard(
        name = name,
        imageUrl = season.posterUrl(showPosterUrl),
        blurHash = null,
        subtitle = subtitle,
        cardWidth = cardWidth,
        onClick = onClick,
    ) {
        if (download != null) {
            SeerrDownloadRing(summary = download.summary)
        }
        SeerrSeasonPill(season = season, modifier = Modifier.align(Alignment.TopEnd))
    }
}

internal fun SeerrSeasonEntry.posterUrl(showPosterUrl: String?): String? =
    posterPath?.let { "$SEASON_POSTER_BASE$it" } ?: showPosterUrl

@Composable
internal fun SeerrSeasonPill(season: SeerrSeasonEntry, modifier: Modifier = Modifier) {
    val download = season.download
    if (download != null) {
        val (container, content) = seerrDownloadChipColors(download.summary.state)
        val label = seerrDownloadLabel(download.summary)
        CardPill(
            text =
                if (download.is4k) stringResource(R.string.seerr_download_4k_fmt, label) else label,
            containerColor = container,
            contentColor = content,
            modifier = modifier,
        )
        return
    }
    val mediaStatus =
        when (season.status) {
            SeerrSeasonStatus.AVAILABLE -> MediaStatus.AVAILABLE
            SeerrSeasonStatus.PARTIAL -> MediaStatus.PARTIALLY_AVAILABLE
            SeerrSeasonStatus.PROCESSING -> MediaStatus.PROCESSING
            SeerrSeasonStatus.PENDING -> MediaStatus.PENDING
            SeerrSeasonStatus.BLOCKED -> MediaStatus.BLOCKLISTED
            SeerrSeasonStatus.REQUESTABLE -> null
        }
    if (mediaStatus != null) {
        val attributes = mediaStatusAttributes(mediaStatus)
        CardPill(
            text = stringResource(attributes.textRes),
            containerColor = attributes.containerColor,
            contentColor = attributes.contentColor,
            modifier = modifier,
        )
    } else {
        CardPill(
            text = stringResource(R.string.seerr_detail_request),
            containerColor = Color.Black.copy(alpha = 0.6f),
            contentColor = Color.White,
            modifier = modifier,
        )
    }
}
