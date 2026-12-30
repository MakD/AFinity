package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeType
import com.makd.afinity.data.models.audiobookshelf.AbsFeedEpisodeState
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminPill
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.AdminTargetCard
import com.makd.afinity.ui.admin.components.FloatingButtonSpace
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.audiobookshelf.item.components.ListenedGreen
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.SelectionIndicator
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.utils.rememberHideKeyboard

private const val KNOWN_EPISODE_ALPHA = 0.55f

@Composable
fun AbsFindEpisodesScreen(
    onBackClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: AbsFindEpisodesViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnBackClick by rememberUpdatedState(onBackClick)
    val currentOnShowMessage by rememberUpdatedState(onShowMessage)
    val startedText = stringResource(R.string.abs_find_episodes_started)
    val message = state.message
    val messageText = message?.text()
    val selectedCount = state.selected.count { it in rows.missing }

    LaunchedEffect(state.sent) {
        if (state.sent) {
            currentOnShowMessage(startedText)
            currentOnBackClick()
        }
    }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    AdminScaffold(
        title = stringResource(R.string.abs_find_episodes_title),
        onBackClick = onBackClick,
        snackbarHostState = snackbarHostState,
        actions = {
            if (!state.feed.isNullOrEmpty()) {
                AfinityTopBarButton(
                    onClick = viewModel::toggleOrder,
                    iconRes = R.drawable.ic_arrows_sort,
                    contentDescription =
                        stringResource(
                            if (state.isNewestFirst) R.string.abs_find_episodes_oldest_first
                            else R.string.abs_find_episodes_newest_first,
                        ),
                )
            }
        },
        floatingActionButton = {
            if (selectedCount > 0 && !state.sent) {
                AdminSaveButton(
                    saving = state.sending,
                    onSave = viewModel::download,
                    label = stringResource(R.string.abs_find_episodes_download_fmt, selectedCount),
                    savingLabel = stringResource(R.string.abs_find_episodes_sending),
                    iconRes = R.drawable.ic_download_arrow,
                )
            }
        },
    ) { contentPadding ->
        val podcast = state.podcast
        when {
            podcast == null && state.loadFailed ->
                AdminLoadContent(
                    data = podcast,
                    failed = true,
                    onRetry = viewModel::load,
                    contentPadding = contentPadding,
                ) {}
            state.feedFailed ->
                FeedMessage(
                    title = stringResource(R.string.abs_find_episodes_failed_title),
                    message = stringResource(R.string.abs_find_episodes_failed_message),
                    contentPadding = contentPadding,
                    onRetry = viewModel::load,
                )
            podcast == null || state.feed == null -> FeedLoading(contentPadding)
            state.feed?.isEmpty() == true ->
                FeedMessage(
                    title = stringResource(R.string.abs_find_episodes_empty_title),
                    message = stringResource(R.string.abs_find_episodes_empty_message),
                    contentPadding = contentPadding,
                    onRetry = null,
                )
            else ->
                FeedPage(
                    podcast = podcast,
                    state = state,
                    rows = rows,
                    viewModel = viewModel,
                    contentPadding = contentPadding,
                )
        }
    }
}

