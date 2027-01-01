package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsSignInSettings
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.AdminWarning
import com.makd.afinity.ui.admin.components.ReportUnsavedChanges
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.config.FieldHelp
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.richtext.RichTextField

private val SplitMinWidth = 720.dp
private const val MATCH_BY_EMAIL = "email"
private const val MATCH_BY_USERNAME = "username"

@Composable
fun AbsSignInScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsSignInViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    val hasLinkedAdmin by viewModel.hasLinkedAdmin.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var isDiscardOpen by rememberSaveable { mutableStateOf(false) }
    var isTurnOffOpen by rememberSaveable { mutableStateOf(false) }
    val isDirty = state.isDirty
    val messageText = state.message?.text()

    BackHandler(enabled = isDirty) { isDiscardOpen = true }
    ReportUnsavedChanges(isDirty)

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
                onBackClick()
            },
            onDismiss = { isDiscardOpen = false },
        )
    }
    if (isTurnOffOpen && state.turnsPasswordOff) {
        TurnPasswordsOffDialog(
            isAdminUnlinked = hasLinkedAdmin == false,
            onConfirm = {
                isTurnOffOpen = false
                viewModel.save()
            },
            onDismiss = { isTurnOffOpen = false },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.abs_sign_in_title),
        onBackClick = { if (isDirty) isDiscardOpen = true else onBackClick() },
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (isDirty) {
                AdminSaveButton(
                    saving = state.isSaving,
                    onSave = {
                        if (state.turnsPasswordOff) isTurnOffOpen = true else viewModel.save()
                    },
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
            val isLandscape = isLandscapeWindow()
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                if (settings.allowsOpenId && isLandscape && maxWidth >= SplitMinWidth) {
                    AdminSplitForm(
                        start = {
                            MethodsGroup(state = state, settings = settings, viewModel = viewModel)
                            MessageField(state = state, viewModel = viewModel)
                        },
                        end = { OpenIdGroup(settings = settings) },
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
                        MethodsGroup(state = state, settings = settings, viewModel = viewModel)
                        MessageField(state = state, viewModel = viewModel)
                        if (settings.allowsOpenId) OpenIdGroup(settings = settings)
                    }
                }
            }
        }
    }
}

@Composable
private fun MethodsGroup(
    state: AbsSignInState,
    settings: AbsSignInSettings,
    viewModel: AbsSignInViewModel,
) {
    val allowsPassword = state.form?.allowsPassword == true
    val isOnlyMethod = allowsPassword && !settings.allowsOpenId

    SettingsGroup(
        title = stringResource(R.string.abs_sign_in_ways),
        startPadding = 0.dp,
        endPadding = 0.dp,
    ) {
        SettingsSwitchItem(
            title = stringResource(R.string.login_method_password),
            subtitle =
                stringResource(
                    if (isOnlyMethod) R.string.abs_sign_in_password_only
                    else R.string.abs_sign_in_password_summary,
                ),
            checked = allowsPassword,
            onCheckedChange = viewModel::setAllowsPassword,
            enabled = !isOnlyMethod && !state.isSaving,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsItem(
            title = stringResource(R.string.abs_sign_in_openid),
            subtitle =
                stringResource(
                    if (settings.allowsOpenId) R.string.state_toggle_on
                    else R.string.abs_sign_in_openid_off,
                ),
        )
    }
}

@Composable
private fun MessageField(state: AbsSignInState, viewModel: AbsSignInViewModel) {
    val message = state.form?.message ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RichTextField(
            value = message,
            onValueChange = viewModel::setMessage,
            label = stringResource(R.string.abs_sign_in_message),
            resetKey = state.messageLoadCount,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.abs_sign_in_message_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun OpenIdGroup(settings: AbsSignInSettings) {
    SettingsGroup(
        title = stringResource(R.string.abs_sign_in_openid),
        startPadding = 0.dp,
        endPadding = 0.dp,
    ) {
        FieldHelp(
            text = stringResource(R.string.abs_sign_in_openid_note),
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
        )
        TextRow(R.string.abs_sign_in_issuer_url, settings.issuerUrl, isFirst = true)
        TextRow(R.string.abs_sign_in_authorize_url, settings.authorizeUrl)
        TextRow(R.string.abs_sign_in_token_url, settings.tokenUrl)
        TextRow(R.string.abs_sign_in_userinfo_url, settings.userInfoUrl)
        TextRow(R.string.abs_sign_in_jwks_url, settings.jwksUrl)
        TextRow(R.string.abs_sign_in_logout_url, settings.logoutUrl)
        TextRow(R.string.abs_sign_in_client_id, settings.clientId)
        TextRow(
            labelRes = R.string.abs_sign_in_client_secret,
            value =
                if (settings.hasClientSecret) {
                    stringResource(R.string.abs_sign_in_client_secret_saved)
                } else {
                    null
                },
        )
        TextRow(R.string.abs_sign_in_signing_algorithm, settings.signingAlgorithm)
        TextRow(
            labelRes = R.string.abs_sign_in_mobile_redirects,
            value = settings.mobileRedirects.joinToString("\n"),
        )
        TextRow(
            labelRes = R.string.abs_sign_in_redirect_subfolder,
            value = settings.redirectSubfolder,
            emptyRes = R.string.config_none,
        )
        TextRow(R.string.abs_sign_in_button_text, settings.buttonText)
        TextRow(
            labelRes = R.string.abs_sign_in_match_by,
            value =
                when (settings.matchExistingBy) {
                    MATCH_BY_EMAIL -> stringResource(R.string.user_email)
                    MATCH_BY_USERNAME -> stringResource(R.string.login_username_label)
                    else -> settings.matchExistingBy
                },
            emptyRes = R.string.abs_sign_in_match_none,
        )
        FlagRow(R.string.abs_sign_in_auto_launch, settings.launchesAutomatically)
        FlagRow(R.string.abs_sign_in_auto_register, settings.registersAutomatically)
        TextRow(R.string.abs_sign_in_group_claim, settings.groupClaim)
        TextRow(R.string.abs_sign_in_permissions_claim, settings.permissionsClaim)
    }
}

@Composable
private fun TextRow(
    @StringRes labelRes: Int,
    value: String?,
    @StringRes emptyRes: Int = R.string.config_not_set,
    isFirst: Boolean = false,
) {
    if (!isFirst) SettingsDivider(startPadding = 16.dp)
    SettingsItem(
        title = stringResource(labelRes),
        subtitle = if (value.isNullOrBlank()) stringResource(emptyRes) else value,
        subtitleMaxLines = Int.MAX_VALUE,
    )
}

@Composable
private fun FlagRow(@StringRes labelRes: Int, isOn: Boolean) {
    TextRow(
        labelRes = labelRes,
        value = stringResource(if (isOn) R.string.state_toggle_on else R.string.state_toggle_off),
    )
}

@Composable
private fun TurnPasswordsOffDialog(
    isAdminUnlinked: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityConfirmDialog(
        title = stringResource(R.string.abs_sign_in_turn_off_title),
        message = stringResource(R.string.abs_sign_in_turn_off_message),
        confirmLabel = stringResource(R.string.abs_sign_in_turn_off_confirm),
        focusDismissOnTv = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        extra = {
            Text(
                text = stringResource(R.string.abs_sign_in_turn_off_risk),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (isAdminUnlinked) {
                AdminWarning(text = stringResource(R.string.abs_sign_in_turn_off_unlinked))
            }
        },
    )
}
