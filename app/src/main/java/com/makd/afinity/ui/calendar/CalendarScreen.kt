@file:UnstableApi

package com.makd.afinity.ui.calendar

import androidx.compose.animation.core.animate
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.calendar.CalendarDay
import com.makd.afinity.data.models.calendar.CalendarEntry
import com.makd.afinity.data.models.calendar.CalendarFilters
import com.makd.afinity.data.models.calendar.CalendarKind
import com.makd.afinity.data.models.calendar.CalendarTarget
import com.makd.afinity.data.models.calendar.MonthRange
import com.makd.afinity.data.models.calendar.calendarWindow
import com.makd.afinity.data.models.calendar.compactStart
import com.makd.afinity.data.models.calendar.compactWindow
import com.makd.afinity.data.models.calendar.monthWindow
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.JumpFab
import com.makd.afinity.ui.components.TvTopBarAction
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.components.rememberTvListFocus
import com.makd.afinity.ui.utils.LocalIsTelevision
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private val ScreenPadding = 16.dp
private val LandscapeMonthWidth = 360.dp
private val TelevisionMonthWidth = 376.dp
private val TopDayHiddenHeight = 48.dp

@Composable
fun CalendarScreen(
    onBackClick: () -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onSeriesClick: (String) -> Unit,
    onPersonClick: (AfinityPerson) -> Unit,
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
        viewModel.showMonth(YearMonth.from(LocalDate.ofEpochDay(selectedDay)))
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
            onMonthsVisible = viewModel::onMonthsVisible,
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
    onMonthsVisible: (MonthRange) -> Unit,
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
    val scope = rememberCoroutineScope()
    val firstDayOfWeek = uiState.firstDayOfWeek
    val rows =
        remember(uiState.days, uiState.months) {
            uiState.months?.let { uiState.days.toRows(it) }.orEmpty()
        }
    val markedDay = remember(uiState.days, selected) { uiState.days.nearestDay(selected)?.date }
    val dots: Map<LocalDate, List<CalendarKind>> =
        remember(uiState.days) {
            uiState.days.associate { day -> day.date to day.entries.map { it.kind } }
        }

    var isWholeMonth by rememberSaveable { mutableStateOf(false) }
    var monthDay by rememberSaveable { mutableLongStateOf(selected.toEpochDay()) }
    var compactDay by rememberSaveable { mutableLongStateOf(selected.toEpochDay()) }
    var followsSelection by rememberSaveable { mutableStateOf(true) }
    var jumps by remember { mutableIntStateOf(0) }
    var focusesToday by remember { mutableStateOf(false) }

    val shownMonth = YearMonth.from(LocalDate.ofEpochDay(monthDay))
    val window = calendarWindow(shownMonth, uiState.today, firstDayOfWeek)

    fun highlight(date: LocalDate, keepsMonth: Boolean = false) {
        if (!keepsMonth || date !in monthWindow(shownMonth, firstDayOfWeek)) {
            monthDay = date.toEpochDay()
        }
        val shownWeeks =
            compactWindow(
                LocalDate.ofEpochDay(compactDay),
                calendarWindow(YearMonth.from(date), uiState.today, firstDayOfWeek),
                firstDayOfWeek,
            )
        if (date !in shownWeeks) compactDay = date.toEpochDay()
        onSelect(date)
    }

    fun select(date: LocalDate) {
        followsSelection = true
        jumps++
        highlight(date, keepsMonth = isTelevision)
        onShowMonth(YearMonth.from(date))
    }

    fun foldMonth() {
        compactDay = selected.toEpochDay()
        isWholeMonth = false
    }

    fun showMonth(month: YearMonth) {
        followsSelection = true
        jumps++
        highlight(if (month == YearMonth.from(uiState.today)) uiState.today else month.atDay(1))
        onShowMonth(month)
    }

    fun showToday() {
        showMonth(YearMonth.from(uiState.today))
        if (isTelevision) {
            focusesToday = true
        } else {
            scope.launch {
                animate(toolbarScroll.state.offset, 0f) { offset, _ ->
                    toolbarScroll.state.offset = offset
                }
            }
        }
    }

    LaunchedEffect(focusesToday) {
        if (focusesToday) {
            dayFocus.requester(uiState.today).requestFocus()
            focusesToday = false
        }
    }

    fun focusEntries(date: LocalDate) {
        val key = uiState.days.nearestDay(date)?.entries?.firstOrNull()?.key ?: return
        listFocus?.rowRequesters?.get(key)?.requestFocus()
    }

    FollowSelection(
        rows = rows,
        selected = selected,
        listState = listState,
        isFollowing = followsSelection,
        jumps = jumps,
        animates = !isTelevision,
    )
    ReportScrolling(
        rows = rows,
        listState = listState,
        onMonthsVisible = onMonthsVisible,
        onTopDay = { if (!followsSelection && !isTelevision) highlight(it) },
    )

    val isShownMonthLoaded = uiState.months?.contains(YearMonth.from(selected)) == true
    val sideInList by
        remember(listState, rows, uiState.days, uiState.today) {
            val day = uiState.days.nearestDay(uiState.today)?.date
            val rowsByKey = rows.associateBy { it.key }
            derivedStateOf { day?.let { listState.sideOf(it, rowsByKey) } }
        }
    val todaySide =
        when {
            isShownMonthLoaded -> sideInList
            selected > uiState.today -> TodaySide.ABOVE
            selected < uiState.today -> TodaySide.BELOW
            else -> null
        }
    var shownSide by remember { mutableStateOf(TodaySide.ABOVE) }
    LaunchedEffect(todaySide) { todaySide?.let { shownSide = it } }

    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isDragged) {
        if (isDragged) {
            followsSelection = false
            if (isWholeMonth) foldMonth()
        }
    }

    val month: @Composable (Modifier) -> Unit = { monthModifier ->
        CalendarMonth(
            month = shownMonth,
            weeks = if (isWide) monthWindow(shownMonth, firstDayOfWeek).weeks else window.weeks,
            today = uiState.today,
            selected = selected,
            dots = dots,
            cellSize = if (isTelevision) CalendarCellSize.Television else CalendarCellSize.Touch,
            dayFocus = dayFocus,
            actions =
                CalendarMonthActions(
                    onPreviousMonth = { showMonth(shownMonth.minusMonths(1)) },
                    onNextMonth = { showMonth(shownMonth.plusMonths(1)) },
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
                    onToday = if (isTelevision && todaySide != null) ::showToday else null,
                ),
            compactStart =
                if (isWide) null
                else compactStart(LocalDate.ofEpochDay(compactDay), window, firstDayOfWeek),
            isWholeMonth = isWide || isWholeMonth,
            modifier = monthModifier,
        )
    }

    val timeline: @Composable (Modifier) -> Unit = { timelineModifier ->
        Box(modifier = timelineModifier.nestedScroll(toolbarScroll)) {
            Box(modifier = Modifier.fillMaxSize().loadingFade()) {
                when {
                    !isShownMonthLoaded ->
                        if (uiState.loadFailed) {
                            FullScreenError(
                                message = stringResource(R.string.error_load_content_generic),
                                actionText = stringResource(R.string.action_retry),
                                onActionClick = onRetry,
                            )
                        } else {
                            FullScreenLoading()
                        }
                    uiState.days.isNotEmpty() ->
                        CalendarTimeline(
                            rows = rows,
                            today = uiState.today,
                            markedDay = markedDay,
                            isLoadingLater = uiState.isLoadingLater,
                            loadFailed = uiState.loadFailed,
                            listState = listState,
                            listFocus = listFocus,
                            contentPadding =
                                PaddingValues(
                                    start = ScreenPadding,
                                    top = TimelineTopFade,
                                    end = ScreenPadding,
                                    bottom =
                                        playerClearance +
                                            if (isTelevision) ScreenPadding
                                            else FAB_CONTENT_BOTTOM_PADDING,
                                ),
                            actions =
                                CalendarTimelineActions(
                                    onEntryClick = onEntryClick,
                                    onEntryFocused = { if (isTelevision) highlight(it.date) },
                                    onRetry = onRetry,
                                ),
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
            if (!isTelevision) {
                JumpFab(
                    visible = todaySide != null,
                    label = stringResource(R.string.cd_back_to_today),
                    onClick = ::showToday,
                    pointsDown = shownSide == TodaySide.BELOW,
                    modifier =
                        Modifier.align(Alignment.BottomEnd)
                            .padding(end = ScreenPadding, bottom = ScreenPadding + playerClearance),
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
    jumps: Int,
    animates: Boolean,
) {
    fun selectedIndex() =
        rows.indexOfFirst { it.date >= selected }.takeIf { it >= 0 } ?: rows.lastIndex

    val placedRows = remember { mutableStateOf<List<CalendarRow>?>(null) }
    SideEffect {
        if (placedRows.value !== rows) {
            placedRows.value = rows
            if (isFollowing && rows.isNotEmpty()) listState.requestScrollToItem(selectedIndex())
        }
    }
    LaunchedEffect(rows, selected, isFollowing, jumps) {
        if (!isFollowing || rows.isEmpty()) return@LaunchedEffect
        if (animates) listState.animateScrollToItem(selectedIndex())
        else listState.scrollToItem(selectedIndex())
    }
}

@Composable
private fun ReportScrolling(
    rows: List<CalendarRow>,
    listState: LazyListState,
    onMonthsVisible: (MonthRange) -> Unit,
    onTopDay: (LocalDate) -> Unit,
) {
    val rowsByKey by rememberUpdatedState(remember(rows) { rows.associateBy { it.key } })
    val currentOnMonthsVisible by rememberUpdatedState(onMonthsVisible)
    val currentOnTopDay by rememberUpdatedState(onTopDay)
    val hiddenHeight = with(LocalDensity.current) { TopDayHiddenHeight.roundToPx() }

    LaunchedEffect(listState) {
        snapshotFlow {
            val months =
                listState.layoutInfo.visibleItemsInfo.mapNotNull { item ->
                    rowsByKey[item.key]?.let { YearMonth.from(it.date) }
                }
            if (months.isEmpty()) null else MonthRange(months.first(), months.last())
        }
            .filterNotNull()
            .collect { currentOnMonthsVisible(it) }
    }
    LaunchedEffect(listState, hiddenHeight) {
        snapshotFlow { listState.topDay(rowsByKey, hiddenHeight) }
            .filterNotNull()
            .collect { currentOnTopDay(it) }
    }
}

private fun LazyListState.topDay(rows: Map<String, CalendarRow>, hiddenHeight: Int): LocalDate? {
    val row =
        layoutInfo.visibleItemsInfo.firstNotNullOfOrNull { item ->
            rows[item.key]?.takeIf {
                it !is CalendarRow.Heading && item.offset + item.size > hiddenHeight
            }
        }
    return if (row is CalendarRow.Empty) row.month.atDay(1) else row?.date
}

private enum class TodaySide {
    ABOVE,
    BELOW,
}

private fun LazyListState.sideOf(day: LocalDate, rows: Map<String, CalendarRow>): TodaySide? {
    val visible = layoutInfo.visibleItemsInfo.mapNotNull { rows[it.key] }
    return when {
        visible.isEmpty() || visible.any { it is CalendarRow.Entry && it.date == day } -> null
        visible.first().date > day -> TodaySide.ABOVE
        else -> TodaySide.BELOW
    }
}

private fun List<CalendarDay>.nearestDay(date: LocalDate): CalendarDay? =
    firstOrNull { it.date >= date } ?: lastOrNull()
