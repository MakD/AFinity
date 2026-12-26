package com.makd.afinity.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.manager.DownloadPermissions
import com.makd.afinity.data.manager.MediaRefreshBus
import com.makd.afinity.data.manager.RefreshTrigger
import com.makd.afinity.data.models.calendar.CalendarContent
import com.makd.afinity.data.models.calendar.CalendarDay
import com.makd.afinity.data.models.calendar.CalendarEpisodes
import com.makd.afinity.data.models.calendar.CalendarFilters
import com.makd.afinity.data.models.calendar.MonthRange
import com.makd.afinity.data.models.calendar.toRequestedIds
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.data.repository.calendar.CalendarRepository
import com.makd.afinity.data.repository.calendar.CalendarSnapshot
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.ui.components.EpisodeSelection
import com.makd.afinity.ui.item.delegates.ItemUserDataDelegate
import com.makd.afinity.ui.livetv.VisibleRefresh
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

data class CalendarUiState(
    val today: LocalDate,
    val firstDayOfWeek: DayOfWeek,
    val wantedMonths: MonthRange,
    val months: MonthRange? = null,
    val content: CalendarContent = CalendarContent(),
    val filters: CalendarFilters = CalendarFilters(),
    val loadFailed: Boolean = false,
    val days: List<CalendarDay> = emptyList(),
) {
    val isLoadingLater: Boolean
        get() = months != null && wantedMonths.last > months.last

    fun withDays(): CalendarUiState =
        copy(days = months?.let { content.daysIn(it.window, filters) }.orEmpty())
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel
@Inject
constructor(
    private val calendarRepository: CalendarRepository,
    private val itemStore: ItemStore,
    mediaRefreshBus: MediaRefreshBus,
    jellyseerrRepository: JellyseerrRepository,
    mediaRepository: MediaRepository,
    userDataRepository: UserDataRepository,
    downloadRepository: DownloadRepository,
    itemUserDataDelegate: ItemUserDataDelegate,
    downloadPermissions: DownloadPermissions,
) : ViewModel() {

    private val owner = calendarRepository.currentOwner()
    private var restoreJob: Job? = null
    private var reloadJob: Job? = null
    private var monthsJob: Job? = null
    private var moviesJob: Job? = null
    private var requestsJob: Job? = null
    private var firstMovies = CompletableDeferred(Unit)

    private val _uiState = MutableStateFlow(initialState())

    private val liveState: StateFlow<CalendarUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val content = state.content
            val library = content.library
            val episodes = live(library.episodes)
            val shows =
                liveEach(library.shows, { it.show }) { scheduled, show ->
                    scheduled.copy(show = show)
                }
            val movies =
                liveEach(content.movies, { it.movie }) { scheduled, movie ->
                    scheduled.copy(movie = movie)
                }
            if (
                episodes === library.episodes &&
                    shows === library.shows &&
                    movies === content.movies
            ) {
                state
            } else {
                state.copy(
                    content =
                        content.copy(library = CalendarEpisodes(episodes, shows), movies = movies),
                )
            }
        }

    val uiState: StateFlow<CalendarUiState> =
        liveState
            .map { it.withDays() }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), _uiState.value)

    val isSeerrConnected: StateFlow<Boolean> = jellyseerrRepository.isAuthenticated
    val isDownloadAllowedByServer: StateFlow<Boolean> = downloadPermissions.isAllowedByServer
    val canDownloadOnNetwork: StateFlow<Boolean> = downloadPermissions.isAllowedOnNetwork

    val episodeSelection =
        EpisodeSelection(
            scope = viewModelScope,
            mediaRepository = mediaRepository,
            userDataRepository = userDataRepository,
            itemUserDataDelegate = itemUserDataDelegate,
            downloadRepository = downloadRepository,
        )

    private val refresh = VisibleRefresh(viewModelScope, REFRESH_INTERVAL) { reload() }

    init {
        restoreJob = viewModelScope.launch { restore() }
        viewModelScope.launch {
            merge(
                    mediaRefreshBus.events
                        .filter {
                            it == RefreshTrigger.LIBRARY_CHANGED ||
                                it == RefreshTrigger.CONTENT_RESYNC
                        }
                        .map {},
                    jellyseerrRepository.isAuthenticated.drop(1).map {},
                )
                .debounce(CHANGE_DEBOUNCE)
                .collect { refresh.invalidate() }
        }
        viewModelScope.launch {
            jellyseerrRepository.isAuthenticated
                .flatMapLatest { jellyseerrRepository.observeRequests() }
                .map { requests ->
                    requests.mapTo(HashSet()) { Triple(it.id, it.status, it.media.status) }
                }
                .debounce(CHANGE_DEBOUNCE)
                .distinctUntilChanged()
                .drop(1)
                .collect { refresh.invalidate() }
        }
        if (owner != null) {
            viewModelScope.launch {
                _uiState.collect { state ->
                    state.months?.let {
                        calendarRepository.saveCalendar(CalendarSnapshot(owner, it, state.content))
                    }
                }
            }
        }
    }

    fun setScreenVisible(visible: Boolean) {
        if (visible && updateToday()) refresh.invalidate()
        refresh.setVisible(visible)
    }

    fun showMonth(month: YearMonth) {
        want(_uiState.value.wantedMonths.including(MonthRange.around(month)))
    }

    fun onMonthsVisible(visible: MonthRange) {
        val currentMonth = YearMonth.from(_uiState.value.today)
        val scrollable =
            MonthRange(
                currentMonth.minusMonths(SCROLLABLE_MONTHS),
                currentMonth.plusMonths(SCROLLABLE_MONTHS),
            )
        want(
            listOf(visible.first.minusMonths(1), visible.last.plusMonths(1))
                .filter { it in scrollable }
                .fold(_uiState.value.wantedMonths) { months, month -> months.including(month) },
        )
    }

    fun setFilters(filters: CalendarFilters) {
        _uiState.update { it.copy(filters = filters) }
    }

    fun retry() {
        if (_uiState.value.months == null) refresh.invalidate() else loadMonths(refreshes = false)
    }

    private fun want(months: MonthRange) {
        _uiState.update { it.copy(wantedMonths = months) }
        val state = _uiState.value
        val hasStarted = state.months != null || state.loadFailed
        val isComplete = state.months?.let { months.missingFrom(it) == null } == true
        if (hasStarted && !isComplete && monthsJob?.isActive != true) {
            loadMonths(refreshes = false)
        }
    }

    private fun reload() {
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            restoreJob?.join()
            updateToday()
            loadMovies()
            loadMonths(refreshes = true)
            loadRequests()
        }
    }

    private fun updateToday(): Boolean {
        val today = LocalDate.now()
        if (today == _uiState.value.today) return false
        _uiState.update {
            it.copy(
                today = today,
                wantedMonths = it.wantedMonths.including(MonthRange.around(YearMonth.from(today))),
            )
        }
        return true
    }

    private fun loadMonths(refreshes: Boolean) {
        monthsJob?.cancel()
        monthsJob = viewModelScope.launch {
            _uiState.update { it.copy(loadFailed = false) }
            try {
                if (refreshes && _uiState.value.months != null) {
                    val months = _uiState.value.wantedMonths
                    val refreshed = calendarRepository.libraryEpisodes(months)
                    showEpisodes(months) { refreshed }
                }
                while (true) {
                    val state = _uiState.value
                    val loaded = state.months
                    if (loaded == null) {
                        val months = state.wantedMonths
                        val episodes = calendarRepository.libraryEpisodes(months)
                        firstMovies.await()
                        showEpisodes(months) { episodes }
                    } else {
                        val months = state.wantedMonths.missingFrom(loaded) ?: break
                        val episodes = calendarRepository.libraryEpisodes(months)
                        showEpisodes(loaded.including(months)) { it + episodes }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e !is NoActiveSessionException) Timber.e(e, "Failed to load the calendar")
                _uiState.update { it.copy(loadFailed = true) }
            }
        }
    }

    private fun showEpisodes(
        months: MonthRange,
        change: (CalendarEpisodes) -> CalendarEpisodes,
    ) {
        _uiState.update {
            it.copy(
                months = months,
                content = it.content.copy(library = change(it.content.library)),
            )
        }
        viewModelScope.launch {
            val zones = calendarRepository.lookUpZones(_uiState.value.content.library.shows)
            _uiState.update {
                it.copy(content = it.content.copy(library = it.content.library.withZones(zones)))
            }
        }
    }

    private fun loadMovies() {
        moviesJob?.cancel()
        val answered = CompletableDeferred<Unit>()
        firstMovies = answered
        moviesJob = viewModelScope.launch {
            try {
                calendarRepository.libraryMovies().collect { movies ->
                    _uiState.update { it.copy(content = it.content.copy(movies = movies)) }
                    answered.complete(Unit)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e !is NoActiveSessionException) {
                    Timber.w(e, "Failed to load movies for the calendar")
                }
            } finally {
                answered.complete(Unit)
            }
        }
    }

    private fun loadRequests() {
        requestsJob?.cancel()
        requestsJob = viewModelScope.launch {
            val requests = calendarRepository.requests() ?: return@launch
            _uiState.update {
                it.copy(content = it.content.copy(requested = requests.toRequestedIds()))
            }
            launch {
                val episodes = calendarRepository.requestedEpisodes(requests)
                _uiState.update {
                    it.copy(content = it.content.copy(requestedEpisodes = episodes))
                }
            }
            launch {
                val movies = calendarRepository.requestedMovies(requests)
                _uiState.update { it.copy(content = it.content.copy(requestedMovies = movies)) }
            }
        }
    }

    private fun initialState(): CalendarUiState {
        val today = LocalDate.now()
        val currentMonth = YearMonth.from(today)
        val state =
            CalendarUiState(
                today = today,
                firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek,
                wantedMonths = MonthRange.around(currentMonth),
            )
        val saved =
            calendarRepository.savedCalendar(owner)?.takeIf { currentMonth in it.months }
                ?: return state
        keepItems(saved.content)
        return state.copy(months = saved.months, content = saved.content).withDays()
    }

    private suspend fun restore() {
        if (owner == null || _uiState.value.months != null) return
        val saved = calendarRepository.restoreCalendar(owner) ?: return
        if (YearMonth.from(_uiState.value.today) !in saved.months) return
        keepItems(saved.content)
        _uiState.update { it.copy(months = saved.months, content = saved.content) }
    }

    private fun keepItems(content: CalendarContent) {
        itemStore.putCached(
            content.library.episodes +
                content.library.shows.map { it.show } +
                content.movies.map { it.movie },
        )
    }

    private companion object {
        val REFRESH_INTERVAL = 30.minutes
        val CHANGE_DEBOUNCE = 2.seconds
        const val SCROLLABLE_MONTHS = 12L
    }
}
