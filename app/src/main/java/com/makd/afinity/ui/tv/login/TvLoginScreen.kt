package com.makd.afinity.ui.tv.login

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.models.user.User
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.ForgetAccountDialog
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.LocalNetworkPermissionCard
import com.makd.afinity.ui.login.LoginErrorBanner
import com.makd.afinity.ui.login.LoginUiState
import com.makd.afinity.ui.login.LoginViewModel
import com.makd.afinity.ui.theme.TvScreenInset
import com.makd.afinity.ui.tv.apps.LocalIsTvHomeScreen
import com.makd.afinity.ui.tv.apps.TvAllAppsScreen
import com.makd.afinity.ui.tv.apps.TvAppsAndSystemButtons
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.tv.components.TvButtonStyle
import com.makd.afinity.ui.utils.rememberHideKeyboard
import com.makd.afinity.ui.utils.requestFocusWhenReady

private enum class TvLoginStep {
    CONNECTING,
    SERVER,
    ADDRESS,
    ACCOUNT,
    PASSWORD,
}

private class TvPasswordSignIn(val user: User?, val sessionExpired: Boolean = false)

private class TvServerChoice(val server: Server, val isSaved: Boolean, val nearbyAddress: String?)

@Composable
fun TvLoginScreen(
    viewModel: LoginViewModel,
    openedForServer: Boolean,
    onLoginSuccess: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val serverUrl by viewModel.serverUrl.collectAsStateWithLifecycle()
    val publicUsers by viewModel.publicUsers.collectAsStateWithLifecycle()
    val savedServers by viewModel.savedServers.collectAsStateWithLifecycle()
    val savedUsers by viewModel.savedUsers.collectAsStateWithLifecycle()
    val currentOnLoginSuccess by rememberUpdatedState(onLoginSuccess)

    val signedInUserId = remember { viewModel.signedInUserId }

    var passwordSignIn by remember { mutableStateOf<TvPasswordSignIn?>(null) }
    var oneTapUser by remember { mutableStateOf<User?>(null) }
    var userToForget by remember { mutableStateOf<User?>(null) }
    var showsAllApps by rememberSaveable { mutableStateOf(false) }
    var accountsReady by remember(uiState.isConnectedToServer) { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.discoverServers() }

    LifecycleResumeEffect(Unit) {
        viewModel.recheckLocalNetworkPermission()
        onPauseOrDispose {}
    }

    LifecycleStartEffect(uiState.isConnectedToServer) {
        if (uiState.isConnectedToServer) viewModel.keepQuickConnectReady()
        onStopOrDispose { viewModel.stopQuickConnect() }
    }

    LaunchedEffect(uiState.isLoggedIn) { if (uiState.isLoggedIn) currentOnLoginSuccess() }

    LaunchedEffect(uiState.isConnectedToServer) {
        if (uiState.isConnectedToServer) {
            viewModel.loadSavedAccounts()
            accountsReady = true
        } else {
            passwordSignIn = null
            oneTapUser = null
        }
    }

    LaunchedEffect(uiState.error, uiState.isLoggingIn, oneTapUser) {
        val user = oneTapUser
        if (uiState.error != null && !uiState.isLoggingIn && user != null) {
            oneTapUser = null
            passwordSignIn = TvPasswordSignIn(user, sessionExpired = true)
        }
    }

    val leavePassword = {
        passwordSignIn = null
        viewModel.updatePassword("")
    }
    val leaveAddress = { if (openedForServer) onLeave() else viewModel.cancelAddServer() }

    val step =
        when {
            uiState.isConnectedToServer ->
                if (passwordSignIn != null) TvLoginStep.PASSWORD else TvLoginStep.ACCOUNT
            openedForServer && uiState.isConnecting -> TvLoginStep.CONNECTING
            uiState.showAddServerInput -> TvLoginStep.ADDRESS
            else -> TvLoginStep.SERVER
        }

    BackHandler(enabled = step == TvLoginStep.PASSWORD) { leavePassword() }
    BackHandler(enabled = step == TvLoginStep.ACCOUNT && !openedForServer) {
        viewModel.cancelAddServer()
    }
    BackHandler(enabled = step == TvLoginStep.ADDRESS && !openedForServer) { leaveAddress() }

    userToForget?.let { user ->
        ForgetAccountDialog(
            userName = user.name,
            onConfirm = { viewModel.forgetSavedUser(user) },
            onDismiss = { userToForget = null },
        )
    }

    if (showsAllApps) {
        BackHandler { showsAllApps = false }
        TvAllAppsScreen(
            onBackClick = { showsAllApps = false },
            onHomeClick = null,
            modifier = modifier,
        )
        return
    }

    val isChoosing = step == TvLoginStep.SERVER || step == TvLoginStep.ACCOUNT

    TvLoginFrame(
        showsTvButtons = isChoosing && LocalIsTvHomeScreen.current,
        onAllAppsClick = { showsAllApps = true },
        modifier = modifier,
    ) {
        when (step) {
            TvLoginStep.CONNECTING -> FullScreenLoading()

            TvLoginStep.SERVER ->
                TvServerStep(
                    uiState = uiState,
                    savedServers = savedServers,
                    onServerClick = { choice ->
                        if (choice.isSaved) {
                            viewModel.selectSavedServer(choice.server, choice.nearbyAddress)
                        } else {
                            viewModel.setServerUrl(choice.server.address)
                            viewModel.connectToServer()
                        }
                    },
                    onEnterAddressClick = {
                        viewModel.setServerUrl("")
                        viewModel.showAddNewServer()
                    },
                    onSearchClick = viewModel::discoverServers,
                    onOpened = viewModel::loadSavedServers,
                    onLocalNetworkPermissionGranted = viewModel::onLocalNetworkPermissionGranted,
                )

            TvLoginStep.ADDRESS ->
                TvAddressStep(
                    serverUrl = serverUrl,
                    serverUrlError = uiState.serverUrlError,
                    error = uiState.error,
                    isConnecting = uiState.isConnecting,
                    onUrlChange = viewModel::setServerUrl,
                    onConnect = viewModel::connectToServer,
                    onBack = leaveAddress,
                )

            TvLoginStep.ACCOUNT -> {
                val savedAccounts =
                    remember(savedUsers, uiState.connectedServerId) {
                        savedUsers.filter { it.serverId == uiState.connectedServerId }
                    }
                val accounts =
                    remember(savedAccounts, publicUsers) {
                        (savedAccounts + publicUsers).distinctBy { it.id }
                    }
                TvAccountStep(
                    accounts = accounts,
                    savedAccounts = savedAccounts,
                    signedInUserId = signedInUserId,
                    accountsReady = accountsReady,
                    serverUrl = serverUrl,
                    error = uiState.error,
                    quickConnectCode = uiState.quickConnectCode,
                    signingIn = oneTapUser,
                    onAccountClick = { user ->
                        viewModel.selectUser(user)
                        if (savedAccounts.any { it.id == user.id }) {
                            oneTapUser = user
                            viewModel.loginWithSavedUser(user)
                        } else {
                            passwordSignIn = TvPasswordSignIn(user)
                        }
                    },
                    onForgetAccount = { userToForget = it },
                    onOtherUserClick = {
                        viewModel.updateUsername("")
                        viewModel.updatePassword("")
                        passwordSignIn = TvPasswordSignIn(user = null)
                    },
                    onSwitchServerClick = viewModel::cancelAddServer,
                )
            }

            TvLoginStep.PASSWORD -> {
                val signIn = passwordSignIn
                TvPasswordStep(
                    user = signIn?.user,
                    serverUrl = serverUrl,
                    username = uiState.username,
                    password = uiState.password,
                    error =
                        if (signIn?.sessionExpired == true) {
                            stringResource(R.string.error_session_expired_login)
                        } else {
                            uiState.error
                        },
                    isSigningIn = uiState.isLoggingIn,
                    onUsernameChange = viewModel::updateUsername,
                    onPasswordChange = viewModel::updatePassword,
                    onSignIn = {
                        passwordSignIn = TvPasswordSignIn(signIn?.user)
                        viewModel.login()
                    },
                    onBack = leavePassword,
                )
            }
        }
    }
}

