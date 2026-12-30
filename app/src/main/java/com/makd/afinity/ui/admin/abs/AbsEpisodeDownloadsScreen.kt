package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownload
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloads
import com.makd.afinity.ui.admin.components.AdminArtworkImage
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.isLandscapeWindow

private class WaitingPodcast(
    val itemId: String?,
    val title: String?,
    val episodes: List<AbsEpisodeDownload>,
)

@Composable
fun AbsEpisodeDownloadsScreen(
    onBackClick: () -> Unit,
    viewModel: AbsEpisodeDownloadsViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val message = state.message
    val messageText = message?.text()

    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    state.clearingItemId?.let { itemId ->
        val downloads = (state.downloads ?: AbsEpisodeDownloads()).ofPodcast(itemId)
        ClearEpisodeQueueDialog(
            count = downloads.waiting.size,
            isOneRunning = downloads.running != null,
            working = state.isClearing,
            error = state.clearError,
            onConfirm = viewModel::clear,
            onDismiss = viewModel::dismissClear,
        )
    }

    AdminScaffold(
        title = stringResource(R.string.abs_episode_downloads_title),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.downloads,
            failed = state.failed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { downloads ->
            val waiting = remember(downloads) { downloads.waitingByPodcast() }
            when {
                downloads.isEmpty -> NothingDownloading(contentPadding)
                isLandscapeWindow() ->
                    AdminSplitLayout(
                        pane = {
                            RunningDownload(downloads.running, viewModel.imageBase)
                        },
                        itemSpacing = 0.dp,
                    ) {
                        waitingDownloads(waiting, viewModel::askToClear)
                    }
                else ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(contentPadding),
                        contentPadding =
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 16.dp,
                                bottom = adminContentBottomPadding(hasFloatingButton = false),
                            ),
                    ) {
                        if (downloads.running != null) {
                            item(key = "running") {
                                RunningDownload(downloads.running, viewModel.imageBase)
                            }
                        }
                        waitingDownloads(waiting, viewModel::askToClear)
                    }
            }
        }
    }
}

@Composable
private fun NothingDownloading(contentPadding: PaddingValues) {
    Box(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        AdminStateMessage(
            iconRes = R.drawable.ic_download_arrow,
            title = stringResource(R.string.abs_episode_downloads_empty_title),
            message = stringResource(R.string.abs_episode_downloads_empty_message),
        )
    }
}

@Composable
private fun RunningDownload(running: AbsEpisodeDownload?, imageBase: String) {
    SettingsGroup(
        title = stringResource(R.string.action_now),
        startPadding = 0.dp,
        endPadding = 0.dp,
    ) {
        if (running == null) {
            SettingsItem(title = stringResource(R.string.abs_episode_downloads_empty_title))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AdminArtworkImage(
                    artwork =
                        matchArtwork(
                            absCoverUrl(imageBase, running.libraryItemId),
                            isPodcast = true,
                        ),
                    corner = 8.dp,
                    modifier = Modifier.width(56.dp),
                )
                DownloadText(
                    title = running.title,
                    details = episodeFacts(running.publishedAt, lead = running.podcastTitle),
                    modifier = Modifier.weight(1f),
                )
                EpisodeDownloadSpinner()
            }
        }
    }
}

private fun LazyListScope.waitingDownloads(
    podcasts: List<WaitingPodcast>,
    onClear: (itemId: String) -> Unit,
) {
    podcasts.forEach { podcast ->
        item(key = "podcast_${podcast.itemId}") {
            WaitingHeader(podcast = podcast, onClear = onClear)
        }
        itemsIndexed(items = podcast.episodes, key = { _, episode -> episode.id }) { index, episode
            ->
            ChapterGroupPart(isFirst = index == 0, isLast = index == podcast.episodes.lastIndex) {
                DownloadText(
                    title = episode.title,
                    details = episodeFacts(episode.publishedAt, lead = episode.placeLabel()),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun WaitingHeader(podcast: WaitingPodcast, onClear: (itemId: String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = podcast.title ?: stringResource(R.string.unknown_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = podcast.episodes.size.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (podcast.itemId != null) {
            AdminRowButton(
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.cd_abs_podcast_clear),
                onClick = { onClear(podcast.itemId) },
            )
        }
    }
}

@Composable
private fun DownloadText(title: String?, details: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = title ?: stringResource(R.string.unknown_title),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (details.isNotEmpty()) {
            Text(
                text = details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun AbsEpisodeDownload.placeLabel(): String? {
    val season = season?.ifBlank { null }
    val episode = episode?.ifBlank { null }
    return when {
        season != null && episode != null ->
            stringResource(R.string.abs_episode_place_fmt, season, episode)
        season != null -> stringResource(R.string.abs_episode_place_season_fmt, season)
        episode != null -> stringResource(R.string.abs_episode_place_episode_fmt, episode)
        else -> null
    }
}

private fun AbsEpisodeDownloads.waitingByPodcast(): List<WaitingPodcast> =
    waiting
        .groupBy { it.libraryItemId }
        .map { (itemId, episodes) ->
            WaitingPodcast(
                itemId = itemId,
                title = episodes.firstNotNullOfOrNull { it.podcastTitle },
                episodes = episodes,
            )
        }
