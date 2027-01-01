package com.makd.afinity.ui.settings.servers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.navigation.LocalPlayerOffset
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AFinitySnackbarHost
import com.makd.afinity.ui.components.AfinityBackButton
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.ForgetAccountDialog
import com.makd.afinity.ui.components.LocalPaneSubPageHost
import com.makd.afinity.ui.components.PaneSubPage
import com.makd.afinity.ui.components.SettingsGroupTitle
import com.makd.afinity.ui.components.TvListFocusArea
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberTvListFocus
import com.makd.afinity.ui.components.tvListFocus
import com.makd.afinity.ui.components.tvListRow
import com.makd.afinity.ui.settings.ServerSessionGroup
import com.makd.afinity.ui.settings.ServerSessionGroupItem
import com.makd.afinity.ui.settings.SessionSwitcherViewModel
import com.makd.afinity.ui.settings.UserSession
import com.makd.afinity.ui.settings.servers.components.DeleteServerConfirmationDialog
import com.makd.afinity.ui.settings.servers.components.EmptyServersState
import com.makd.afinity.ui.settings.servers.components.UnverifiedAddressDialog

@Composable
fun ServerManagementScreen(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit,
    onAddServerClick: () -> Unit,
    onEditServerClick: (serverId: String) -> Unit,
    onOpenControlPanel: (() -> Unit)?,
    onOpenAudiobookshelfControlPanel: (() -> Unit)?,
    isDualPane: Boolean = false,
    onLoginToServer: (serverAddress: String) -> Unit = {},
    viewModel: ServerManagementViewModel = hiltViewModel(),
    sessionViewModel: SessionSwitcherViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sessionState by sessionViewModel.state.collectAsStateWithLifecycle()
    var sessionToForget by remember { mutableStateOf<UserSession?>(null) }

    val accountsSection: @Composable (ServerWithUserCount) -> Unit = { detail ->
        val group =
            sessionState.sessionGroups.firstOrNull { it.server.id == detail.server.id }
                ?: ServerSessionGroup(server = detail.server, sessions = emptyList())
        sessionToForget?.let { session ->
            ForgetAccountDialog(
                userName = session.username,
                onConfirm = { sessionViewModel.forgetSession(session) },
                onDismiss = { sessionToForget = null },
            )
        }
        ServerSessionGroupItem(
            sessionGroup = group,
            onSessionClick = { session ->
                viewModel.hideServerDetail()
                sessionViewModel.switchSession(session)
            },
            onForgetSession = { session -> sessionToForget = session },
            onAddAccountClick = {
                viewModel.hideServerDetail()
                onLoginToServer(detail.server.address)
            },
        )
    }
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isAudiobookshelfAdmin by viewModel.isAudiobookshelfAdmin.collectAsStateWithLifecycle()
    val isAudiobookshelfReachable by
        viewModel.isAudiobookshelfReachable.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val detailSnackbarHostState = remember { SnackbarHostState() }
    val playerOffset = LocalPlayerOffset.current
    val isDetailOpen = state.detailServer != null

    LaunchedEffect(Unit) { viewModel.loadServers() }

    LaunchedEffect(state.error) {
        state.error?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearError()
        }
    }

    LaunchedEffect(sessionState.error) {
        sessionState.error?.let { error ->
            sessionViewModel.clearError()
            if (isDetailOpen) detailSnackbarHostState.showSnackbar(error)
            else snackbarHostState.showSnackbar(error)
        }
    }

    LaunchedEffect(isDetailOpen) {
        if (!isDetailOpen) detailSnackbarHostState.currentSnackbarData?.dismiss()
    }

    val usePaneDetail = isDualPane && LocalPaneSubPageHost.current != null

    ServerListPane(
        state = state,
        isOffline = isOffline,
        isAdmin = isAdmin,
        snackbarHostState = snackbarHostState,
        detailSnackbarHostState = detailSnackbarHostState,
        playerOffset = playerOffset,
        showDetailDialog = !usePaneDetail,
        showBackButton = !isDualPane,
        onBackClick = onBackClick,
        onAddServerClick = onAddServerClick,
        onEditServerClick = onEditServerClick,
        onOpenControlPanel = onOpenControlPanel,
        isAudiobookshelfAdmin = isAudiobookshelfAdmin,
        isAudiobookshelfReachable = isAudiobookshelfReachable,
        onOpenAudiobookshelfControlPanel = onOpenAudiobookshelfControlPanel,
        viewModel = viewModel,
        accountsSection = accountsSection,
        modifier = modifier,
    )

    val paneServer = state.detailServer
    if (usePaneDetail && paneServer != null) {
        key(paneServer.server.id) {
            PaneSubPage(
                title = paneServer.server.name,
                onDismiss = { viewModel.hideServerDetail() },
            ) {
                ServerDetailContent(
                    serverWithCount = paneServer,
                    stats = state.detailStats,
                    statsLoading = state.statsLoading,
                    serverStorage = state.detailStorage,
                    isAdmin = isAdmin,
                    onDismiss = { viewModel.hideServerDetail() },
                    onControlPanelClick = onOpenControlPanel,
                    isAudiobookshelfAdmin = isAudiobookshelfAdmin,
                    isAudiobookshelfReachable = isAudiobookshelfReachable,
                    onAudiobookshelfControlPanelClick = onOpenAudiobookshelfControlPanel,
                    framed = true,
                    modifier = Modifier.fillMaxSize(),
                    accountsSection = { accountsSection(paneServer) },
                    snackbarHostState = detailSnackbarHostState,
                )
            }
        }
    }
}

