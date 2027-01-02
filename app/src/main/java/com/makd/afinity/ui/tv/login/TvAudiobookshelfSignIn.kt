package com.makd.afinity.ui.tv.login

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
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
import com.makd.afinity.ui.audiobookshelf.login.AudiobookshelfLoginUiState
import com.makd.afinity.ui.audiobookshelf.login.AudiobookshelfLoginViewModel
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityPasswordField
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.DiscoveredServicesSection
import com.makd.afinity.ui.components.FieldWithActions
import com.makd.afinity.ui.components.InsecureConnectionBanner
import com.makd.afinity.ui.components.LocalNetworkPermissionCard
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.login.LoginErrorBanner
import com.makd.afinity.ui.theme.TvScreenInset
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.tv.components.TvButtonStyle
import com.makd.afinity.ui.utils.rememberHideKeyboard
import com.makd.afinity.ui.utils.requestFocusWhenReady

private val MoveKeys = setOf(Key.DirectionUp, Key.DirectionDown)

@Composable
internal fun TvAudiobookshelfSignIn(
    viewModel: AudiobookshelfLoginViewModel,
    onDismiss: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val discoveredServices by viewModel.discoveredServices.collectAsStateWithLifecycle()
    val needsPermission by viewModel.discoveryNeedsPermission.collectAsStateWithLifecycle()
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(Unit) { viewModel.discoverLocalServers() }
    LaunchedEffect(uiState.isLoggedIn) { if (uiState.isLoggedIn) currentOnDismiss() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = afinityDialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = TvScreenInset),
                horizontalArrangement = Arrangement.spacedBy(48.dp),
            ) {
                SignInIntro(modifier = Modifier.weight(0.4f).fillMaxHeight())
                SignInForm(
                    uiState = uiState,
                    discoveredServices = discoveredServices,
                    needsPermission = needsPermission,
                    viewModel = viewModel,
                    onBack = onDismiss,
                    modifier = Modifier.weight(0.6f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun SignInIntro(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_headphones),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = stringResource(R.string.abs_connect_title),
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            text = stringResource(R.string.tv_abs_sign_in_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SignInForm(
    uiState: AudiobookshelfLoginUiState,
    discoveredServices: List<DiscoveredService>,
    needsPermission: Boolean,
    viewModel: AudiobookshelfLoginViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val autofillManager = LocalAutofillManager.current
    val hideKeyboard = rememberHideKeyboard()
    val servicesFocus = remember { FocusRequester() }
    val addressFocus = remember { FocusRequester() }
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    var passwordVisible by remember { mutableStateOf(false) }
    var remoteUsed by remember { mutableStateOf(false) }
    var isTyping by remember { mutableStateOf(false) }
    val typeInto: (FocusRequester) -> Unit = { field ->
        isTyping = true
        field.requestFocus()
    }
    val hasServices = discoveredServices.isNotEmpty()
    val submit = {
        if (!uiState.isLoggingIn) {
            autofillManager?.commit()
            hideKeyboard()
            viewModel.login()
        }
    }

    LaunchedEffect(hasServices) {
        if (!remoteUsed) {
            (if (hasServices) servicesFocus else addressFocus).requestFocusWhenReady()
        }
    }

    Column(
        modifier =
            modifier
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        remoteUsed = true
                        if (event.key in MoveKeys) isTyping = false
                    }
                    false
                }
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        LoginErrorBanner(error = uiState.error)
        DiscoveredServicesSection(
            services = discoveredServices,
            onSelect = { service ->
                viewModel.updateServerUrl(service.url)
                typeInto(usernameFocus)
            },
            modifier = Modifier.focusRequester(servicesFocus).focusGroup(),
        )
        AfinityTextField(
            value = uiState.serverUrl,
            onValueChange = viewModel::updateServerUrl,
            label = stringResource(R.string.label_server_url),
            placeholder = stringResource(R.string.abs_server_url_placeholder),
            leadingIcon = painterResource(R.drawable.ic_link_rotated),
            supportingText = uiState.serverUrlError,
            isError = uiState.serverUrlError != null,
            keyboardOptions =
                KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { typeInto(usernameFocus) }),
            modifier = Modifier.fillMaxWidth().focusRequester(addressFocus),
        )
        AfinityTextField(
            value = uiState.username,
            onValueChange = viewModel::updateUsername,
            label = stringResource(R.string.placeholder_username),
            leadingIcon = painterResource(R.drawable.ic_user),
            keyboardOptions =
                KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { typeInto(passwordFocus) }),
            modifier =
                Modifier.fillMaxWidth().focusRequester(usernameFocus).semantics {
                    contentType = ContentType.Username
                },
            keyboardOnFocus = isTyping,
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
                label = stringResource(R.string.login_password_label),
                leadingIcon = painterResource(R.drawable.ic_lock_filled),
                trailingIcon = trailingIcon,
                revealed = passwordVisible,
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
                keyboardOnFocus = isTyping,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(
                text = stringResource(R.string.btn_login),
                onClick = submit,
                style = TvButtonStyle.Primary,
                loading = uiState.isLoggingIn,
            )
            TvButton(text = stringResource(R.string.action_back), onClick = onBack)
        }
        InsecureConnectionBanner(serverUrl = uiState.serverUrl)
        if (needsPermission) {
            LocalNetworkPermissionCard(
                onGranted = viewModel::onLocalNetworkPermissionGranted,
                body = stringResource(R.string.local_network_permission_discovery_body),
            )
        }
    }
}
