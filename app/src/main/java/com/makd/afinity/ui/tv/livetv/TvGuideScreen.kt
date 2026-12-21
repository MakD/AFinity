@file:UnstableApi

package com.makd.afinity.ui.tv.livetv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.LocalTvTopBarActions
import com.makd.afinity.ui.components.ShowInTvTopBar
import com.makd.afinity.ui.components.TvTopBarAction
import com.makd.afinity.ui.livetv.components.LiveTvFilterDialog
import com.makd.afinity.ui.livetv.components.RecordingEventsSnackbar
import com.makd.afinity.ui.livetv.components.programDayLabel
import com.makd.afinity.ui.livetv.components.rememberCurrentTime
import com.makd.afinity.ui.livetv.guide.LiveTvGuideUiState
import com.makd.afinity.ui.livetv.guide.LiveTvGuideViewModel
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.player.PlayerLauncher
import java.time.LocalDate
import java.time.LocalDateTime

private val DetailsHeight = 132.dp

@Composable
fun TvGuideScreen(
    onBackClick: () -> Unit,
    mainUiState: MainUiState,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onChannelClick: (String) -> Unit,
    onProgramClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LiveTvGuideViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gridFocus = remember { FocusRequester() }

    LifecycleResumeEffect(viewModel) {
        viewModel.setScreenVisible(true)
        viewModel.refreshAfterTimerChanges()
        onPauseOrDispose { viewModel.setScreenVisible(false) }
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(stringResource(R.string.livetv_tab_guide)) },
                onBackClick = onBackClick,
                onSearchClick = onSearchClick,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = mainUiState.userName,
                        imageUrl = mainUiState.userProfileImageUrl,
                    ),
                backgroundOpacity = backgroundOpacity,
            )
        },
        modifier = modifier,
        preferredFocus = { if (uiState.epgChannels.isNotEmpty()) gridFocus else null },
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            TvGuideContent(
                uiState = uiState,
                viewModel = viewModel,
                gridFocus = gridFocus,
                onChannelClick = onChannelClick,
                onProgramClick = onProgramClick,
            )
        }
    }
}

@Composable
private fun BoxScope.TvGuideContent(
    uiState: LiveTvGuideUiState,
    viewModel: LiveTvGuideViewModel,
    gridFocus: FocusRequester,
    onChannelClick: (String) -> Unit,
    onProgramClick: (String) -> Unit,
) {
    val viewOptions by viewModel.viewOptions.collectAsStateWithLifecycle()
    val state = rememberTvGuideState()
    val cache = remember { GuideSlotCache() }
    val data =
        remember(uiState.epgChannels, uiState.epgPrograms, uiState.epgStartTime) {
            GuideData(uiState.epgChannels, uiState.epgPrograms, uiState.epgStartTime, cache)
        }
    val now = rememberCurrentTime()
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val activeFilters = viewOptions.activeCount(includeGuideOptions = true)

    LaunchedEffect(uiState.epgChannels) { state.syncChannels(uiState.epgChannels) }
    LaunchedEffect(uiState.scrollToTime, data) {
        val target = uiState.scrollToTime ?: return@LaunchedEffect
        state.goTo(target, data, LocalDateTime.now())
        viewModel.onScrollConsumed()
    }
    LaunchedEffect(now, data) { if (uiState.scrollToTime == null) state.followTime(data, now) }

    LocalTvTopBarActions.current?.let { topBar ->
        ShowInTvTopBar(topBar) {
            TvGuideDayAction(
                days = uiState.days,
                selectedDay = uiState.selectedDay,
                now = now,
                onSelectDay = {
                    viewModel.selectDay(it, state.cursorTime.toLocalTime())
                    gridFocus.requestFocus()
                },
            )
            TvTopBarAction(
                label = stringResource(R.string.action_now),
                iconRes = R.drawable.ic_clock,
                onClick = {
                    viewModel.jumpToNow()
                    gridFocus.requestFocus()
                },
            )
            if (uiState.loadFailed) {
                TvTopBarAction(
                    label = stringResource(R.string.action_retry),
                    iconRes = R.drawable.ic_refresh,
                    onClick = viewModel::retry,
                )
            }
            TvTopBarAction(
                label = stringResource(R.string.cd_filter_fab),
                iconRes =
                    if (activeFilters > 0) R.drawable.ic_filter_active else R.drawable.ic_filter,
                selected = activeFilters > 0,
                count = activeFilters.takeIf { it > 0 },
                onClick = { showFilters = true },
            )
        }
    }

    when {
        uiState.loadFailed && uiState.epgPrograms.isEmpty() ->
            FullScreenError(
                message = stringResource(R.string.livetv_guide_load_failed),
                actionText = stringResource(R.string.action_retry),
                onActionClick = viewModel::retry,
            )
        uiState.epgChannels.isEmpty() && uiState.isEpgLoading -> FullScreenLoading()
        uiState.epgChannels.isEmpty() ->
            FullScreenEmpty(message = stringResource(R.string.livetv_empty_generic))
        else ->
            TvGuideLoaded(
                uiState = uiState,
                viewModel = viewModel,
                state = state,
                data = data,
                now = now,
                gridFocus = gridFocus,
                onChannelClick = onChannelClick,
                onProgramClick = onProgramClick,
            )
    }

    if (showFilters) {
        LiveTvFilterDialog(
            options = viewOptions,
            showGuideOptions = true,
            onApply = viewModel::applyViewOptions,
            onDismiss = { showFilters = false },
        )
    }
}

