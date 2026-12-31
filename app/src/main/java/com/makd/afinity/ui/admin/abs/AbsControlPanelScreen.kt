package com.makd.afinity.ui.admin.abs

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsBackupJob
import com.makd.afinity.data.models.audiobookshelf.AbsServerTotals
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.tasks.TaskTone
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsGroupTitle
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.StatTile
import com.makd.afinity.ui.settings.servers.ServerHeader
import com.makd.afinity.ui.settings.servers.TaskDivider
import com.makd.afinity.ui.settings.servers.TaskRowAction
import com.makd.afinity.ui.settings.servers.TaskStatusRow
import com.makd.afinity.ui.settings.servers.components.ActiveSession
import com.makd.afinity.ui.settings.servers.components.ActiveSessionsSection
import com.makd.afinity.util.formatFileSize

private const val MS_PER_SECOND = 1_000
private const val SECONDS_PER_HOUR = 3_600.0
private const val NARROW_TILES_PER_ROW = 2
private const val WIDE_TILES_PER_ROW = 3
private val WideTotalsMinWidth = 560.dp

@Composable
fun AbsControlPanelScreen(
    onBackClick: () -> Unit,
    onOpenGeneral: () -> Unit,
    onOpenLibraries: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenMetadataProviders: () -> Unit,
    onOpenRssFeeds: () -> Unit,
    onOpenYear: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenSessions: () -> Unit,
    onOpenApiKeys: () -> Unit,
    onOpenBackups: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenEmail: () -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenItem: (String) -> Unit,
    onPlaySession: (AbsSession) -> Unit,
    viewModel: AbsControlPanelViewModel,
    modifier: Modifier = Modifier,
    isDualPane: Boolean = false,
) {
    val backupJob by viewModel.backupJob.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val userCount by viewModel.userCount.collectAsStateWithLifecycle()
    val libraryCount by viewModel.libraryCount.collectAsStateWithLifecycle()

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
            ServerHeader(
                name = stringResource(R.string.pref_audiobookshelf),
                version = account?.serverVersion,
                iconRes = R.drawable.ic_audiobookshelf_light,
            )

            if (!isDualPane) {
                AbsControlPanelOverview(
                    onOpenItem = onOpenItem,
                    onPlaySession = onPlaySession,
                    viewModel = viewModel,
                )
            }

            SettingsGroup(
                title = stringResource(R.string.section_server),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_settings),
                    title = stringResource(R.string.config_general_title),
                    subtitle = stringResource(R.string.abs_general_summary),
                    onClick = onOpenGeneral,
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
                    subtitle =
                        libraryCount?.let { stringResource(R.string.libraries_count_fmt, it) }
                            ?: stringResource(R.string.libraries_admin_summary),
                    onClick = onOpenLibraries,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_bookmarks),
                    title = stringResource(R.string.abs_terms_title),
                    subtitle = stringResource(R.string.abs_terms_summary),
                    onClick = onOpenTerms,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_search),
                    title = stringResource(R.string.abs_providers_title),
                    subtitle = stringResource(R.string.abs_providers_summary),
                    onClick = onOpenMetadataProviders,
                )
            }

            SettingsGroup(
                title = stringResource(R.string.abs_section_listening),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_history),
                    title = stringResource(R.string.abs_sessions_title),
                    subtitle = stringResource(R.string.abs_sessions_summary),
                    onClick = onOpenSessions,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_rss),
                    title = stringResource(R.string.abs_feeds_title),
                    subtitle = stringResource(R.string.abs_feeds_summary),
                    onClick = onOpenRssFeeds,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_calendar),
                    title = stringResource(R.string.abs_year_title),
                    subtitle = stringResource(R.string.abs_year_summary),
                    onClick = onOpenYear,
                )
            }

            SettingsGroup(
                title = stringResource(R.string.section_advanced),
                startPadding = 0.dp,
                endPadding = 0.dp,
            ) {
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
                        stringResource(
                            when (backupJob) {
                                null -> R.string.server_backups_summary
                                AbsBackupJob.Creating -> R.string.server_backup_creating
                                AbsBackupJob.Restoring -> R.string.abs_backup_restoring
                                is AbsBackupJob.Uploading -> R.string.abs_backup_uploading
                                is AbsBackupJob.Downloading -> R.string.abs_backup_downloading
                            },
                        ),
                    onClick = onOpenBackups,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_logs),
                    title = stringResource(R.string.title_server_logs),
                    subtitle = stringResource(R.string.abs_logs_summary),
                    onClick = onOpenLogs,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_message_outgoing),
                    title = stringResource(R.string.plugin_category_notifications),
                    subtitle = stringResource(R.string.abs_notifications_summary),
                    onClick = onOpenNotifications,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_book),
                    title = stringResource(R.string.abs_email_title),
                    subtitle = stringResource(R.string.abs_email_summary),
                    onClick = onOpenEmail,
                )
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_login),
                    title = stringResource(R.string.abs_sign_in_title),
                    subtitle = stringResource(R.string.abs_sign_in_summary),
                    onClick = onOpenSignIn,
                )
            }
        }
    }
}

