package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsBackup
import com.makd.afinity.data.models.audiobookshelf.AbsBackupJob
import com.makd.afinity.data.models.audiobookshelf.AbsBackupSetup
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminProgressRow
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.rememberAdminTimeFormatter
import com.makd.afinity.ui.admin.libraries.LibraryMenu
import com.makd.afinity.ui.admin.libraries.ServerFolderPickerDialog
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.formatFileSize
import java.time.Instant
import java.time.ZoneId

private const val DEFAULT_BACKUP_SCHEDULE = "30 1 * * *"
private const val BACKUP_MIME_TYPE = "application/octet-stream"
private const val ANY_MIME_TYPE = "*/*"
private const val NO_SIZE_LIMIT = 0

private enum class BackupDialog {
    KEEP,
    MAX_SIZE,
    FOLDER,
    RESTORE,
    DELETE,
}

@Composable
fun AbsBackupsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsBackupsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var dialog by rememberSaveable { mutableStateOf<BackupDialog?>(null) }
    var targetId by rememberSaveable { mutableStateOf<String?>(null) }
    val target = state.setup?.backups?.firstOrNull { it.id == targetId }

    val saveLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
        ) { uri ->
            targetId?.let { id -> if (uri != null) viewModel.download(id, uri) }
        }
    val pickLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.upload(uri)
        }

    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(
                message.serverText ?: resources.getString(message.textRes),
            )
        }
    }

    state.setup?.let { setup ->
        BackupDialogs(
            dialog = dialog,
            setup = setup,
            target = target,
            itemFilesTask = state.itemFilesTask,
            viewModel = viewModel,
            onDismiss = { dialog = null },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.title_server_backups),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.setup,
            failed = state.failed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { setup ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                item(key = "note") { AdminNote(text = stringResource(R.string.abs_backups_note)) }
                item(key = "actions") {
                    BackupActions(
                        job = state.job,
                        enabled = state.canChange,
                        onCreate = viewModel::create,
                        onUpload = { pickLauncher.launch(arrayOf(ANY_MIME_TYPE)) },
                    )
                }
                item(key = "settings") {
                    BackupSettings(
                        setup = setup,
                        enabled = state.canChange,
                        onSetSchedule = viewModel::setSchedule,
                        onValidateSchedule = viewModel::validateSchedule,
                        onOpen = { dialog = it },
                    )
                }
                item(key = "backups") {
                    BackupList(
                        backups = setup.backups,
                        enabled = state.canChange,
                        onRestore = {
                            targetId = it.id
                            dialog = BackupDialog.RESTORE
                        },
                        onDownload = {
                            targetId = it.id
                            saveLauncher.launch(it.fileName)
                        },
                        onDelete = {
                            targetId = it.id
                            dialog = BackupDialog.DELETE
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupDialogs(
    dialog: BackupDialog?,
    setup: AbsBackupSetup,
    target: AbsBackup?,
    itemFilesTask: AbsTask?,
    viewModel: AbsBackupsViewModel,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        null -> Unit
        BackupDialog.KEEP ->
            BackupsToKeepDialog(
                current = setup.backupsToKeep,
                onConfirm = {
                    viewModel.setBackupsToKeep(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        BackupDialog.MAX_SIZE ->
            MaxBackupSizeDialog(
                current = setup.maxSizeGb,
                onConfirm = {
                    viewModel.setMaxSize(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        BackupDialog.FOLDER ->
            ServerFolderPickerDialog(
                loadFolders = viewModel::browseFolders,
                conflictRes = { null },
                onConfirm = { path ->
                    viewModel.setFolder(path)
                    onDismiss()
                },
                onDismiss = onDismiss,
                title = stringResource(R.string.abs_backup_folder_title),
                hint = stringResource(R.string.abs_backup_folder_hint),
                confirmLabel = stringResource(R.string.action_save),
            )
        BackupDialog.RESTORE ->
            if (target != null) {
                RestoreBackupDialog(
                    created = target.createdLabel(),
                    itemFilesTask = itemFilesTask,
                    onConfirm = {
                        viewModel.restore(target.id)
                        onDismiss()
                    },
                    onDismiss = onDismiss,
                )
            }
        BackupDialog.DELETE ->
            if (target != null) {
                AfinityConfirmDialog(
                    title = stringResource(R.string.abs_backup_delete_title),
                    subject = target.createdLabel(),
                    message = stringResource(R.string.abs_backup_delete_message),
                    confirmLabel = stringResource(R.string.action_delete),
                    onConfirm = {
                        viewModel.delete(target.id)
                        onDismiss()
                    },
                    onDismiss = onDismiss,
                )
            }
    }
}

@Composable
private fun BackupActions(
    job: AbsBackupJob?,
    enabled: Boolean,
    onCreate: () -> Unit,
    onUpload: () -> Unit,
) {
    SettingsGroup {
        when (job) {
            null -> {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_add),
                    title = stringResource(R.string.server_backup_create),
                    onClick = onCreate,
                    enabled = enabled,
                    trailing = {},
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_upload),
                    title = stringResource(R.string.abs_backup_upload),
                    subtitle = stringResource(R.string.abs_backup_upload_summary),
                    onClick = onUpload,
                    enabled = enabled,
                    trailing = {},
                )
            }
            AbsBackupJob.Creating ->
                AdminProgressRow(
                    title = stringResource(R.string.server_backup_creating),
                    subtitle = stringResource(R.string.server_backup_creating_summary),
                    iconRes = R.drawable.ic_history,
                )
            AbsBackupJob.Restoring ->
                AdminProgressRow(
                    title = stringResource(R.string.abs_backup_restoring),
                    subtitle = stringResource(R.string.abs_backup_restoring_summary),
                    iconRes = R.drawable.ic_restore,
                )
            is AbsBackupJob.Uploading ->
                AdminProgressRow(
                    title = stringResource(R.string.abs_backup_uploading),
                    subtitle = job.fileName,
                    iconRes = R.drawable.ic_upload,
                    percent = job.percent,
                )
            is AbsBackupJob.Downloading ->
                AdminProgressRow(
                    title = stringResource(R.string.abs_backup_downloading),
                    subtitle = job.fileName,
                    iconRes = R.drawable.ic_download,
                    percent = job.percent,
                )
        }
    }
}

@Composable
private fun BackupSettings(
    setup: AbsBackupSetup,
    enabled: Boolean,
    onSetSchedule: (expression: String) -> Unit,
    onValidateSchedule: suspend (expression: String) -> Result<Unit>,
    onOpen: (BackupDialog) -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.settings_title)) {
        AbsScheduleRows(
            label = stringResource(R.string.abs_backup_automatic),
            expression = setup.schedule,
            defaultExpression = DEFAULT_BACKUP_SCHEDULE,
            nextRunFormat = R.string.abs_backup_next_fmt,
            enabled = enabled,
            timeZone = setup.timeZone,
            onChange = onSetSchedule,
            onValidate = onValidateSchedule,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsItem(
            title = stringResource(R.string.abs_backup_keep),
            subtitle = setup.backupsToKeep.toString(),
            onClick = { onOpen(BackupDialog.KEEP) },
            enabled = enabled,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsItem(
            title = stringResource(R.string.abs_backup_max_size),
            subtitle =
                if (setup.maxSizeGb == NO_SIZE_LIMIT) {
                    stringResource(R.string.abs_backup_no_limit)
                } else {
                    stringResource(R.string.abs_backup_max_size_fmt, setup.maxSizeGb)
                },
            onClick = { onOpen(BackupDialog.MAX_SIZE) },
            enabled = enabled,
        )
        SettingsDivider(startPadding = 16.dp)
        if (setup.isFolderFixed) {
            SettingsItem(
                title = stringResource(R.string.abs_backup_folder),
                subtitle = setup.folder + "\n" + stringResource(R.string.abs_backup_folder_fixed),
            )
        } else {
            SettingsItem(
                title = stringResource(R.string.abs_backup_folder),
                subtitle = setup.folder,
                onClick = { onOpen(BackupDialog.FOLDER) },
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun BackupList(
    backups: List<AbsBackup>,
    enabled: Boolean,
    onRestore: (AbsBackup) -> Unit,
    onDownload: (AbsBackup) -> Unit,
    onDelete: (AbsBackup) -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.abs_backups_on_server)) {
        if (backups.isEmpty()) {
            Text(
                text = stringResource(R.string.server_backups_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        backups.forEachIndexed { index, backup ->
            key(backup.id) {
                if (index > 0) SettingsDivider()
                BackupRow(
                    backup = backup,
                    enabled = enabled,
                    onRestore = { onRestore(backup) },
                    onDownload = { onDownload(backup) },
                    onDelete = { onDelete(backup) },
                )
            }
        }
    }
}

@Composable
private fun BackupRow(
    backup: AbsBackup,
    enabled: Boolean,
    onRestore: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val size = backup.sizeBytes?.let { formatFileSize(context, it) }
    val errorColor = MaterialTheme.colorScheme.error.takeUnless { backup.isRestorable }
    val restoreAction =
        DetailMenuAction(
            label = stringResource(R.string.abs_backup_restore),
            iconRes = R.drawable.ic_restore,
            onClick = onRestore,
        )
    val fileActions =
        listOf(
            DetailMenuAction(
                label = stringResource(R.string.action_download),
                iconRes = R.drawable.ic_download,
                onClick = onDownload,
            ),
            DetailMenuAction(
                label = stringResource(R.string.action_delete),
                iconRes = R.drawable.ic_delete,
                onClick = onDelete,
                destructive = true,
            ),
        )

    SettingsItem(
        icon =
            painterResource(
                id =
                    if (backup.isRestorable) R.drawable.ic_database
                    else R.drawable.ic_alert_triangle,
            ),
        title = backup.createdLabel(),
        subtitle =
            if (backup.isRestorable) {
                listOfNotNull(size, backup.serverVersion).joinToString(" · ")
            } else {
                stringResource(R.string.abs_backup_too_old)
            },
        subtitleColor = errorColor,
        iconTint = errorColor,
        trailing = {
            LibraryMenu(
                actions =
                    if (backup.isRestorable) listOf(restoreAction) + fileActions else fileActions,
                enabled = enabled,
                contentDescription = stringResource(R.string.cd_abs_backup_actions),
            )
        },
    )
}

@Composable
private fun AbsBackup.createdLabel(): String {
    val formatter = rememberAdminTimeFormatter(DateSkeleton.MONTH_DAY_YEAR)
    return createdAt?.let {
        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(formatter)
    } ?: fileName
}