@Composable
private fun FeedLoading(contentPadding: PaddingValues) {
    Column(
        modifier = Modifier.fillMaxSize().padding(contentPadding).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        CircularProgressIndicator(modifier = Modifier.padding(bottom = 8.dp))
        Text(
            text = stringResource(R.string.abs_find_episodes_loading_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.abs_find_episodes_loading_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FeedMessage(
    title: String,
    message: String,
    contentPadding: PaddingValues,
    onRetry: (() -> Unit)?,
) {
    Column(
        modifier =
            Modifier.fillMaxSize().padding(contentPadding).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
    ) {
        AdminStateMessage(
            iconRes = R.drawable.ic_rss,
            title = title,
            message = message,
            actionText = onRetry?.let { stringResource(R.string.action_retry) },
            onAction = onRetry,
        )
    }
}

@Composable
private fun FeedPage(
    podcast: LibraryItem,
    state: AbsFindEpisodesUiState,
    rows: AbsFeedRows,
    viewModel: AbsFindEpisodesViewModel,
    contentPadding: PaddingValues,
) {
    val listState = rememberLazyListState()
    val hideKeyboard = rememberHideKeyboard()
    val onToggle: (Int) -> Unit = { index ->
        hideKeyboard()
        viewModel.toggle(index)
    }

    val firstShown = rows.shown.firstOrNull()?.index
    LaunchedEffect(firstShown) { listState.scrollToItem(0) }

    val hasNoMatch = rows.shown.isEmpty() && state.search.isNotBlank()
    if (isLandscapeWindow()) {
        AdminSplitLayout(
            pane = {
                PodcastCard(
                    podcast = podcast,
                    episodeCount = state.feed.orEmpty().size,
                    imageBase = viewModel.imageBase,
                )
                FeedSearch(state = state, onSearch = hideKeyboard, viewModel = viewModel)
                FeedSummary(state = state, rows = rows, onToggleShown = viewModel::toggleShown)
            },
            listState = listState,
            itemSpacing = 0.dp,
        ) {
            if (hasNoMatch) item(key = "no_match") { NoMatchingEpisodes() }
            feedRows(rows, state.selected, !state.sending, onToggle)
            item { FloatingButtonSpace() }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = adminContentBottomPadding(hasFloatingButton = true),
                ),
        ) {
            item(key = "search") {
                FeedSearch(state = state, onSearch = hideKeyboard, viewModel = viewModel)
            }
            item(key = "summary") {
                FeedSummary(
                    state = state,
                    rows = rows,
                    onToggleShown = viewModel::toggleShown,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            if (hasNoMatch) item(key = "no_match") { NoMatchingEpisodes() }
            feedRows(rows, state.selected, !state.sending, onToggle)
        }
    }
}

@Composable
private fun NoMatchingEpisodes() {
    AdminStateMessage(
        iconRes = R.drawable.ic_search,
        title = stringResource(R.string.admin_identify_no_results),
        message = stringResource(R.string.abs_find_episodes_no_match),
    )
}

@Composable
private fun PodcastCard(podcast: LibraryItem, episodeCount: Int, imageBase: String) {
    val metadata = podcast.media.metadata
    AdminTargetCard(
        artwork =
            matchArtwork(
                absCoverUrl(imageBase, podcast.id).takeIf { podcast.media.coverPath != null },
                isPodcast = true,
            ),
        title = metadata.title.orEmpty(),
        byline = metadata.author,
        location = stringResource(R.string.abs_find_episodes_in_feed_fmt, episodeCount),
        label = stringResource(R.string.media_type_podcast),
    )
}

@Composable
private fun FeedSearch(
    state: AbsFindEpisodesUiState,
    onSearch: () -> Unit,
    viewModel: AbsFindEpisodesViewModel,
) {
    AfinityTextField(
        value = state.search,
        onValueChange = viewModel::setSearch,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.abs_find_episodes_search),
        leadingIcon = painterResource(id = R.drawable.ic_search),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    )
}

@Composable
private fun FeedSummary(
    state: AbsFindEpisodesUiState,
    rows: AbsFeedRows,
    onToggleShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownMissing = rows.shownMissing
    val areAllSelected = shownMissing.isNotEmpty() && state.selected.containsAll(shownMissing)
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                stringResource(
                    if (state.isNewestFirst) R.string.abs_find_episodes_newest_summary_fmt
                    else R.string.abs_find_episodes_oldest_summary_fmt,
                    rows.missing.size,
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onToggleShown,
            enabled = shownMissing.isNotEmpty() && !state.sending,
        ) {
            Text(
                stringResource(
                    if (areAllSelected) R.string.action_clear else R.string.downloads_select_all,
                ),
            )
        }
    }
}

private fun LazyListScope.feedRows(
    rows: AbsFeedRows,
    selected: Set<Int>,
    enabled: Boolean,
    onToggle: (Int) -> Unit,
) {
    val shown = rows.shown
    itemsIndexed(items = shown, key = { _, row -> row.index }) { position, row ->
        ChapterGroupPart(isFirst = position == 0, isLast = position == shown.lastIndex) {
            FeedEpisodeRow(
                row = row,
                isSelected = row.index in selected,
                enabled = enabled,
                onToggle = { onToggle(row.index) },
            )
        }
    }
}

@Composable
private fun FeedEpisodeRow(
    row: AbsFeedRow,
    isSelected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val episode = row.episode
    val isMissing = row.state == AbsFeedEpisodeState.MISSING
    val type = AbsEpisodeType.of(episode.type)
    val stateLabel =
        when (row.state) {
            AbsFeedEpisodeState.MISSING -> null
            AbsFeedEpisodeState.WAITING -> stringResource(R.string.abs_find_episodes_waiting)
            AbsFeedEpisodeState.ON_SERVER -> stringResource(R.string.abs_find_episodes_on_server)
        }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .then(
                    if (isMissing) {
                        Modifier.toggleable(
                            value = isSelected,
                            enabled = enabled,
                            role = Role.Checkbox,
                            onValueChange = { onToggle() },
                        )
                    } else {
                        Modifier.alpha(KNOWN_EPISODE_ALPHA)
                    },
                )
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (row.state) {
            AbsFeedEpisodeState.MISSING ->
                SelectionIndicator(selected = isSelected, unselectedColor = Color.Transparent)
            AbsFeedEpisodeState.WAITING ->
                StateIcon(R.drawable.ic_schedule, MaterialTheme.colorScheme.onSurfaceVariant)
            AbsFeedEpisodeState.ON_SERVER -> StateIcon(R.drawable.ic_circle_check, ListenedGreen)
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = episode.numberedTitle.ifEmpty { stringResource(R.string.unknown_title) },
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (type != AbsEpisodeType.FULL) AdminPill(text = stringResource(type.labelRes))
            }
            if (episode.subtitle.isNotEmpty()) {
                Text(
                    text = episode.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text =
                    episodeFacts(
                        publishedAt = episode.publishedAt,
                        durationSeconds = episode.durationSeconds,
                        sizeBytes = episode.sizeBytes,
                        lead = stateLabel,
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun StateIcon(iconRes: Int, tint: Color) {
    Icon(
        painter = painterResource(id = iconRes),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(24.dp),
    )
}