@Composable
private fun BoxScope.TvGuideLoaded(
    uiState: LiveTvGuideUiState,
    viewModel: LiveTvGuideViewModel,
    state: TvGuideState,
    data: GuideData,
    now: LocalDateTime,
    gridFocus: FocusRequester,
    onChannelClick: (String) -> Unit,
    onProgramClick: (String) -> Unit,
) {
    val context = LocalContext.current
    val viewOptions by viewModel.viewOptions.collectAsStateWithLifecycle()
    val canManageLiveTv by viewModel.canManageLiveTv.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val keys = remember(state) { TvGuideKeys(state) }
    var opened by remember { mutableStateOf<TvOpenedSlot?>(null) }
    var gridHasFocus by remember { mutableStateOf(false) }

    val watch: (AfinityChannel) -> Unit = { channel ->
        PlayerLauncher.launchLiveChannel(
            context = context,
            channelId = channel.id,
            channelName = channel.name,
        )
    }
    SideEffect {
        keys.data = data
        keys.onOpenSlot = { channel, slot -> opened = TvOpenedSlot(channel, slot, data.start) }
        keys.onOpenChannel = { onChannelClick(it.id.toString()) }
        keys.onWatch = watch
        keys.onLeaveWindow = { time ->
            if (!uiState.isWindowLoading && time.toLocalDate() in uiState.days) {
                viewModel.selectDay(time.toLocalDate(), time.toLocalTime())
            }
        }
    }

    RecordingEventsSnackbar(viewModel.recorder.events, snackbarHostState)
    TvGuideBack(
        state = state,
        data = data,
        now = now,
        enabled = gridHasFocus,
        onReturnToToday = viewModel::jumpToNow,
    )

    Column(
        modifier =
            Modifier.fillMaxSize().padding(horizontal = 16.dp).onFocusChanged {
                gridHasFocus = it.hasFocus
            },
    ) {
        TvGuideDetails(
            state = state,
            data = data,
            now = now,
            indicators = viewOptions.indicators,
            loadDetails = viewModel::getProgramDetails,
            modifier = Modifier.fillMaxWidth().height(DetailsHeight),
        )
        Box(modifier = Modifier.fillMaxWidth().height(2.dp)) {
            if (uiState.isWindowLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        TvGuideGrid(
            state = state,
            data = data,
            now = now,
            viewOptions = viewOptions,
            keys = keys,
            focusRequester = gridFocus,
            onVisibleChannelsChanged = viewModel::onVisibleChannelsChanged,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }

    SnackbarHost(
        hostState = snackbarHostState,
        snackbar = { AFinitySnackbar(it) },
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
    )

    opened?.let { current ->
        TvProgramWindow(
            opened = current,
            program = current.latestProgram(uiState),
            now = now,
            indicators = viewOptions.indicators,
            canRecord = canManageLiveTv,
            loadDetails = viewModel::getProgramDetails,
            onWatch = {
                opened = null
                watch(current.channel)
            },
            onToggleRecording = {
                opened = null
                viewModel.recorder.toggleSingle(it)
            },
            onToggleSeries = {
                opened = null
                viewModel.recorder.toggleSeries(it)
            },
            onOpenProgram = {
                opened = null
                onProgramClick(it.id.toString())
            },
            onOpenChannel = {
                opened = null
                onChannelClick(current.channel.id.toString())
            },
            onDismiss = { opened = null },
        )
    }
}

@Composable
private fun TvGuideBack(
    state: TvGuideState,
    data: GuideData,
    now: LocalDateTime,
    enabled: Boolean,
    onReturnToToday: () -> Unit,
) {
    val isAway by remember(state, data, now) { computedStateOf { !state.isAtStart(data, now) } }
    BackHandler(enabled = enabled && isAway) {
        state.goToFirstChannelNow(data, LocalDateTime.now())
        onReturnToToday()
    }
}

@Composable
private fun TvGuideDayAction(
    days: List<LocalDate>,
    selectedDay: LocalDate,
    now: LocalDateTime,
    onSelectDay: (LocalDate) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TvTopBarAction(
            label = programDayLabel(selectedDay.atStartOfDay(), now),
            iconRes = R.drawable.ic_calendar,
            onClick = { if (days.size > 1) expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            days.forEach { day ->
                DropdownMenuItem(
                    text = { Text(programDayLabel(day.atStartOfDay(), now)) },
                    trailingIcon =
                        if (day == selectedDay) {
                            {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                )
                            }
                        } else null,
                    onClick = {
                        expanded = false
                        if (day != selectedDay) onSelectDay(day)
                    },
                )
            }
        }
    }
}
