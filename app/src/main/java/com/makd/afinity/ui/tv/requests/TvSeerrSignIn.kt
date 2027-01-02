package com.makd.afinity.ui.tv.requests

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.discovery.DiscoveredService
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityPasswordField
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.DiscoveredServicesSection
import com.makd.afinity.ui.components.FieldWithActions
import com.makd.afinity.ui.components.InsecureConnectionBanner
import com.makd.afinity.ui.components.LocalNetworkPermissionCard
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.jellyseerr.JellyseerrLoginUiState
import com.makd.afinity.ui.jellyseerr.JellyseerrLoginViewModel
import com.makd.afinity.ui.login.LoginErrorBanner
import com.makd.afinity.ui.theme.TvScreenInset
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.tv.components.TvButtonStyle
import com.makd.afinity.ui.utils.rememberHideKeyboard
import com.makd.afinity.ui.utils.requestFocusWhenReady
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private enum class TvSeerrStep {
    ADDRESS,
    QUICK_CONNECT,
    PASSWORD,
}

private val SavedAddressWait = 300.milliseconds

@Composable
internal fun TvSeerrSignIn(viewModel: JellyseerrLoginViewModel, onDismiss: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val discoveredServices by viewModel.discoveredServices.collectAsStateWithLifecycle()
    val needsPermission by viewModel.discoveryNeedsPermission.collectAsStateWithLifecycle()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var usesPassword by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.discoverLocalServers() }

    LaunchedEffect(uiState.loginSuccess) {
        if (uiState.loginSuccess) {
            viewModel.resetLoginSuccess()
            currentOnDismiss()
        }
    }

    DisposableEffect(viewModel) { onDispose { viewModel.changeServer() } }

    val step =
        when {
            !uiState.serverFound -> TvSeerrStep.ADDRESS
            uiState.quickConnectAvailable && !usesPassword -> TvSeerrStep.QUICK_CONNECT
            else -> TvSeerrStep.PASSWORD
        }

    val goBack = {
        if (!uiState.isLoading && !uiState.isQuickConnecting) {
            when {
                step == TvSeerrStep.ADDRESS -> onDismiss()
                step == TvSeerrStep.PASSWORD && uiState.quickConnectAvailable -> {
                    viewModel.clearError()
                    usesPassword = false
                }
                else -> {
                    usesPassword = false
                    viewModel.changeServer()
                }
            }
        }
    }

    Dialog(
        onDismissRequest = goBack,
        properties = afinityDialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            when (step) {
                TvSeerrStep.ADDRESS ->
                    TvSeerrAddressStep(
                        uiState = uiState,
                        discoveredServices = discoveredServices,
                        needsPermission = needsPermission,
                        viewModel = viewModel,
                        onBack = goBack,
                    )
                TvSeerrStep.QUICK_CONNECT ->
                    TvSeerrQuickConnectStep(
                        uiState = uiState,
                        onQuickConnect = viewModel::loginWithQuickConnect,
                        onUsePassword = {
                            viewModel.clearError()
                            usesPassword = true
                        },
                        onChangeAddress = goBack,
                    )
                TvSeerrStep.PASSWORD ->
                    TvSeerrPasswordStep(
                        uiState = uiState,
                        viewModel = viewModel,
                        onBack = goBack,
                    )
            }
        }
    }
}

@Composable
private fun TvSeerrForm(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TvScreenInset, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.jellyseerr_connect_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun TvSeerrAddressStep(
    uiState: JellyseerrLoginUiState,
    discoveredServices: List<DiscoveredService>,
    needsPermission: Boolean,
    viewModel: JellyseerrLoginViewModel,
    onBack: () -> Unit,
) {
    val hideKeyboard = rememberHideKeyboard()
    val servicesFocus = remember { FocusRequester() }
    val addressFocus = remember { FocusRequester() }
    val connectFocus = remember { FocusRequester() }
    var remoteUsed by remember { mutableStateOf(false) }
    val hasServices = discoveredServices.isNotEmpty()
    val connect = {
        hideKeyboard()
        viewModel.findServer()
    }

    LaunchedEffect(hasServices) {
        val hasAddress =
            withTimeoutOrNull(SavedAddressWait) {
                viewModel.uiState.first { it.serverUrl.isNotBlank() }
            } != null
        if (remoteUsed) return@LaunchedEffect
        val start =
            when {
                hasAddress -> connectFocus
                hasServices -> servicesFocus
                else -> addressFocus
            }
        start.requestFocusWhenReady()
    }

    TvSeerrForm(
        modifier =
            Modifier.onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) remoteUsed = true
                false
            },
    ) {
        DiscoveredServicesSection(
            services = discoveredServices,
            onSelect = { service ->
                viewModel.updateServerUrl(service.url)
                connect()
            },
            modifier = Modifier.focusRequester(servicesFocus).focusGroup(),
        )
        AfinityTextField(
            value = uiState.serverUrl,
            onValueChange = viewModel::updateServerUrl,
            label = stringResource(R.string.label_server_url),
            placeholder = stringResource(R.string.jellyseerr_placeholder_url),
            leadingIcon = painterResource(R.drawable.ic_link_rotated),
            supportingText = uiState.serverUrlError,
            isError = uiState.serverUrlError != null,
            keyboardOptions =
                KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { connect() }),
            modifier = Modifier.fillMaxWidth().focusRequester(addressFocus),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(
                text = stringResource(R.string.login_btn_connect),
                onClick = connect,
                modifier = Modifier.focusRequester(connectFocus),
                style = TvButtonStyle.Primary,
                loading = uiState.isCheckingServer,
            )
            TvButton(text = stringResource(R.string.action_back), onClick = onBack)
        }
        LoginErrorBanner(error = uiState.error)
        InsecureConnectionBanner(serverUrl = uiState.serverUrl)
        if (needsPermission) {
            LocalNetworkPermissionCard(
                onGranted = viewModel::onLocalNetworkPermissionGranted,
                body = stringResource(R.string.local_network_permission_discovery_body),
            )
        }
    }
}