@Composable
fun AbsControlPanelOverviewScreen(
    onOpenItem: (String) -> Unit,
    onPlaySession: (AbsSession) -> Unit,
    viewModel: AbsControlPanelViewModel,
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
            AbsControlPanelOverview(
                onOpenItem = onOpenItem,
                onPlaySession = onPlaySession,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun CommandErrorEffect(
    viewModel: AbsControlPanelViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val commandFailedMessage = stringResource(R.string.session_command_failed)

    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.commandError.collect { snackbarHostState.showSnackbar(commandFailedMessage) }
    }
}

@Composable
private fun AbsControlPanelOverview(
    onOpenItem: (String) -> Unit,
    onPlaySession: (AbsSession) -> Unit,
    viewModel: AbsControlPanelViewModel,
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val stoppingTaskIds by viewModel.stoppingTaskIds.collectAsStateWithLifecycle()
    val totals by viewModel.totals.collectAsStateWithLifecycle()
    val sessionsFailed by viewModel.sessionsFailed.collectAsStateWithLifecycle()
    val tasksFailed by viewModel.tasksFailed.collectAsStateWithLifecycle()

    var sheetSessionId by rememberSaveable { mutableStateOf<String?>(null) }

    sessions
        ?.firstOrNull { it.id == sheetSessionId }
        ?.let { session ->
            AbsSessionSheet(
                session = session,
                isOpen = true,
                canDelete = false,
                imageBase = viewModel.imageBase,
                onDismiss = { sheetSessionId = null },
                onOpenItem = { itemId ->
                    sheetSessionId = null
                    onOpenItem(itemId)
                },
                onPlay = {
                    sheetSessionId = null
                    onPlaySession(it)
                },
                onClose = {
                    sheetSessionId = null
                    viewModel.closeSession(session.id)
                },
                onDelete = {},
            )
        }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (sessionsFailed || tasksFailed) {
            AfinityErrorBanner(
                message = stringResource(R.string.error_load_content_generic),
                onAction = viewModel::retry,
            )
        }

        if (!sessionsFailed) {
            val openSessions = sessions
            val imageBase = viewModel.imageBase
            val listening =
                remember(openSessions) { openSessions.orEmpty().filter { it.isListening } }
            val cards =
                remember(listening, imageBase) { listening.map { it.toActiveSession(imageBase) } }
            ActiveSessionsSection(
                sessions = cards,
                idleCount = openSessions.orEmpty().size - cards.size,
                loading = openSessions == null,
                onOpenSession = { index -> sheetSessionId = listening.getOrNull(index)?.id },
            )
        }

        if (tasks.isNotEmpty()) {
            AbsTasksGroup(
                tasks = tasks,
                stoppingTaskIds = stoppingTaskIds,
                onStop = viewModel::stopTask,
            )
        }

        ServerTotals(totals = totals)
    }
}

