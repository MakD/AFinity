package com.makd.afinity.ui.admin.keys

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.SecureWindowEffect
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityNameDialog
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.util.logging.LogClipboard
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

private const val MASKED_KEY_PREFIX = "•••• •••• •••• "
private const val VISIBLE_KEY_SUFFIX_LENGTH = 4
private const val KEY_GROUP_LENGTH = 4

@Composable
fun ApiKeysScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ApiKeysViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)
    val copiedMessage = stringResource(R.string.api_key_copied)
    val clipboardLabel = stringResource(R.string.title_api_keys)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.commandError.collect { snackbarHostState.showSnackbar(commandFailedMessage) }
    }

    ApiKeysContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onRetry = viewModel::load,
        onToggleRevealed = viewModel::toggleRevealed,
        onCopy = { token ->
            scope.launch {
                LogClipboard.copy(context, clipboardLabel, token)
                snackbarHostState.showSnackbar(copiedMessage)
            }
        },
        onCreate = viewModel::create,
        onDismissCreated = viewModel::dismissCreated,
        onRevoke = viewModel::revoke,
        modifier = modifier,
    )
}

@Composable
private fun ApiKeysContent(
    state: ApiKeysUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onRetry: () -> Unit,
    onToggleRevealed: (rowId: String) -> Unit,
    onCopy: (token: String) -> Unit,
    onCreate: (appName: String) -> Unit,
    onDismissCreated: () -> Unit,
    onRevoke: (rowId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var revokeTarget by rememberSaveable { mutableStateOf<String?>(null) }
    val createdKey = state.keys?.firstOrNull { it.rowId == state.createdRowId }

    SecureWindowEffect(enabled = state.revealedRowIds.isNotEmpty() || createdKey != null)

    if (createdKey != null) {
        KeyCreatedDialog(
            message = stringResource(R.string.api_key_created_message, createdKey.appName),
            keyText = createdKey.token.chunked(KEY_GROUP_LENGTH).joinToString(" "),
            onCopy = {
                onCopy(createdKey.token)
                onDismissCreated()
            },
            onDismiss = onDismissCreated,
        )
    }

    if (showCreate) {
        AfinityNameDialog(
            title = stringResource(R.string.api_key_new_title),
            label = stringResource(R.string.api_key_app_name_label),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = { appName ->
                onCreate(appName)
                showCreate = false
            },
            onDismiss = { showCreate = false },
        )
    }

    state.keys
        ?.firstOrNull { it.rowId == revokeTarget }
        ?.let { key ->
            AfinityConfirmDialog(
                title = stringResource(R.string.api_key_revoke_title),
                message = stringResource(R.string.api_key_revoke_message, key.appName),
                confirmLabel = stringResource(R.string.api_key_revoke),
                onConfirm = {
                    onRevoke(key.rowId)
                    revokeTarget = null
                },
                onDismiss = { revokeTarget = null },
            )
        }

    AdminScaffold(
        title = stringResource(R.string.title_api_keys),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.keys != null) {
                NewApiKeyButton(onClick = { if (!state.isBusy) showCreate = true })
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.keys,
            failed = state.failed,
            onRetry = onRetry,
            contentPadding = contentPadding,
        ) { keys ->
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
                    AdminNote(text = stringResource(R.string.api_keys_note))
                }
                item(key = "keys") {
                    SettingsGroup {
                        if (keys.isEmpty()) {
                            Text(
                                text = stringResource(R.string.api_keys_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                            )
                        }
                        keys.forEachIndexed { index, key ->
                            if (index > 0) SettingsDivider()
                            ServerApiKeyRow(
                                key = key,
                                revealed = key.rowId in state.revealedRowIds,
                                actionsEnabled = !state.isBusy,
                                onToggleRevealed = { onToggleRevealed(key.rowId) },
                                onCopy = { onCopy(key.token) },
                                onRevoke = { revokeTarget = key.rowId },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerApiKeyRow(
    key: AdminApiKeyRow,
    revealed: Boolean,
    actionsEnabled: Boolean,
    onToggleRevealed: () -> Unit,
    onCopy: () -> Unit,
    onRevoke: () -> Unit,
) {
    val created =
        remember(key.created) {
            key.created.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        }

    ApiKeyRow(
        name = key.appName,
        actions = {
            AdminRowButton(
                iconRes = if (revealed) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                contentDescription =
                    if (revealed) stringResource(R.string.cd_api_key_hide)
                    else stringResource(R.string.cd_api_key_show),
                onClick = onToggleRevealed,
            )
            AdminRowButton(
                iconRes = R.drawable.ic_clipboard,
                contentDescription = stringResource(R.string.api_key_copy),
                onClick = onCopy,
            )
            DeleteApiKeyButton(
                contentDescription = stringResource(R.string.api_key_revoke),
                enabled = actionsEnabled,
                onClick = onRevoke,
            )
        },
    ) {
        ApiKeyDetail(text = stringResource(R.string.api_key_created_fmt, created))
        Text(
            text =
                if (revealed) key.token
                else MASKED_KEY_PREFIX + key.token.takeLast(VISIBLE_KEY_SUFFIX_LENGTH),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
