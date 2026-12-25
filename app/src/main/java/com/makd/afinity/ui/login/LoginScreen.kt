package com.makd.afinity.ui.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.makd.afinity.R
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.models.user.User
import com.makd.afinity.ui.components.AfinityBackButton
import com.makd.afinity.ui.components.AfinityPasswordField
import com.makd.afinity.ui.components.AfinitySegmentedTabs
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.ForgetAccountDialog
import com.makd.afinity.ui.components.LoadingButton
import com.makd.afinity.ui.components.LocalNetworkPermissionCard
import com.makd.afinity.ui.components.SegmentedTab
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.rememberAccountPicture
import com.makd.afinity.ui.utils.tvFocusRing
import com.makd.afinity.util.isInsecurePublicUrl

enum class LoginMethod {
    PASSWORD,
    QUICK_CONNECT,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    viewModel: LoginViewModel,
    widthSizeClass: WindowWidthSizeClass,
) {
    val loginState by
        viewModel.loginState.collectAsStateWithLifecycle(
            initialValue =
                LoginState(
                    uiState = LoginUiState(),
                    serverUrl = "",
                    publicUsers = emptyList(),
                    hasServerUrl = false,
                    isConnectedToServer = false,
                ),
        )
    val savedServers by viewModel.savedServers.collectAsStateWithLifecycle()
    val savedUsers by viewModel.savedUsers.collectAsStateWithLifecycle()
    var userToForget by remember { mutableStateOf<User?>(null) }

    userToForget?.let { user ->
        ForgetAccountDialog(
            userName = user.name,
            onConfirm = { viewModel.forgetSavedUser(user) },
            onDismiss = { userToForget = null },
        )
    }

    var selectedLoginMethod by remember { mutableStateOf(LoginMethod.PASSWORD) }

    LaunchedEffect(Unit) { viewModel.discoverServers() }

    LifecycleResumeEffect(Unit) {
        viewModel.recheckLocalNetworkPermission()
        onPauseOrDispose {}
    }

    LaunchedEffect(loginState.uiState.isLoggedIn) {
        if (loginState.uiState.isLoggedIn) {
            onLoginSuccess()
        }
    }

    val isLandscape = isLandscapeWindow()
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (onBackClick != null) {
                AfinityTopBar(
                    title = {},
                    navigationIcon = { AfinityBackButton(onClick = onBackClick) },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        Box(
            modifier =
                Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (isExpanded) {
                val expandedTopSpacer = if (isLandscape) 16.dp else 48.dp
                val expandedBetweenSpacer = if (isLandscape) 24.dp else 48.dp
                val expandedBottomSpacer = if (isLandscape) 24.dp else 48.dp
                AnimatedContent(
                    targetState = loginState.uiState.isConnectedToServer,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "ExpandedLoginStateTransition",
                ) { isConnected ->
                    Row(
                        modifier =
                            Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (!isConnected) {
                            Column(
                                modifier =
                                    Modifier.weight(1f)
                                        .fillMaxHeight()
                                        .imePadding()
                                        .padding(end = 24.dp)
                                        .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Top,
                            ) {
                                Spacer(modifier = Modifier.height(expandedTopSpacer))
                                LoginHeader(isConnected = false, serverUrl = "")
                                Spacer(modifier = Modifier.height(expandedBetweenSpacer))
                                LocalDiscoveryContent(
                                    discoveredServers = loginState.uiState.discoveredServers,
                                    isDiscovering = loginState.uiState.isDiscovering,
                                    onDiscoveredServerSelect = { server ->
                                        val url =
                                            server.address.ifBlank { "http://${server.name}:8096" }
                                        viewModel.setServerUrl(url)
                                        viewModel.connectToServer()
                                    },
                                    onDiscoverServers = viewModel::discoverServers,
                                    needsLocalNetworkPermission =
                                        loginState.uiState.needsLocalNetworkPermission,
                                    onLocalNetworkPermissionGranted =
                                        viewModel::onLocalNetworkPermissionGranted,
                                )
                                Spacer(modifier = Modifier.height(expandedBottomSpacer))
                            }

                            VerticalDivider(
                                modifier = Modifier.padding(vertical = expandedTopSpacer),
                            )
                            Column(
                                modifier =
                                    Modifier.weight(1f)
                                        .fillMaxHeight()
                                        .imePadding()
                                        .padding(start = 24.dp)
                                        .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Top,
                            ) {
                                Spacer(modifier = Modifier.height(expandedTopSpacer))
                                LoginErrorBanner(error = loginState.uiState.error)
                                InsecureConnectionBanner(serverUrl = loginState.serverUrl)
                                ManualServerContent(
                                    serverUrl = loginState.serverUrl,
                                    savedServers = savedServers,
                                    isConnecting = loginState.uiState.isConnecting,
                                    showAddServerInput = loginState.uiState.showAddServerInput,
                                    onUrlChange = viewModel::setServerUrl,
                                    onConnectToServer = viewModel::connectToServer,
                                    onSavedServerSelect = viewModel::selectServer,
                                    onAddNewServer = viewModel::showAddNewServer,
                                    onCancelAddServer = viewModel::cancelAddServer,
                                    serverUrlError = loginState.uiState.serverUrlError,
                                )
                                Spacer(modifier = Modifier.height(expandedBottomSpacer))
                            }
                        } else {
                            Column(
                                modifier =
                                    Modifier.weight(1f)
                                        .fillMaxHeight()
                                        .imePadding()
                                        .padding(end = 24.dp)
                                        .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Top,
                            ) {
                                Spacer(modifier = Modifier.height(expandedTopSpacer))
                                LoginHeader(isConnected = true, serverUrl = loginState.serverUrl)
                                Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 16.dp))
                                TextButton(onClick = { viewModel.setServerUrl("") }) {
                                    Text(stringResource(R.string.login_switch_server))
                                }
                                Spacer(
                                    modifier = Modifier.height(if (isLandscape) 16.dp else 24.dp),
                                )
                                UserSelectionAndTabs(
                                    uiState = loginState.uiState,
                                    savedUsers = savedUsers,
                                    publicUsers = loginState.publicUsers,
                                    serverUrl = loginState.serverUrl,
                                    selectedMethod = selectedLoginMethod,
                                    onMethodChange = { selectedLoginMethod = it },
                                    onUserSelect = viewModel::selectUser,
                                    onSavedUserLogin = viewModel::loginWithSavedUser,
                                    onForgetSavedUser = { userToForget = it },
                                )
                                Spacer(modifier = Modifier.height(expandedBottomSpacer))
                            }

                            VerticalDivider(
                                modifier = Modifier.padding(vertical = expandedTopSpacer),
                            )
                            Column(
                                modifier =
                                    Modifier.weight(1f)
                                        .fillMaxHeight()
                                        .imePadding()
                                        .padding(start = 24.dp)
                                        .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Top,
                            ) {
                                Spacer(modifier = Modifier.height(expandedTopSpacer))
                                LoginErrorBanner(error = loginState.uiState.error)
                                InsecureConnectionBanner(serverUrl = loginState.serverUrl)
                                UserLoginForms(
                                    uiState = loginState.uiState,
                                    selectedMethod = selectedLoginMethod,
                                    onUsernameChange = viewModel::updateUsername,
                                    onPasswordChange = viewModel::updatePassword,
                                    onLogin = viewModel::login,
                                    onQuickConnectStart = viewModel::startQuickConnect,
                                    onQuickConnectCancel = viewModel::cancelQuickConnect,
                                )
                                Spacer(modifier = Modifier.height(expandedBottomSpacer))
                            }
                        }
                    }
                }
            } else {
                val topSpacerHeight = if (isLandscape) 16.dp else 64.dp
                val bottomSpacerHeight = if (isLandscape) 32.dp else 64.dp
                val innerSpacing = if (isLandscape) 16.dp else 32.dp
                Column(
                    modifier =
                        Modifier.widthIn(max = 550.dp)
                            .fillMaxSize()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top,
                ) {
                    Spacer(modifier = Modifier.height(topSpacerHeight))

                    LoginHeader(
                        isConnected = loginState.uiState.isConnectedToServer,
                        serverUrl = loginState.serverUrl,
                    )

                    Spacer(modifier = Modifier.height(innerSpacing))

                    LoginErrorBanner(error = loginState.uiState.error)

                    InsecureConnectionBanner(serverUrl = loginState.serverUrl)

                    AnimatedContent(
                        targetState = loginState.uiState.isConnectedToServer,
                        transitionSpec = {
                            (slideInVertically { height -> height } + fadeIn()).togetherWith(
                                slideOutVertically { height -> -height } + fadeOut(),
                            ) using SizeTransform(clip = false)
                        },
                        label = "LoginStateTransition",
                    ) { isConnected ->
                        if (!isConnected) {
                            Column(verticalArrangement = Arrangement.spacedBy(innerSpacing)) {
                                ManualServerContent(
                                    serverUrl = loginState.serverUrl,
                                    savedServers = savedServers,
                                    isConnecting = loginState.uiState.isConnecting,
                                    showAddServerInput = loginState.uiState.showAddServerInput,
                                    onUrlChange = viewModel::setServerUrl,
                                    onConnectToServer = viewModel::connectToServer,
                                    onSavedServerSelect = viewModel::selectServer,
                                    onAddNewServer = viewModel::showAddNewServer,
                                    onCancelAddServer = viewModel::cancelAddServer,
                                    serverUrlError = loginState.uiState.serverUrlError,
                                )

                                LocalDiscoveryContent(
                                    discoveredServers = loginState.uiState.discoveredServers,
                                    isDiscovering = loginState.uiState.isDiscovering,
                                    onDiscoveredServerSelect = { server ->
                                        val url =
                                            server.address.ifBlank { "http://${server.name}:8096" }
                                        viewModel.setServerUrl(url)
                                        viewModel.connectToServer()
                                    },
                                    onDiscoverServers = viewModel::discoverServers,
                                    needsLocalNetworkPermission =
                                        loginState.uiState.needsLocalNetworkPermission,
                                    onLocalNetworkPermissionGranted =
                                        viewModel::onLocalNetworkPermissionGranted,
                                )
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                TextButton(onClick = { viewModel.setServerUrl("") }) {
                                    Text(stringResource(R.string.login_switch_server))
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                UserSelectionAndTabs(
                                    uiState = loginState.uiState,
                                    savedUsers = savedUsers,
                                    publicUsers = loginState.publicUsers,
                                    serverUrl = loginState.serverUrl,
                                    selectedMethod = selectedLoginMethod,
                                    onMethodChange = { selectedLoginMethod = it },
                                    onUserSelect = viewModel::selectUser,
                                    onSavedUserLogin = viewModel::loginWithSavedUser,
                                    onForgetSavedUser = { userToForget = it },
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                UserLoginForms(
                                    uiState = loginState.uiState,
                                    selectedMethod = selectedLoginMethod,
                                    onUsernameChange = viewModel::updateUsername,
                                    onPasswordChange = viewModel::updatePassword,
                                    onLogin = viewModel::login,
                                    onQuickConnectStart = viewModel::startQuickConnect,
                                    onQuickConnectCancel = viewModel::cancelQuickConnect,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(bottomSpacerHeight))
                }
            }
        }
    }
}

@Composable
internal fun LoginErrorBanner(error: String?) {
    AnimatedVisibility(
        visible = error != null,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.padding(bottom = 16.dp).fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_info),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = error ?: "",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
internal fun InsecureConnectionBanner(serverUrl: String) {
    val showWarning = remember(serverUrl) { isInsecurePublicUrl(serverUrl) }

    AnimatedVisibility(
        visible = showWarning,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.padding(bottom = 16.dp).fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_info),
                    contentDescription = stringResource(R.string.cd_security_warning),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.warning_http_insecure),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun LoginHeader(isConnected: Boolean, serverUrl: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (!isConnected) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style =
                        MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1).sp,
                        ),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.login_connect_to_jellyfin),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        } else {
            ConnectedServerPill(serverUrl = serverUrl)
        }
    }
}

