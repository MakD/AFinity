package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminPill
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminGroupShape
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.SettingsDivider

@Composable
fun AbsLibraryIssuesScreen(
    onBackClick: () -> Unit,
    onOpenItem: (String) -> Unit,
    viewModel: AbsLibraryIssuesViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val libraryName by viewModel.libraryName.collectAsStateWithLifecycle()
    val isLibraryBusy by viewModel.isLibraryBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)
    val currentOnBackClick by rememberUpdatedState(onBackClick)
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val itemCount = state.items.orEmpty().size

    LaunchedEffect(viewModel) {
        viewModel.commandError.collect { message ->
            snackbarHostState.showSnackbar(message ?: commandFailedMessage)
        }
    }

    LaunchedEffect(viewModel) { viewModel.removed.collect { currentOnBackClick() } }

    if (confirmRemove && itemCount > 0) {
        AfinityConfirmDialog(
            title = stringResource(R.string.abs_issues_remove_title),
            message =
                stringResource(
                    R.string.abs_issues_remove_message,
                    itemCount,
                    libraryName.orEmpty(),
                ),
            confirmLabel = stringResource(R.string.action_remove),
            enabled = !isLibraryBusy,
            warning = if (isLibraryBusy) stringResource(R.string.abs_issues_wait_scan) else null,
            onConfirm = {
                confirmRemove = false
                viewModel.removeAll()
            },
            onDismiss = { confirmRemove = false },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.abs_issues_title),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        bottomBar =
            if (itemCount > 0) {
                {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column(
                            modifier =
                                Modifier.navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (isLibraryBusy) {
                                Text(
                                    text = stringResource(R.string.abs_issues_wait_scan),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AbsDangerButton(
                                label =
                                    if (state.isRemoving) {
                                        stringResource(R.string.abs_library_removing)
                                    } else {
                                        stringResource(R.string.abs_issues_remove_all)
                                    },
                                onClick = { confirmRemove = true },
                                enabled = !state.isRemoving && !isLibraryBusy,
                            )
                        }
                    }
                }
            } else {
                null
            },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.items,
            failed = state.failed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { items ->
            if (items.isEmpty()) {
                FullScreenEmpty(
                    message = stringResource(R.string.abs_issues_empty),
                    modifier = Modifier.padding(contentPadding),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                    contentPadding = PaddingValues(vertical = 16.dp),
                ) {
                    item(key = "note") {
                        AdminNote(text = stringResource(R.string.abs_issues_note))
                    }
                    itemsIndexed(items = items, key = { _, item -> item.id }) { index, item ->
                        Surface(
                            shape =
                                adminGroupShape(
                                    isFirst = index == 0,
                                    isLast = index == items.lastIndex,
                                ),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier =
                                Modifier.padding(
                                        start = 16.dp,
                                        top = if (index == 0) 16.dp else 0.dp,
                                        end = 16.dp,
                                    )
                                    .fillMaxWidth(),
                        ) {
                            Column {
                                if (index > 0) SettingsDivider(startPadding = 16.dp)
                                IssueRow(
                                    item = item,
                                    imageBase = viewModel.imageBase,
                                    onClick = { onOpenItem(item.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IssueRow(item: LibraryItem, imageBase: String, onClick: () -> Unit) {
    val metadata = item.media.metadata
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AbsListCover(
            imageUrl = absCoverUrl(imageBase, item.id).takeIf { item.media.coverPath != null },
            isPodcast = item.mediaType == ABS_MEDIA_TYPE_PODCAST,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = metadata.title ?: stringResource(R.string.unknown_title),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            (metadata.authorName ?: metadata.author)
                ?.takeIf { it.isNotBlank() }
                ?.let { author ->
                    Text(
                        text = author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
        }
        AdminPill(
            text =
                stringResource(
                    if (item.isMissing == true) R.string.abs_issues_missing
                    else R.string.abs_issues_invalid,
                ),
        )
    }
}
