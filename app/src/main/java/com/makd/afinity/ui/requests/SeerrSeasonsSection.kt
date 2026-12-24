package com.makd.afinity.ui.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.SeerrSeasonEntry
import com.makd.afinity.data.models.jellyseerr.SeerrSeasonStatus
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardPill
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.formatRuntimeMinutes
import com.makd.afinity.ui.item.components.shared.DetailSectionTitle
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

    val cardModifier = Modifier.fillMaxWidth().aspectRatio(CardDimensions.ASPECT_RATIO_PORTRAIT)
    val cardColors =
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    val cardElevation = CardDefaults.cardElevation(defaultElevation = 4.dp)

    Column(modifier = Modifier.width(cardWidth)) {
        if (onClick != null) {
            Card(
                onClick = onClick,
                modifier = cardModifier,
                colors = cardColors,
                elevation = cardElevation,
            ) {
                SeasonPoster(
                    season = season,
                    name = name,
                    showPosterUrl = showPosterUrl,
                    cardWidth = cardWidth,
                )
            }
        } else {
            Card(modifier = cardModifier, colors = cardColors, elevation = cardElevation) {
                SeasonPoster(
                    season = season,
                    name = name,
                    showPosterUrl = showPosterUrl,
                    cardWidth = cardWidth,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SeasonPoster(
    season: SeerrSeasonEntry,
    name: String,
    showPosterUrl: String?,
    cardWidth: Dp,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AsyncImage(
            imageUrl = season.posterPath?.let { "$SEASON_POSTER_BASE$it" } ?: showPosterUrl,
            contentDescription = name,
            blurHash = null,
            targetWidth = cardWidth,
            targetHeight = cardWidth * 3f / 2f,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        val download = season.download
        if (download != null) {
            SeerrDownloadRing(summary = download.summary)
        }
        SeasonPill(season = season, modifier = Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun SeasonPill(season: SeerrSeasonEntry, modifier: Modifier = Modifier) {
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
