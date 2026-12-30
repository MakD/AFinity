package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsUploadItem
import com.makd.afinity.ui.admin.components.AdminCardShape
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminRemoveButton
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.FloatingButtonSpace
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.player.utils.KeepScreenOn
import com.makd.afinity.util.formatFileSize

@Composable
fun AbsUploadScreen(onClose: () -> Unit, viewModel: AbsUploadViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showLeave by rememberSaveable { mutableStateOf(false) }
    val hasWork = state.cardsLeft.isNotEmpty()

    KeepScreenOn(state.isUploading)
    BackHandler(enabled = hasWork) { showLeave = true }

    if (showLeave) {
        val leave = {
            showLeave = false
            onClose()
        }
        if (state.isUploading) {
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_upload_stop_title),
                message = stringResource(R.string.abs_upload_stop_message),
                confirmLabel = stringResource(R.string.task_stop_run),
                onConfirm = leave,
                onDismiss = { showLeave = false },
            )
        } else {
            AdminDiscardDialog(
                message = stringResource(R.string.abs_upload_leave_message),
                onDiscard = leave,
                onDismiss = { showLeave = false },
            )
        }
    }

    AdminScaffold(
        title = stringResource(R.string.abs_upload_title),
        onBackClick = null,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = { if (hasWork) showLeave = true else onClose() },
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        floatingActionButton = {
            if (hasWork) {
                AdminSaveButton(
                    saving = state.isUploading,
                    onSave = viewModel::upload,
                    enabled = state.canUpload,
                    label = stringResource(R.string.abs_upload_confirm_fmt, state.cardsLeft.size),
                    savingLabel = stringResource(R.string.abs_upload_running),
                    iconRes = R.drawable.ic_upload,
                )
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.library,
            failed = state.loadFailed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) {
            if (isLandscapeWindow()) {
                AdminSplitLayout(pane = { UploadOptions(state, viewModel) }) {
                    uploadCards(state, viewModel)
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "options") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            UploadOptions(state, viewModel)
                        }
                    }
                    uploadCards(state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun UploadOptions(state: AbsUploadUiState, viewModel: AbsUploadViewModel) {
    val filesLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files
            ->
            if (files.isNotEmpty()) viewModel.addFiles(files)
        }
    val folderLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
            if (folder != null) viewModel.addFolder(folder)
        }
    val canChange = !state.isUploading

    AbsFolderField(
        folders = state.folders,
        selected = state.folder,
        onSelect = { if (canChange) viewModel.setFolder(it) },
    )
    if (!state.isPodcast) {
        SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
            SettingsSwitchItem(
                title = stringResource(R.string.abs_upload_look_up),
                subtitle =
                    stringResource(
                        R.string.abs_upload_look_up_summary_fmt,
                        state.providerName ?: state.library?.provider.orEmpty(),
                    ),
                checked = state.looksUp,
                onCheckedChange = viewModel::setLooksUp,
                enabled = canChange,
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = { filesLauncher.launch(arrayOf("*/*")) },
            enabled = canChange && !state.isReading,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Text(text = stringResource(R.string.abs_upload_choose_files))
        }
        FilledTonalButton(
            onClick = { folderLauncher.launch(null) },
            enabled = canChange && !state.isReading,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Text(text = stringResource(R.string.abs_upload_choose_folder))
        }
    }
    if (state.isReading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    if (state.ignoredCount > 0) {
        AdminNote(
            text =
                stringResource(
                    R.string.abs_upload_ignored_fmt,
                    fileCountText(state.ignoredCount),
                ),
            modifier = Modifier,
        )
    }
    if (state.cards.isNotEmpty() && state.cardsLeft.isEmpty()) {
        AdminNote(
            text = stringResource(R.string.abs_upload_done_note),
            modifier = Modifier,
        )
    }
}

@Composable
internal fun fileCountText(count: Int): String =
    pluralStringResource(R.plurals.media_info_files, count, count)

private fun LazyListScope.uploadCards(state: AbsUploadUiState, viewModel: AbsUploadViewModel) {
    if (state.cards.isEmpty()) {
        item(key = "empty") {
            AdminStateMessage(
                iconRes = R.drawable.ic_upload,
                title = stringResource(R.string.abs_upload_empty_title),
                message =
                    stringResource(
                        if (state.isPodcast) R.string.abs_upload_empty_message_podcast
                        else R.string.abs_upload_empty_message_book,
                    ),
            )
        }
    }
    items(items = state.cards, key = { it.id }) { card ->
        Surface(
            shape = AdminCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.isUploading || !card.isLeft) {
                RunningCard(card, state.isPodcast)
            } else {
                EditableCard(card, state.isPodcast, viewModel)
            }
        }
    }
}

@Composable
private fun EditableCard(
    card: AbsUploadCard,
    isPodcast: Boolean,
    viewModel: AbsUploadViewModel,
) {
    val item = card.item
    val isLookingUp = card.progress == AbsUploadProgress.LookingUp
    Column(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text =
                    if (isLookingUp) stringResource(R.string.abs_upload_looking_up)
                    else filesLabel(item),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            AdminRemoveButton(
                contentDescription = stringResource(R.string.cd_abs_upload_remove_fmt, item.title),
                onClick = { viewModel.remove(card.id) },
            )
        }
        AfinityTextField(
            value = item.title,
            onValueChange = { viewModel.edit(card.id) { copy(title = it) } },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.admin_field_title),
            enabled = !isLookingUp,
        )
        if (!isPodcast) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AfinityTextField(
                    value = item.author,
                    onValueChange = { viewModel.edit(card.id) { copy(author = it) } },
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.abs_author_label),
                    enabled = !isLookingUp,
                )
                AfinityTextField(
                    value = item.series,
                    onValueChange = { viewModel.edit(card.id) { copy(series = it) } },
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.abs_tab_series),
                    enabled = !isLookingUp,
                )
            }
        }
        val problem = card.problemText()
        val directory = item.directory(isPodcast)
        if (problem != null) {
            Text(
                text = problem,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        } else if (directory.isNotEmpty()) {
            Text(
                text = stringResource(R.string.abs_goes_in_fmt, directory),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RunningCard(card: AbsUploadCard, isPodcast: Boolean) {
    val item = card.item
    val context = LocalContext.current
    val progress = card.progress
    val size = item.sizeBytes
    Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            val names = listOf(item.author, item.series).filter { it.isNotBlank() }
            if (!isPodcast && names.isNotEmpty()) {
                SmallText(text = names.joinToString(" • "))
            }
            if (progress is AbsUploadProgress.Sending) {
                val sent = if (size > 0) progress.sentBytes.coerceAtMost(size) else 0L
                val barModifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                if (size > 0) {
                    LinearProgressIndicator(
                        progress = { sent.toFloat() / size },
                        modifier = barModifier,
                    )
                } else {
                    LinearProgressIndicator(modifier = barModifier)
                }
                SmallText(
                    text =
                        stringResource(
                            R.string.abs_upload_progress_fmt,
                            formatFileSize(context, sent),
                            formatFileSize(context, size),
                        ),
                )
            } else {
                val problem = card.problemText()
                SmallText(
                    text =
                        problem
                            ?: stringResource(
                                if (progress == AbsUploadProgress.Done) R.string.abs_upload_done
                                else R.string.abs_find_episodes_waiting,
                            ),
                    isError = problem != null,
                )
            }
        }
        if (progress == AbsUploadProgress.Done) {
            Icon(
                painter = painterResource(id = R.drawable.ic_circle_check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SmallText(text: String, isError: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color =
            if (isError) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun filesLabel(item: AbsUploadItem): String {
    val count = fileCountText(item.files.size)
    if (item.sizeBytes <= 0) return count
    return "$count • ${formatFileSize(LocalContext.current, item.sizeBytes)}"
}

@Composable
private fun AbsUploadCard.problemText(): String? =
    when (progress) {
        is AbsUploadProgress.Failed -> progress.error.text()
        is AbsUploadProgress.Taken ->
            if (progress.itemTitle == null) stringResource(R.string.abs_upload_taken)
            else stringResource(R.string.abs_upload_taken_by_fmt, progress.itemTitle)
        else -> null
    }
