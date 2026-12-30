package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEmailSettings
import com.makd.afinity.data.models.audiobookshelf.AbsEreader
import com.makd.afinity.data.models.audiobookshelf.AbsMailServer
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.ui.admin.components.AdminCodeBox
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNewButton
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminRemoveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.afinityDialogProperties

@Composable
fun AbsEmailScreen(
    onBackClick: () -> Unit,
    onOpenMailServer: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsEmailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val messageText = state.message?.text()

    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    AbsEreaderPanels(editor = viewModel.editor, users = users, canPickPeople = true)
    state.testError?.let { TestFailedDialog(error = it, onDismiss = viewModel::closeTestError) }

    AdminScaffold(
        title = stringResource(R.string.abs_email_title),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.settings != null) {
                AdminNewButton(
                    label = stringResource(R.string.abs_ereaders_new),
                    onClick = viewModel.editor::add,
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
                item(key = "mail") {
                    MailGroup(
                        server = settings.mailServer,
                        isTesting = state.isTesting,
                        onOpenMailServer = onOpenMailServer,
                        onSendTest = viewModel::sendTest,
                    )
                }
                item(key = "ereaders") {
                    EreaderGroup(
                        ereaders = settings.ereaders,
                        users = users,
                        onEdit = viewModel.editor::edit,
                        onRemove = viewModel.editor::askToRemove,
                    )
                }
                senderNote(settings)
            }
        }
    }
}

private fun LazyListScope.senderNote(settings: AbsEmailSettings) {
    val sender = settings.mailServer.fromAddress
    if (sender.isBlank() || settings.ereaders.isEmpty()) return
    item(key = "note") {
        AdminNote(text = stringResource(R.string.abs_ereaders_approve_note_fmt, sender))
    }
}

@Composable
private fun MailGroup(
    server: AbsMailServer,
    isTesting: Boolean,
    onOpenMailServer: () -> Unit,
    onSendTest: () -> Unit,
) {
    val canTest = server.isReady && server.testTarget.isNotBlank()

    SettingsGroup(title = stringResource(R.string.abs_email_section_mail)) {
        SettingsItem(
            title = stringResource(R.string.abs_email_server),
            subtitle =
                if (server.isReady) {
                    stringResource(R.string.abs_email_server_fmt, server.host, server.port)
                } else {
                    stringResource(R.string.abs_email_server_missing)
                },
            onClick = onOpenMailServer,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsItem(
            title = stringResource(R.string.abs_email_test),
            subtitle =
                when {
                    isTesting -> stringResource(R.string.abs_notifications_testing)
                    !server.isReady -> stringResource(R.string.abs_email_test_no_server)
                    !canTest -> stringResource(R.string.abs_email_test_no_address)
                    else -> stringResource(R.string.abs_email_test_fmt, server.testTarget)
                },
            onClick = onSendTest,
            enabled = canTest && !isTesting,
            trailing = {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                }
            },
        )
    }
}

@Composable
private fun EreaderGroup(
    ereaders: List<AbsEreader>,
    users: List<AbsUser>,
    onEdit: (AbsEreader) -> Unit,
    onRemove: (AbsEreader) -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.abs_ereaders_section)) {
        if (ereaders.isEmpty()) {
            Text(
                text = stringResource(R.string.abs_ereaders_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        ereaders.forEachIndexed { index, ereader ->
            key(index, ereader.name) {
                if (index > 0) SettingsDivider(startPadding = 16.dp)
                SettingsItem(
                    title = ereader.name,
                    subtitle = "${ereader.email}\n${ereaderAccessLabel(ereader, users)}",
                    onClick = { onEdit(ereader) },
                    trailing = {
                        AdminRemoveButton(
                            contentDescription =
                                stringResource(
                                    R.string.cd_abs_notifications_remove_fmt,
                                    ereader.name,
                                ),
                            onClick = { onRemove(ereader) },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun TestFailedDialog(error: AbsCommandError, onDismiss: () -> Unit) {
    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        title = { AfinityDialogTitle(text = stringResource(error.textRes)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.abs_email_test_failed_message),
                    style = MaterialTheme.typography.bodyMedium,
                )
                error.serverText?.let { AdminCodeBox(text = it) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
