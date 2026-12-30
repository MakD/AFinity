package com.makd.afinity.ui.admin.abs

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsApiKey
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.SecureWindowEffect
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.keys.ApiKeyDetail
import com.makd.afinity.ui.admin.keys.ApiKeyRow
import com.makd.afinity.ui.admin.keys.DeleteApiKeyButton
import com.makd.afinity.ui.admin.keys.KeyCreatedDialog
import com.makd.afinity.ui.admin.keys.NewApiKeyButton
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormatter
import com.makd.afinity.util.logging.LogClipboard
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

private enum class ApiKeyDialog {
    CREATE,
    EDIT,
    DELETE,
}

@Composable
fun AbsApiKeysScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsApiKeysViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var dialog by rememberSaveable { mutableStateOf<ApiKeyDialog?>(null) }
    var targetId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(
                message.serverText ?: resources.getString(message.textRes),
            )
        }
    }

    CreatedKey(
        key = state.createdKey,
        snackbarHostState = snackbarHostState,
        onDismiss = viewModel::dismissCreated,
    )

    ApiKeyDialogs(
        dialog = dialog,
        state = state,
        target = state.keys?.firstOrNull { it.id == targetId },
        viewModel = viewModel,
        onDismiss = { dialog = null },
    )

    AdminScaffold(
        title = stringResource(R.string.title_api_keys),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.keys != null) {
                NewApiKeyButton(
                    onClick = { if (!state.isBusy) dialog = ApiKeyDialog.CREATE },
                )
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.keys,
            failed = state.failed,
            onRetry = viewModel::retry,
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
                    AdminNote(text = stringResource(R.string.abs_api_keys_note))
                }
                item(key = "keys") {
                    ApiKeyList(
                        keys = keys,
                        canChange = state::canChange,
                        enabled = !state.isBusy,
                        onEdit = {
                            targetId = it.id
                            dialog = ApiKeyDialog.EDIT
                        },
                        onDelete = {
                            targetId = it.id
                            dialog = ApiKeyDialog.DELETE
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatedKey(
    key: AbsApiKey?,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.api_key_copied)
    val clipboardLabel = stringResource(R.string.title_api_keys)
    val secret = key?.secret

    SecureWindowEffect(enabled = secret != null)

    if (key != null && secret != null) {
        KeyCreatedDialog(
            message = stringResource(R.string.abs_api_key_created_message, key.name),
            keyText = secret,
            onCopy = {
                scope.launch {
                    LogClipboard.copy(context, clipboardLabel, secret)
                    onDismiss()
                    snackbarHostState.showSnackbar(copiedMessage)
                }
            },
            onDismiss = onDismiss,
            closesOutside = false,
        )
    }
}

@Composable
private fun ApiKeyDialogs(
    dialog: ApiKeyDialog?,
    state: AbsApiKeysUiState,
    target: AbsApiKey?,
    viewModel: AbsApiKeysViewModel,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        null -> Unit
        ApiKeyDialog.CREATE ->
            NewAbsApiKeyDialog(
                users = state.users,
                onConfirm = {
                    viewModel.create(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        ApiKeyDialog.EDIT ->
            if (target != null) {
                EditAbsApiKeyDialog(
                    key = target,
                    users = state.users,
                    onConfirm = { userId, isActive ->
                        viewModel.change(target, userId, isActive)
                        onDismiss()
                    },
                    onDismiss = onDismiss,
                )
            }
        ApiKeyDialog.DELETE ->
            if (target != null) {
                AfinityConfirmDialog(
                    title = stringResource(R.string.abs_api_key_delete_title),
                    message = stringResource(R.string.api_key_revoke_message, target.name),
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
private fun ApiKeyList(
    keys: List<AbsApiKey>,
    canChange: (AbsApiKey) -> Boolean,
    enabled: Boolean,
    onEdit: (AbsApiKey) -> Unit,
    onDelete: (AbsApiKey) -> Unit,
) {
    val now = remember(keys) { Instant.now() }

    SettingsGroup {
        if (keys.isEmpty()) {
            Text(
                text = stringResource(R.string.api_keys_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        keys.forEachIndexed { index, apiKey ->
            key(apiKey.id) {
                if (index > 0) SettingsDivider()
                AbsApiKeyRow(
                    apiKey = apiKey,
                    isExpired = apiKey.isExpired(now),
                    canChange = canChange(apiKey),
                    enabled = enabled,
                    onEdit = { onEdit(apiKey) },
                    onDelete = { onDelete(apiKey) },
                )
            }
        }
    }
}

@Composable
private fun AbsApiKeyRow(
    apiKey: AbsApiKey,
    isExpired: Boolean,
    canChange: Boolean,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val expiry = apiKey.expiry?.dayLabel()
    val created = apiKey.created?.dayLabel()
    val expiryText =
        when {
            isExpired -> null
            expiry != null -> stringResource(R.string.abs_api_key_expires_fmt, expiry)
            else -> stringResource(R.string.abs_api_key_never_expires)
        }
    val createdText = created?.let { stringResource(R.string.api_key_created_fmt, it) }
    val dates = listOfNotNull(expiryText, createdText).joinToString(" · ")

    ApiKeyRow(
        name = apiKey.name,
        onClick = onEdit.takeIf { canChange && enabled && !isExpired },
        actions = {
            if (canChange) {
                DeleteApiKeyButton(
                    contentDescription = stringResource(R.string.cd_abs_api_key_delete),
                    enabled = enabled,
                    onClick = onDelete,
                )
            }
        },
    ) {
        apiKey.user?.let {
            ApiKeyDetail(text = stringResource(R.string.abs_api_key_acts_as_fmt, it.username))
        }
        if (dates.isNotEmpty()) ApiKeyDetail(text = dates)
        if (isExpired) {
            ApiKeyDetail(
                text = stringResource(R.string.abs_api_key_expired_fmt, expiry.orEmpty()),
                color = MaterialTheme.colorScheme.error,
            )
        } else if (!apiKey.isActive) {
            ApiKeyDetail(
                text = stringResource(R.string.abs_api_key_turned_off),
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (!canChange) ApiKeyDetail(text = stringResource(R.string.abs_api_key_root_only))
    }
}

@Composable
private fun Instant.dayLabel(): String {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { localizedDateFormatter(locale, DateSkeleton.MONTH_DAY_YEAR) }
    return atZone(ZoneId.systemDefault()).format(formatter)
}
