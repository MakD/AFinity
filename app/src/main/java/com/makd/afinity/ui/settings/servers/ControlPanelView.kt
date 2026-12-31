package com.makd.afinity.ui.settings.servers

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.admin.ActivityFilter
import com.makd.afinity.data.models.server.StorageDevice
import com.makd.afinity.ui.admin.components.AdminPill
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.QuickActionButton
import com.makd.afinity.ui.admin.config.ConfigFormIds
import com.makd.afinity.ui.admin.plugins.labelRes
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsGroupTitle
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.settings.servers.components.ActiveSessionsSection
import com.makd.afinity.ui.settings.servers.components.SessionRemoteSheet
import com.makd.afinity.ui.settings.servers.components.toActiveSession
import com.makd.afinity.util.formatFileSize
import org.jellyfin.sdk.model.api.PluginInfo
import org.jellyfin.sdk.model.api.SessionInfoDto
import org.jellyfin.sdk.model.api.TaskCompletionStatus
import org.jellyfin.sdk.model.api.TaskInfo
import org.jellyfin.sdk.model.api.TaskState

@Composable
fun ControlPanelScreen(
    onBackClick: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenLibraries: () -> Unit,
    onOpenActivity: (ActivityFilter) -> Unit,
    onOpenDevices: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenApiKeys: () -> Unit,
    onOpenBackups: () -> Unit,
    onOpenSettings: (formId: String) -> Unit,
    modifier: Modifier = Modifier,
    isDualPane: Boolean = false,
    viewModel: ControlPanelViewModel = hiltViewModel(),
) {
    val tasks by viewModel.scheduledTasks.collectAsStateWithLifecycle()
    val serverName by viewModel.serverName.collectAsStateWithLifecycle()
    val serverVersion by viewModel.serverVersion.collectAsStateWithLifecycle()
    val systemInfo by viewModel.systemInfo.collectAsStateWithLifecycle()
    val pluginProblems by viewModel.pluginProblems.collectAsStateWithLifecycle()
    val pluginsPendingRestart by viewModel.pluginsPendingRestart.collectAsStateWithLifecycle()
    val restartingPluginNames by viewModel.restartingPluginNames.collectAsStateWithLifecycle()
    val isCreatingBackup by viewModel.isCreatingBackup.collectAsStateWithLifecycle()
    val userCount by viewModel.userCount.collectAsStateWithLifecycle()
    val deviceCount by viewModel.deviceCount.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    if (!isDualPane) {
        CommandErrorEffect(viewModel = viewModel, snackbarHostState = snackbarHostState)
    }

    AdminScaffold(
        title = stringResource(R.string.title_control_panel),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding)
                    .padding(
                        start = 16.dp,
                        top = 16.dp,
                        end = if (isDualPane) 0.dp else 16.dp,
                        bottom = 16.dp,
                    ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            ServerHeader(name = serverName, version = systemInfo?.version ?: serverVersion)

            if (!isDualPane) {
                ControlPanelOverview(
                    viewModel = viewModel,
                    onOpenActivity = onOpenActivity,
                    onOpenPlugins = onOpenPlugins,
                    onOpenTask = onOpenTask,
                )
            }

            val runningTasks = tasks.orEmpty().filter { it.state != TaskState.IDLE }

            SettingsGroup(
                title = stringResource(R.string.section_server),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_settings),
                    title = stringResource(R.string.config_general_title),
                    subtitle = stringResource(R.string.config_general_summary),
                    onClick = { onOpenSettings(ConfigFormIds.GENERAL) },
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_users_group),
                    title = stringResource(R.string.title_users),
                    subtitle =
                        userCount?.let { stringResource(R.string.users_count_fmt, it) }
                            ?: stringResource(R.string.users_summary),
                    onClick = onOpenUsers,
                )
            }

            SettingsGroup(
                title = stringResource(R.string.libraries_title),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_folder),
                    title = stringResource(R.string.libraries_title),
                    subtitle = stringResource(R.string.libraries_admin_summary),
                    onClick = onOpenLibraries,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_layout_grid),
                    title = stringResource(R.string.config_library_display_title),
                    subtitle = stringResource(R.string.config_library_display_summary),
                    onClick = { onOpenSettings(ConfigFormIds.LIBRARY_DISPLAY) },
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_info),
                    title = stringResource(R.string.config_metadata_title),
                    subtitle = stringResource(R.string.config_metadata_summary),
                    onClick = { onOpenSettings(ConfigFormIds.LIBRARY_METADATA) },
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_edit),
                    title = stringResource(R.string.config_nfo_title),
                    subtitle = stringResource(R.string.config_nfo_summary),
                    onClick = { onOpenSettings(ConfigFormIds.NFO) },
                )
            }

            SettingsGroup(
                title = stringResource(R.string.config_playback_title),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_movie),
                    title = stringResource(R.string.config_transcoding_title),
                    subtitle = stringResource(R.string.config_transcoding_summary),
                    onClick = { onOpenSettings(ConfigFormIds.TRANSCODING) },
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_replay),
                    title = stringResource(R.string.config_section_resume),
                    subtitle = stringResource(R.string.config_resume_summary),
                    onClick = { onOpenSettings(ConfigFormIds.RESUME) },
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_speed),
                    title = stringResource(R.string.config_section_streaming),
                    subtitle = stringResource(R.string.config_streaming_summary),
                    onClick = { onOpenSettings(ConfigFormIds.STREAMING) },
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_photo_search),
                    title = stringResource(R.string.config_trickplay_title),
                    subtitle = stringResource(R.string.config_trickplay_summary),
                    onClick = { onOpenSettings(ConfigFormIds.TRICKPLAY) },
                )
            }

            SettingsGroup(
                title = stringResource(R.string.title_devices),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_devices),
                    title = stringResource(R.string.title_devices),
                    subtitle =
                        deviceCount?.let { stringResource(R.string.devices_count_fmt, it) }
                            ?: stringResource(R.string.devices_summary),
                    onClick = onOpenDevices,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_history),
                    title = stringResource(R.string.title_activity),
                    subtitle = stringResource(R.string.activity_summary),
                    onClick = { onOpenActivity(ActivityFilter.ALL) },
                )
            }

            SettingsGroup(
                title = stringResource(R.string.section_advanced),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_world),
                    title = stringResource(R.string.config_networking_title),
                    subtitle = stringResource(R.string.config_networking_summary),
                    onClick = { onOpenSettings(ConfigFormIds.NETWORKING) },
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_lock_filled),
                    title = stringResource(R.string.title_api_keys),
                    subtitle = stringResource(R.string.api_keys_summary),
                    onClick = onOpenApiKeys,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_database),
                    title = stringResource(R.string.title_server_backups),
                    subtitle =
                        if (isCreatingBackup) stringResource(R.string.server_backup_creating)
                        else stringResource(R.string.server_backups_summary),
                    onClick = onOpenBackups,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_logs),
                    title = stringResource(R.string.title_server_logs),
                    subtitle = stringResource(R.string.server_logs_summary),
                    onClick = onOpenLogs,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_schedule),
                    title = stringResource(R.string.title_scheduled_tasks),
                    subtitle =
                        runningTasks.firstOrNull()?.name?.let {
                            stringResource(R.string.tasks_running_fmt, it)
                        } ?: stringResource(R.string.scheduled_tasks_summary),
                    onClick = onOpenTasks,
                )
            }

            SettingsGroup(
                title = stringResource(R.string.title_plugins),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_puzzle),
                    title = stringResource(R.string.title_plugins),
                    subtitle =
                        when {
                            pluginsPendingRestart -> stringResource(R.string.plugin_status_restart)
                            pluginProblems.isNotEmpty() -> pluginProblems.first().name
                            else -> stringResource(R.string.plugins_summary)
                        },
                    onClick = onOpenPlugins,
                )
            }
        }
    }
}

