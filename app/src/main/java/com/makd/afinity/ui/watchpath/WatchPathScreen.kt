package com.makd.afinity.ui.watchpath

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.ui.components.AFinitySnackbarHost
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.ScrolledTopBarScrim
import com.makd.afinity.ui.components.afinityTopAppBarHeight
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.portraitHeroHeight
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.item.components.shared.LandscapeDetailTheme
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.theme.CardDimensions
import kotlinx.coroutines.delay

private val WIDE_LAYOUT_MIN_WIDTH = 840.dp
private val WIDE_SIDE_PANEL_WIDTH = 440.dp
private val WIDE_HERO_HEIGHT = 470.dp
private val ROUTE_LINK_MAX_WIDTH = 180.dp
private const val LANDSCAPE_HERO_FRACTION = 0.9f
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
    viewModel: WatchPathViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val seerrAvailable by viewModel.seerrAvailable.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    WatchPathEffects(viewModel, snackbarHostState)

    val isLandscape = isLandscapeWindow()
    val wide = windowWidthDp() >= WIDE_LAYOUT_MIN_WIDTH || isLandscape
    val pack = uiState.pack
    val openCharacters: () -> Unit = {
        if (pack != null) onCharactersClick(pack.id, uiState.routeId)
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = {},
                onBackClick = onBackClick,
                onHomeClick = onHomeClick,
                backgroundOpacity = backgroundOpacity,
                actions = {
                    if (!wide && pack != null) {
                        PortraitOverflow(
                            state = uiState,
                            onSavePlaylist = viewModel::savePlaylist,
                            onCharactersClick = openCharacters,
                        )
                    }
                },
            )
        },
        mode = AfinityScreenMode.Hero,
        snackbarHost = { AFinitySnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        when {
            uiState.isLoading -> FullScreenLoading(modifier = Modifier.padding(innerPadding))
            uiState.hasError || pack == null ->
                FullScreenError(
                    message = stringResource(R.string.watch_path_load_failed),
                    actionText = stringResource(R.string.action_retry),
                    onActionClick = viewModel::load,
                    modifier = Modifier.padding(innerPadding),
                )
            else -> {
                val content: @Composable () -> Unit = {
                    WatchPathAccentProvider(pack.theme?.accent) {
                        WatchPathContent(
                            state = uiState,
                            isLandscape = isLandscape,
                            wide = wide,
                            seerrAvailable = seerrAvailable,
                            bottomPadding =
                                innerPadding.calculateBottomPadding() + playerClearance(),
                            onSelect = viewModel::select,
                            onSelectStop = viewModel::selectStop,
                            onPlay = viewModel::play,
                            onItemClick = onItemClick,
                            onRequestClick = onRequestClick,
                            onMarkWatched = viewModel::setMarked,
                            onSavePlaylist = viewModel::savePlaylist,
                            onRouteSelected = viewModel::selectRoute,
                            onCharactersClick = openCharacters,
                        )
                    }
                }
                if (isLandscape) LandscapeDetailTheme(content) else content()
            }
        }
    }
}

@UnstableApi
@Composable
internal fun WatchPathEffects(
    viewModel: WatchPathViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val context = LocalContext.current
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
}

@Composable
internal fun rememberSettledState(state: WatchPathUiState): WatchPathUiState {
    var settledEntry by remember { mutableIntStateOf(state.selectedEntry) }
    var settledRoute by remember { mutableStateOf(state.routeId) }
    LaunchedEffect(state.selectedEntry, state.routeId) {
        if (state.routeId == settledRoute) delay(HERO_SETTLE_MS)
        settledRoute = state.routeId
        settledEntry = state.selectedEntry
    }
    return if (settledEntry == state.selectedEntry || settledEntry !in state.entries.indices) state
    else state.copy(selectedEntry = settledEntry)
}

