package com.makd.afinity.ui.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.DownloadEpisode
import com.makd.afinity.data.models.jellyseerr.DownloadingItem
import com.makd.afinity.data.models.jellyseerr.MediaDownloads
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.SeerrDownloadState
import com.makd.afinity.data.models.jellyseerr.preferredLaneDownload
import com.makd.afinity.data.models.jellyseerr.summarizeDownloads
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.DownloadProgressBar
import com.makd.afinity.ui.components.formatRuntimeMinutes
import com.makd.afinity.util.formatFileSize
import timber.log.Timber

private data class SheetRow(
    val item: DownloadingItem,
    val episodes: List<DownloadEpisode>,
    val is4k: Boolean,
)

@Composable
fun SeerrDownloadSheet(
    title: String,
    mediaType: MediaType,
    downloads: MediaDownloads?,
    seasonFilter: Int?,
    serviceUrl: String?,
    serviceUrl4k: String?,
    showServiceLink: Boolean,
    onDismiss: () -> Unit,
) {
    val seasons = seasonFilter?.let { listOf(it) }
    val now = System.currentTimeMillis()
    val rows =
        listOf(false, true).flatMap { is4k ->
            downloads
                ?.lane(is4k)
                .orEmpty()
                .filter { item ->
                    seasonFilter == null || item.episode?.seasonNumber == seasonFilter
                }
                .withIndex()
                .groupBy(
                    { (index, item) -> item.downloadId?.ifBlank { null } ?: "#$index" },
                    { it.value },
                )
                .values
                .map { group -> SheetRow(group.first(), group.mapNotNull { it.episode }, is4k) }
        }
    val header = downloads.preferredLaneDownload(seasons, now)

    LaunchedEffect(rows.isEmpty()) { if (rows.isEmpty()) onDismiss() }
    if (header == null || rows.isEmpty()) return

    val heading =
        if (seasonFilter != null) {
            stringResource(R.string.seerr_download_sheet_season_fmt, title, seasonFilter)
        } else {
            title
        }
    val headerLine =
        listOfNotNull(
                header.summary.minutesLeft?.let {
                    stringResource(R.string.seerr_download_ready_in_fmt, formatRuntimeMinutes(it))
                } ?: seerrDownloadStateName(header.summary.state),
                stringResource(R.string.percent_fmt, header.summary.percent()),
            )
            .joinToString(" · ")
    val linkUrl = if (rows.any { !it.is4k }) serviceUrl else serviceUrl4k
    val uriHandler = LocalUriHandler.current

    AfinityModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = headerLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            rows.forEach { row ->
                SheetDownloadCard(row = row, mediaType = mediaType, nowMillis = now)
            }

            if (showServiceLink && !linkUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        runCatching { uriHandler.openUri(linkUrl) }
                            .onFailure { Timber.w(it, "Could not open $linkUrl") }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_link),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text =
                            stringResource(
                                if (mediaType == MediaType.TV)
                                    R.string.seerr_download_open_in_sonarr
                                else R.string.seerr_download_open_in_radarr,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun episodesLabel(episodes: List<DownloadEpisode>): String? {
    val seasons = episodes.mapNotNull { it.seasonNumber }.distinct().sorted()
    if (seasons.isEmpty()) return null
    if (seasons.size > 1) {
        return stringResource(R.string.seerr_download_seasons_fmt, seasonsLabel(seasons))
    }
    val season = seasons.first()
    val numbers = episodes.mapNotNull { it.episodeNumber }.distinct().sorted()
    return when {
        numbers.isEmpty() -> stringResource(R.string.seerr_season_fmt, season)
        numbers.size == 1 ->
            stringResource(R.string.seerr_download_episode_fmt, season, numbers.first())
        numbers.zipWithNext().all { (a, b) -> b == a + 1 } ->
            stringResource(
                R.string.seerr_download_episode_range_fmt,
                season,
                numbers.first(),
                numbers.last(),
            )
        else ->
            pluralStringResource(
                R.plurals.seerr_download_season_episode_count_fmt,
                numbers.size,
                season,
                numbers.size,
            )
    }
}

@Composable
private fun SheetDownloadCard(row: SheetRow, mediaType: MediaType, nowMillis: Long) {
    val context = LocalContext.current
    val item = row.item
    val summary = summarizeDownloads(listOf(item), null, nowMillis) ?: return
    val label =
        listOfNotNull(
                if (row.is4k) "4K" else null,
                if (mediaType == MediaType.TV) episodesLabel(row.episodes) else null,
            )
            .joinToString(" · ")
    val stateColor =
        when (summary.state) {
            SeerrDownloadState.STALLED -> MaterialTheme.colorScheme.error
            SeerrDownloadState.DOWNLOADING,
            SeerrDownloadState.IMPORTING -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val total = item.size.coerceAtLeast(0.0).toLong()
    val left = item.sizeLeft.coerceIn(0.0, item.size.coerceAtLeast(0.0)).toLong()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (label.isNotEmpty()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                Text(
                    text = seerrDownloadStateName(summary.state).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = stateColor,
                )
            }
            item.title
                ?.takeIf { it.isNotBlank() }
                ?.let { release ->
                    Text(
                        text = release,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            DownloadProgressBar(
                progress = { summary.progress },
                active = summary.state == SeerrDownloadState.DOWNLOADING,
                color =
                    if (summary.state == SeerrDownloadState.STALLED) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
            )
            Row {
                Text(
                    text =
                        if (total > 0) {
                            stringResource(
                                R.string.seerr_download_size_left_fmt,
                                formatFileSize(context, left),
                                formatFileSize(context, total),
                            )
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                summary.minutesLeft?.let { minutes ->
                    if (summary.state == SeerrDownloadState.DOWNLOADING) {
                        Text(
                            text =
                                stringResource(
                                    R.string.player_time_left,
                                    formatRuntimeMinutes(minutes),
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
