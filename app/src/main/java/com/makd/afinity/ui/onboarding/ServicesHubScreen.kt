package com.makd.afinity.ui.onboarding

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.server.ConnectionType
import com.makd.afinity.data.repository.lastfm.PopularitySource
import com.makd.afinity.navigation.LocalSettingsTwoPane
import com.makd.afinity.ui.components.AfinityBackButton
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.AfinitySheetTitle
import com.makd.afinity.ui.components.AfinitySwitch
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.DisclosureBlock
import com.makd.afinity.ui.components.FieldWithActions
import com.makd.afinity.ui.components.LocalNetworkPermissionCard
import com.makd.afinity.ui.components.LocalPaneSubPageHost
import com.makd.afinity.ui.components.PaneSubPage
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.connectionIndicatorColor
import com.makd.afinity.ui.components.connectionLabel
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.item.components.shared.AwardGold
import com.makd.afinity.ui.settings.SettingsViewModel
import com.makd.afinity.ui.settings.servers.AudiobookshelfColor
import com.makd.afinity.ui.settings.servers.CancelColor
import com.makd.afinity.ui.settings.servers.JellyseerrColor
import com.makd.afinity.ui.settings.servers.SaveColor
import com.makd.afinity.ui.settings.servers.ServerManagementViewModel
import com.makd.afinity.ui.settings.servers.ServerWithUserCount
import com.makd.afinity.ui.settings.servers.components.UnverifiedAddressDialog
import com.makd.afinity.ui.settings.servers.lastFmColor
import com.makd.afinity.ui.settings.servers.listenBrainzColor
import com.makd.afinity.ui.settings.servers.mdblistColor
import com.makd.afinity.ui.settings.servers.omdbColor
import com.makd.afinity.ui.settings.servers.tmdbColor
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.rememberHideKeyboard
import com.makd.afinity.ui.utils.rememberTvSwapFocus
import com.makd.afinity.ui.utils.takeFocusOnTv
import com.makd.afinity.util.isLocalAddress
import com.makd.afinity.util.isTailscaleAddress

private val ContentMaxWidth = 560.dp
private val ListPaneWidth = 380.dp
private val ExpandedThreshold = 720.dp

private enum class EditorKind {
    SEERR,
    ABS,
    JELLYFIN,
    RATINGS,
}

private fun liveConnectionTypes(server: ServerWithUserCount?): Map<String, ConnectionType> =
    buildMap {
        if (server == null || !server.isActiveServer) return@buildMap
        if (server.currentConnectionUrl.isNotBlank()) {
            put(server.currentConnectionUrl, server.currentConnectionType)
        }
        val seerrUrl = server.jellyseerrConnectionUrl
        val seerrType = server.jellyseerrConnectionType
        if (seerrUrl != null && seerrType != null) put(seerrUrl, seerrType)
        val absUrl = server.audiobookshelfConnectionUrl
        val absType = server.audiobookshelfConnectionType
        if (absUrl != null && absType != null) put(absUrl, absType)
    }

private fun connectionTypeOf(
    url: String,
    liveTypes: Map<String, ConnectionType> = emptyMap(),
): ConnectionType =
    liveTypes[url]
        ?: when {
            isTailscaleAddress(url) -> ConnectionType.TAILSCALE
            isLocalAddress(url) -> ConnectionType.LOCAL
            else -> ConnectionType.REMOTE
        }

@Composable
private fun addressTypeDots(
    urls: List<String>,
    liveTypes: Map<String, ConnectionType>,
): List<Color> = urls.map { connectionIndicatorColor(connectionTypeOf(it, liveTypes)) }.distinct()