@Composable
private fun AbsTasksGroup(
    tasks: List<AbsTask>,
    stoppingTaskIds: Set<String>,
    onStop: (AbsTask) -> Unit,
) {
    SettingsGroup(
        title = stringResource(R.string.abs_tasks_title),
        startPadding = 0.dp,
        endPadding = 0.dp,
    ) {
        tasks.forEachIndexed { index, task ->
            key(task.id) {
                val isStopping = !task.isFinished && task.id in stoppingTaskIds
                if (index > 0) TaskDivider()
                TaskStatusRow(
                    iconRes = absTaskIconRes(task),
                    title = absTaskTitle(task),
                    subtitle = absTaskStatus(task = task, isStopping = isStopping),
                    tone =
                        when {
                            !task.isFinished -> TaskTone.ACTIVE
                            task.isFailed -> TaskTone.ERROR
                            else -> TaskTone.NEUTRAL
                        },
                    isRunning = !task.isFinished,
                    progress = task.progress?.toDouble(),
                    trailing =
                        if (task.cancellableLibraryId != null) {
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
            }
        }
    }
}

internal class AbsStat(
    @param:DrawableRes val iconRes: Int,
    val value: String?,
    @param:StringRes val labelRes: Int,
)

@Composable
private fun ServerTotals(totals: AbsServerTotals?) {
    val context = LocalContext.current
    val tiles =
        listOf(
            AbsStat(
                iconRes = R.drawable.ic_book_audio,
                value = totals?.books?.toString(),
                labelRes = R.string.abs_books,
            ),
            AbsStat(
                iconRes = R.drawable.ic_broadcast,
                value = totals?.podcasts?.toString(),
                labelRes = R.string.stat_podcasts,
            ),
            AbsStat(
                iconRes = R.drawable.ic_clock,
                value =
                    totals?.let {
                        stringResource(
                            R.string.duration_hours_fmt,
                            it.durationSeconds / SECONDS_PER_HOUR,
                        )
                    },
                labelRes = R.string.audiobook_details_length,
            ),
            AbsStat(
                iconRes = R.drawable.ic_database,
                value = totals?.let { formatFileSize(context, it.sizeBytes) },
                labelRes = R.string.abs_sort_option_size,
            ),
        )

    Column {
        SettingsGroupTitle(title = stringResource(R.string.abs_totals_title))
        AbsStatTiles(tiles = tiles, wideTilesPerRow = tiles.size)
    }
}

@Composable
internal fun AbsStatTiles(
    tiles: List<AbsStat>,
    modifier: Modifier = Modifier,
    wideTilesPerRow: Int = WIDE_TILES_PER_ROW,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tilesPerRow =
            if (maxWidth >= WideTotalsMinWidth) wideTilesPerRow else NARROW_TILES_PER_ROW
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tiles.chunked(tilesPerRow).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { tile ->
                        StatTile(
                            iconRes = tile.iconRes,
                            value = tile.value ?: "–",
                            label = stringResource(tile.labelRes),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

private fun AbsSession.toActiveSession(imageBase: String): ActiveSession =
    ActiveSession(
        id = id,
        title = displayTitle?.takeIf { it.isNotBlank() },
        subtitle = podcastTitle ?: displayAuthor,
        artworkUrl = coverUrl(imageBase),
        isArtworkBlurred = true,
        appName = deviceInfo?.clientName,
        deviceName = deviceInfo?.deviceName,
        deviceIconUrl = null,
        deviceLogoUrl = null,
        playMethodRes = playMethodRes(),
        positionMs = ((currentTime ?: 0.0) * MS_PER_SECOND).toLong(),
        durationMs = duration?.let { (it * MS_PER_SECOND).toLong() },
        isPaused = false,
        isShownPaused = false,
        userName = user?.username,
        userImageUrl = null,
    )