@Composable
private fun TvSeerrQuickConnectStep(
    uiState: JellyseerrLoginUiState,
    onQuickConnect: () -> Unit,
    onUsePassword: () -> Unit,
    onChangeAddress: () -> Unit,
) {
    val quickConnectFocus = remember { FocusRequester() }
    val serverName = uiState.publicSettings?.applicationTitle?.takeIf { it.isNotBlank() }

    LaunchedEffect(Unit) { quickConnectFocus.requestFocusWhenReady() }

    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = TvScreenInset),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(
            modifier = Modifier.weight(0.4f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_seerr_logo),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.height(48.dp),
            )
            Text(
                text = stringResource(R.string.jellyseerr_connect_title),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                text =
                    if (serverName != null) {
                        stringResource(R.string.jellyseerr_connect_subtitle_found_fmt, serverName)
                    } else {
                        stringResource(R.string.jellyseerr_connect_message)
                    },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier.weight(0.6f).fillMaxHeight(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                LoginErrorBanner(error = uiState.error)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_server),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = uiState.serverUrl,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = stringResource(R.string.jellyseerr_quick_connect_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TvButton(
                            text = stringResource(R.string.jellyseerr_quick_connect_button),
                            onClick = onQuickConnect,
                            modifier = Modifier.focusRequester(quickConnectFocus),
                            style = TvButtonStyle.Primary,
                            loading = uiState.isQuickConnecting,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvButton(
                        text = stringResource(R.string.tv_seerr_use_password),
                        onClick = { if (!uiState.isQuickConnecting) onUsePassword() },
                        iconRes = R.drawable.ic_lock_filled,
                    )
                    TvButton(
                        text = stringResource(R.string.tv_seerr_change_address),
                        onClick = onChangeAddress,
                        iconRes = R.drawable.ic_link_rotated,
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSeerrPasswordStep(
    uiState: JellyseerrLoginUiState,
    viewModel: JellyseerrLoginViewModel,
    onBack: () -> Unit,
) {
    val autofillManager = LocalAutofillManager.current
    val hideKeyboard = rememberHideKeyboard()
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    var passwordVisible by remember { mutableStateOf(false) }
    val usesJellyfin = uiState.useJellyfinAuth
    val settings = uiState.publicSettings
    val canSwitchAccount = settings == null || (settings.localLogin && settings.mediaServerLogin)
    val submit = {
        if (!uiState.isLoading) {
            autofillManager?.commit()
            hideKeyboard()
            viewModel.login()
        }
    }

    LaunchedEffect(Unit) {
        (if (uiState.email.isBlank()) usernameFocus else passwordFocus).requestFocusWhenReady()
    }

    TvSeerrForm {
        AfinityTextField(
            value = uiState.email,
            onValueChange = viewModel::updateEmail,
            label =
                stringResource(
                    if (usesJellyfin) R.string.label_jellyfin_username
                    else R.string.label_seerr_email,
                ),
            leadingIcon = painterResource(R.drawable.ic_user),
            supportingText = uiState.emailError,
            isError = uiState.emailError != null,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = if (usesJellyfin) KeyboardType.Text else KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
            keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
            modifier =
                Modifier.fillMaxWidth().focusRequester(usernameFocus).semantics {
                    contentType =
                        if (usesJellyfin) ContentType.Username else ContentType.EmailAddress
                },
            keyboardOnFocus = true,
        )
        FieldWithActions(
            actions = { actionsModifier ->
                IconButton(
                    onClick = { passwordVisible = !passwordVisible },
                    modifier = actionsModifier,
                ) {
                    Icon(
                        painter =
                            painterResource(
                                if (passwordVisible) R.drawable.ic_visibility_off
                                else R.drawable.ic_visibility,
                            ),
                        contentDescription =
                            stringResource(
                                if (passwordVisible) R.string.cd_hide_password
                                else R.string.cd_show_password,
                            ),
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { fieldModifier, trailingIcon ->
            AfinityPasswordField(
                value = uiState.password,
                onValueChange = viewModel::updatePassword,
                label =
                    stringResource(
                        if (usesJellyfin) R.string.label_jellyfin_password
                        else R.string.label_seerr_password,
                    ),
                leadingIcon = painterResource(R.drawable.ic_lock_filled),
                trailingIcon = trailingIcon,
                revealed = passwordVisible,
                isError = uiState.passwordError != null,
                supportingText = uiState.passwordError,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                onImeAction = submit,
                modifier =
                    fieldModifier.focusRequester(passwordFocus).semantics {
                        contentType = ContentType.Password
                    },
                keyboardOnFocus = true,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(
                text = stringResource(R.string.btn_login),
                onClick = submit,
                style = TvButtonStyle.Primary,
                loading = uiState.isLoading,
            )
            if (canSwitchAccount) {
                TvButton(
                    text =
                        stringResource(
                            if (usesJellyfin) R.string.tv_seerr_use_seerr_account
                            else R.string.tv_seerr_use_jellyfin_account,
                        ),
                    onClick = {
                        if (!uiState.isLoading) viewModel.setUseJellyfinAuth(!usesJellyfin)
                    },
                )
            }
            TvButton(text = stringResource(R.string.action_back), onClick = onBack)
        }
        LoginErrorBanner(error = uiState.error)
    }
}
