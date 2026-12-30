package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsNotification
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationSettings
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNewButton
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinitySwitch
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.theme.isDarkSurface

private const val APPRISE_URL = "https://github.com/caronc/apprise-api"

private enum class LimitDialog {
    ADDRESS,
    FAILED_TRIES,
    QUEUE,
}

@Composable
fun AbsNotificationsScreen(
    onBackClick: () -> Unit,
    onOpenNotification: (String) -> Unit,
    onAddNotification: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsNotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var dialog by rememberSaveable { mutableStateOf<LimitDialog?>(null) }
    var message by remember { mutableStateOf<AbsCommandError?>(null) }
    val messageText = message?.text()

    LaunchedEffect(viewModel) { viewModel.messages.collect { message = it } }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            message = null
        }
    }

    state.settings?.let { settings ->
        LimitDialogs(
            dialog = dialog,
            settings = settings,
            viewModel = viewModel,
            onDismiss = { dialog = null },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.plugin_category_notifications),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.settings != null) {
                AdminNewButton(
                    label = stringResource(R.string.abs_notifications_new),
                    onClick = onAddNotification,
                )
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.settings,
            failed = state.failed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { settings ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentPadding =
                    PaddingValues(
                        top = 16.dp,
                        bottom = adminContentBottomPadding(hasFloatingButton = true),
                    ),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                item(key = "note") {
                    AdminNote(text = stringResource(R.string.abs_notifications_note))
                }
                item(key = "server") {
                    AppriseServerGroup(settings = settings, onOpen = { dialog = it })
                }
                item(key = "notifications") {
                    NotificationList(
                        notifications = settings.notifications,
                        onOpen = onOpenNotification,
                        onSetEnabled = viewModel::setEnabled,
                    )
                }
            }
        }
    }
}

@Composable
private fun LimitDialogs(
    dialog: LimitDialog?,
    settings: AbsNotificationSettings,
    viewModel: AbsNotificationsViewModel,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        null -> Unit
        LimitDialog.ADDRESS ->
            AppriseServerDialog(
                current = settings.appriseAddress.orEmpty(),
                onConfirm = {
                    viewModel.setAppriseAddress(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        LimitDialog.FAILED_TRIES ->
            FailedTriesDialog(
                current = settings.maxFailedTries,
                onConfirm = {
                    viewModel.setMaxFailedTries(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        LimitDialog.QUEUE ->
            WaitingMessagesDialog(
                current = settings.maxQueue,
                onConfirm = {
                    viewModel.setMaxQueue(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
    }
}

@Composable
private fun AppriseServerGroup(
    settings: AbsNotificationSettings,
    onOpen: (LimitDialog) -> Unit,
) {
    val uriHandler = LocalUriHandler.current

    SettingsGroup(title = stringResource(R.string.abs_notifications_section_server)) {
        SettingsItem(
            title = stringResource(R.string.abs_notifications_address),
            subtitle =
                settings.appriseAddress?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.abs_notifications_address_missing),
            onClick = { onOpen(LimitDialog.ADDRESS) },
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsItem(
            title = stringResource(R.string.abs_notifications_failed_tries),
            subtitle = settings.maxFailedTries.toString(),
            onClick = { onOpen(LimitDialog.FAILED_TRIES) },
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsItem(
            title = stringResource(R.string.abs_notifications_queue),
            subtitle = settings.maxQueue.toString(),
            onClick = { onOpen(LimitDialog.QUEUE) },
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsItem(
            title = stringResource(R.string.abs_notifications_about),
            subtitle = stringResource(R.string.abs_notifications_about_summary),
            onClick = { runCatching { uriHandler.openUri(APPRISE_URL) } },
            leading = {
                Image(
                    painter =
                        painterResource(
                            id =
                                if (isDarkSurface()) R.drawable.ic_brand_apprise_light
                                else R.drawable.ic_brand_apprise_dark,
                        ),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            },
        )
    }
}

@Composable
private fun NotificationList(
    notifications: List<AbsNotification>,
    onOpen: (String) -> Unit,
    onSetEnabled: (AbsNotification, Boolean) -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.abs_notifications_send_when)) {
        if (notifications.isEmpty()) {
            Text(
                text = stringResource(R.string.abs_notifications_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        notifications.forEachIndexed { index, notification ->
            key(notification.id) {
                val problem = notificationProblem(notification)
                if (index > 0) SettingsDivider(startPadding = 16.dp)
                SettingsItem(
                    title = notificationEventTitle(notification.eventName),
                    subtitle = notificationSummary(notification, hasProblem = problem != null),
                    onClick = { onOpen(notification.id) },
                    belowSubtitle =
                        problem?.let {
                            {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        },
                    trailing = {
                        AfinitySwitch(
                            checked = notification.isEnabled,
                            onCheckedChange = { onSetEnabled(notification, it) },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun notificationSummary(notification: AbsNotification, hasProblem: Boolean): String {
    val lastSent =
        notification.lastFiredAt
            ?.takeIf { !hasProblem }
            ?.let { stringResource(R.string.abs_notifications_last_sent_fmt, absMomentLabel(it)) }
    return listOfNotNull(
            notification.services.joinToString().takeIf { it.isNotEmpty() },
            lastSent,
        )
        .joinToString("\n")
}

@Composable
private fun notificationProblem(notification: AbsNotification): String? {
    val lastFiredAt = notification.lastFiredAt
    return when {
        notification.failedTries <= 0 -> null
        !notification.isEnabled ->
            stringResource(R.string.abs_notifications_turned_off_fmt, notification.failedTries)
        lastFiredAt == null -> null
        else ->
            stringResource(
                R.string.abs_notifications_failed_fmt,
                notification.failedTries,
                absMomentLabel(lastFiredAt),
            )
    }
}