@Composable
private fun WatchPathContent(
    state: WatchPathUiState,
    isLandscape: Boolean,
    wide: Boolean,
    seerrAvailable: Boolean,
    bottomPadding: Dp,
    onSelect: (Int) -> Unit,
    onSelectStop: (Int) -> Unit,
    onPlay: (Int) -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onRequestClick: (WatchPathNode) -> Unit,
    onMarkWatched: (Int, Boolean) -> Unit,
    onSavePlaylist: () -> Unit,
    onRouteSelected: (String) -> Unit,
    onCharactersClick: () -> Unit,
) {
    val heroState = rememberSettledState(state)
    if (!wide) {
        PortraitContent(
            state = state,
            heroState = heroState,
            seerrAvailable = seerrAvailable,
            bottomPadding = bottomPadding,
            onSelect = onSelect,
            onSelectStop = onSelectStop,
            onPlay = onPlay,
            onItemClick = onItemClick,
            onRequestClick = onRequestClick,
            onMarkWatched = onMarkWatched,
            onRouteSelected = onRouteSelected,
            onCharactersClick = onCharactersClick,
        )
        return
    }
    val scrollState = rememberScrollState()
    val heroText: @Composable () -> Unit = {
        WatchPathHeroText(
            state = heroState,
            seerrAvailable = seerrAvailable,
            wide = true,
            onPlay = onPlay,
            onItemClick = onItemClick,
            onRequestClick = onRequestClick,
            onMarkWatched = onMarkWatched,
            extraButtons = {
                SavePlaylistButton(state = state, onClick = onSavePlaylist)
                RoutePickerButton(state = state, onRouteSelected = onRouteSelected)
            },
            sidePanel = {
                if (heroState.characters.isNotEmpty()) {
                    Box(modifier = Modifier.width(WIDE_SIDE_PANEL_WIDTH)) {
                        WatchPathCharacters(
                            state = heroState,
                            onCharactersClick = onCharactersClick,
                        )
                    }
                }
            },
        )
    }
    Box(modifier = Modifier.fillMaxSize()) {
        if (isLandscape) WatchPathCinematicBackdrop(state = heroState)
        WideContent(
            state = state,
            scrollState = scrollState,
            bottomPadding = bottomPadding,
            onSelect = onSelect,
            onSelectStop = onSelectStop,
            onCharactersClick = onCharactersClick,
        ) {
            if (isLandscape) {
                LandscapeHero(heroText)
            } else {
                WatchPathPictureHero(
                    state = heroState,
                    minHeight = WIDE_HERO_HEIGHT,
                    text = heroText,
                )
            }
        }
        if (isLandscape) {
            ScrolledTopBarScrim(
                scrolled = scrollState.canScrollBackward,
                barHeight = afinityTopAppBarHeight(),
            )
        }
    }
}

@Composable
private fun LandscapeHero(text: @Composable () -> Unit) {
    val minHeight = (windowHeightDp() * LANDSCAPE_HERO_FRACTION).coerceAtMost(WIDE_HERO_HEIGHT)
    Box(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = minHeight)
                .statusBarsPadding()
                .padding(top = afinityTopAppBarHeight()),
        contentAlignment = Alignment.BottomStart,
    ) {
        text()
    }
}

@Composable
private fun WideContent(
    state: WatchPathUiState,
    scrollState: ScrollState,
    bottomPadding: Dp,
    onSelect: (Int) -> Unit,
    onSelectStop: (Int) -> Unit,
    onCharactersClick: () -> Unit,
    hero: @Composable () -> Unit,
) {
    Column(
        modifier =
            Modifier.fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = bottomPadding + 24.dp),
    ) {
        hero()
        Column(
            modifier =
                Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                ),
        ) {
            WatchPathSummary(
                state = state,
                onSelectStop = onSelectStop,
                onCharactersClick = onCharactersClick,
            )
            WatchPathStrip(state = state, onSelect = onSelect)
        }
    }
}

