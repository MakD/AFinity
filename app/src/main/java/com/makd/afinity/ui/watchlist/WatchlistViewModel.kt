package com.makd.afinity.ui.watchlist

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.DownloadPermissions
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.jellyseerr.withArtwork
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.ItemFilterCriteria
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.ui.components.EpisodeSelection
import com.makd.afinity.ui.favorites.chips.MediaTypeChip
import com.makd.afinity.ui.favorites.chips.MediaTypeChipsState
import com.makd.afinity.ui.favorites.chips.MediaTypeChipsView
import com.makd.afinity.ui.favorites.chips.MediaTypeFactsState
import com.makd.afinity.ui.item.delegates.ItemUserDataDelegate
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

@OptIn(FlowPreview::class)
@HiltViewModel
class WatchlistViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val userDataRepository: UserDataRepository,
    private val downloadRepository: DownloadRepository,
    private val appDataRepository: AppDataRepository,
    private val mediaRepository: MediaRepository,
    private val itemUserDataDelegate: ItemUserDataDelegate,
    private val downloadPermissions: DownloadPermissions,
    private val itemStore: ItemStore,
    private val jellyseerrRepository: JellyseerrRepository,
    preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WatchlistUiState())
    private var lastWatchlistLoadedAt = System.currentTimeMillis()

    private val _seerrItems = MutableStateFlow<List<SearchResultItem>>(emptyList())
    val seerrItems: StateFlow<List<SearchResultItem>> =
        combine(_seerrItems, jellyseerrRepository.watchlistArtwork) { items, artwork ->
                items.map { it.withArtwork(artwork) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _isSeerrLoading = MutableStateFlow(false)
    val isSeerrLoading: StateFlow<Boolean> = _isSeerrLoading.asStateFlow()
    private var seerrJob: Job? = null
    private var seerrPagesLoaded = 0
    private var seerrTotalPages = 1

    val chips =
        MediaTypeChipsState(
            scope = viewModelScope,
            preferencesRepository = preferencesRepository,
            key = MediaTypeChipsState.WATCHLIST_KEY,
        )

    val chipFacts =
        MediaTypeFactsState(
            scope = viewModelScope,
            mediaRepository = mediaRepository,
            membership = ItemFilterCriteria(isLiked = true),
        )

    fun onSeerrItemVisible(item: SearchResultItem) {
        jellyseerrRepository.loadWatchlistArtwork(item)
    }

    val isDownloadAllowedByServer: StateFlow<Boolean> = downloadPermissions.isAllowedByServer

    val canDownloadOnNetwork: StateFlow<Boolean> = downloadPermissions.isAllowedOnNetwork

    val uiState: StateFlow<WatchlistUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val boxSets = live(state.boxSets)
            val movies = live(state.movies)
            val shows = live(state.shows)
            val seasons = live(state.seasons)
            val episodes = live(state.episodes)
            if (
                boxSets === state.boxSets &&
                    movies === state.movies &&
                    shows === state.shows &&
                    seasons === state.seasons &&
                    episodes === state.episodes
            ) {
                state
            } else {
                state.copy(
                    boxSets = boxSets,
                    movies = movies,
                    shows = shows,
                    seasons = seasons,
                    episodes = episodes,
                )
            }
        }

    private val showsSeerrChip =
        combine(seerrItems, _isSeerrLoading, chips.saved) { items, loading, saved ->
                items.isNotEmpty() || (loading && saved?.selected == MediaTypeChip.NOT_IN_LIBRARY)
            }
            .distinctUntilChanged()

    internal val chipsView: StateFlow<MediaTypeChipsView<List<AfinityItem>>?> =
        combine(uiState, chips.saved, chipFacts.entries, showsSeerrChip) {
                state,
                saved,
                entries,
                showsSeerr ->
                { saved?.let { state.chipsView(it, entries, showsSeerr) } }
            }
            .conflate()
            .map { build -> build() }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val episodeSelection =
        EpisodeSelection(
            scope = viewModelScope,
            mediaRepository = mediaRepository,
            userDataRepository = userDataRepository,
            itemUserDataDelegate = itemUserDataDelegate,
            downloadRepository = downloadRepository,
        )

    val selectedEpisode: StateFlow<AfinityEpisode?> = episodeSelection.selected

    val selectedEpisodeWatchlistStatus: StateFlow<Boolean> = episodeSelection.watchlistStatus

    val selectedEpisodeDownloadInfo: StateFlow<DownloadInfo?> = episodeSelection.downloadInfo

    init {
        viewModelScope.launch {
            combine(
                    appDataRepository.watchlistData,
                    appDataRepository.watchlistLoaded,
                    appDataRepository.watchlistLoadFailed,
                ) { data, loaded, failed ->
                    Triple(data, loaded, failed)
                }
                .collect { (data, loaded, failed) ->
                    _uiState.value =
                        WatchlistUiState(
                            boxSets = data.boxSets,
                            movies = data.movies,
                            shows = data.shows,
                            seasons = data.seasons,
                            episodes = data.episodes,
                            isLoading = !loaded && !failed,
                            error =
                                if (failed && !loaded) {
                                    context.getString(R.string.error_content_unavailable_server)
                                } else {
                                    null
                                },
                        )
                    if (loaded) lastWatchlistLoadedAt = System.currentTimeMillis()
                }
        }

        viewModelScope.launch {
            appDataRepository.lastResyncAt.collect { at ->
                if (at <= lastWatchlistLoadedAt) return@collect
                lastWatchlistLoadedAt = System.currentTimeMillis()
                appDataRepository.reloadWatchlist()
            }
        }

        viewModelScope.launch {
            combine(jellyseerrRepository.currentSessionId, jellyseerrRepository.isAuthenticated) {
                    sessionId,
                    isAuth ->
                    sessionId != null && isAuth
                }
                .distinctUntilChanged()
                .collect { active ->
                    if (active) {
                        loadSeerrWatchlist()
                    } else {
                        seerrJob?.cancel()
                        seerrPagesLoaded = 0
                        seerrTotalPages = 1
                        _seerrItems.value = emptyList()
                        _isSeerrLoading.value = false
                    }
                }
        }

        viewModelScope.launch {
            jellyseerrRepository.watchlistEvents.collect {
                if (jellyseerrRepository.isAuthenticated.value) loadSeerrWatchlist()
            }
        }

        viewModelScope.launch {
            jellyseerrRepository.requestEvents.collect { event ->
                val request = event.request
                val updatedMediaInfo = request.media.copy(requests = listOfNotNull(request))
                _seerrItems.update { items ->
                    items.map { item ->
                        if (
                            item.id == request.media.tmdbId &&
                                item.mediaType == request.media.mediaType
                        ) {
                            item.copy(mediaInfo = updatedMediaInfo)
                        } else {
                            item
                        }
                    }
                }
            }
        }
    }

    private fun loadSeerrWatchlist() {
        seerrJob?.cancel()
        _isSeerrLoading.value = true
        seerrJob = viewModelScope.launch {
            val pages = (1..seerrPagesLoaded.coerceAtLeast(1)).map { fetchSeerrPage(it) }
            ensureActive()
            if (null !in pages) {
                _seerrItems.value = pages.filterNotNull().flatten().distinctTitles()
            }
            _isSeerrLoading.value = false
        }
    }

    fun loadMoreSeerrItems() {
        if (seerrJob?.isActive == true) return
        if (seerrPagesLoaded >= seerrTotalPages) return
        seerrJob = viewModelScope.launch {
            val knownCount = _seerrItems.value.size
            while (_seerrItems.value.size == knownCount && seerrPagesLoaded < seerrTotalPages) {
                val items = fetchSeerrPage(seerrPagesLoaded + 1) ?: return@launch
                ensureActive()
                _seerrItems.update { (it + items).distinctTitles() }
            }
        }
    }

    private suspend fun fetchSeerrPage(page: Int): List<SearchResultItem>? {
        val result = jellyseerrRepository.getWatchlist(page).getOrNull() ?: return null
        seerrPagesLoaded = maxOf(seerrPagesLoaded, page)
        seerrTotalPages = result.totalPages
        return result.results.filter { it.mediaInfo?.getJellyfinItemId() == null }
    }

    private fun List<SearchResultItem>.distinctTitles(): List<SearchResultItem> = distinctBy {
        it.mediaType to it.id
    }

    fun onScreenResumed() {
        if (appDataRepository.lastUserDataChangedAt.value > lastWatchlistLoadedAt) {
            viewModelScope.launch {
                appDataRepository.reloadWatchlist()
                lastWatchlistLoadedAt = System.currentTimeMillis()
            }
        }
    }

    fun loadWatchlist() {
        if (appDataRepository.watchlistLoaded.value) return
        viewModelScope.launch { appDataRepository.reloadWatchlist() }
    }

    fun retry() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            appDataRepository.reloadWatchlist()
        }
        if (jellyseerrRepository.isAuthenticated.value) loadSeerrWatchlist()
    }

    fun onItemClick(item: AfinityItem) {
        Timber.d("Watchlist item clicked: ${item.name} (${item.id})")
    }

    fun selectEpisode(episode: AfinityEpisode) = episodeSelection.select(episode)

    fun clearSelectedEpisode() = episodeSelection.clear()

    fun toggleEpisodeFavorite(episode: AfinityEpisode) = episodeSelection.toggleFavorite(episode)

    fun toggleEpisodeWatchlist(episode: AfinityEpisode) = episodeSelection.toggleWatchlist(episode)

    fun toggleEpisodeWatched(episode: AfinityEpisode) = episodeSelection.toggleWatched(episode)
}

data class WatchlistUiState(
    val boxSets: List<AfinityBoxSet> = emptyList(),
    val movies: List<AfinityMovie> = emptyList(),
    val shows: List<AfinityShow> = emptyList(),
    val seasons: List<AfinitySeason> = emptyList(),
    val episodes: List<AfinityEpisode> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val userProfileImageUrl: String? = null,
)
