package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsRssFeed
import com.makd.afinity.data.models.audiobookshelf.absFeedPath
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminRemoveButton
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.utils.IntentUtils

@Composable
fun AbsRssFeedsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsRssFeedsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val closing = state.closingFeed

    if (closing == null) {
        state.openFeed?.let { feed ->
            AbsRssFeedSheet(
                feed = feed,
                address = state.address,
                canClose = true,
                onClose = { viewModel.askToClose(feed) },
                onDismiss = viewModel::hideDetails,
            )
        }
    } else {
        CloseRssFeedDialog(
            name = closing.displayTitle(),
            working = state.isBusy,
            error = state.closeError,
            onConfirm = { viewModel.close(closing) },
            onDismiss = viewModel::dismissClose,
        )
    }

    AdminScaffold(
        title = stringResource(R.string.abs_feeds_title),
        onBackClick = onBackClick,
        modifier = modifier,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.feeds,
            failed = state.failed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { feeds ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                item(key = "note") { AdminNote(text = stringResource(R.string.abs_feeds_note)) }
                item(key = "feeds") {
                    FeedList(
                        feeds = feeds,
                        address = state.address,
                        imageBase = viewModel.imageBase,
                        enabled = !state.isBusy,
                        onOpen = viewModel::showDetails,
                        onClose = viewModel::askToClose,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedList(
    feeds: List<AbsRssFeed>,
    address: String,
    imageBase: String,
    enabled: Boolean,
    onOpen: (AbsRssFeed) -> Unit,
    onClose: (AbsRssFeed) -> Unit,
) {
    val context = LocalContext.current

    SettingsGroup {
        if (feeds.isEmpty()) {
            Text(
                text = stringResource(R.string.abs_feeds_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        feeds.forEachIndexed { index, feed ->
            key(feed.id) {
                val title = feed.displayTitle()
                if (index > 0) SettingsDivider(startPadding = 16.dp)
                SettingsItem(
                    title = title,
                    subtitle = feedSummary(feed),
                    onClick = { onOpen(feed) },
                    leading = {
                        AbsListCover(imageUrl = feed.coverUrl(imageBase), isPodcast = false)
                    },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AdminRowButton(
                                iconRes = R.drawable.ic_share,
                                contentDescription =
                                    stringResource(R.string.cd_abs_feeds_share_fmt, title),
                                onClick = {
                                    IntentUtils.shareText(context, address + feed.feedPath)
                                },
                                enabled = address.isNotEmpty(),
                            )
                            AdminRemoveButton(
                                contentDescription =
                                    stringResource(R.string.cd_abs_feeds_close_fmt, title),
                                onClick = { onClose(feed) },
                                enabled = enabled,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun feedSummary(feed: AbsRssFeed): String =
    listOfNotNull(
            feed.kind?.let { stringResource(it.labelRes) },
            stringResource(R.string.abs_feeds_episodes_fmt, feed.episodes.size),
        )
        .joinToString(" · ")

private fun AbsRssFeed.coverUrl(imageBase: String): String? =
    if (coverPath == null || imageBase.isEmpty()) null
    else "$imageBase${absFeedPath(slug)}/cover?ts=${entityUpdatedAt ?: 0L}"
