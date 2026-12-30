package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloads
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import com.makd.afinity.ui.admin.components.AdminDateTimeFields
import com.makd.afinity.ui.admin.components.AdminNumberDialog
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.AdminWarning
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinitySheetTitle
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.DeleteItemDialog
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.settings.servers.components.SessionSheetHost
import java.time.LocalDateTime
import java.time.ZoneId

private val EPISODE_LIMIT_RANGE = 0..Int.MAX_VALUE

private enum class AutomaticDialog {
    SCHEDULE,
    LIMIT,
    KEEP,
}

@Composable
internal fun AbsPodcastMessage.text(): String {
    val message =
        if (argument == null) stringResource(textRes) else stringResource(textRes, argument)
    return if (serverText == null) message
    else stringResource(R.string.abs_providers_error_detail_fmt, message, serverText)
}

@Composable
internal fun AbsPodcastPanels(controller: AbsPodcastController, onShowMessage: (String) -> Unit) {
    val state by controller.state.collectAsStateWithLifecycle()
    val currentOnShowMessage by rememberUpdatedState(onShowMessage)
    val message = state.message
    val messageText = message?.text()

    LaunchedEffect(message) {
        if (messageText != null) {
            currentOnShowMessage(messageText)
            controller.consumeMessage()
        }
    }

    when (state.panel) {
        null -> Unit
        AbsPodcastPanel.CHECK ->
            CheckNewEpisodesDialog(
                state = state,
                onConfirm = controller::checkNew,
                onDismiss = controller::dismiss,
            )
        AbsPodcastPanel.AUTOMATIC -> AutomaticDownloadsSheet(state = state, controller = controller)
        AbsPodcastPanel.MATCH_ALL ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_podcast_match_all_title),
                message = stringResource(R.string.abs_podcast_match_all_message),
                confirmLabel = stringResource(R.string.abs_match_action),
                destructive = false,
                working = state.isBusy,
                warning = state.error?.text(),
                onConfirm = controller::matchAll,
                onDismiss = controller::dismiss,
            )
        AbsPodcastPanel.CLEAR ->
            ClearEpisodeQueueDialog(
                count = state.downloads.waiting.size,
                isOneRunning = state.downloads.running != null,
                working = state.isBusy,
                error = state.error,
                onConfirm = controller::clearQueue,
                onDismiss = controller::dismiss,
            )
        AbsPodcastPanel.DELETE ->
            DeleteEpisodesDialog(
                episodes = state.deleteTargets,
                deleting = state.isBusy,
                error = state.error,
                onConfirm = controller::deleteEpisodes,
                onDismiss = controller::dismiss,
            )
    }
}

