package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeMatch
import com.makd.afinity.data.models.audiobookshelf.AbsFeedEpisode
import com.makd.afinity.ui.admin.components.AdminCardShape
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminResultsHeader
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSearchButton
import com.makd.afinity.ui.admin.components.AdminSearchFieldGap
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.AdminTargetCard
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.utils.rememberHideKeyboard

@Composable
fun AbsMatchEpisodeScreen(onClose: () -> Unit, viewModel: AbsMatchEpisodeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val hideKeyboard = rememberHideKeyboard()
    val currentOnClose by rememberUpdatedState(onClose)
    val message = state.message
    val messageText = message?.text()

    LaunchedEffect(state.saved) { if (state.saved) currentOnClose() }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    state.choice?.let { choice ->
        ReplaceDialog(
            choice = choice,
            working = state.saving,
            error = state.error,
            onConfirm = viewModel::replace,
            onDismiss = viewModel::closeChoice,
        )
    }

    val runSearch = {
        hideKeyboard()
        viewModel.search()
    }
    val onChoose: (AbsFeedEpisode) -> Unit = { found ->
        hideKeyboard()
        viewModel.choose(found)
    }

    AdminScaffold(
        title = stringResource(R.string.abs_match_episode_title),
        onBackClick = null,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = onClose,
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.target,
            failed = state.loadFailed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { target ->
            if (isLandscapeWindow()) {
                AdminSplitLayout(
                    pane = {
                        EpisodeCard(target = target, imageBase = viewModel.imageBase)
                        TitleSearch(state, viewModel::setTitle, runSearch)
                    },
                    listState = listState,
                ) {
                    foundEpisodes(state, viewModel::search, onChoose)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                    contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = adminContentBottomPadding(hasFloatingButton = false),
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { EpisodeCard(target = target, imageBase = viewModel.imageBase) }
                    item { TitleSearch(state, viewModel::setTitle, runSearch) }
                    foundEpisodes(state, viewModel::search, onChoose)
                }
            }
        }
    }
}

@Composable
private fun EpisodeCard(target: AbsMatchEpisodeTarget, imageBase: String) {
    val podcast = target.podcast
    val episode = target.episode
    AdminTargetCard(
        artwork =
            matchArtwork(
                absCoverUrl(imageBase, podcast.id).takeIf { podcast.media.coverPath != null },
                isPodcast = true,
            ),
        title = episode.title,
        byline = null,
        location =
            episodeFacts(
                publishedAt = episode.publishedAt,
                durationSeconds = episode.duration,
                lead = podcast.media.metadata.title,
            ),
        label = stringResource(R.string.abs_sort_episode),
    )
}

@Composable
private fun TitleSearch(
    state: AbsMatchEpisodeUiState,
    onTitleChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AdminSearchFieldGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AfinityTextField(
            value = state.title,
            onValueChange = onTitleChange,
            label = stringResource(R.string.abs_match_episode_search),
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        )
        AdminSearchButton(
            searching = state.searching,
            enabled = state.canSearch || state.searching,
            onClick = onSearch,
        )
    }
}

private fun LazyListScope.foundEpisodes(
    state: AbsMatchEpisodeUiState,
    onRetry: () -> Unit,
    onChoose: (AbsFeedEpisode) -> Unit,
) {
    if (state.results.isNotEmpty()) {
        item { AdminResultsHeader(count = state.results.size) }
        items(state.results) { found ->
            FoundEpisodeCard(episode = found, onClick = { onChoose(found) })
        }
    } else if (state.searchFailed) {
        item {
            AdminStateMessage(
                iconRes = R.drawable.ic_cloud_off,
                title = stringResource(R.string.admin_identify_search_failed_title),
                message = stringResource(R.string.admin_identify_search_failed_message),
                actionText = stringResource(R.string.action_retry),
                onAction = onRetry,
            )
        }
    } else if (state.hasSearched && !state.searching) {
        item {
            AdminStateMessage(
                iconRes = R.drawable.ic_search,
                title = stringResource(R.string.admin_identify_no_results),
                message = stringResource(R.string.abs_match_episode_no_results),
            )
        }
    }
}

@Composable
private fun FoundEpisodeCard(episode: AbsFeedEpisode, onClick: () -> Unit) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(AdminCardShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = episode.numberedTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (episode.subtitle.isNotEmpty()) {
            Text(
                text = episode.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = episodeFacts(episode.publishedAt, episode.durationSeconds),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReplaceDialog(
    choice: AbsEpisodeMatch,
    working: Boolean,
    error: AbsCommandError?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val fieldNames = choice.fields.map { stringResource(it.labelRes) }.joinToString(", ")
    val replaced =
        if (choice.fields.isEmpty()) null
        else stringResource(R.string.abs_match_episode_replaced_fmt, fieldNames)
    val linked = if (choice.linksToFeed) stringResource(R.string.abs_match_episode_linked) else null
    AfinityConfirmDialog(
        title = stringResource(R.string.abs_match_episode_confirm_title),
        subject = choice.episode.numberedTitle,
        message = listOfNotNull(replaced, linked).joinToString(" "),
        confirmLabel = stringResource(R.string.abs_chapters_replace),
        destructive = false,
        working = working,
        warning = error?.text(),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
