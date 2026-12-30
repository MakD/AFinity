package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastListEntry
import com.makd.afinity.ui.admin.components.AdminFieldHeader
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.FloatingButtonSpace
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.components.adminGroupShape
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.isLandscapeWindow

@Composable
fun AbsImportPodcastsScreen(
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: AbsImportPodcastsViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnShowMessage by rememberUpdatedState(onShowMessage)
    val startedText = stringResource(R.string.abs_podcast_list_import_started)
    val error = state.error
    val errorText = error?.text()

    LaunchedEffect(state.isStarted) {
        if (state.isStarted) {
            currentOnShowMessage(startedText)
            currentOnClose()
        }
    }

    LaunchedEffect(error) {
        if (errorText != null) {
            snackbarHostState.showSnackbar(errorText)
            viewModel.consumeError()
        }
    }

    AdminScaffold(
        title = stringResource(R.string.abs_podcast_list_import_title),
        onBackClick = null,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = onClose,
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.canImport) {
                AdminSaveButton(
                    saving = state.isImporting,
                    onSave = viewModel::start,
                    label =
                        stringResource(
                            R.string.abs_podcast_list_import_confirm_fmt,
                            state.podcasts.orEmpty().size,
                        ),
                    savingLabel = stringResource(R.string.abs_add_podcast_adding),
                )
            }
        },
    ) { contentPadding ->
        if (state.isNotAList || state.podcasts?.isEmpty() == true) {
            Box(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                AdminStateMessage(
                    iconRes = R.drawable.ic_apple_podcast,
                    title = stringResource(R.string.abs_podcast_list_empty_title),
                    message = stringResource(R.string.abs_podcast_list_empty_message),
                )
            }
            return@AdminScaffold
        }
        AdminLoadContent(
            data = state.podcasts,
            failed = state.loadFailed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { podcasts ->
            if (isLandscapeWindow()) {
                AdminSplitLayout(
                    pane = { ImportOptions(state, viewModel) },
                    itemSpacing = 0.dp,
                ) {
                    podcastList(podcasts)
                    item { FloatingButtonSpace() }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                    contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = adminContentBottomPadding(hasFloatingButton = true),
                        ),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ImportOptions(state, viewModel)
                        }
                    }
                    podcastList(podcasts)
                }
            }
        }
    }
}

@Composable
private fun ImportOptions(
    state: AbsImportPodcastsUiState,
    viewModel: AbsImportPodcastsViewModel,
) {
    AbsFolderField(
        folders = state.folders,
        selected = state.folder,
        onSelect = viewModel::setFolder,
    )
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        SettingsSwitchItem(
            title = stringResource(R.string.abs_podcast_automatic),
            subtitle = stringResource(R.string.abs_podcast_list_automatic_summary),
            checked = state.downloadsEpisodes,
            onCheckedChange = viewModel::setDownloadsEpisodes,
            enabled = !state.isImporting,
        )
    }
}

private fun LazyListScope.podcastList(podcasts: List<AbsPodcastListEntry>) {
    item {
        AdminFieldHeader(
            title = stringResource(R.string.abs_podcast_list_count_fmt, podcasts.size),
            modifier = Modifier.padding(start = 16.dp),
        )
    }
    itemsIndexed(podcasts) { index, podcast ->
        Surface(
            shape = adminGroupShape(isFirst = index == 0, isLast = index == podcasts.lastIndex),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                if (index > 0) SettingsDivider(startPadding = 16.dp)
                val address = podcast.feedUrl.orEmpty()
                val title = podcast.title?.takeIf { it.isNotBlank() }
                SettingsItem(
                    title = title ?: address,
                    subtitle = address.takeIf { title != null },
                )
            }
        }
    }
    item {
        AdminNote(
            text = stringResource(R.string.abs_podcast_list_note),
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}
