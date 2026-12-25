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
import com.makd.afinity.data.models.calendar.CalendarWindow
import com.makd.afinity.data.models.calendar.calendarWindow
import com.makd.afinity.data.models.calendar.toRequestedIds
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.data.repository.calendar.CalendarRepository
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
    val month: YearMonth,
    val today: LocalDate,
    val firstDayOfWeek: DayOfWeek,
    val content: CalendarContent = CalendarContent(),
    val filters: CalendarFilters = CalendarFilters(),
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val days: List<CalendarDay> = emptyList(),
) {
    val window: CalendarWindow = calendarWindow(month, today, firstDayOfWeek)
    val currentMonth: YearMonth = YearMonth.from(today)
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

    private val loadedMonths = HashMap<YearMonth, CalendarEpisodes>()
    private val monthJobs = HashMap<YearMonth, Job>()
    private var moviesJob: Job? = null
    private var requestsJob: Job? = null

    private val _uiState = MutableStateFlow(initialState())

    private val liveState: StateFlow<CalendarUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val content = state.content
            val library = content.library
            val episodes =
                liveEach(library.episodes, { it.episode }) { scheduled, episode ->
                    scheduled.copy(episode = episode)
                }
            val shows = live(library.shows)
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
            .map { it.copy(days = it.content.daysIn(it.window, it.filters)) }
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
    }

    fun setScreenVisible(visible: Boolean) {
        if (visible && updateToday()) refresh.invalidate()
        refresh.setVisible(visible)
    }

    fun showMonth(month: YearMonth) {
        if (month == _uiState.value.month) return
        val loaded = loadedMonths[month]
        _uiState.update {
            it.copy(
                month = month,
                content = it.content.copy(library = loaded ?: CalendarEpisodes()),
                isLoading = loaded == null,
                loadFailed = false,
            )
        }
        if (loaded == null && monthJobs[month]?.isActive != true) loadEpisodes()
    }

    fun setFilters(filters: CalendarFilters) {
        _uiState.update { it.copy(filters = filters) }
    }

    fun retry() {
        _uiState.update { it.copy(isLoading = true, loadFailed = false) }
        refresh.invalidate()
    }

    private fun reload() {
        updateToday()
        monthJobs.values.forEach { it.cancel() }
        monthJobs.clear()
        loadedMonths.clear()
        loadEpisodes()
        loadMovies()
        loadRequests()
    }

    private fun updateToday(): Boolean {
        val today = LocalDate.now()
        if (today == _uiState.value.today) return false
        _uiState.update { it.copy(today = today) }
        return true
    }

    private fun loadEpisodes() {
        val month = _uiState.value.month
        val window = _uiState.value.window
        monthJobs[month] = viewModelScope.launch {
            try {
                calendarRepository.libraryEpisodes(window).collect { episodes ->
                    loadedMonths[month] = episodes
                    updateIfShown(month) {
                        it.copy(
                            content = it.content.copy(library = episodes),
                            isLoading = false,
                            loadFailed = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e !is NoActiveSessionException) Timber.e(e, "Failed to load the calendar")
                updateIfShown(month) {
                    it.copy(
                        isLoading = false,
                        loadFailed = it.content.library.episodes.isEmpty(),
                    )
                }
            }
        }
    }

    private fun updateIfShown(month: YearMonth, change: (CalendarUiState) -> CalendarUiState) {
        _uiState.update { if (it.month == month) change(it) else it }
    }

    private fun loadMovies() {
        moviesJob?.cancel()
        moviesJob = viewModelScope.launch {
            try {
                calendarRepository.libraryMovies().collect { movies ->
                    _uiState.update { it.copy(content = it.content.copy(movies = movies)) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e !is NoActiveSessionException) {
                    Timber.w(e, "Failed to load movies for the calendar")
                }
            }
        }
    }

    private fun loadRequests() {
        requestsJob?.cancel()
        requestsJob = viewModelScope.launch {
            val requests = calendarRepository.requests()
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

    private companion object {
        val REFRESH_INTERVAL = 30.minutes
        val CHANGE_DEBOUNCE = 2.seconds

        fun initialState(): CalendarUiState {
            val today = LocalDate.now()
            return CalendarUiState(
                month = YearMonth.from(today),
                today = today,
                firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek,
            )
        }
    }
}