@Composable
private fun PortraitContent(
    state: WatchPathUiState,
    heroState: WatchPathUiState,
    seerrAvailable: Boolean,
    bottomPadding: Dp,
    onSelect: (Int) -> Unit,
    onSelectStop: (Int) -> Unit,
    onPlay: (Int) -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onRequestClick: (WatchPathNode) -> Unit,
    onMarkWatched: (Int, Boolean) -> Unit,
    onRouteSelected: (String) -> Unit,
    onCharactersClick: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val detailHeroHeight = portraitHeroHeight()
        var belowHeroHeight by remember { mutableStateOf<Dp?>(null) }
        val spareHeight = belowHeroHeight?.let { maxHeight - bottomPadding - 8.dp - it }
        val heroHeight = spareHeight?.let { max(detailHeroHeight, it) } ?: detailHeroHeight
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = bottomPadding + 8.dp),
        ) {
            WatchPathPictureHero(state = heroState, minHeight = heroHeight) {
                WatchPathHeroText(
                    state = heroState,
                    seerrAvailable = seerrAvailable,
                    wide = false,
                    onPlay = onPlay,
                    onItemClick = onItemClick,
                    onRequestClick = onRequestClick,
                    onMarkWatched = onMarkWatched,
                )
            }
            Column(
                modifier =
                    Modifier.onSizeChanged { size ->
                        belowHeroHeight = with(density) { size.height.toDp() }
                    },
            ) {
                WatchPathCharacterChips(
                    state = heroState,
                    onCharactersClick = onCharactersClick,
                    modifier = Modifier.padding(top = 8.dp),
                )
                WatchPathSummary(
                    state = state,
                    onSelectStop = onSelectStop,
                    onCharactersClick = onCharactersClick,
                    showCharacters = false,
                    routePicker = {
                        RoutePickerLink(state = state, onRouteSelected = onRouteSelected)
                    },
                )
                WatchPathStrip(state = state, onSelect = onSelect)
            }
        }
    }
}

@Composable
private fun RoutePickerLink(state: WatchPathUiState, onRouteSelected: (String) -> Unit) {
    val pack = state.pack ?: return
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier =
                Modifier.clip(RoundedCornerShape(8.dp))
                    .clickable(
                        enabled = pack.routes.size > 1,
                        onClickLabel = stringResource(R.string.watch_path_choose_route),
                    ) {
                        menuOpen = true
                    }
                    .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = pack.routes[state.routeId]?.name.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = ROUTE_LINK_MAX_WIDTH),
            )
            if (pack.routes.size > 1) {
                Icon(
                    painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        RouteMenu(
            state = state,
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            onRouteSelected = onRouteSelected,
        )
    }
}

@Composable
private fun PortraitOverflow(
    state: WatchPathUiState,
    onSavePlaylist: () -> Unit,
    onCharactersClick: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        AfinityTopBarButton(
            onClick = { menuOpen = true },
            iconRes = R.drawable.ic_dots_vertical,
            contentDescription = stringResource(R.string.watch_path_more_options),
        )
        AfinityActionMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            actions =
                listOfNotNull(
                    DetailMenuAction(
                        label = stringResource(R.string.watch_path_save_playlist),
                        iconRes = R.drawable.ic_playlist_add,
                        onClick = onSavePlaylist,
                        enabled = !state.isSavingPlaylist && state.ownedCount > 0,
                    ),
                    DetailMenuAction(
                            label = stringResource(R.string.watch_path_all_characters),
                            iconRes = R.drawable.ic_users_group,
                            onClick = onCharactersClick,
                        )
                        .takeIf { state.characters.isNotEmpty() },
                ),
        )
    }
}

@Composable
private fun WatchPathSummary(
    state: WatchPathUiState,
    onSelectStop: (Int) -> Unit,
    onCharactersClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCharacters: Boolean = true,
    routePicker: (@Composable () -> Unit)? = null,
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
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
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
                                .takeIf { showCharacters && it.isNotEmpty() }
                                ?.let {
                                    stringResource(R.string.watch_path_characters_met, met, it.size)
                                },
                        )
                        .joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    if (showCharacters && state.characters.isNotEmpty())
                        Modifier.weight(1f).clickable(onClick = onCharactersClick)
                    else Modifier.weight(1f),
            )
            routePicker?.invoke()
        }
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
) {
    val pack = state.pack?.takeIf { it.routes.size > 1 } ?: return
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(onClick = { menuOpen = true }) {
            Text(
                stringResource(
                    R.string.watch_path_route,
                    pack.routes[state.routeId]?.name.orEmpty(),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RouteMenu(
            state = state,
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            onRouteSelected = onRouteSelected,
        )
    }
}

@Composable
internal fun RouteMenu(
    state: WatchPathUiState,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onRouteSelected: (String) -> Unit,
) {
    val pack = state.pack ?: return
    AfinityActionMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        actions =
            pack.routes.map { (id, route) ->
                DetailMenuAction(
                    label = route.name,
                    iconRes =
                        if (id == state.routeId) R.drawable.ic_check
                        else R.drawable.ic_list_details,
                    onClick = { onRouteSelected(id) },
                    trailingText = route.keys.size.toString(),
                    supportingText = route.tagline,
                )
            },
    )
}