@Composable
fun ControlPanelOverviewScreen(
    onOpenActivity: (ActivityFilter) -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenTask: (String) -> Unit,
    viewModel: ControlPanelViewModel,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    CommandErrorEffect(viewModel = viewModel, snackbarHostState = snackbarHostState)

    AdminScaffold(
        title = stringResource(R.string.control_panel_overview),
        onBackClick = null,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding)
                    .padding(16.dp),
        ) {
            ControlPanelOverview(
                viewModel = viewModel,
                onOpenActivity = onOpenActivity,
                onOpenPlugins = onOpenPlugins,
                onOpenTask = onOpenTask,
            )
        }
    }
}

@Composable
private fun CommandErrorEffect(
    viewModel: ControlPanelViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val commandFailedMessage = stringResource(R.string.session_command_failed)

    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.commandError.collect { snackbarHostState.showSnackbar(commandFailedMessage) }
    }
}

@Composable
private fun ControlPanelOverview(
    viewModel: ControlPanelViewModel,
    onOpenActivity: (ActivityFilter) -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenTask: (String) -> Unit,
) {
    val tasks by viewModel.scheduledTasks.collectAsStateWithLifecycle()
    val sessions by viewModel.activeSessions.collectAsStateWithLifecycle()
    val isLibraryRefreshing by viewModel.isLibraryRefreshing.collectAsStateWithLifecycle()
    val pendingPause by viewModel.pendingPause.collectAsStateWithLifecycle()
    val pendingTaskCommands by viewModel.pendingTaskCommands.collectAsStateWithLifecycle()
    val sessionsFailed by viewModel.sessionsFailed.collectAsStateWithLifecycle()
    val tasksFailed by viewModel.tasksFailed.collectAsStateWithLifecycle()
    val serverName by viewModel.serverName.collectAsStateWithLifecycle()
    val systemInfo by viewModel.systemInfo.collectAsStateWithLifecycle()
    val pluginProblems by viewModel.pluginProblems.collectAsStateWithLifecycle()
    val pluginsPendingRestart by viewModel.pluginsPendingRestart.collectAsStateWithLifecycle()
    val restartingPluginNames by viewModel.restartingPluginNames.collectAsStateWithLifecycle()
    val failedSignIns by viewModel.failedSignIns.collectAsStateWithLifecycle()
    val fullDisks by viewModel.fullDisks.collectAsStateWithLifecycle()

    val remoteSessionId by viewModel.remoteSessionId.collectAsStateWithLifecycle()
    val pendingPowerAction by viewModel.pendingPowerAction.collectAsStateWithLifecycle()

    val remoteSession = sessions?.firstOrNull { it.id != null && it.id == remoteSessionId }

    if (remoteSession != null) {
        SessionRemoteSheet(
            session = remoteSession,
            imageBase = viewModel.imageBase,
            isOwnSession = remoteSession.userId == viewModel.currentUserId,
            pendingPause = remoteSession.id?.let { pendingPause[it] },
            onDismiss = { viewModel.showRemote(null) },
            onTogglePause = { viewModel.togglePause(remoteSession) },
            onSeekBy = { viewModel.seekBy(remoteSession, it) },
            onSeekTo = { ticks -> remoteSession.id?.let { viewModel.seekTo(it, ticks) } },
            onPlaystate = { command ->
                remoteSession.id?.let { viewModel.sendPlaystate(it, command) }
            },
            onSetVolume = { volume -> remoteSession.id?.let { viewModel.setVolume(it, volume) } },
            onToggleMute = {
                remoteSession.id?.let {
                    viewModel.toggleMute(it, remoteSession.playState?.isMuted == true)
                }
            },
            onSendMessage = { text -> remoteSession.id?.let { viewModel.sendMessage(it, text) } },
        )
    }

    if (pendingPowerAction == ServerPowerAction.RESTART) {
        AfinityConfirmDialog(
            title = stringResource(R.string.dialog_restart_server_title),
            message = stringResource(R.string.dialog_restart_server_message, serverName),
            confirmLabel = stringResource(R.string.action_restart),
            onConfirm = {
                viewModel.restartServer()
                viewModel.confirmPowerAction(null)
            },
            onDismiss = { viewModel.confirmPowerAction(null) },
        )
    }

    if (pendingPowerAction == ServerPowerAction.SHUTDOWN) {
        AfinityConfirmDialog(
            title = stringResource(R.string.dialog_shutdown_server_title),
            message = stringResource(R.string.dialog_shutdown_server_message, serverName),
            confirmLabel = stringResource(R.string.action_shutdown),
            onConfirm = {
                viewModel.shutdownServer()
                viewModel.confirmPowerAction(null)
            },
            onDismiss = { viewModel.confirmPowerAction(null) },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (sessionsFailed || tasksFailed) {
            AfinityErrorBanner(
                message = stringResource(R.string.error_load_content_generic),
                onAction = viewModel::retry,
            )
        }

        val restartRequired = systemInfo?.hasPendingRestart == true || pluginsPendingRestart
        val failedTasks =
            tasks.orEmpty().filter { it.lastExecutionResult?.status == TaskCompletionStatus.FAILED }
        val needsAttention =
            restartRequired ||
                failedSignIns > 0 ||
                fullDisks.isNotEmpty() ||
                pluginProblems.isNotEmpty() ||
                failedTasks.isNotEmpty()
        if (needsAttention) {
            AttentionCard(
                serverName = serverName,
                restartRequired = restartRequired,
                restartingPluginNames = restartingPluginNames,
                hasPendingConfigRestart = systemInfo?.hasPendingRestart == true,
                failedSignIns = failedSignIns,
                fullDisks = fullDisks,
                pluginProblems = pluginProblems,
                failedTasks = failedTasks,
                onRestart = { viewModel.confirmPowerAction(ServerPowerAction.RESTART) },
                onOpenSignIns = { onOpenActivity(ActivityFilter.FAILED_SIGN_INS) },
                onOpenPlugins = onOpenPlugins,
                onOpenTask = onOpenTask,
            )
        }

        if (!sessionsFailed) {
            JellyfinSessionsSection(
                sessions = sessions ?: emptyList(),
                imageBase = viewModel.imageBase,
                loading = sessions == null,
                pendingPause = pendingPause,
                onOpenRemote = { viewModel.showRemote(it.id) },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickActionButton(
                label = stringResource(R.string.action_refresh_libraries),
                icon = painterResource(R.drawable.ic_refresh),
                onClick = { viewModel.refreshAllLibraries() },
                isLoading = isLibraryRefreshing,
                enabled = !isLibraryRefreshing,
                modifier = Modifier.weight(1f),
            )
            QuickActionButton(
                label = stringResource(R.string.action_restart),
                icon = painterResource(R.drawable.ic_restart),
                onClick = { viewModel.confirmPowerAction(ServerPowerAction.RESTART) },
                isDangerous = true,
                modifier = Modifier.weight(1f),
            )
            QuickActionButton(
                label = stringResource(R.string.action_shutdown),
                icon = painterResource(R.drawable.ic_power),
                onClick = { viewModel.confirmPowerAction(ServerPowerAction.SHUTDOWN) },
                isDangerous = true,
                modifier = Modifier.weight(1f),
            )
        }

        val runningTasks = tasks.orEmpty().filter { it.state != TaskState.IDLE }
        if (runningTasks.isNotEmpty()) {
            SettingsGroup(
                title = stringResource(R.string.category_running),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
                runningTasks.forEachIndexed { index, task ->
                    val taskId = task.id ?: return@forEachIndexed
                    androidx.compose.runtime.key(taskId) {
                        if (index > 0) TaskDivider()
                        TaskRow(
                            task = task,
                            isPending = taskId in pendingTaskCommands,
                            onOpen = { onOpenTask(taskId) },
                            onRun = {},
                            onStop = { viewModel.stopTask(taskId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ServerHeader(
    name: String,
    version: String?,
    @DrawableRes iconRes: Int = R.drawable.ic_server,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier =
                Modifier.size(48.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(14.dp),
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (version != null) {
                Text(
                    text = stringResource(R.string.server_version_fmt, version),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AttentionCard(
    serverName: String,
    restartRequired: Boolean,
    restartingPluginNames: List<String>,
    hasPendingConfigRestart: Boolean,
    failedSignIns: Int,
    fullDisks: List<StorageDevice>,
    pluginProblems: List<PluginInfo>,
    failedTasks: List<TaskInfo>,
    onRestart: () -> Unit,
    onOpenSignIns: () -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenTask: (String) -> Unit,
) {
    Column {
        SettingsGroupTitle(title = stringResource(R.string.section_needs_attention))
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                var shown = 0
                if (restartRequired) {
                    shown++
                    val targetServer =
                        serverName.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.generic_server_name)
                    val restartTitle =
                        serverName
                            .takeIf { it.isNotBlank() }
                            ?.let { stringResource(R.string.attention_server_restart_title, it) }
                            ?: stringResource(R.string.attention_restart_required)
                    val restartSubtitle =
                        when {
                            restartingPluginNames.size == 1 ->
                                stringResource(
                                    R.string.attention_restart_plugin_single,
                                    targetServer,
                                    restartingPluginNames.first(),
                                )
                            restartingPluginNames.size > 1 ->
                                stringResource(
                                    R.string.attention_restart_plugin_multiple,
                                    targetServer,
                                    restartingPluginNames.size,
                                    restartingPluginNames.take(2).joinToString(", "),
                                )
                            hasPendingConfigRestart ->
                                stringResource(R.string.attention_restart_config, targetServer)
                            else ->
                                stringResource(
                                    R.string.attention_restart_required_summary,
                                    targetServer,
                                )
                        }
                    SettingsItem(
                        icon = painterResource(id = R.drawable.ic_restart),
                        title = restartTitle,
                        subtitle = restartSubtitle,
                        trailing = {
                            TextButton(onClick = onRestart) {
                                Text(stringResource(R.string.action_restart))
                            }
                        },
                    )
                }
                if (failedSignIns > 0) {
                    if (shown++ > 0) SettingsDivider()
                    SettingsItem(
                        icon = painterResource(id = R.drawable.ic_security),
                        title = stringResource(R.string.attention_failed_sign_ins),
                        subtitle = stringResource(R.string.attention_failed_sign_ins_summary),
                        onClick = onOpenSignIns,
                        trailing = { AdminPill(text = failedSignIns.toString()) },
                    )
                }
                val context = LocalContext.current
                fullDisks.forEach { disk ->
                    if (shown++ > 0) SettingsDivider()
                    SettingsItem(
                        icon = painterResource(id = R.drawable.ic_database),
                        title = disk.label,
                        subtitle =
                            stringResource(
                                R.string.attention_disk_full_fmt,
                                formatFileSize(context, disk.freeSpace),
                            ),
                    )
                }
                pluginProblems.forEach { plugin ->
                    if (shown++ > 0) SettingsDivider()
                    SettingsItem(
                        icon = painterResource(id = R.drawable.ic_puzzle),
                        title = plugin.name,
                        subtitle = plugin.status.labelRes()?.let { stringResource(it) },
                        onClick = onOpenPlugins,
                    )
                }
                failedTasks.forEach { task ->
                    val taskId = task.id ?: return@forEach
                    if (shown++ > 0) SettingsDivider()
                    SettingsItem(
                        icon = painterResource(id = R.drawable.ic_alert_triangle),
                        title = task.name.orEmpty(),
                        subtitle = stringResource(R.string.attention_task_failed),
                        onClick = { onOpenTask(taskId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun JellyfinSessionsSection(
    sessions: List<SessionInfoDto>,
    imageBase: String,
    loading: Boolean,
    pendingPause: Map<String, Boolean>,
    onOpenRemote: (SessionInfoDto) -> Unit,
) {
    val playing =
        remember(sessions) {
            sessions
                .filter { it.nowPlayingItem != null }
                .sortedWith(compareBy({ it.userName }, { it.deviceName }, { it.client }, { it.id }))
        }
    val cards =
        remember(playing, imageBase, pendingPause) {
            playing.mapNotNull { session ->
                session.toActiveSession(imageBase, session.id?.let { pendingPause[it] })
            }
        }

    ActiveSessionsSection(
        sessions = cards,
        idleCount = sessions.size - playing.size,
        loading = loading,
        onOpenSession = { index -> playing.getOrNull(index)?.let(onOpenRemote) },
    )
}