@Composable
private fun ServerListPane(
    state: ServerManagementState,
    isOffline: Boolean,
    isAdmin: Boolean?,
    snackbarHostState: SnackbarHostState,
    detailSnackbarHostState: SnackbarHostState,
    playerOffset: androidx.compose.ui.unit.Dp,
    showDetailDialog: Boolean,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onAddServerClick: () -> Unit,
    onEditServerClick: (serverId: String) -> Unit,
    onOpenControlPanel: (() -> Unit)?,
    isAudiobookshelfAdmin: Boolean,
    isAudiobookshelfReachable: Boolean,
    onOpenAudiobookshelfControlPanel: (() -> Unit)?,
    viewModel: ServerManagementViewModel,
    accountsSection: @Composable (ServerWithUserCount) -> Unit,
    modifier: Modifier = Modifier,
) {
    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopBar(
                title = { AfinityTopAppBarTitle(stringResource(R.string.server_management_title)) },
                navigationIcon = { if (showBackButton) AfinityBackButton(onClick = onBackClick) },
                backgroundOpacity = backgroundOpacity,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (!isOffline) onAddServerClick() },
                modifier = Modifier.padding(bottom = playerClearance()),
                containerColor =
                    if (isOffline) MaterialTheme.colorScheme.surfaceContainerHighest
                    else MaterialTheme.colorScheme.primary,
                contentColor =
                    if (isOffline) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    else MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_add),
                    contentDescription = stringResource(R.string.cd_add_server),
                )
            }
        },
        snackbarHost = { AFinitySnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        val customPadding =
            PaddingValues(
                top = paddingValues.calculateTopPadding(),
                start = paddingValues.calculateStartPadding(layoutDirection),
                end = paddingValues.calculateEndPadding(layoutDirection),
                bottom = max(paddingValues.calculateBottomPadding(), playerOffset),
            )
        if (state.isLoading && state.servers.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(customPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (state.servers.isEmpty()) {
            EmptyServersState(modifier = Modifier.fillMaxSize().padding(customPadding))
        } else {
            val activeServer = state.servers.firstOrNull { it.isActiveServer }
            val savedServers = state.servers.filter { !it.isActiveServer }
            val listFocus = rememberTvListFocus()

            TvListFocusArea(listFocus) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().tvListFocus(listFocus),
                    contentPadding =
                        PaddingValues(
                            top = customPadding.calculateTopPadding() + 16.dp,
                            start = customPadding.calculateStartPadding(layoutDirection) + 16.dp,
                            end = customPadding.calculateEndPadding(layoutDirection) + 16.dp,
                            bottom =
                                customPadding.calculateBottomPadding() +
                                    adminContentBottomPadding(hasFloatingButton = true),
                        ),
                ) {
                    if (activeServer != null) {
                        item(key = "header_active") {
                            SettingsGroupTitle(
                                title = stringResource(R.string.server_section_active),
                            )
                        }
                        item(key = activeServer.server.id) {
                            ServerCard(
                                serverWithCount = activeServer,
                                onClick = { viewModel.showServerDetail(activeServer) },
                                onEditClick = { onEditServerClick(activeServer.server.id) },
                                onDeleteClick = { viewModel.showDeleteConfirmation(activeServer) },
                                modifier =
                                    Modifier.fillMaxWidth().tvListRow(activeServer.server.id),
                            )
                        }
                    }

                    if (savedServers.isNotEmpty()) {
                        item(key = "header_saved") {
                            SettingsGroupTitle(
                                title = stringResource(R.string.server_section_saved),
                                modifier =
                                    if (activeServer != null) Modifier.padding(top = 24.dp)
                                    else Modifier,
                            )
                        }
                        itemsIndexed(items = savedServers, key = { _, item -> item.server.id }) {
                            index,
                            serverWithCount ->
                            ServerCard(
                                serverWithCount = serverWithCount,
                                onClick = { viewModel.showServerDetail(serverWithCount) },
                                onEditClick = { onEditServerClick(serverWithCount.server.id) },
                                onDeleteClick = {
                                    viewModel.showDeleteConfirmation(serverWithCount)
                                },
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .padding(top = if (index == 0) 0.dp else 12.dp)
                                        .tvListRow(serverWithCount.server.id),
                            )
                        }
                    }
                }
            }
        }

        state.pendingAddress?.let { pending ->
            UnverifiedAddressDialog(
                url = pending.url,
                onConfirm = { viewModel.confirmPendingAddress() },
                onDismiss = { viewModel.dismissPendingAddress() },
            )
        }

        state.serverToDelete?.let { serverToDelete ->
            DeleteServerConfirmationDialog(
                serverWithCount = serverToDelete,
                onConfirm = { viewModel.deleteServer(serverToDelete.server.id) },
                onDismiss = { viewModel.hideDeleteConfirmation() },
            )
        }

        if (showDetailDialog) {
            state.detailServer?.let { detailServer ->
                ServerDetailDialog(
                    serverWithCount = detailServer,
                    stats = state.detailStats,
                    statsLoading = state.statsLoading,
                    serverStorage = state.detailStorage,
                    isAdmin = isAdmin,
                    onDismiss = { viewModel.hideServerDetail() },
                    onControlPanelClick =
                        onOpenControlPanel?.let { openControlPanel ->
                            {
                                viewModel.hideServerDetail()
                                openControlPanel()
                            }
                        },
                    isAudiobookshelfAdmin = isAudiobookshelfAdmin,
                    isAudiobookshelfReachable = isAudiobookshelfReachable,
                    onAudiobookshelfControlPanelClick =
                        onOpenAudiobookshelfControlPanel?.let { openControlPanel ->
                            {
                                viewModel.hideServerDetail()
                                openControlPanel()
                            }
                        },
                    accountsSection = { accountsSection(detailServer) },
                    snackbarHostState = detailSnackbarHostState,
                )
            }
        }
    }
}
