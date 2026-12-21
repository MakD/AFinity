package com.makd.afinity.ui.tv.watchpath

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import com.makd.afinity.data.repository.watchpath.WatchPathStop
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.afinityTopAppBarHeight
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.item.components.shared.DetailPrimaryButton
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.tv.components.TvActionButtonSize
import com.makd.afinity.ui.tv.components.TvActionRow
import com.makd.afinity.ui.tv.components.TvActionSpacing
import com.makd.afinity.ui.utils.tvFocusColors
import com.makd.afinity.ui.watchpath.LocalWatchPathAccent
import com.makd.afinity.ui.watchpath.PhaseHeroText
import com.makd.afinity.ui.watchpath.RouteMenu
import com.makd.afinity.ui.watchpath.StopHeroText
import com.makd.afinity.ui.watchpath.WatchPathBackdrop
import com.makd.afinity.ui.watchpath.WatchPathEffects
import com.makd.afinity.ui.watchpath.WatchPathEntry
import com.makd.afinity.ui.watchpath.WatchPathStrip
import com.makd.afinity.ui.watchpath.WatchPathUiState
import com.makd.afinity.ui.watchpath.WatchPathViewModel
import com.makd.afinity.ui.watchpath.rememberSettledState
import com.makd.afinity.ui.watchpath.watchPathAccent
import com.makd.afinity.ui.watchpath.watchPathAccentColor

private val StripPosterWidth = 96.dp
private val TextMaxWidth = 620.dp
private val OkKeys =
    setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlay, Key.MediaPlayPause)

private class TvWatchPathActions(
    val onPlay: (Int) -> Unit,
    val onItemClick: (AfinityItem) -> Unit,
    val onRequestClick: ((WatchPathNode) -> Unit)?,
    val onMarkWatched: (Int, Boolean) -> Unit,
    val onSavePlaylist: () -> Unit,
    val onRouteSelected: (String) -> Unit,
    val onCharactersClick: () -> Unit,
)

@UnstableApi
@Composable
fun TvWatchPathScreen(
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
    val stripFocus = remember { FocusRequester() }
    val pack = uiState.pack
    val background = MaterialTheme.colorScheme.background
    val accent =
        remember(pack?.theme?.accent, background) {
            watchPathAccentColor(pack?.theme?.accent, background) ?: Color.Unspecified
        }

    WatchPathEffects(viewModel, snackbarHostState)

    CompositionLocalProvider(LocalWatchPathAccent provides accent) {
        AfinityScreen(
            topBar = { backgroundOpacity ->
                AfinityTopAppBar(
                    title = { if (pack != null) TvWatchPathTitle(name = pack.name, uiState) },
                    onBackClick = onBackClick,
                    onHomeClick = onHomeClick,
                    backgroundOpacity = backgroundOpacity,
                )
            },
            mode = AfinityScreenMode.Hero,
            snackbarHost = {
                SnackbarHost(snackbarHostState, snackbar = { AFinitySnackbar(it) })
            },
            preferredFocus = { if (uiState.hasError) null else stripFocus },
            modifier = modifier.fillMaxSize(),
        ) {
            when {
                uiState.isLoading -> FullScreenLoading()
                uiState.hasError || pack == null ->
                    FullScreenError(
                        message = stringResource(R.string.watch_path_load_failed),
                        actionText = stringResource(R.string.action_retry),
                        onActionClick = viewModel::load,
                    )
                else ->
                    TvWatchPathContent(
                        state = uiState,
                        stripFocus = stripFocus,
                        onSelect = viewModel::select,
                        actions =
                            TvWatchPathActions(
                                onPlay = viewModel::play,
                                onItemClick = onItemClick,
                                onRequestClick = onRequestClick.takeIf { seerrAvailable },
                                onMarkWatched = viewModel::setMarked,
                                onSavePlaylist = viewModel::savePlaylist,
                                onRouteSelected = viewModel::selectRoute,
                                onCharactersClick = { onCharactersClick(pack.id, uiState.routeId) },
                            ),
                    )
            }
        }
    }
}

@Composable
private fun TvWatchPathTitle(name: String, state: WatchPathUiState) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AfinityTopAppBarTitle(text = name)
        Text(
            text =
                stringResource(R.string.watch_path_progress, state.watchedCount, state.stops.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun TvWatchPathContent(
    state: WatchPathUiState,
    stripFocus: FocusRequester,
    onSelect: (Int) -> Unit,
    actions: TvWatchPathActions,
) {
    val settledState = rememberSettledState(state)
    val buttonsFocus = remember { FocusRequester() }
    val background = MaterialTheme.colorScheme.background

    Box(modifier = Modifier.fillMaxSize()) {
        WatchPathBackdrop(state = settledState, modifier = Modifier.fillMaxSize())
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to background.copy(alpha = 0.92f),
                            0.55f to background.copy(alpha = 0.45f),
                            1f to Color.Transparent,
                        ),
                    )
                    .background(
                        Brush.verticalGradient(
                            0.2f to Color.Transparent,
                            0.62f to background,
                        ),
                    ),
        )
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .padding(
                        top = afinityTopAppBarHeight(),
                        bottom = playerClearance() + 12.dp,
                    ),
        ) {
            Column(
                modifier =
                    Modifier.weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = CardDimensions.RowGutter),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
            ) {
                TvWatchPathText(settledState)
                TvWatchPathButtons(
                    state = settledState,
                    actions = actions,
                    modifier = Modifier.padding(top = 8.dp).focusRequester(buttonsFocus),
                )
            }
            TvWatchPathStrip(
                state = state,
                focusRequester = stripFocus,
                buttonsFocus = buttonsFocus,
                onSelect = onSelect,
                actions = actions,
            )
        }
    }
}

