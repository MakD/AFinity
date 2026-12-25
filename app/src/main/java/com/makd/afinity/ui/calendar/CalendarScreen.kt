@file:UnstableApi

package com.makd.afinity.ui.calendar

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.calendar.CalendarEntry
import com.makd.afinity.data.models.calendar.CalendarFilters
import com.makd.afinity.data.models.calendar.CalendarKind
import com.makd.afinity.data.models.calendar.CalendarTarget
import com.makd.afinity.data.models.calendar.calendarWindow
import com.makd.afinity.data.models.calendar.compactStart
import com.makd.afinity.data.models.calendar.monthWindow
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.TvTopBarAction
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.components.rememberTvListFocus
import com.makd.afinity.ui.utils.LocalIsTelevision
import java.time.LocalDate
import java.time.YearMonth

private val ScreenPadding = 16.dp
private val LandscapeMonthWidth = 360.dp
private val TelevisionMonthWidth = 376.dp

@Composable
fun CalendarScreen(
    onBackClick: () -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onSeriesClick: (String) -> Unit,
    onPersonClick: (String) -> Unit,
    onRequestClick: (mediaType: String, tmdbId: Int, title: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSeerrConnected by viewModel.isSeerrConnected.collectAsStateWithLifecycle()
    val selectedEpisode by viewModel.episodeSelection.selected.collectAsStateWithLifecycle()
    val watchlistStatus by viewModel.episodeSelection.watchlistStatus.collectAsStateWithLifecycle()
    val episodeDownload by viewModel.episodeSelection.downloadInfo.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()

    val isTelevision = LocalIsTelevision.current
    val isWide = isLandscapeWindow()
    val filterCount = uiState.filters.activeCount
    val dayFocus = remember { CalendarDayFocus() }
    var selectedDay by rememberSaveable { mutableLongStateOf(uiState.today.toEpochDay()) }
    var showFilters by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        val day = LocalDate.ofEpochDay(selectedDay)
        if (day !in viewModel.uiState.value.window) viewModel.showMonth(YearMonth.from(day))
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.setScreenVisible(true)
        onPauseOrDispose { viewModel.setScreenVisible(false) }
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(stringResource(R.string.calendar_title)) },
                onBackClick = onBackClick,
                backgroundOpacity = backgroundOpacity,
                actions = {
                    if (isWide && !isTelevision) {
                        TvTopBarAction(
                            label = stringResource(R.string.cd_filter_fab),
                            iconRes =
                                if (filterCount > 0) R.drawable.ic_filter_active
                                else R.drawable.ic_filter,
                            onClick = { showFilters = true },
                            selected = filterCount > 0,
                            count = filterCount.takeIf { it > 0 },
                        )
                    }
                },
            )
        },
        preferredFocus = { dayFocus.requester(LocalDate.ofEpochDay(selectedDay)) },
        modifier = modifier,
    ) { paddingValues ->
        CalendarPanes(
            uiState = uiState,
            selected = LocalDate.ofEpochDay(selectedDay),
            dayFocus = dayFocus,
            isWide = isWide,
            onSelect = { selectedDay = it.toEpochDay() },
            onShowMonth = viewModel::showMonth,
            onEntryClick = { entry ->
                when (val target = entry.target) {
                    is CalendarTarget.Episode -> viewModel.episodeSelection.select(target.episode)
                    is CalendarTarget.Series -> onSeriesClick(target.seriesId.toString())
                    is CalendarTarget.Movie -> onItemClick(target.movie)
                    is CalendarTarget.Request ->
                        onRequestClick(
                            target.mediaType.toApiString(),
                            target.tmdbId,
                            target.title,
                        )
                }
            },
            onFilterClick = { showFilters = true },
            onClearFilters = { viewModel.setFilters(CalendarFilters()) },
            onRetry = viewModel::retry,
            modifier = Modifier.padding(paddingValues),
        )
    }

    if (showFilters) {
        CalendarFilterDialog(
            filters = uiState.filters,
            showsRequested = isSeerrConnected,
            onApply = viewModel::setFilters,
            onDismiss = { showFilters = false },
        )
    }

    EpisodeOverlayHandler(
        selectedEpisode = selectedEpisode,
        watchlistStatus = watchlistStatus,
        downloadInfo = episodeDownload,
        isDownloadAllowedByServer = isDownloadAllowedByServer,
        canDownloadOnNetwork = canDownloadOnNetwork,
        onClearSelection = viewModel.episodeSelection::clear,
        onToggleFavorite = viewModel.episodeSelection::toggleFavorite,
        onToggleWatchlist = viewModel.episodeSelection::toggleWatchlist,
        onToggleWatched = viewModel.episodeSelection::toggleWatched,
        onNavigateToSeries = onSeriesClick,
        onNavigateToPerson = onPersonClick,
    )
}

