package com.makd.afinity.ui.watchpath

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.theme.CardDimensions
import kotlinx.coroutines.delay

private val WIDE_LAYOUT_MIN_WIDTH = 840.dp
private val WIDE_SIDE_PANEL_WIDTH = 440.dp
private const val HERO_SETTLE_MS = 150L

@UnstableApi
@Composable
fun WatchPathScreen(
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    onItemClick: (AfinityItem) -> Unit,
    onRequestClick: (WatchPathNode) -> Unit,
    onCharactersClick: (packId: String, routeId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WatchPathViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val seerrAvailable by viewModel.seerrAvailable.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(Unit) {
        viewModel.playRequests.collect { request ->
            PlayerLauncher.launch(
                context = context,
                itemId = request.itemId,
                mediaSourceId = request.mediaSourceId,
                startPositionMs = request.startPositionMs,
                seasonId = request.seasonId,
            )
        }
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(resources.getString(it)) }
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = {},
                onBackClick = onBackClick,
                onHomeClick = onHomeClick,
                backgroundOpacity = backgroundOpacity,
            )
        },
        mode = AfinityScreenMode.Hero,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        when {
            uiState.isLoading -> FullScreenLoading(modifier = Modifier.padding(innerPadding))
            uiState.hasError || uiState.pack == null ->
                FullScreenError(
                    message = stringResource(R.string.watch_path_load_failed),
                    actionText = stringResource(R.string.action_retry),
                    onActionClick = viewModel::load,
                    modifier = Modifier.padding(innerPadding),
                )
            else ->
                WatchPathContent(
                    state = uiState,
                    seerrAvailable = seerrAvailable,
                    bottomPadding = innerPadding.calculateBottomPadding() + playerClearance(),
                    onSelect = viewModel::select,
                    onSelectStop = viewModel::selectStop,
                    onPlay = viewModel::play,
                    onItemClick = onItemClick,
                    onRequestClick = onRequestClick,
                    onSavePlaylist = viewModel::savePlaylist,
                    onRouteSelected = viewModel::selectRoute,
                    onCharactersClick = {
                        uiState.pack?.let { onCharactersClick(it.id, uiState.routeId) }
                    },
                )
        }
    }
}

@Composable
private fun WatchPathContent(
    state: WatchPathUiState,
    seerrAvailable: Boolean,
    bottomPadding: Dp,
    onSelect: (Int) -> Unit,
    onSelectStop: (Int) -> Unit,
    onPlay: (Int) -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onRequestClick: (WatchPathNode) -> Unit,
    onSavePlaylist: () -> Unit,
    onRouteSelected: (String) -> Unit,
    onCharactersClick: () -> Unit,
) {
    val wide = windowWidthDp() >= WIDE_LAYOUT_MIN_WIDTH || isLandscapeWindow()
    var settledEntry by remember { mutableIntStateOf(state.selectedEntry) }
    var settledRoute by remember { mutableStateOf(state.routeId) }
    LaunchedEffect(state.selectedEntry, state.routeId) {
        if (state.routeId == settledRoute) delay(HERO_SETTLE_MS)
        settledRoute = state.routeId
        settledEntry = state.selectedEntry
    }
    val heroState =
        if (settledEntry == state.selectedEntry || settledEntry !in state.entries.indices) state
        else state.copy(selectedEntry = settledEntry)
    Column(
        modifier =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = bottomPadding + 24.dp),
    ) {
        if (wide) {
            WatchPathHero(
                state = heroState,
                seerrAvailable = seerrAvailable,
                wide = true,
                onPlay = onPlay,
                onItemClick = onItemClick,
                onRequestClick = onRequestClick,
                extraButtons = {
                    SavePlaylistButton(state = state, onClick = onSavePlaylist)
                    RoutePickerButton(state = state, onRouteSelected = onRouteSelected)
                },
                sidePanel = {
                    WatchPathCharacters(
                        state = heroState,
                        onCharactersClick = onCharactersClick,
                        asCard = true,
                        modifier = Modifier.width(WIDE_SIDE_PANEL_WIDTH),
                    )
                },
            )
            WatchPathSummary(
                state = state,
                onSelectStop = onSelectStop,
                onCharactersClick = onCharactersClick,
            )
            WatchPathStrip(state = state, onSelect = onSelect, metrics = WideStrip)
        } else {
            WatchPathHero(
                state = heroState,
                seerrAvailable = seerrAvailable,
                wide = false,
                onPlay = onPlay,
                onItemClick = onItemClick,
                onRequestClick = onRequestClick,
            )
            WatchPathSummary(
                state = state,
                onSelectStop = onSelectStop,
                onCharactersClick = onCharactersClick,
            )
            WatchPathStrip(state = state, onSelect = onSelect, metrics = PhoneStrip)
            WatchPathCharacters(
                state = heroState,
                onCharactersClick = onCharactersClick,
                asCard = false,
                modifier = Modifier.padding(top = 24.dp),
            )
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = CardDimensions.RowGutter)
                        .padding(top = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SavePlaylistButton(
                    state = state,
                    onClick = onSavePlaylist,
                    modifier = Modifier.weight(1f),
                )
                RoutePickerButton(
                    state = state,
                    onRouteSelected = onRouteSelected,
                    modifier = Modifier.weight(1f),
                    fill = true,
                )
            }
        }
    }
}

@Composable
private fun WatchPathSummary(
    state: WatchPathUiState,
    onSelectStop: (Int) -> Unit,
    onCharactersClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val met = state.characters.count { it.met }
    val totalTitles = state.pack?.nodes?.size ?: 0
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = CardDimensions.RowGutter, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text =
                listOfNotNull(
                        stringResource(
                                R.string.watch_path_route_short,
                                state.stops.size,
                                totalTitles,
                                totalTitles - state.stops.size,
                            )
                            .takeIf { totalTitles > state.stops.size },
                        stringResource(
                            R.string.watch_path_progress,
                            state.watchedCount,
                            state.stops.size,
                        ),
                        stringResource(R.string.watch_path_in_library, state.ownedCount),
                        state.characters
                            .takeIf { it.isNotEmpty() }
                            ?.let {
                                stringResource(R.string.watch_path_characters_met, met, it.size)
                            },
                    )
                    .joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                if (state.characters.isNotEmpty()) Modifier.clickable(onClick = onCharactersClick)
                else Modifier,
        )
        WatchPathMiniMap(state = state, onSelectStop = onSelectStop)
    }
}

@Composable
private fun SavePlaylistButton(
    state: WatchPathUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !state.isSavingPlaylist && state.ownedCount > 0,
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_playlist_add),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.watch_path_save_playlist),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RoutePickerButton(
    state: WatchPathUiState,
    onRouteSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    val pack = state.pack ?: return
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { menuOpen = true },
            enabled = pack.routes.size > 1,
            modifier = if (fill) Modifier.fillMaxWidth() else Modifier,
        ) {
            Text(
                stringResource(
                    R.string.watch_path_route,
                    pack.routes[state.routeId]?.name.orEmpty(),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AfinityActionMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            actions =
                pack.routes.map { (id, route) ->
                    DetailMenuAction(
                        label = route.name,
                        iconRes =
                            if (id == state.routeId) R.drawable.ic_check
                            else R.drawable.ic_list_details,
                        onClick = { onRouteSelected(id) },
                        trailingText = route.keys.size.toString(),
                    )
                },
        )
    }
}