@Composable
private fun TvLoginFrame(
    showsTvButtons: Boolean,
    onAllAppsClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column {
            if (showsTvButtons) {
                TvAppsAndSystemButtons(
                    onAllAppsClick = onAllAppsClick,
                    modifier =
                        Modifier.align(Alignment.End).padding(top = 12.dp, end = TvScreenInset),
                )
            }
            content()
        }
    }
}

@Composable
private fun TvServerStep(
    uiState: LoginUiState,
    savedServers: List<Server>,
    onServerClick: (TvServerChoice) -> Unit,
    onEnterAddressClick: () -> Unit,
    onSearchClick: () -> Unit,
    onOpened: () -> Unit,
    onLocalNetworkPermissionGranted: () -> Unit,
) {
    val choices =
        remember(savedServers, uiState.discoveredServers) {
            serverChoices(savedServers, uiState.discoveredServers)
        }
    val firstServer = remember { FocusRequester() }
    val enterAddress = remember { FocusRequester() }
    var remoteUsed by remember { mutableStateOf(false) }
    var chosenId by remember { mutableStateOf<String?>(null) }
    val firstId = choices.firstOrNull()?.server?.id

    LaunchedEffect(Unit) { onOpened() }

    LaunchedEffect(firstId) {
        if (!remoteUsed) {
            (if (firstId != null) firstServer else enterAddress).requestFocusWhenReady()
        }
    }

    Row(
        modifier =
            Modifier.fillMaxSize().padding(horizontal = TvScreenInset).onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) remoteUsed = true
                false
            },
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(
            modifier = Modifier.weight(0.4f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            TvLoginBrand()
            Text(
                text = stringResource(R.string.tv_login_choose_server),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                text = stringResource(R.string.tv_login_choose_server_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier.weight(0.6f).fillMaxHeight(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LoginErrorBanner(error = uiState.error)
                if (uiState.needsLocalNetworkPermission) {
                    LocalNetworkPermissionCard(onGranted = onLocalNetworkPermissionGranted)
                }
                choices.forEachIndexed { index, choice ->
                    key(choice.server.id) {
                        TvServerCard(
                            choice = choice,
                            isConnecting = uiState.isConnecting && chosenId == choice.server.id,
                            onClick = {
                                if (!uiState.isConnecting) {
                                    chosenId = choice.server.id
                                    onServerClick(choice)
                                }
                            },
                            modifier =
                                if (index == 0) Modifier.focusRequester(firstServer) else Modifier,
                        )
                    }
                }
                if (
                    choices.isEmpty() &&
                        !uiState.isDiscovering &&
                        !uiState.needsLocalNetworkPermission
                ) {
                    Text(
                        text = stringResource(R.string.login_no_servers_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvButton(
                        text = stringResource(R.string.tv_login_enter_address),
                        onClick = { if (!uiState.isConnecting) onEnterAddressClick() },
                        iconRes = R.drawable.ic_plus,
                        modifier = Modifier.focusRequester(enterAddress),
                    )
                    TvButton(
                        text =
                            stringResource(
                                if (uiState.isDiscovering) R.string.tv_login_searching
                                else R.string.tv_login_search_again,
                            ),
                        onClick = onSearchClick,
                        iconRes = R.drawable.ic_refresh,
                        loading = uiState.isDiscovering,
                    )
                }
            }
        }
    }
}

private fun serverChoices(saved: List<Server>, nearby: List<Server>): List<TvServerChoice> {
    fun Server.isSameAs(other: Server) =
        id == other.id || address.trimEnd('/') == other.address.trimEnd('/')

    val savedChoices = saved.map { server ->
        TvServerChoice(
            server = server,
            isSaved = true,
            nearbyAddress = nearby.firstOrNull { it.isSameAs(server) }?.address,
        )
    }
    val newChoices =
        nearby
            .filter { candidate -> saved.none { it.isSameAs(candidate) } }
            .map { TvServerChoice(server = it, isSaved = false, nearbyAddress = it.address) }
    return (savedChoices + newChoices).distinctBy { it.server.id }
}

@Composable
private fun TvServerCard(
    choice: TvServerChoice,
    isConnecting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier =
                    Modifier.size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_server),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = choice.server.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = choice.server.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isConnecting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(
                    text =
                        stringResource(
                            if (choice.nearbyAddress != null) R.string.tv_login_server_nearby
                            else R.string.tv_login_server_saved,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TvAddressStep(
    serverUrl: String,
    serverUrlError: String?,
    error: String?,
    isConnecting: Boolean,
    onUrlChange: (String) -> Unit,
    onConnect: () -> Unit,
    onBack: () -> Unit,
) {
    val hideKeyboard = rememberHideKeyboard()
    val addressFocus = remember { FocusRequester() }
    val connect = {
        if (!isConnecting) {
            hideKeyboard()
            onConnect()
        }
    }

    LaunchedEffect(Unit) { addressFocus.requestFocusWhenReady() }

    Column(
        modifier =
            Modifier.fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TvScreenInset, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.tv_login_address_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            AfinityTextField(
                value = serverUrl,
                onValueChange = onUrlChange,
                placeholder = stringResource(R.string.login_server_url_placeholder),
                label = stringResource(R.string.login_server_url_label),
                leadingIcon = painterResource(R.drawable.ic_link_rotated),
                supportingText = serverUrlError,
                isError = serverUrlError != null,
                keyboardOptions =
                    KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { connect() }),
                modifier = Modifier.fillMaxWidth().focusRequester(addressFocus),
                keyboardOnFocus = true,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton(
                    text = stringResource(R.string.login_btn_connect),
                    onClick = connect,
                    style = TvButtonStyle.Primary,
                    loading = isConnecting,
                )
                TvButton(text = stringResource(R.string.action_back), onClick = onBack)
            }
            LoginErrorBanner(error = error)
        }
    }
}
