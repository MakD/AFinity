package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloads
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.ReportUnsavedChanges
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.libraries.LibraryFolders
import com.makd.afinity.ui.admin.libraries.ServerFolderPickerDialog
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.settings.servers.TaskRowAction

@Composable
fun AbsLibraryDetailScreen(
    onBackClick: () -> Unit,
    onOpenEpisodeDownloads: () -> Unit,
    onOpenAuthors: () -> Unit,
    onOpenNarrators: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsLibraryDetailViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val editor = viewModel.editor
    val formState by editor.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)
    val scheduleMissingMessage = stringResource(R.string.abs_schedule_not_saved)
    var isScheduleReported by rememberSaveable { mutableStateOf(!viewModel.isScheduleMissing) }
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    var showAddFolder by rememberSaveable { mutableStateOf(false) }
    var folderToRemove by rememberSaveable { mutableStateOf<String?>(null) }

    val library = state.library
    val hasChanges = formState.isDirty && !state.missing
    val requestClose: () -> Unit = { if (hasChanges) showDiscard = true else onBackClick() }

    LaunchedEffect(viewModel) {
        viewModel.commandError.collect { message ->
            snackbarHostState.showSnackbar(message ?: commandFailedMessage)
        }
    }

    LaunchedEffect(Unit) {
        if (!isScheduleReported) {
            isScheduleReported = true
            snackbarHostState.showSnackbar(scheduleMissingMessage)
        }
    }

    BackHandler(enabled = hasChanges) { showDiscard = true }
    ReportUnsavedChanges(hasChanges)

    if (showDiscard) {
        AdminDiscardDialog(
            message = stringResource(R.string.config_discard_message),
            onDiscard = {
                showDiscard = false
                onBackClick()
            },
            onDismiss = { showDiscard = false },
        )
    }

    if (showAddFolder && !state.missing) {
        ServerFolderPickerDialog(
            loadFolders = viewModel::browseFolders,
            conflictRes = { path -> folderConflictRes(path, state.folderPaths) },
            onConfirm = { path ->
                viewModel.addFolder(path)
                showAddFolder = false
            },
            onDismiss = { showAddFolder = false },
            isInUse = { path -> isFolderInUse(path, state.folderPaths) },
        )
    }

    folderToRemove
        ?.takeIf { it in state.folderPaths && state.folderPaths.size > 1 && !state.missing }
        ?.let { path ->
            AfinityConfirmDialog(
                title = stringResource(R.string.library_folder_remove_title),
                message = stringResource(R.string.abs_library_folder_remove_message, path),
                confirmLabel = stringResource(R.string.action_remove),
                onConfirm = {
                    viewModel.removeFolder(path)
                    folderToRemove = null
                },
                onDismiss = { folderToRemove = null },
            )
        }

    AdminScaffold(
        title = library?.name ?: stringResource(R.string.libraries_title),
        onBackClick = requestClose,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (hasChanges) {
                AdminSaveButton(
                    saving = formState.isSaving,
                    enabled = formState.canSave && !state.isRemoving,
                    onSave = editor::save,
                )
            }
        },
    ) { contentPadding ->
        if (state.missing) {
            FullScreenEmpty(
                message = stringResource(R.string.library_not_found),
                modifier = Modifier.padding(contentPadding),
            )
        } else {
            AdminLoadContent(
                data = library,
                failed = state.failed,
                onRetry = viewModel::load,
                contentPadding = contentPadding,
            ) { loaded ->
                val isPodcast = loaded.mediaType == ABS_MEDIA_TYPE_PODCAST
                val editable = !formState.isSaving && !state.isRemoving
                Column(
                    modifier =
                        Modifier.fillMaxSize()
                            .padding(contentPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(
                                top = 16.dp,
                                bottom = adminContentBottomPadding(hasChanges),
                            ),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    ScanRow(
                        task = state.task,
                        isStopping = state.isStopping,
                        isRemoving = state.isRemoving,
                        onScan = viewModel::scan,
                        onStop = viewModel::stop,
                    ) {
                        if (isPodcast) {
                            SettingsDivider()
                            EpisodeDownloadsRow(
                                downloads = state.episodeDownloads,
                                onClick = onOpenEpisodeDownloads,
                            )
                        } else {
                            SettingsDivider()
                            SettingsItem(
                                icon = painterResource(id = R.drawable.ic_user),
                                title = stringResource(R.string.abs_filter_authors),
                                subtitle = people?.authors?.toString(),
                                onClick = onOpenAuthors,
                            )
                            SettingsDivider()
                            SettingsItem(
                                icon = painterResource(id = R.drawable.ic_microphone),
                                title = stringResource(R.string.abs_filter_narrators),
                                subtitle = people?.narrators?.toString(),
                                onClick = onOpenNarrators,
                            )
                        }
                    }
                    AbsLibraryDetails(
                        editor = editor,
                        state = formState,
                        enabled = editable,
                        isPodcast = isPodcast,
                        contentType = {
                            SettingsItem(
                                title = stringResource(R.string.library_add_type),
                                subtitle =
                                    stringResource(
                                        R.string.abs_library_type_fixed_fmt,
                                        stringResource(
                                            if (isPodcast) R.string.stat_podcasts
                                            else R.string.abs_books,
                                        ),
                                    ),
                            )
                        },
                    )
                    LibraryFolders(
                        locations = state.folderPaths,
                        enabled = !state.isChangingFolders && !state.isRemoving,
                        onAdd = { showAddFolder = true },
                        onRemove = { path -> folderToRemove = path },
                    )
                    AbsLibraryOptions(
                        editor = editor,
                        state = formState,
                        enabled = editable,
                        timeZone = state.timeZone,
                        onValidateSchedule = viewModel::validateSchedule,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanRow(
    task: AbsTask?,
    isStopping: Boolean,
    isRemoving: Boolean,
    onScan: () -> Unit,
    onStop: (AbsTask) -> Unit,
    moreRows: @Composable () -> Unit,
) {
    val status =
        when {
            isRemoving -> R.string.abs_library_removing
            isStopping -> R.string.task_stopping
            task?.action == AbsTask.ACTION_LIBRARY_MATCH -> R.string.abs_library_matching
            task != null -> R.string.library_scanning
            else -> null
        }
    SettingsGroup {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_refresh),
            title = stringResource(R.string.library_scan),
            subtitle = status?.let { stringResource(it) },
            onClick = onScan.takeIf { task == null },
            enabled = !isRemoving,
            trailing =
                if (task != null) {
                    {
                        TaskRowAction(
                            isRunning = true,
                            isBusy = isStopping,
                            onRun = {},
                            onStop = { onStop(task) },
                        )
                    }
                } else {
                    null
                },
        )
        moreRows()
    }
}

@Composable
private fun EpisodeDownloadsRow(downloads: AbsEpisodeDownloads?, onClick: () -> Unit) {
    val subtitle =
        when {
            downloads == null -> null
            downloads.isEmpty -> stringResource(R.string.abs_episode_downloads_empty_title)
            else ->
                listOfNotNull(
                        downloads.running?.let {
                            stringResource(R.string.abs_episode_downloads_running)
                        },
                        downloads.waiting.size
                            .takeIf { it > 0 }
                            ?.let { stringResource(R.string.abs_podcast_waiting_fmt, it) },
                    )
                    .joinToString(" • ")
        }
    SettingsItem(
        icon = painterResource(id = R.drawable.ic_download_arrow),
        title = stringResource(R.string.abs_episode_downloads_title),
        subtitle = subtitle,
        onClick = onClick,
    )
}