@Composable
private fun ConnectedServerPill(serverUrl: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(bottom = 16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_server),
                    contentDescription = stringResource(R.string.cd_server_icon),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = serverUrl.removePrefix("http://").removePrefix("https://"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = stringResource(R.string.login_welcome_back),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ManualServerContent(
    serverUrl: String,
    savedServers: List<Server>,
    isConnecting: Boolean,
    showAddServerInput: Boolean,
    onUrlChange: (String) -> Unit,
    onConnectToServer: () -> Unit,
    onSavedServerSelect: (Server) -> Unit,
    onAddNewServer: () -> Unit,
    onCancelAddServer: () -> Unit,
    serverUrlError: String? = null,
) {
    val showSavedServers = savedServers.isNotEmpty() && !showAddServerInput

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showSavedServers) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.login_saved_servers),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                )
                TextButton(onClick = onAddNewServer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_plus),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.login_add_new_server))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                savedServers.forEach { server ->
                    SavedServerCard(
                        server = server,
                        isSelected = false,
                        isConnecting = false,
                        onClick = { onSavedServerSelect(server) },
                    )
                }
            }
        } else {
            Column {
                AfinityTextField(
                    value = serverUrl,
                    onValueChange = onUrlChange,
                    placeholder = stringResource(R.string.login_server_url_placeholder),
                    label = stringResource(R.string.login_server_url_label),
                    leadingIcon = painterResource(id = R.drawable.ic_link_rotated),
                    supportingText = serverUrlError,
                    isError = serverUrlError != null,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions = KeyboardActions(onDone = { onConnectToServer() }),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onConnectToServer,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    enabled = serverUrl.isNotBlank() && !isConnecting,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    if (isConnecting) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 3.dp,
                        )
                    } else {
                        Text(
                            stringResource(R.string.login_btn_connect),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                if (savedServers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onCancelAddServer, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.login_btn_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalDiscoveryContent(
    discoveredServers: List<Server>,
    isDiscovering: Boolean,
    onDiscoveredServerSelect: (Server) -> Unit,
    onDiscoverServers: () -> Unit,
    needsLocalNetworkPermission: Boolean = false,
    onLocalNetworkPermissionGranted: () -> Unit = {},
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.login_local_network),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (isDiscovering) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = onDiscoverServers) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.login_refresh),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (needsLocalNetworkPermission) {
            LocalNetworkPermissionCard(
                onGranted = onLocalNetworkPermissionGranted,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        if (discoveredServers.isNotEmpty()) {
            discoveredServers.forEach { server ->
                Surface(
                    onClick = { onDiscoveredServerSelect(server) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_server),
                            contentDescription = stringResource(R.string.cd_server_icon),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                server.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                server.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else if (!isDiscovering) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.login_no_servers_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

@Composable
private fun SavedServerCard(
    server: Server,
    isSelected: Boolean,
    isConnecting: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier =
                    Modifier.size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = server.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    server.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    server.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (isConnecting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun UserSelectionAndTabs(
    uiState: LoginUiState,
    savedUsers: List<User>,
    publicUsers: List<User>,
    serverUrl: String,
    selectedMethod: LoginMethod,
    onMethodChange: (LoginMethod) -> Unit,
    onUserSelect: (User) -> Unit,
    onSavedUserLogin: (User) -> Unit,
    onForgetSavedUser: (User) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        val allUsers = (savedUsers + publicUsers).distinctBy { it.id }

        if (allUsers.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(allUsers, key = { it.id.toString() }) { user ->
                    val isSelected = uiState.selectedUser?.id == user.id
                    val isSaved = savedUsers.any { it.id == user.id }
                    UserAvatarItem(
                        user = user,
                        isSelected = isSelected,
                        isSaved = isSaved,
                        serverUrl = serverUrl,
                        onClick = {
                            if (!uiState.isLoggingIn) {
                                if (isSaved) onSavedUserLogin(user) else onUserSelect(user)
                            }
                        },
                        onLongClick =
                            if (isSaved && !uiState.isLoggingIn) {
                                { onForgetSavedUser(user) }
                            } else null,
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        val methods = listOf(LoginMethod.PASSWORD, LoginMethod.QUICK_CONNECT)
        AfinitySegmentedTabs(
            tabs =
                listOf(
                    SegmentedTab(stringResource(R.string.login_method_password)),
                    SegmentedTab(stringResource(R.string.login_method_quick_connect)),
                ),
            selectedIndex = methods.indexOf(selectedMethod).coerceAtLeast(0),
            onSelect = { onMethodChange(methods[it]) },
            horizontalPadding = 0.dp,
        )
    }
}

@Composable
private fun UserLoginForms(
    uiState: LoginUiState,
    selectedMethod: LoginMethod,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onQuickConnectStart: () -> Unit,
    onQuickConnectCancel: () -> Unit,
) {
    AnimatedContent(targetState = selectedMethod, label = "AuthMethod") { method ->
        if (method == LoginMethod.PASSWORD) {
            PasswordForm(
                uiState = uiState,
                onUsernameChange = onUsernameChange,
                onPasswordChange = onPasswordChange,
                onLogin = onLogin,
            )
        } else {
            QuickConnectView(
                uiState = uiState,
                onStart = onQuickConnectStart,
                onCancel = onQuickConnectCancel,
            )
        }
    }
}

@Composable
private fun UserAvatarItem(
    user: User,
    isSelected: Boolean,
    isSaved: Boolean,
    serverUrl: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val imageUrl = userPictureUrl(serverUrl, user.id, user.primaryImageTag)
    val picture =
        rememberAccountPicture(
            serverId = user.serverId,
            userId = user.id,
            size = 64.dp,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )

    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier.width(84.dp)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {
                        if (isSaved) picture.lift()
                        onClick()
                    },
                    onLongClick = onLongClick,
                ),
    ) {
        Box(
            modifier =
                Modifier.size(if (isSelected) 84.dp else 72.dp)
                    .tvFocusRing(interactionSource, CircleShape)
                    .border(
                        width = if (isSelected) 3.dp else 0.dp,
                        color =
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else Color.Transparent,
                        shape = CircleShape,
                    )
                    .padding(4.dp)
                    .then(picture.modifier)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model =
                        ImageRequest.Builder(LocalContext.current)
                            .data(imageUrl)
                            .crossfade(true)
                            .build(),
                    onSuccess = { picture.painter = it.painter },
                    contentDescription = stringResource(R.string.cd_user_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = user.name.first().uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = user.name,
            style =
                if (isSelected) MaterialTheme.typography.labelLarge
                else MaterialTheme.typography.bodyMedium,
            color =
                if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun PasswordForm(
    uiState: LoginUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val autofillManager = LocalAutofillManager.current
    var passwordVisible by remember { mutableStateOf(false) }
    val passwordFocusRequester = remember { FocusRequester() }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AfinityTextField(
            value = uiState.username,
            onValueChange = onUsernameChange,
            label = stringResource(R.string.login_username_label),
            leadingIcon = painterResource(id = R.drawable.ic_user),
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                ),
            keyboardActions =
                KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Username },
        )

        AfinityPasswordField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            label = stringResource(R.string.login_password_label),
            leadingIcon = painterResource(id = R.drawable.ic_lock_filled),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        painter =
                            if (passwordVisible) painterResource(id = R.drawable.ic_visibility)
                            else painterResource(id = R.drawable.ic_visibility_off),
                        contentDescription = null,
                    )
                }
            },
            revealed = passwordVisible,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
            onImeAction = {
                autofillManager?.commit()
                focusManager.clearFocus()
                onLogin()
            },
            modifier =
                Modifier.fillMaxWidth().focusRequester(passwordFocusRequester).semantics {
                    contentType = ContentType.Password
                },
        )

        Spacer(modifier = Modifier.height(8.dp))

        LoadingButton(
            loading = uiState.isLoggingIn,
            text = stringResource(R.string.login_btn_sign_in),
            onClick = {
                autofillManager?.commit()
                focusManager.clearFocus()
                onLogin()
            },
            enabled = uiState.username.isNotBlank(),
        )
    }
}

@Composable
private fun QuickConnectView(uiState: LoginUiState, onStart: () -> Unit, onCancel: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier =
            Modifier.fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLow,
                    RoundedCornerShape(24.dp),
                )
                .padding(24.dp),
    ) {
        if (uiState.quickConnectCode == null && !uiState.isLoggingIn) {
            Icon(
                painter = painterResource(id = R.drawable.ic_qrcode),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.login_quick_connect_description),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(stringResource(R.string.login_btn_generate_code))
            }
        } else if (uiState.quickConnectCode != null) {
            Text(
                text = uiState.quickConnectCode,
                style =
                    MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.sp,
                    ),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.login_quick_connect_instructions),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onCancel) {
                Icon(painter = painterResource(id = R.drawable.ic_close), contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.login_btn_cancel))
            }
        } else {
            CircularProgressIndicator()
        }
    }
}