private fun maskKey(key: String): String =
    if (key.length <= 3) "*".repeat(key.length)
    else "*".repeat((key.length - 3).coerceAtMost(12)) + key.takeLast(3)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicesHubScreen(
    onFinish: () -> Unit,
    onNavigateToServerManagement: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes finishLabel: Int = R.string.services_hub_finish_go_to_app,
    showRatings: Boolean = false,
    showAppBar: Boolean = false,
    showBackButton: Boolean = true,
    viewModel: ServicesHubViewModel = hiltViewModel(),
) {
    val serverName by viewModel.serverName.collectAsStateWithLifecycle()
    val seerrConnected by viewModel.isJellyseerrConnected.collectAsStateWithLifecycle()
    val absConnected by viewModel.isAudiobookshelfConnected.collectAsStateWithLifecycle()
    val remoteVerifying by viewModel.remoteVerifying.collectAsStateWithLifecycle()
    val remoteError by viewModel.remoteError.collectAsStateWithLifecycle()
    val remoteNeedsPermission by
        viewModel.remoteNeedsLocalNetworkPermission.collectAsStateWithLifecycle()

    val smViewModel: ServerManagementViewModel = hiltViewModel()
    val smState by smViewModel.state.collectAsStateWithLifecycle()
    val currentServer = smState.servers.firstOrNull { it.isActiveServer }

    var seenServiceState by rememberSaveable { mutableStateOf<Pair<Boolean, Boolean>?>(null) }
    LaunchedEffect(seerrConnected, absConnected) {
        val now = seerrConnected to absConnected
        if (seenServiceState != null && seenServiceState != now) smViewModel.loadServers()
        seenServiceState = now
    }

    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val tmdbKey by settingsViewModel.tmdbApiKey.collectAsStateWithLifecycle()
    val mdbKey by settingsViewModel.mdbListApiKey.collectAsStateWithLifecycle()
    val omdbKey by settingsViewModel.omdbApiKey.collectAsStateWithLifecycle()
    val lastFmKey by settingsViewModel.lastFmApiKey.collectAsStateWithLifecycle()
    val listenBrainzToken by settingsViewModel.listenBrainzToken.collectAsStateWithLifecycle()
    val refusedKeys by settingsViewModel.refusedPopularityKeys.collectAsStateWithLifecycle()
    val lastFmWorks = lastFmKey.isNotBlank() && PopularitySource.LAST_FM !in refusedKeys
    val listenBrainzWorks =
        listenBrainzToken.isNotBlank() && PopularitySource.LISTENBRAINZ !in refusedKeys
    val ratingsCount =
        listOf(
                tmdbKey.isNotBlank(),
                mdbKey.isNotBlank(),
                omdbKey.isNotBlank(),
                listenBrainzWorks,
                lastFmWorks,
            )
            .count { it }

    val dimDot = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    val liveTypes = liveConnectionTypes(currentServer)
    val seerrDots =
        if (seerrConnected)
            addressTypeDots(
                currentServer?.jellyseerrAddresses.orEmpty().map { it.address },
                liveTypes,
            )
        else emptyList()
    val absDots =
        if (absConnected)
            addressTypeDots(
                currentServer?.audiobookshelfAddresses.orEmpty().map { it.address },
                liveTypes,
            )
        else emptyList()
    val jellyfinAddresses =
        currentServer
            ?.let { s -> (listOf(s.server.address) + s.addresses.map { it.address }).distinct() }
            .orEmpty()
    val remoteAdded = jellyfinAddresses.any { connectionTypeOf(it) != ConnectionType.LOCAL }
    val remoteDots = if (remoteAdded) addressTypeDots(jellyfinAddresses, liveTypes) else emptyList()
    val ratingsDots =
        listOf(
            if (tmdbKey.isNotBlank()) tmdbColor else dimDot,
            if (mdbKey.isNotBlank()) mdblistColor else dimDot,
            if (omdbKey.isNotBlank()) omdbColor else dimDot,
            if (listenBrainzWorks) listenBrainzColor else dimDot,
            if (lastFmWorks) lastFmColor else dimDot,
        )

    var showSeerrSheet by remember { mutableStateOf(false) }
    var showAbsSheet by remember { mutableStateOf(false) }
    var showSeerrDisconnect by remember { mutableStateOf(false) }
    var showAbsDisconnect by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<EditorKind?>(null) }
    val editorSheetState = rememberAfinitySheetState()
    val seerrSheetState = rememberAfinitySheetState()
    val absSheetState = rememberAfinitySheetState()

    var showWikidataSheet by remember { mutableStateOf(false) }
    var showWikidataDisconnect by remember { mutableStateOf(false) }
    val wikidataSheetState = rememberAfinitySheetState()
    val wikidataEnabled by settingsViewModel.wikidataEnabled.collectAsStateWithLifecycle()
    val onWikidataTile = {
        if (wikidataEnabled) showWikidataDisconnect = true else showWikidataSheet = true
    }

    var showSubtitleDbConnect by remember { mutableStateOf(false) }
    var showSubtitleDbManage by remember { mutableStateOf(false) }
    var showSubtitleDbRemoveAll by remember { mutableStateOf(false) }
    var showSubtitleDbDisconnect by remember { mutableStateOf(false) }
    val subtitleDbConnectSheetState = rememberAfinitySheetState()
    val subtitleDbManageSheetState = rememberAfinitySheetState()
    val subtitleDbEnabled by settingsViewModel.subtitleDbEnabled.collectAsStateWithLifecycle()
    val subtitleDbStats by settingsViewModel.deviceSubtitleStats.collectAsStateWithLifecycle()
    val hubContext = LocalContext.current
    val subtitleDbSize = Formatter.formatShortFileSize(hubContext, subtitleDbStats.bytes)
    val subtitleDbStatus =
        when {
            subtitleDbStats.count > 0 ->
                pluralStringResource(
                    R.plurals.subtitledb_status_saved_fmt,
                    subtitleDbStats.count,
                    subtitleDbStats.count,
                    subtitleDbSize,
                )
            subtitleDbEnabled -> stringResource(R.string.services_hub_status_connected)
            else -> stringResource(R.string.services_hub_status_not_set_up)
        }
    val onSubtitleDbTile = {
        if (subtitleDbEnabled || subtitleDbStats.count > 0) showSubtitleDbManage = true
        else showSubtitleDbConnect = true
    }

    val onSeerrTile = { if (seerrConnected) selected = EditorKind.SEERR else showSeerrSheet = true }
    val onAbsTile = { if (absConnected) selected = EditorKind.ABS else showAbsSheet = true }
    val onRemoteTile = { selected = EditorKind.JELLYFIN }
    val onRatingsTile = {
        settingsViewModel.refreshMdbListUsage()
        selected = EditorKind.RATINGS
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    ) {
        val expanded = maxWidth >= ExpandedThreshold
        val inSettingsPane = LocalSettingsTwoPane.current && LocalPaneSubPageHost.current != null
        val sheetPaneModifier = if (expanded) Modifier.padding(start = ListPaneWidth) else Modifier
        val contentInsets =
            if (showAppBar)
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                )
            else WindowInsets.safeDrawing

        Column(modifier = Modifier.fillMaxSize()) {
            if (showAppBar) {
                AfinityTopBar(
                    title = { AfinityTopAppBarTitle(stringResource(R.string.services_hub_title)) },
                    navigationIcon = {
                        if (showBackButton) AfinityBackButton(onClick = onFinish)
                    },
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (expanded) {
                    Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(contentInsets)) {
                        HubList(
                            modifier = Modifier.width(ListPaneWidth).fillMaxHeight(),
                            serverName = serverName,
                            finishLabel = finishLabel,
                            showRatings = showRatings,
                            showWelcome = !showAppBar,
                            showFinish = !showAppBar,
                            seerrConnected = seerrConnected,
                            absConnected = absConnected,
                            remoteAdded = remoteAdded,
                            ratingsCount = ratingsCount,
                            seerrDots = seerrDots,
                            absDots = absDots,
                            remoteDots = remoteDots,
                            ratingsDots = ratingsDots,
                            selected = selected,
                            onSeerr = onSeerrTile,
                            onAbs = onAbsTile,
                            onRemote = onRemoteTile,
                            onRatings = onRatingsTile,
                            wikidataEnabled = wikidataEnabled,
                            onWikidata = onWikidataTile,
                            subtitleDbActive = subtitleDbEnabled,
                            subtitleDbStatus = subtitleDbStatus,
                            onSubtitleDb = onSubtitleDbTile,
                            onFinish = onFinish,
                            onServerManagement = onNavigateToServerManagement,
                            markDone = viewModel::markFirstRunDone,
                        )
                        VerticalDivider()
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            val kind = selected
                            if (
                                kind != null &&
                                    (kind == EditorKind.RATINGS || currentServer != null)
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    EditorHeader(
                                        title = stringResource(editorTitle(kind)),
                                        onClose = { selected = null },
                                    )
                                    EditorContent(
                                        kind = kind,
                                        server = currentServer,
                                        smViewModel = smViewModel,
                                        settingsViewModel = settingsViewModel,
                                        onDisconnect = {
                                            selected = null
                                            if (kind == EditorKind.SEERR) showSeerrDisconnect = true
                                            else if (kind == EditorKind.ABS)
                                                showAbsDisconnect = true
                                        },
                                        onAddJellyfin = { url ->
                                            viewModel.verifyAndSaveRemoteAddress(url) {
                                                smViewModel.loadServers()
                                            }
                                        },
                                        remoteVerifying = remoteVerifying,
                                        remoteError = remoteError,
                                        remoteNeedsLocalNetworkPermission = remoteNeedsPermission,
                                        onLocalNetworkPermissionGranted =
                                            viewModel::onLocalNetworkPermissionGranted,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                EditorEmpty()
                            }
                        }
                    }
                } else {
                    HubList(
                        modifier = Modifier.fillMaxSize().windowInsetsPadding(contentInsets),
                        serverName = serverName,
                        finishLabel = finishLabel,
                        showRatings = showRatings,
                        showWelcome = !showAppBar,
                        showFinish = !showAppBar,
                        seerrConnected = seerrConnected,
                        absConnected = absConnected,
                        remoteAdded = remoteAdded,
                        ratingsCount = ratingsCount,
                        seerrDots = seerrDots,
                        absDots = absDots,
                        remoteDots = remoteDots,
                        ratingsDots = ratingsDots,
                        selected = null,
                        onSeerr = onSeerrTile,
                        onAbs = onAbsTile,
                        onRemote = onRemoteTile,
                        onRatings = onRatingsTile,
                        wikidataEnabled = wikidataEnabled,
                        onWikidata = onWikidataTile,
                        subtitleDbActive = subtitleDbEnabled,
                        subtitleDbStatus = subtitleDbStatus,
                        onSubtitleDb = onSubtitleDbTile,
                        onFinish = onFinish,
                        onServerManagement = onNavigateToServerManagement,
                        markDone = viewModel::markFirstRunDone,
                        capWidth = !inSettingsPane,
                    )

                    val kind = selected
                    if (kind != null && (kind == EditorKind.RATINGS || currentServer != null)) {
                        if (inSettingsPane) {
                            PaneSubPage(
                                title = stringResource(editorTitle(kind)),
                                onDismiss = { selected = null },
                            ) {
                                EditorContent(
                                    kind = kind,
                                    server = currentServer,
                                    smViewModel = smViewModel,
                                    settingsViewModel = settingsViewModel,
                                    onDisconnect = {
                                        selected = null
                                        if (kind == EditorKind.SEERR) showSeerrDisconnect = true
                                        else if (kind == EditorKind.ABS) showAbsDisconnect = true
                                    },
                                    onAddJellyfin = { url ->
                                        viewModel.verifyAndSaveRemoteAddress(url) {
                                            smViewModel.loadServers()
                                        }
                                    },
                                    remoteVerifying = remoteVerifying,
                                    remoteError = remoteError,
                                    remoteNeedsLocalNetworkPermission = remoteNeedsPermission,
                                    onLocalNetworkPermissionGranted =
                                        viewModel::onLocalNetworkPermissionGranted,
                                    modifier = Modifier.weight(1f).imePadding(),
                                )
                            }
                        } else {
                            AfinityModalBottomSheet(
                                onDismissRequest = { selected = null },
                                sheetState = editorSheetState,
                                modifier = sheetPaneModifier,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().imePadding()) {
                                    AfinitySheetTitle(
                                        text = stringResource(editorTitle(kind)),
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                    EditorContent(
                                        kind = kind,
                                        server = currentServer,
                                        smViewModel = smViewModel,
                                        settingsViewModel = settingsViewModel,
                                        onDisconnect = {
                                            selected = null
                                            if (kind == EditorKind.SEERR) showSeerrDisconnect = true
                                            else if (kind == EditorKind.ABS)
                                                showAbsDisconnect = true
                                        },
                                        onAddJellyfin = { url ->
                                            viewModel.verifyAndSaveRemoteAddress(url) {
                                                smViewModel.loadServers()
                                            }
                                        },
                                        remoteVerifying = remoteVerifying,
                                        remoteError = remoteError,
                                        remoteNeedsLocalNetworkPermission = remoteNeedsPermission,
                                        onLocalNetworkPermissionGranted =
                                            viewModel::onLocalNetworkPermissionGranted,
                                        modifier = Modifier.padding(bottom = 24.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showWikidataDisconnect) {
            AlertDialog(
                properties = afinityDialogProperties(),
                onDismissRequest = { showWikidataDisconnect = false },
                title = {
                    AfinityDialogTitle(text = stringResource(R.string.wikidata_disconnect_title))
                },
                text = { Text(stringResource(R.string.wikidata_disconnect_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            settingsViewModel.setWikidataEnabled(false)
                            showWikidataDisconnect = false
                        },
                    ) {
                        Text(stringResource(R.string.wikidata_disconnect_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showWikidataDisconnect = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }
        if (showSubtitleDbConnect) {
            SubtitleDbConnectSheet(
                sheetState = subtitleDbConnectSheetState,
                modifier = sheetPaneModifier,
                onDismiss = { showSubtitleDbConnect = false },
                onEnable = {
                    settingsViewModel.setSubtitleDbEnabled(true)
                    showSubtitleDbConnect = false
                },
            )
        }
        if (showSubtitleDbManage) {
            SubtitleDbManageSheet(
                sheetState = subtitleDbManageSheetState,
                modifier = sheetPaneModifier,
                enabled = subtitleDbEnabled,
                count = subtitleDbStats.count,
                sizeText = subtitleDbSize,
                onDismiss = { showSubtitleDbManage = false },
                onRemoveAll = { showSubtitleDbRemoveAll = true },
                onDisconnect = { showSubtitleDbDisconnect = true },
                onEnable = { settingsViewModel.setSubtitleDbEnabled(true) },
            )
        }
        if (showSubtitleDbRemoveAll) {
            AlertDialog(
                properties = afinityDialogProperties(),
                onDismissRequest = { showSubtitleDbRemoveAll = false },
                title = {
                    AfinityDialogTitle(text = stringResource(R.string.subtitledb_remove_all_title))
                },
                text = { Text(stringResource(R.string.subtitledb_remove_all_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            settingsViewModel.removeAllDeviceSubtitles()
                            showSubtitleDbRemoveAll = false
                        },
                        colors =
                            ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                    ) {
                        Text(stringResource(R.string.action_remove))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSubtitleDbRemoveAll = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }
        if (showSubtitleDbDisconnect) {
            AlertDialog(
                properties = afinityDialogProperties(),
                onDismissRequest = { showSubtitleDbDisconnect = false },
                title = {
                    AfinityDialogTitle(text = stringResource(R.string.subtitledb_disconnect_title))
                },
                text = { Text(stringResource(R.string.subtitledb_disconnect_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            settingsViewModel.setSubtitleDbEnabled(false)
                            showSubtitleDbDisconnect = false
                            showSubtitleDbManage = false
                        },
                    ) {
                        Text(stringResource(R.string.action_disconnect))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSubtitleDbDisconnect = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }
        if (showWikidataSheet) {
            WikidataConnectSheet(
                sheetState = wikidataSheetState,
                modifier = sheetPaneModifier,
                onDismiss = { showWikidataSheet = false },
                onEnable = {
                    settingsViewModel.setWikidataEnabled(true)
                    showWikidataSheet = false
                },
            )
        }
        if (showSeerrSheet) {
            com.makd.afinity.ui.settings.JellyseerrBottomSheet(
                onDismiss = { showSeerrSheet = false },
                sheetState = seerrSheetState,
                modifier = sheetPaneModifier,
            )
        }
        if (showAbsSheet) {
            com.makd.afinity.ui.settings.AudiobookshelfBottomSheet(
                onDismiss = { showAbsSheet = false },
                sheetState = absSheetState,
                modifier = sheetPaneModifier,
            )
        }
        smState.pendingAddress?.let { pending ->
            UnverifiedAddressDialog(
                url = pending.url,
                onConfirm = { smViewModel.confirmPendingAddress() },
                onDismiss = { smViewModel.dismissPendingAddress() },
            )
        }
        if (showSeerrDisconnect) {
            DisconnectDialog(
                serviceName = "Seerr",
                onConfirm = {
                    showSeerrDisconnect = false
                    viewModel.disconnectJellyseerr()
                },
                onDismiss = { showSeerrDisconnect = false },
            )
        }
        if (showAbsDisconnect) {
            DisconnectDialog(
                serviceName = "Audiobookshelf",
                onConfirm = {
                    showAbsDisconnect = false
                    viewModel.disconnectAudiobookshelf()
                },
                onDismiss = { showAbsDisconnect = false },
            )
        }
    }
}

@StringRes
private fun editorTitle(kind: EditorKind): Int =
    when (kind) {
        EditorKind.SEERR -> R.string.services_hub_editor_title_seerr
        EditorKind.ABS -> R.string.services_hub_editor_title_abs
        EditorKind.JELLYFIN -> R.string.services_hub_editor_title_jellyfin
        EditorKind.RATINGS -> R.string.services_hub_editor_title_ratings
    }

@Composable
private fun HubList(
    modifier: Modifier,
    serverName: String?,
    @StringRes finishLabel: Int,
    showRatings: Boolean,
    showWelcome: Boolean,
    showFinish: Boolean,
    seerrConnected: Boolean,
    absConnected: Boolean,
    remoteAdded: Boolean,
    ratingsCount: Int,
    seerrDots: List<Color>,
    absDots: List<Color>,
    remoteDots: List<Color>,
    ratingsDots: List<Color>,
    selected: EditorKind?,
    onSeerr: () -> Unit,
    onAbs: () -> Unit,
    onRemote: () -> Unit,
    onRatings: () -> Unit,
    wikidataEnabled: Boolean,
    onWikidata: () -> Unit,
    subtitleDbActive: Boolean,
    subtitleDbStatus: String,
    onSubtitleDb: () -> Unit,
    onFinish: () -> Unit,
    onServerManagement: () -> Unit,
    markDone: () -> Unit,
    capWidth: Boolean = true,
) {
    Column(modifier = modifier) {
        Column(
            modifier =
                Modifier.weight(1f)
                    .align(Alignment.CenterHorizontally)
                    .then(if (capWidth) Modifier.widthIn(max = ContentMaxWidth) else Modifier)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
        ) {
            if (showWelcome) {
                Spacer(Modifier.height(28.dp))
                Text(
                    text =
                        serverName?.let { stringResource(R.string.services_hub_welcome_named, it) }
                            ?: stringResource(R.string.services_hub_welcome),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.services_hub_welcome_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
            } else {
                Spacer(Modifier.height(12.dp))
            }

            val tiles: List<@Composable RowScope.() -> Unit> = buildList {
                add {
                    ServiceTile(
                        iconRes = R.drawable.ic_seerr_logo,
                        name = "Seerr",
                        connected = seerrConnected,
                        accent = JellyseerrColor,
                        statusText =
                            stringResource(
                                if (seerrConnected) R.string.services_hub_status_connected
                                else R.string.services_hub_status_not_set_up,
                            ),
                        isSelected = selected == EditorKind.SEERR,
                        onClick = onSeerr,
                        modifier = Modifier.weight(1f),
                        trailingDots = seerrDots,
                    )
                }
                add {
                    ServiceTile(
                        iconRes = R.drawable.ic_audiobookshelf_light,
                        name = "Audiobookshelf",
                        connected = absConnected,
                        accent = AudiobookshelfColor,
                        statusText =
                            stringResource(
                                if (absConnected) R.string.services_hub_status_connected
                                else R.string.services_hub_status_not_set_up,
                            ),
                        isSelected = selected == EditorKind.ABS,
                        onClick = onAbs,
                        modifier = Modifier.weight(1f),
                        trailingDots = absDots,
                    )
                }
                add {
                    ServiceTile(
                        iconRes = R.drawable.ic_world,
                        name = stringResource(R.string.services_hub_tile_remote),
                        connected = remoteAdded,
                        accent = MaterialTheme.colorScheme.primary,
                        statusText =
                            stringResource(
                                if (remoteAdded) R.string.services_hub_status_added
                                else R.string.services_hub_status_not_set_up,
                            ),
                        isSelected = selected == EditorKind.JELLYFIN,
                        onClick = onRemote,
                        modifier = Modifier.weight(1f),
                        trailingDots = remoteDots,
                    )
                }
                if (showRatings) {
                    add {
                        ServiceTile(
                            iconRes = R.drawable.ic_visibility,
                            name = stringResource(R.string.services_hub_tile_ratings),
                            connected = ratingsCount > 0,
                            accent = tmdbColor,
                            statusText =
                                if (ratingsCount > 0)
                                    stringResource(
                                        R.string.services_hub_status_ratings_count,
                                        ratingsCount,
                                        ratingsDots.size,
                                    )
                                else stringResource(R.string.services_hub_status_not_set_up),
                            isSelected = selected == EditorKind.RATINGS,
                            onClick = onRatings,
                            modifier = Modifier.weight(1f),
                            trailingDots = ratingsDots,
                        )
                    }
                }
                add {
                    ServiceTile(
                        iconRes = R.drawable.ic_laurel,
                        name = stringResource(R.string.services_hub_tile_wikidata),
                        connected = wikidataEnabled,
                        accent = AwardGold,
                        statusText =
                            stringResource(
                                if (wikidataEnabled) R.string.services_hub_status_connected
                                else R.string.services_hub_status_not_set_up,
                            ),
                        isSelected = false,
                        onClick = onWikidata,
                        modifier = Modifier.weight(1f),
                    )
                }
                add {
                    ServiceTile(
                        iconRes = R.drawable.ic_subtitles,
                        name = stringResource(R.string.services_hub_tile_subtitledb),
                        connected = subtitleDbActive,
                        accent = MaterialTheme.colorScheme.primary,
                        statusText = subtitleDbStatus,
                        isSelected = false,
                        onClick = onSubtitleDb,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            tiles.chunked(2).forEachIndexed { index, rowTiles ->
                if (index > 0) Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowTiles.forEach { tile -> tile() }
                    if (rowTiles.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(24.dp))
            val moreServersLabel = stringResource(R.string.services_hub_more_servers)
            val onMoreServersClick = {
                markDone()
                onServerManagement()
            }
            if (LocalIsTelevision.current) {
                TvButton(text = moreServersLabel, onClick = onMoreServersClick)
            } else {
                TextButton(onClick = onMoreServersClick, contentPadding = PaddingValues(0.dp)) {
                    Text(moreServersLabel)
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        if (showFinish) {
            Row(
                modifier =
                    Modifier.align(Alignment.CenterHorizontally)
                        .widthIn(max = ContentMaxWidth)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .takeFocusOnTv(enabled = true),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(
                    onClick = {
                        markDone()
                        onFinish()
                    },
                ) {
                    Text(stringResource(finishLabel))
                }
            }
        }
    }
}

@Composable
private fun EditorHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onClose) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.action_close),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun EditorEmpty() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.services_hub_editor_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EditorContent(
    kind: EditorKind,
    server: ServerWithUserCount?,
    smViewModel: ServerManagementViewModel,
    settingsViewModel: SettingsViewModel,
    onDisconnect: () -> Unit,
    onAddJellyfin: (String) -> Unit,
    remoteVerifying: Boolean,
    remoteError: String?,
    remoteNeedsLocalNetworkPermission: Boolean,
    onLocalNetworkPermissionGranted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val liveTypes = liveConnectionTypes(server)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (kind) {
            EditorKind.SEERR ->
                if (server != null) {
                    AddressHint(R.string.services_hub_address_service_seerr)
                    server.jellyseerrAddresses.forEachIndexed { index, addr ->
                        AddressRow(
                            url = addr.address,
                            isPrimary = false,
                            onSetPrimary = null,
                            onDelete = { smViewModel.deleteJellyseerrAddress(addr.id) },
                            liveTypes = liveTypes,
                            isLast = index == server.jellyseerrAddresses.lastIndex,
                        )
                    }
                    AddAddressBar(
                        verifying = false,
                        error = null,
                        onAdd = { smViewModel.addJellyseerrAddress(server.server.id, it) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                    SeerrWatchlistSyncRow(settingsViewModel)
                    Spacer(Modifier.height(4.dp))
                    DisconnectButton(onDisconnect)
                }
            EditorKind.ABS ->
                if (server != null) {
                    AddressHint(R.string.services_hub_address_service_abs)
                    server.audiobookshelfAddresses.forEachIndexed { index, addr ->
                        AddressRow(
                            url = addr.address,
                            isPrimary = false,
                            onSetPrimary = null,
                            onDelete = { smViewModel.deleteAudiobookshelfAddress(addr.id) },
                            liveTypes = liveTypes,
                            isLast = index == server.audiobookshelfAddresses.lastIndex,
                        )
                    }
                    AddAddressBar(
                        verifying = false,
                        error = null,
                        onAdd = { smViewModel.addAudiobookshelfAddress(server.server.id, it) },
                    )
                    Spacer(Modifier.height(4.dp))
                    DisconnectButton(onDisconnect)
                }
            EditorKind.JELLYFIN ->
                if (server != null) {
                    AddressHint(R.string.services_hub_address_service_jellyfin)
                    val primary = server.server.address
                    AddressRow(
                        url = primary,
                        isPrimary = true,
                        onSetPrimary = null,
                        onDelete = null,
                        liveTypes = liveTypes,
                    )
                    val others = server.addresses.filter { it.address != primary }
                    others.forEachIndexed { index, addr ->
                        AddressRow(
                            url = addr.address,
                            isPrimary = false,
                            onSetPrimary = {
                                smViewModel.setPrimaryAddress(server.server.id, addr.address)
                            },
                            onDelete = { smViewModel.deleteAddress(addr.id) },
                            liveTypes = liveTypes,
                            isLast = index == others.lastIndex,
                        )
                    }
                    AddAddressBar(
                        verifying = remoteVerifying,
                        error = remoteError,
                        onAdd = onAddJellyfin,
                        needsLocalNetworkPermission = remoteNeedsLocalNetworkPermission,
                        onLocalNetworkPermissionGranted = onLocalNetworkPermissionGranted,
                    )
                }
            EditorKind.RATINGS -> RatingsKeys(settingsViewModel)
        }
    }
}

@Composable
private fun AddressHint(@StringRes serviceName: Int) {
    Text(
        text = stringResource(R.string.services_hub_address_hint, stringResource(serviceName)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AddressRow(
    url: String,
    isPrimary: Boolean,
    onSetPrimary: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    liveTypes: Map<String, ConnectionType>,
    isLast: Boolean = false,
) {
    val connectionType = connectionTypeOf(url, liveTypes)
    val typeColor = connectionIndicatorColor(connectionType)
    val typeLabel = connectionLabel(connectionType)
    val isTelevision = LocalIsTelevision.current
    val focusManager = LocalFocusManager.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier =
                Modifier.weight(1f).let {
                    if (onSetPrimary != null) it.clickable(onClick = onSetPrimary) else it
                },
        ) {
            Row(
                modifier =
                    Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(8.dp).background(typeColor, CircleShape))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = url.substringAfter("://"),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                    )
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = typeColor,
                    )
                }
                if (isPrimary) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    ) {
                        Text(
                            text = stringResource(R.string.services_hub_address_primary),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                } else if (onDelete != null && !isTelevision) {
                    RemoveAddressButton(onClick = onDelete, modifier = Modifier.size(28.dp))
                }
            }
        }
        if (isTelevision && !isPrimary && onDelete != null) {
            RemoveAddressButton(
                onClick = {
                    if (isLast) focusManager.moveFocus(FocusDirection.Down)
                    onDelete()
                },
                modifier = Modifier.padding(start = 8.dp).size(36.dp),
            )
        }
    }
}

@Composable
private fun RemoveAddressButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = stringResource(R.string.action_remove),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun AddAddressBar(
    verifying: Boolean,
    error: String?,
    onAdd: (String) -> Unit,
    needsLocalNetworkPermission: Boolean = false,
    onLocalNetworkPermissionGranted: () -> Unit = {},
) {
    var input by remember { mutableStateOf("") }
    val isTelevision = LocalIsTelevision.current
    val tvFocus = rememberTvSwapFocus(Unit)
    val add = {
        tvFocus?.requestFocus()
        onAdd(input.trim())
        input = ""
    }
    Column {
        FieldWithActions(
            actions = { actionsModifier ->
                Row(
                    modifier = actionsModifier,
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (verifying) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                    } else {
                        IconButton(
                            onClick = add,
                            enabled = input.isNotBlank(),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_save),
                                contentDescription =
                                    stringResource(R.string.services_hub_action_verify),
                                tint =
                                    if (input.isNotBlank()) SaveColor
                                    else SaveColor.copy(alpha = 0.3f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().then(tvFocus?.modifier ?: Modifier),
            insidePadding = PaddingValues(end = 12.dp),
        ) { fieldModifier, trailingIcon ->
            AfinityTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = stringResource(R.string.services_hub_add_address_placeholder),
                enabled = !verifying || isTelevision,
                keyboardOptions = tvDoneKeyboardOptions(),
                keyboardActions = tvDoneKeyboardActions { if (input.isNotBlank()) add() },
                trailingIcon = trailingIcon,
                modifier = fieldModifier,
            )
        }
        if (needsLocalNetworkPermission) {
            Spacer(Modifier.height(10.dp))
            LocalNetworkPermissionCard(onGranted = onLocalNetworkPermissionGranted)
        } else if (error != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun SeerrWatchlistSyncRow(settingsViewModel: SettingsViewModel) {
    val enabled by settingsViewModel.seerrWatchlistSync.collectAsStateWithLifecycle()
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .toggleable(
                    value = enabled,
                    role = Role.Switch,
                    onValueChange = settingsViewModel::setSeerrWatchlistSync,
                )
                .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.seerr_watchlist_sync_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.seerr_watchlist_sync_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        AfinitySwitch(checked = enabled, onCheckedChange = null)
    }
}

@Composable
private fun DisconnectButton(onDisconnect: () -> Unit) {
    TextButton(
        onClick = onDisconnect,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) {
        Text(stringResource(R.string.action_disconnect))
    }
}

@Composable
private fun RatingsKeys(viewModel: SettingsViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tmdb by viewModel.tmdbApiKey.collectAsStateWithLifecycle()
    val mdb by viewModel.mdbListApiKey.collectAsStateWithLifecycle()
    val omdb by viewModel.omdbApiKey.collectAsStateWithLifecycle()
    val lastFm by viewModel.lastFmApiKey.collectAsStateWithLifecycle()
    val listenBrainz by viewModel.listenBrainzToken.collectAsStateWithLifecycle()
    val refusedKeys by viewModel.refusedPopularityKeys.collectAsStateWithLifecycle()
    var editingLabel by remember { mutableStateOf<String?>(null) }
    Text(
        text = stringResource(R.string.services_hub_ratings_intro),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    RatingKeyRow(
        label = "TMDB",
        labelColor = tmdbColor,
        currentKey = tmdb,
        validating = uiState.isTmdbKeyValidating,
        error = uiState.tmdbKeyValidationError,
        editing = editingLabel == "TMDB",
        onEditingChange = { editingLabel = if (it) "TMDB" else null },
        onSave = { viewModel.validateAndSaveTmdbKey(it) { editingLabel = null } },
    )
    val mdbUsage by viewModel.mdbListUsage.collectAsStateWithLifecycle()

    RatingKeyRow(
        label = "MDBList",
        labelColor = mdblistColor,
        currentKey = mdb,
        validating = uiState.isMdbListKeyValidating,
        error = uiState.mdbListKeyValidationError,
        editing = editingLabel == "MDBList",
        onEditingChange = { editingLabel = if (it) "MDBList" else null },
        onSave = {
            viewModel.validateAndSaveMdbListKey(it) {
                editingLabel = null
                viewModel.refreshMdbListUsage()
            }
        },
        meta =
            mdbUsage?.let { stringResource(R.string.mdblist_usage_fmt, it.remaining, it.limit) }
                ?: stringResource(R.string.mdblist_usage_unknown),
    )
    RatingKeyRow(
        label = "OMDb",
        labelColor = omdbColor,
        currentKey = omdb,
        validating = uiState.isOmdbKeyValidating,
        error = uiState.omdbKeyValidationError,
        editing = editingLabel == "OMDb",
        onEditingChange = { editingLabel = if (it) "OMDb" else null },
        onSave = { viewModel.validateAndSaveOmdbKey(it) { editingLabel = null } },
    )
    RatingKeyRow(
        label = "ListenBrainz",
        labelColor = listenBrainzColor,
        currentKey = listenBrainz,
        validating = uiState.isListenBrainzTokenValidating,
        error = uiState.listenBrainzTokenValidationError,
        editing = editingLabel == "ListenBrainz",
        onEditingChange = { editingLabel = if (it) "ListenBrainz" else null },
        onSave = { viewModel.validateAndSaveListenBrainzToken(it) { editingLabel = null } },
        meta = popularityKeyMeta(PopularitySource.LISTENBRAINZ in refusedKeys),
        hint = stringResource(R.string.listenbrainz_token_hint),
    )
    RatingKeyRow(
        label = "Last.fm",
        labelColor = lastFmColor,
        currentKey = lastFm,
        validating = uiState.isLastFmKeyValidating,
        error = uiState.lastFmKeyValidationError,
        editing = editingLabel == "Last.fm",
        onEditingChange = { editingLabel = if (it) "Last.fm" else null },
        onSave = { viewModel.validateAndSaveLastFmKey(it) { editingLabel = null } },
        meta = popularityKeyMeta(PopularitySource.LAST_FM in refusedKeys),
    )
}

@Composable
private fun popularityKeyMeta(refused: Boolean): String =
    stringResource(if (refused) R.string.api_key_refused_meta else R.string.lastfm_key_meta)

@Composable
private fun RatingKeyRow(
    label: String,
    labelColor: Color,
    currentKey: String,
    validating: Boolean,
    error: String?,
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    onSave: (String) -> Unit,
    meta: String? = null,
    hint: String? = null,
) {
    var input by remember(currentKey) { mutableStateOf(currentKey) }

    LaunchedEffect(editing) { if (!editing) input = currentKey }

    val isTelevision = LocalIsTelevision.current
    val showsSavedKey = currentKey.isNotBlank() && !editing && !validating
    val tvFocus = rememberTvSwapFocus(showsSavedKey)
    val tvFocusModifier = tvFocus?.modifier ?: Modifier
    val save = {
        tvFocus?.requestFocus()
        onSave(input.trim())
    }

    if (showsSavedKey) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier =
                Modifier.fillMaxWidth().then(tvFocusModifier).clickable { onEditingChange(true) },
        ) {
            Row(
                modifier = Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = labelColor,
                    )
                    Text(
                        text = maskKey(currentKey),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                    )
                }
                if (meta != null) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
                IconButton(
                    onClick = { onEditingChange(true) },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_edit),
                        contentDescription = stringResource(R.string.services_hub_action_edit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    } else {
        FieldWithActions(
            actions = { actionsModifier ->
                if (validating) {
                    Box(
                        modifier = actionsModifier.size(36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                } else if (editing) {
                    Row(
                        modifier = actionsModifier,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (input.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    tvFocus?.requestFocus()
                                    input = ""
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_clear),
                                    contentDescription = stringResource(R.string.action_remove),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                tvFocus?.requestFocus()
                                onEditingChange(false)
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_cancel_save),
                                contentDescription = stringResource(R.string.action_cancel),
                                tint = CancelColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = save,
                            enabled = input.trim() != currentKey,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_save),
                                contentDescription = stringResource(R.string.action_save),
                                tint =
                                    if (input.trim() != currentKey) SaveColor
                                    else SaveColor.copy(alpha = 0.3f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().then(tvFocusModifier),
            insidePadding = PaddingValues(end = 12.dp),
        ) { fieldModifier, trailingIcon ->
            AfinityTextField(
                value = input,
                onValueChange = {
                    input = it
                    if (!editing) onEditingChange(true)
                },
                label = label,
                labelColor = labelColor,
                isError = error != null,
                enabled = !validating || isTelevision,
                supportingText = error ?: hint,
                keyboardOptions = tvDoneKeyboardOptions(),
                keyboardActions = tvDoneKeyboardActions { if (input.trim() != currentKey) save() },
                trailingIcon = trailingIcon,
                modifier = fieldModifier,
            )
        }
    }
}

@Composable
private fun tvDoneKeyboardOptions(): KeyboardOptions =
    if (LocalIsTelevision.current) KeyboardOptions(imeAction = ImeAction.Done)
    else KeyboardOptions.Default

@Composable
private fun tvDoneKeyboardActions(onDone: () -> Unit): KeyboardActions {
    val hideKeyboard = rememberHideKeyboard()
    return if (LocalIsTelevision.current) {
        KeyboardActions(
            onDone = {
                hideKeyboard()
                onDone()
            },
        )
    } else {
        KeyboardActions.Default
    }
}

@Composable
private fun ServiceTile(
    iconRes: Int,
    name: String,
    connected: Boolean,
    accent: Color,
    statusText: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingDots: List<Color> = emptyList(),
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color =
            when {
                isSelected -> MaterialTheme.colorScheme.primaryContainer
                connected -> accent.copy(alpha = 0.13f)
                else -> MaterialTheme.colorScheme.surfaceContainer
            },
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.heightIn(min = 120.dp).padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (connected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
                if (trailingDots.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        trailingDots.forEach { dotColor ->
                            Box(modifier = Modifier.size(7.dp).background(dotColor, CircleShape))
                        }
                    }
                } else if (!connected) {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier =
                            Modifier.size(7.dp)
                                .background(
                                    if (connected) accent
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                            alpha = 0.4f,
                                        ),
                                    CircleShape,
                                ),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color =
                            if (connected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DisconnectDialog(serviceName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        title = {
            AfinityDialogTitle(
                text = stringResource(R.string.services_hub_disconnect_title, serviceName),
            )
        },
        text = { Text(stringResource(R.string.services_hub_disconnect_message)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors =
                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(stringResource(R.string.action_disconnect))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WikidataConnectSheet(
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onEnable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AfinityModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_laurel),
                    contentDescription = null,
                    tint = AwardGold,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = stringResource(R.string.wikidata_connect_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                text = stringResource(R.string.wikidata_connect_blurb),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            DisclosureBlock(
                title = stringResource(R.string.wikidata_connect_sends_title),
                body = stringResource(R.string.wikidata_connect_sends_body),
            )
            DisclosureBlock(
                title = stringResource(R.string.wikidata_connect_never_title),
                body = stringResource(R.string.wikidata_connect_never_body),
            )

            Text(
                text = stringResource(R.string.wikidata_scope_note),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(onClick = onEnable, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.wikidata_connect_action))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubtitleDbConnectSheet(
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onEnable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AfinityModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SubtitleDbSheetTitle(text = stringResource(R.string.subtitledb_connect_title))
            Text(
                text = stringResource(R.string.subtitledb_connect_blurb),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DisclosureBlock(
                title = stringResource(R.string.wikidata_connect_sends_title),
                body = stringResource(R.string.subtitledb_sends_body),
            )
            DisclosureBlock(
                title = stringResource(R.string.wikidata_connect_never_title),
                body = stringResource(R.string.wikidata_connect_never_body),
            )
            Text(
                text = stringResource(R.string.wikidata_scope_note),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onEnable, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.subtitledb_connect_action))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubtitleDbManageSheet(
    sheetState: SheetState,
    enabled: Boolean,
    count: Int,
    sizeText: String,
    onDismiss: () -> Unit,
    onRemoveAll: () -> Unit,
    onDisconnect: () -> Unit,
    onEnable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AfinityModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SubtitleDbSheetTitle(text = stringResource(R.string.services_hub_tile_subtitledb))
            Text(
                text =
                    if (count > 0) {
                        pluralStringResource(
                            R.plurals.subtitledb_manage_body_fmt,
                            count,
                            count,
                            sizeText,
                        )
                    } else {
                        stringResource(R.string.subtitledb_manage_body_empty)
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.wikidata_scope_note),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onRemoveAll,
                    enabled = count > 0,
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                ) {
                    Text(stringResource(R.string.subtitledb_remove_all))
                }
                if (enabled) {
                    FilledTonalButton(onClick = onDisconnect) {
                        Text(stringResource(R.string.action_disconnect))
                    }
                } else {
                    Button(onClick = onEnable) {
                        Text(stringResource(R.string.subtitledb_connect_action))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SubtitleDbSheetTitle(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_subtitles),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
