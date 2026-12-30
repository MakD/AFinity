package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_TEST_EVENT
import com.makd.afinity.data.models.audiobookshelf.appriseServiceName
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminFieldHeader
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminRemoveButton
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.ReportUnsavedChanges
import com.makd.afinity.ui.admin.components.SecureWindowEffect
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.isLandscapeWindow

private val SplitMinWidth = 720.dp
private const val MESSAGE_MIN_LINES = 3

private sealed interface EditDialog {
    data object Discard : EditDialog

    data object Test : EditDialog

    data object Delete : EditDialog

    data class Address(val current: String?) : EditDialog {
        override fun toString(): String = "Address"
    }
}

@Composable
fun AbsNotificationEditScreen(
    onClose: () -> Unit,
    viewModel: AbsNotificationEditViewModel,
    modifier: Modifier = Modifier,
) {
    val state = viewModel.state
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnClose by rememberUpdatedState(onClose)
    val lifecycleOwner = LocalLifecycleOwner.current
    var dialog by remember { mutableStateOf<EditDialog?>(null) }
    val hasUnsavedChanges = state.hasUnsavedChanges
    val messageText = state.message?.text()

    SecureWindowEffect(enabled = true)
    BackHandler(enabled = hasUnsavedChanges) { dialog = EditDialog.Discard }
    ReportUnsavedChanges(hasUnsavedChanges)

    LaunchedEffect(state.isDone, lifecycleOwner) {
        if (state.isDone) lifecycleOwner.withResumed { currentOnClose() }
    }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    EditDialogs(
        dialog = dialog,
        state = state,
        viewModel = viewModel,
        onClose = onClose,
        onDismiss = { dialog = null },
    )

    AdminScaffold(
        title =
            stringResource(
                if (state.isNew) R.string.abs_notifications_new
                else R.string.abs_notifications_edit,
            ),
        onBackClick = null,
        modifier = modifier,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = { if (hasUnsavedChanges) dialog = EditDialog.Discard else onClose() },
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.form != null && !state.isDone && (state.isNew || state.isDirty)) {
                AdminSaveButton(
                    saving = state.work == AbsNotificationWork.SAVING,
                    onSave = viewModel::save,
                    enabled = state.canSave && state.work == null,
                    label =
                        stringResource(
                            if (state.isNew) R.string.action_create
                            else R.string.admin_save_changes,
                        ),
                )
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.form,
            failed = state.failed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { form ->
            val isLandscape = isLandscapeWindow()
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                if (isLandscape && maxWidth >= SplitMinWidth) {
                    AdminSplitForm(
                        start = {
                            EventField(form = form, state = state, viewModel = viewModel)
                            AddressGroup(form, viewModel, onOpen = { dialog = it })
                            EnabledGroup(form, viewModel)
                        },
                        end = {
                            TextFields(form = form, state = state, viewModel = viewModel)
                            if (!state.isNew) {
                                ActionGroup(form, state, viewModel, onOpen = { dialog = it })
                            }
                        },
                    )
                } else {
                    Column(
                        modifier =
                            Modifier.fillMaxSize()
                                .padding(contentPadding)
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 16.dp,
                                    bottom = adminContentBottomPadding(hasFloatingButton = true),
                                ),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        EventField(form = form, state = state, viewModel = viewModel)
                        AddressGroup(form, viewModel, onOpen = { dialog = it })
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            TextFields(form = form, state = state, viewModel = viewModel)
                        }
                        EnabledGroup(form, viewModel)
                        if (!state.isNew) {
                            ActionGroup(form, state, viewModel, onOpen = { dialog = it })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditDialogs(
    dialog: EditDialog?,
    state: AbsNotificationEditState,
    viewModel: AbsNotificationEditViewModel,
    onClose: () -> Unit,
    onDismiss: () -> Unit,
) {
    val form = state.form ?: return
    when (dialog) {
        null -> Unit
        EditDialog.Discard ->
            AdminDiscardDialog(
                message = stringResource(R.string.admin_discard_message),
                onDiscard = {
                    onDismiss()
                    onClose()
                },
                onDismiss = onDismiss,
            )
        EditDialog.Test ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_notifications_test_title),
                subject = notificationEventTitle(form.eventName),
                message =
                    if (form.eventName == ABS_TEST_EVENT) {
                        stringResource(R.string.abs_notifications_test_message_all)
                    } else {
                        stringResource(
                            R.string.abs_notifications_test_message_fmt,
                            form.services.joinToString(),
                        )
                    },
                confirmLabel = stringResource(R.string.action_send),
                destructive = false,
                onConfirm = {
                    viewModel.sendTest()
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        EditDialog.Delete ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_notifications_delete_title),
                subject = notificationEventTitle(form.eventName),
                message = stringResource(R.string.abs_notifications_delete_message),
                confirmLabel = stringResource(R.string.action_delete),
                onConfirm = {
                    viewModel.delete()
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        is EditDialog.Address ->
            ServiceAddressDialog(
                current = dialog.current,
                taken = form.addresses,
                onConfirm = {
                    viewModel.setAddress(dialog.current, it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
    }
}

@Composable
private fun EventField(
    form: AbsNotificationForm,
    state: AbsNotificationEditState,
    viewModel: AbsNotificationEditViewModel,
) {
    AdminDropdownField(
        label = stringResource(R.string.abs_notifications_send_when),
        valueLabel = notificationEventTitle(form.eventName),
        entries = state.events.map { notificationEventTitle(it.name) to it },
        isSelected = { it.name == form.eventName },
        onSelect = viewModel::setEvent,
        supportingText = notificationEventHelp(form.eventName, state.event?.description),
        entryDescription = { notificationEventHelp(it.name, it.description) },
    )
}

@Composable
private fun AddressGroup(
    form: AbsNotificationForm,
    viewModel: AbsNotificationEditViewModel,
    onOpen: (EditDialog) -> Unit,
) {
    SettingsGroup(
        title = stringResource(R.string.abs_notifications_send_to),
        startPadding = 0.dp,
        endPadding = 0.dp,
    ) {
        form.addresses.forEach { address ->
            key(address) {
                val service = appriseServiceName(address).ifEmpty { address }
                SettingsItem(
                    title = service,
                    subtitle = address,
                    onClick = { onOpen(EditDialog.Address(address)) },
                    trailing = {
                        AdminRemoveButton(
                            contentDescription =
                                stringResource(R.string.cd_abs_notifications_remove_fmt, service),
                            onClick = { viewModel.removeAddress(address) },
                        )
                    },
                )
                SettingsDivider(startPadding = 16.dp)
            }
        }
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_add),
            title = stringResource(R.string.abs_notifications_add_address),
            subtitle =
                if (form.addresses.isEmpty()) {
                    stringResource(R.string.abs_notifications_address_needed)
                } else {
                    null
                },
            onClick = { onOpen(EditDialog.Address(null)) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextFields(
    form: AbsNotificationForm,
    state: AbsNotificationEditState,
    viewModel: AbsNotificationEditViewModel,
) {
    AfinityTextField(
        value = form.title,
        onValueChange = viewModel::setTitle,
        modifier =
            Modifier.fillMaxWidth().onFocusChanged {
                if (it.isFocused) viewModel.onFieldFocused(AbsNotificationField.TITLE)
            },
        label = stringResource(R.string.admin_field_title),
    )
    AfinityTextField(
        value = form.message,
        onValueChange = viewModel::setMessage,
        modifier =
            Modifier.fillMaxWidth().onFocusChanged {
                if (it.isFocused) viewModel.onFieldFocused(AbsNotificationField.MESSAGE)
            },
        label = stringResource(R.string.abs_notifications_message),
        singleLine = false,
        minLines = MESSAGE_MIN_LINES,
    )
    val details = state.event?.variables.orEmpty()
    if (details.isNotEmpty()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AdminFieldHeader(title = stringResource(R.string.abs_notifications_details))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                details.forEach { name ->
                    key(name) {
                        SuggestionChip(
                            onClick = { viewModel.insertDetail(name) },
                            label = { Text(name) },
                            shape = CircleShape,
                            border = null,
                            colors =
                                SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    labelColor = MaterialTheme.colorScheme.primary,
                                ),
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.abs_notifications_details_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EnabledGroup(form: AbsNotificationForm, viewModel: AbsNotificationEditViewModel) {
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        SettingsSwitchItem(
            title = stringResource(R.string.abs_notifications_enabled),
            checked = form.isEnabled,
            onCheckedChange = viewModel::setEnabled,
        )
    }
}

@Composable
private fun ActionGroup(
    form: AbsNotificationForm,
    state: AbsNotificationEditState,
    viewModel: AbsNotificationEditViewModel,
    onOpen: (EditDialog) -> Unit,
) {
    val isIdle = state.work == null
    val blockedRes = state.testBlockedRes
    val isTesting = state.work == AbsNotificationWork.TESTING

    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_message_outgoing),
            title = stringResource(R.string.abs_notifications_test),
            subtitle =
                stringResource(
                    when {
                        isTesting -> R.string.abs_notifications_testing
                        else -> blockedRes ?: R.string.abs_notifications_test_summary
                    },
                ),
            onClick = { onOpen(EditDialog.Test) },
            enabled = isIdle && blockedRes == null,
        )
        if (form.eventName == ABS_TEST_EVENT) {
            SettingsDivider()
            SettingsItem(
                icon = painterResource(id = R.drawable.ic_alert_triangle),
                title = stringResource(R.string.abs_notifications_test_fail),
                subtitle =
                    stringResource(blockedRes ?: R.string.abs_notifications_test_fail_summary),
                onClick = viewModel::testFailedTry,
                enabled = isIdle && blockedRes == null,
            )
        }
        SettingsDivider()
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_delete),
            iconTint = MaterialTheme.colorScheme.error,
            title = stringResource(R.string.abs_notifications_delete),
            onClick = { onOpen(EditDialog.Delete) },
            enabled = isIdle,
        )
    }
}
