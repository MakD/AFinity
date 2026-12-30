package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.makd.afinity.R
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminFieldHeader
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.ReportUnsavedChanges
import com.makd.afinity.ui.admin.components.SecureWindowEffect
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityPasswordField
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.isLandscapeWindow

private val SplitMinWidth = 720.dp
private const val PORT_DIGITS = 5

private val EmailKeyboard =
    KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false)

private typealias EditForm = ((AbsMailServerForm) -> AbsMailServerForm) -> Unit

@Composable
fun AbsMailServerScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsMailServerViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnClose by rememberUpdatedState(onClose)
    val lifecycleOwner = LocalLifecycleOwner.current
    var isDiscardOpen by remember { mutableStateOf(false) }
    val isDirty = state.isDirty
    val messageText = state.message?.text()

    SecureWindowEffect(enabled = true)
    BackHandler(enabled = isDirty) { isDiscardOpen = true }
    ReportUnsavedChanges(isDirty)

    LaunchedEffect(state.isDone, lifecycleOwner) {
        if (state.isDone) lifecycleOwner.withResumed { currentOnClose() }
    }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    if (isDiscardOpen) {
        AdminDiscardDialog(
            message = stringResource(R.string.admin_discard_message),
            onDiscard = {
                isDiscardOpen = false
                onClose()
            },
            onDismiss = { isDiscardOpen = false },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.abs_email_server),
        onBackClick = null,
        modifier = modifier,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = { if (isDirty) isDiscardOpen = true else onClose() },
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (isDirty) {
                AdminSaveButton(
                    saving = state.isSaving,
                    onSave = viewModel::save,
                    enabled = state.canSave,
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
                            ServerFields(form = form, onEdit = viewModel::edit)
                            SecurityGroup(form = form, onEdit = viewModel::edit)
                        },
                        end = {
                            SignInFields(form = form, onEdit = viewModel::edit)
                            AddressFields(form = form, onEdit = viewModel::edit)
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
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ServerFields(form = form, onEdit = viewModel::edit)
                        SecurityGroup(form = form, onEdit = viewModel::edit)
                        SignInFields(form = form, onEdit = viewModel::edit)
                        AddressFields(form = form, onEdit = viewModel::edit)
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerFields(form: AbsMailServerForm, onEdit: EditForm) {
    AfinityTextField(
        value = form.host,
        onValueChange = { host -> onEdit { it.copy(host = host) } },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.section_server),
        keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
    )
    AfinityTextField(
        value = form.port,
        onValueChange = { typed ->
            val port = typed.filter { it in '0'..'9' }.take(PORT_DIGITS)
            onEdit { it.copy(port = port) }
        },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.abs_email_port),
        isError = !form.isPortValid,
        supportingText =
            stringResource(
                if (form.isPortValid) R.string.abs_email_port_help
                else R.string.abs_email_port_invalid,
            ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun SecurityGroup(form: AbsMailServerForm, onEdit: EditForm) {
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        SettingsSwitchItem(
            title = stringResource(R.string.abs_email_secure),
            subtitle = stringResource(R.string.abs_email_secure_summary),
            checked = form.isSecure,
            onCheckedChange = { isSecure -> onEdit { it.copy(isSecure = isSecure) } },
            subtitleMaxLines = Int.MAX_VALUE,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsSwitchItem(
            title = stringResource(R.string.abs_email_certificates),
            subtitle = stringResource(R.string.abs_email_certificates_summary),
            checked = form.refusesUntrusted,
            onCheckedChange = { refuses -> onEdit { it.copy(refusesUntrusted = refuses) } },
            subtitleMaxLines = Int.MAX_VALUE,
        )
    }
}

@Composable
private fun SignInFields(form: AbsMailServerForm, onEdit: EditForm) {
    var isRevealed by remember { mutableStateOf(false) }

    AdminFieldHeader(title = stringResource(R.string.activity_kind_sign_in))
    AfinityTextField(
        value = form.username,
        onValueChange = { username -> onEdit { it.copy(username = username) } },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.login_username_label),
        keyboardOptions = EmailKeyboard,
    )
    AfinityPasswordField(
        value = form.password,
        onValueChange = { password -> onEdit { it.copy(password = password) } },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.login_password_label),
        revealed = isRevealed,
        trailingIcon = {
            AdminRowButton(
                iconRes =
                    if (isRevealed) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                contentDescription =
                    stringResource(
                        if (isRevealed) R.string.cd_hide_password else R.string.cd_show_password,
                    ),
                onClick = { isRevealed = !isRevealed },
            )
        },
    )
}

@Composable
private fun AddressFields(form: AbsMailServerForm, onEdit: EditForm) {
    AdminFieldHeader(title = stringResource(R.string.abs_email_section_addresses))
    AfinityTextField(
        value = form.fromAddress,
        onValueChange = { address -> onEdit { it.copy(fromAddress = address) } },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.abs_email_from),
        keyboardOptions = EmailKeyboard,
    )
    AfinityTextField(
        value = form.testAddress,
        onValueChange = { address -> onEdit { it.copy(testAddress = address) } },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.abs_email_test_address),
        supportingText = stringResource(R.string.abs_email_test_address_help),
        keyboardOptions = EmailKeyboard,
    )
}