@Composable
private fun CalendarPanes(
    uiState: CalendarUiState,
    selected: LocalDate,
    dayFocus: CalendarDayFocus,
    isWide: Boolean,
    onSelect: (LocalDate) -> Unit,
    onShowMonth: (YearMonth) -> Unit,
    onEntryClick: (CalendarEntry) -> Unit,
    onFilterClick: () -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTelevision = LocalIsTelevision.current
    val playerClearance = playerClearance()
    val listState = rememberLazyListState()
    val listFocus = rememberTvListFocus()
    val toolbarScroll = rememberFilterSortToolbarScrollBehavior()
    val rows = remember(uiState.days) { uiState.days.toRows() }
    val dots: Map<LocalDate, List<CalendarKind>> =
        remember(uiState.days) {
            uiState.days.associate { day -> day.date to day.entries.map { it.kind } }
        }

    var isWholeMonth by rememberSaveable { mutableStateOf(false) }
    var compactDay by rememberSaveable { mutableLongStateOf(selected.toEpochDay()) }
    var followsSelection by rememberSaveable { mutableStateOf(true) }

    fun select(date: LocalDate) {
        followsSelection = true
        onSelect(date)
    }

    fun foldMonth() {
        compactDay = compactStart(selected, uiState.window, uiState.firstDayOfWeek).toEpochDay()
        isWholeMonth = false
    }

    fun showMonth(month: YearMonth) {
        val day = if (month == uiState.currentMonth) uiState.today else month.atDay(1)
        val window = calendarWindow(month, uiState.today, uiState.firstDayOfWeek)
        compactDay = compactStart(day, window, uiState.firstDayOfWeek).toEpochDay()
        select(day)
        onShowMonth(month)
    }

    fun focusEntries(date: LocalDate) {
        val row = rows.firstOrNull { it.entry.date >= date } ?: rows.lastOrNull() ?: return
        listFocus?.rowRequesters?.get(row.entry.key)?.requestFocus()
    }

    FollowSelection(
        rows = rows,
        selected = selected,
        listState = listState,
        isFollowing = followsSelection,
        animates = !isTelevision,
    )

    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isDragged) {
        if (isDragged) {
            followsSelection = false
            if (isWholeMonth) foldMonth()
        }
    }

    val month: @Composable (Modifier) -> Unit = { monthModifier ->
        CalendarMonth(
            month = uiState.month,
            weeks =
                if (isWide) monthWindow(uiState.month, uiState.firstDayOfWeek).weeks
                else uiState.window.weeks,
            today = uiState.today,
            selected = selected,
            dots = dots,
            cellSize = if (isTelevision) CalendarCellSize.Television else CalendarCellSize.Touch,
            dayFocus = dayFocus,
            actions =
                CalendarMonthActions(
                    onPreviousMonth = { showMonth(uiState.month.minusMonths(1)) },
                    onNextMonth = { showMonth(uiState.month.plusMonths(1)) },
                    onDayClick = { date ->
                        select(date)
                        if (isTelevision) focusEntries(date)
                    },
                    onDayFocused = ::select,
                    onLeaveToEntries = { if (isTelevision) focusEntries(selected) },
                    onToggleMonth =
                        if (isWide) null
                        else {
                            { if (isWholeMonth) foldMonth() else isWholeMonth = true }
                        },
                ),
            compactStart =
                if (isWide) null
                else
                    compactStart(
                        LocalDate.ofEpochDay(compactDay),
                        uiState.window,
                        uiState.firstDayOfWeek,
                    ),
            isWholeMonth = isWide || isWholeMonth,
            modifier = monthModifier,
        )
    }

    val timeline: @Composable (Modifier) -> Unit = { timelineModifier ->
        Box(modifier = timelineModifier.nestedScroll(toolbarScroll)) {
            when {
                uiState.isLoading -> FullScreenLoading()
                uiState.loadFailed ->
                    FullScreenError(
                        message = stringResource(R.string.error_load_content_generic),
                        actionText = stringResource(R.string.action_retry),
                        onActionClick = onRetry,
                    )
                rows.isNotEmpty() ->
                    CalendarTimeline(
                        rows = rows,
                        today = uiState.today,
                        listState = listState,
                        listFocus = listFocus,
                        contentPadding =
                            PaddingValues(
                                start = ScreenPadding,
                                top = 8.dp,
                                end = ScreenPadding,
                                bottom =
                                    playerClearance +
                                        if (isWide) ScreenPadding else FAB_CONTENT_BOTTOM_PADDING,
                            ),
                        onEntryClick = onEntryClick,
                        modifier =
                            Modifier.onFocusChanged {
                                if (isTelevision && it.hasFocus) followsSelection = false
                            },
                    )
                uiState.filters.activeCount > 0 ->
                    FullScreenEmpty(
                        title = stringResource(R.string.library_empty_title),
                        message = stringResource(R.string.filter_empty_filtered),
                        actionText = stringResource(R.string.action_clear_filter),
                        onActionClick = onClearFilters,
                    )
                else -> FullScreenEmpty(message = stringResource(R.string.calendar_empty))
            }
            if (isTelevision || !isWide) {
                FilterSortToolbar(
                    onFilterClick = onFilterClick,
                    filterActive = uiState.filters.activeCount > 0,
                    filterCount = uiState.filters.activeCount,
                    scrollBehavior = toolbarScroll,
                    modifier =
                        Modifier.align(Alignment.BottomCenter)
                            .padding(bottom = ScreenPadding + playerClearance),
                )
            }
        }
    }

    if (isWide) {
        Row(modifier = modifier.fillMaxSize()) {
            month(
                Modifier.width(if (isTelevision) TelevisionMonthWidth else LandscapeMonthWidth)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = ScreenPadding,
                        end = ScreenPadding,
                        bottom = ScreenPadding + playerClearance,
                    ),
            )
            timeline(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            month(Modifier.fillMaxWidth().padding(horizontal = ScreenPadding))
            timeline(Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun FollowSelection(
    rows: List<CalendarRow>,
    selected: LocalDate,
    listState: LazyListState,
    isFollowing: Boolean,
    animates: Boolean,
) {
    val shownRows = remember { mutableStateOf<List<CalendarRow>?>(null) }
    LaunchedEffect(rows, selected, isFollowing) {
        val isSameList = shownRows.value === rows
        shownRows.value = rows
        if (!isFollowing || rows.isEmpty()) return@LaunchedEffect
        val index =
            rows.indexOfFirst { it.entry.date >= selected }.takeIf { it >= 0 } ?: rows.lastIndex
        if (animates && isSameList) listState.animateScrollToItem(index)
        else listState.scrollToItem(index)
    }
}