@Composable
private fun CheckNewEpisodesDialog(
    state: AbsPodcastUiState,
    onConfirm: (since: Long?, limit: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val lastCheck = state.settings.lastCheck
    var pickedSince by rememberSaveable { mutableStateOf<LocalDateTime?>(null) }
    var limitText by rememberSaveable { mutableStateOf(state.checkLimit.toString()) }
    val limit = limitText.trim().toIntOrNull()?.takeIf { it in EPISODE_LIMIT_RANGE }
    val isInvalid = limit == null && limitText.isNotBlank()

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_podcast_check_title),
        subject = stringResource(R.string.abs_podcast_check_subject),
        message = null,
        confirmLabel = stringResource(R.string.action_download),
        destructive = false,
        enabled = limit != null,
        working = state.isBusy,
        warning = state.error?.text(),
        onConfirm = {
            val since =
                pickedSince?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
                    ?: lastCheck
            limit?.let { onConfirm(since, it) }
        },
        onDismiss = onDismiss,
        extra = {
            AdminDateTimeFields(
                dateLabel = stringResource(R.string.abs_podcast_check_since),
                value = pickedSince ?: lastCheck?.toLocalDateTime(),
                onChange = { pickedSince = it },
                enabled = !state.isBusy,
            )
            AfinityTextField(
                value = limitText,
                onValueChange = { limitText = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_podcast_limit),
                enabled = !state.isBusy,
                isError = isInvalid,
                supportingText =
                    stringResource(
                        if (isInvalid) R.string.abs_notifications_number_invalid
                        else R.string.abs_podcast_limit_help,
                    ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
    )
}

@Composable
internal fun ClearEpisodeQueueDialog(
    count: Int,
    isOneRunning: Boolean,
    working: Boolean,
    error: AbsCommandError?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityConfirmDialog(
        title = stringResource(R.string.abs_podcast_clear_title),
        message =
            stringResource(
                if (isOneRunning) R.string.abs_podcast_clear_message_running_fmt
                else R.string.abs_podcast_clear_message_fmt,
                count,
            ),
        confirmLabel = stringResource(R.string.action_clear),
        destructive = false,
        working = working,
        warning = error?.text(),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
private fun DeleteEpisodesDialog(
    episodes: List<PodcastEpisode>,
    deleting: Boolean,
    error: AbsCommandError?,
    onConfirm: (withFiles: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var withFiles by rememberSaveable { mutableStateOf(false) }
    val single = episodes.singleOrNull()

    DeleteItemDialog(
        title =
            stringResource(
                if (single != null) R.string.abs_podcast_delete_title
                else R.string.abs_podcast_delete_title_many,
            ),
        targetName =
            single?.title
                ?: stringResource(R.string.abs_podcast_delete_selected_fmt, episodes.size),
        message = stringResource(R.string.abs_podcast_delete_message),
        deleting = deleting,
        errorRes = error?.textRes,
        onConfirm = { onConfirm(withFiles) },
        onDismiss = onDismiss,
        details = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                SettingsSwitchItem(
                    title =
                        stringResource(
                            if (single != null) R.string.abs_podcast_delete_file
                            else R.string.abs_delete_files,
                        ),
                    subtitle =
                        when {
                            withFiles -> null
                            single != null -> stringResource(R.string.abs_podcast_delete_file_kept)
                            else -> stringResource(R.string.abs_podcast_delete_files_kept)
                        },
                    checked = withFiles,
                    onCheckedChange = { withFiles = it },
                    enabled = !deleting,
                )
            }
            if (withFiles) {
                AfinityErrorBanner(
                    message =
                        stringResource(
                            if (single != null) R.string.abs_delete_file_warning
                            else R.string.abs_podcast_delete_files_warning,
                        ),
                )
            }
        },
    )
}

@Composable
private fun AutomaticDownloadsSheet(state: AbsPodcastUiState, controller: AbsPodcastController) {
    val title = stringResource(R.string.abs_podcast_automatic)
    val settings = state.settings
    var dialog by rememberSaveable { mutableStateOf<AutomaticDialog?>(null) }
    val canSwitch = !state.isBusy && (state.hasFeed || settings.isAutomatic)
    val canChange = !state.isBusy && state.hasFeed && settings.isAutomatic

    AutomaticDownloadDialogs(
        dialog = dialog,
        state = state,
        controller = controller,
        onDismiss = { dialog = null },
    )

    SessionSheetHost(title = title, onDismiss = controller::dismiss) { modifier ->
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "title") { AfinitySheetTitle(text = title, horizontalPadding = 0.dp) }
            state.error?.let { error ->
                item(key = "error") { AfinityErrorBanner(message = error.text()) }
            }
            if (!state.hasFeed) {
                item(key = "no_feed") {
                    AdminWarning(text = stringResource(R.string.abs_podcast_automatic_no_feed))
                }
            }
            item(key = "settings") {
                AutomaticDownloadRows(
                    settings = settings,
                    timeZone = state.timeZone,
                    canSwitch = canSwitch,
                    canChange = canChange,
                    onSwitch = controller::setAutomatic,
                    onOpen = { dialog = it },
                )
            }
            if (settings.isAutomatic && settings.keptEpisodeLimit > 0) {
                item(key = "keep") {
                    AdminWarning(
                        text =
                            stringResource(
                                R.string.abs_podcast_keep_note_fmt,
                                settings.keptEpisodeLimit,
                            ),
                    )
                }
            }
            settings.lastCheck?.let { lastCheck ->
                item(key = "last_check") {
                    Text(
                        text =
                            stringResource(
                                R.string.abs_podcast_last_check_fmt,
                                absMomentLabel(lastCheck),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AutomaticDownloadRows(
    settings: AbsPodcastSettings,
    timeZone: String?,
    canSwitch: Boolean,
    canChange: Boolean,
    onSwitch: (Boolean) -> Unit,
    onOpen: (AutomaticDialog) -> Unit,
) {
    val nextCheck = nextRunLabel(settings.schedule, timeZone)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column {
            SettingsSwitchItem(
                title = stringResource(R.string.abs_podcast_automatic_switch),
                subtitle =
                    if (settings.isAutomatic) {
                        nextCheck?.let { stringResource(R.string.abs_podcast_next_check_fmt, it) }
                    } else {
                        stringResource(R.string.state_toggle_off)
                    },
                checked = settings.isAutomatic,
                onCheckedChange = onSwitch,
                enabled = canSwitch,
            )
            SettingsDivider(startPadding = 16.dp)
            SettingsItem(
                title = stringResource(R.string.abs_podcast_check_title),
                subtitle = AbsSchedule.parse(settings.schedule).summary(),
                onClick = { onOpen(AutomaticDialog.SCHEDULE) },
                enabled = canChange,
            )
            SettingsDivider(startPadding = 16.dp)
            SettingsItem(
                title = stringResource(R.string.abs_podcast_limit),
                subtitle =
                    if (settings.newEpisodeLimit == 0) {
                        stringResource(R.string.abs_backup_no_limit)
                    } else {
                        stringResource(
                            R.string.abs_podcast_limit_per_check_fmt,
                            settings.newEpisodeLimit,
                        )
                    },
                onClick = { onOpen(AutomaticDialog.LIMIT) },
                enabled = canChange,
            )
            SettingsDivider(startPadding = 16.dp)
            SettingsItem(
                title = stringResource(R.string.abs_podcast_keep),
                subtitle =
                    if (settings.keptEpisodeLimit == 0) {
                        stringResource(R.string.abs_podcast_keep_all)
                    } else {
                        stringResource(R.string.abs_podcast_keep_fmt, settings.keptEpisodeLimit)
                    },
                onClick = { onOpen(AutomaticDialog.KEEP) },
                enabled = canChange,
            )
        }
    }
}

@Composable
private fun AutomaticDownloadDialogs(
    dialog: AutomaticDialog?,
    state: AbsPodcastUiState,
    controller: AbsPodcastController,
    onDismiss: () -> Unit,
) {
    val settings = state.settings
    val keepWarning = stringResource(R.string.abs_podcast_keep_warning)
    when (dialog) {
        null -> Unit
        AutomaticDialog.SCHEDULE ->
            AbsScheduleDialog(
                initialExpression = settings.schedule,
                timeZone = state.timeZone,
                nextRunFormat = R.string.abs_podcast_next_check_fmt,
                onValidate = controller::validateSchedule,
                onSave = { expression ->
                    controller.setSchedule(expression)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        AutomaticDialog.LIMIT ->
            AdminNumberDialog(
                title = stringResource(R.string.abs_podcast_limit),
                label = stringResource(R.string.abs_podcast_limit_label),
                help = stringResource(R.string.abs_podcast_limit_help),
                invalidText = stringResource(R.string.abs_notifications_number_invalid),
                range = EPISODE_LIMIT_RANGE,
                current = settings.newEpisodeLimit,
                onConfirm = { limit ->
                    controller.setNewEpisodeLimit(limit)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        AutomaticDialog.KEEP ->
            AdminNumberDialog(
                title = stringResource(R.string.abs_podcast_keep),
                label = stringResource(R.string.season_episodes_title),
                help = stringResource(R.string.abs_podcast_keep_help),
                invalidText = stringResource(R.string.abs_notifications_number_invalid),
                range = EPISODE_LIMIT_RANGE,
                current = settings.keptEpisodeLimit,
                onConfirm = { limit ->
                    controller.setKeptEpisodeLimit(limit)
                    onDismiss()
                },
                onDismiss = onDismiss,
                warning = { limit -> keepWarning.takeIf { limit > 0 } },
            )
    }
}

@Composable
internal fun EpisodeQueueCard(
    downloads: AbsEpisodeDownloads,
    canClear: Boolean,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val running = downloads.running
    SettingsGroup(modifier = modifier, startPadding = 0.dp, endPadding = 0.dp) {
        if (running != null) {
            SettingsItem(
                title = running.title ?: stringResource(R.string.unknown_title),
                subtitle = stringResource(R.string.abs_podcast_downloading),
                leading = { EpisodeDownloadSpinner() },
            )
        }
        if (running != null && downloads.waiting.isNotEmpty()) SettingsDivider()
        if (downloads.waiting.isNotEmpty()) {
            SettingsItem(
                title = stringResource(R.string.abs_podcast_waiting_fmt, downloads.waiting.size),
                icon = painterResource(id = R.drawable.ic_schedule),
                trailing =
                    if (canClear) {
                        {
                            AdminRowButton(
                                iconRes = R.drawable.ic_close,
                                contentDescription = stringResource(R.string.cd_abs_podcast_clear),
                                onClick = onClear,
                            )
                        }
                    } else {
                        null
                    },
            )
        }
    }
}

@Composable
internal fun EpisodeDownloadSpinner() {
    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
}

@Composable
internal fun PodcastActionsButton(
    controller: AbsPodcastController,
    onFindEpisodes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val actions =
        listOf(
            DetailMenuAction(
                label = stringResource(R.string.abs_find_episodes_title),
                iconRes = R.drawable.ic_search,
                onClick = { controller.findEpisodes(onFindEpisodes) },
            ),
            DetailMenuAction(
                label = stringResource(R.string.abs_podcast_check_title),
                iconRes = R.drawable.ic_refresh,
                onClick = controller::showCheck,
            ),
            DetailMenuAction(
                label = stringResource(R.string.abs_podcast_automatic),
                iconRes = R.drawable.ic_schedule,
                onClick = controller::showAutomatic,
            ),
            DetailMenuAction(
                label = stringResource(R.string.abs_podcast_match_all),
                iconRes = R.drawable.ic_list_details,
                onClick = controller::askToMatchAll,
            ),
        )

    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter = painterResource(id = R.drawable.ic_dots_vertical),
                contentDescription = stringResource(R.string.cd_abs_podcast_actions),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        AfinityActionMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = actions,
        )
    }
}

@Composable
internal fun NoEpisodesMessage(onFindEpisodes: () -> Unit) {
    AdminStateMessage(
        iconRes = R.drawable.ic_apple_podcast,
        title = stringResource(R.string.abs_podcast_empty_title),
        message = stringResource(R.string.abs_podcast_empty_message),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
        actionText = stringResource(R.string.abs_find_episodes_title),
        onAction = onFindEpisodes,
    )
}

@Composable
internal fun EpisodeSelectionBar(
    count: Int,
    areAllFinished: Boolean,
    canSetFinished: Boolean,
    canDelete: Boolean,
    onSetFinished: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    showsFinished: Boolean = true,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Row(
            modifier =
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showsFinished) {
                FilledTonalButton(
                    onClick = { onSetFinished(!areAllFinished) },
                    enabled = canSetFinished,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            if (areAllFinished) R.string.tv_podcast_mark_unfinished
                            else R.string.tv_podcast_mark_finished,
                        ),
                    )
                }
            }
            if (canDelete) {
                AbsDangerButton(
                    label = stringResource(R.string.abs_podcast_delete_count_fmt, count),
                    onClick = onDelete,
                    enabled = count > 0,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