@Composable
private fun TvWatchPathText(state: WatchPathUiState) {
    Column(
        modifier = Modifier.widthIn(max = TextMaxWidth),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        when (val entry = state.selected) {
            is WatchPathEntry.Stop ->
                state.stops.getOrNull(entry.index)?.let { stop ->
                    StopHeroText(
                        state = state,
                        stop = stop,
                        stopIndex = entry.index,
                        titleLines = 1,
                        overviewLines = 2,
                    )
                }
            is WatchPathEntry.Divider ->
                state.phases.getOrNull(entry.phaseIndex)?.let { phase ->
                    PhaseHeroText(state = state, phase = phase)
                }
            null -> Unit
        }
    }
}

@Composable
private fun TvWatchPathButtons(
    state: WatchPathUiState,
    actions: TvWatchPathActions,
    modifier: Modifier = Modifier,
) {
    val stopIndex = (state.selected as? WatchPathEntry.Stop)?.index
    val stop = stopIndex?.let { state.stops.getOrNull(it) }

    TvActionRow(spacing = TvActionSpacing, modifier = modifier.fillMaxWidth()) {
        if (stop != null) {
            TvStopButtons(state = state, stop = stop, stopIndex = stopIndex, actions = actions)
        }
        if (state.characters.isNotEmpty()) {
            TvActionButton(
                iconRes = R.drawable.ic_users_group,
                label = stringResource(R.string.watch_path_all_characters),
                onClick = actions.onCharactersClick,
                size = TvActionButtonSize,
            )
        }
        if (state.ownedCount > 0) {
            TvActionButton(
                iconRes = R.drawable.ic_playlist_add,
                label = stringResource(R.string.watch_path_save_playlist),
                onClick = actions.onSavePlaylist,
                size = TvActionButtonSize,
            )
        }
        TvRouteButton(state = state, onRouteSelected = actions.onRouteSelected)
    }
}

@Composable
private fun TvStopButtons(
    state: WatchPathUiState,
    stop: WatchPathStop,
    stopIndex: Int,
    actions: TvWatchPathActions,
) {
    val item = stop.playableItem
    if (item != null) {
        DetailPrimaryButton(
            text =
                stringResource(
                    if (stop.status == WatchPathStatus.IN_PROGRESS) R.string.action_resume
                    else R.string.action_play,
                ),
            onClick = { actions.onPlay(stopIndex) },
            icon = painterResource(R.drawable.ic_player_play_filled),
            isLoading = state.isStartingPlayback,
            compactHeight = TvActionButtonSize,
        )
        TvActionButton(
            iconRes = R.drawable.ic_info,
            label = stringResource(R.string.watch_path_details),
            onClick = { actions.onItemClick(item) },
            size = TvActionButtonSize,
        )
        return
    }
    if (actions.onRequestClick != null) {
        DetailPrimaryButton(
            text = stringResource(R.string.watch_path_request),
            onClick = { actions.onRequestClick.invoke(stop.node) },
            icon = painterResource(R.drawable.ic_download),
            compactHeight = TvActionButtonSize,
        )
    }
    TvActionButton(
        iconRes =
            if (stop.markedElsewhere) R.drawable.ic_circle_check
            else R.drawable.ic_circle_check_outline,
        label =
            stringResource(
                if (stop.markedElsewhere) R.string.watch_path_unmark_watched
                else R.string.watch_path_mark_watched,
            ),
        onClick = { actions.onMarkWatched(stopIndex, !stop.markedElsewhere) },
        size = TvActionButtonSize,
    )
}

@Composable
private fun TvRouteButton(state: WatchPathUiState, onRouteSelected: (String) -> Unit) {
    val pack = state.pack?.takeIf { it.routes.size > 1 } ?: return
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        TvActionButton(
            iconRes = R.drawable.ic_list_details,
            label =
                stringResource(
                    R.string.watch_path_route,
                    pack.routes[state.routeId]?.name.orEmpty(),
                ),
            onClick = { menuOpen = true },
            size = TvActionButtonSize,
        )
        RouteMenu(
            state = state,
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            onRouteSelected = onRouteSelected,
        )
    }
}

@Composable
private fun TvWatchPathStrip(
    state: WatchPathUiState,
    focusRequester: FocusRequester,
    buttonsFocus: FocusRequester,
    onSelect: (Int) -> Unit,
    actions: TvWatchPathActions,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr

    fun activate() {
        when (val entry = state.selected) {
            is WatchPathEntry.Stop -> {
                val stop = state.stops.getOrNull(entry.index) ?: return
                if (stop.playableItem != null) actions.onPlay(entry.index)
                else actions.onRequestClick?.invoke(stop.node)
            }
            is WatchPathEntry.Divider -> onSelect(state.selectedEntry + 1)
            null -> Unit
        }
    }

    Box(
        modifier =
            Modifier.fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused }
                .onKeyEvent { event ->
                    val isDown = event.type == KeyEventType.KeyDown
                    val isNewPress = isDown && event.nativeKeyEvent.repeatCount == 0
                    when (event.key) {
                        Key.DirectionLeft,
                        Key.DirectionRight -> {
                            val isForward = (event.key == Key.DirectionRight) == isLtr
                            if (isDown) onSelect(state.selectedEntry + if (isForward) 1 else -1)
                            true
                        }
                        Key.DirectionUp -> isDown && buttonsFocus.requestFocus()
                        in OkKeys -> {
                            if (isNewPress) activate()
                            true
                        }
                        else -> false
                    }
                }
                .focusable(),
    ) {
        WatchPathStrip(
            state = state,
            onSelect = onSelect,
            posterWidth = StripPosterWidth,
            isTouchable = false,
            selectionColor = if (isFocused) tvFocusColors().ring else watchPathAccent(),
        )
    }
}
