package com.makd.afinity.ui.search

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.DownloadPermissions
import com.makd.afinity.data.manager.MediaChangeManager
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.putFrom
import com.makd.afinity.data.manager.resolveChangedItems
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityCollection
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPhoto
import com.makd.afinity.data.models.media.AfinityPhotoAlbum
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.UserDataPatch
import com.makd.afinity.data.models.media.groupedIntoBooks
import com.makd.afinity.data.models.music.MusicSearchResults
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.music.MusicRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.ui.components.EpisodeSelection
import com.makd.afinity.ui.item.delegates.ItemUserDataDelegate
import com.makd.afinity.ui.item.delegates.RandomItemDelegate
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import timber.log.Timber

internal const val SEARCH_RESULT_LIMIT = 50

internal const val EPISODE_SEARCH_LIMIT = 20

internal const val COMBINED_MUSIC_LIMIT = 5

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val jellyseerrRepository: JellyseerrRepository,
    private val appDataRepository: AppDataRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val mediaChangeManager: MediaChangeManager,
    private val downloadRepository: DownloadRepository,
    private val userDataRepository: UserDataRepository,
    private val authRepository: AuthRepository,
    private val databaseRepository: DatabaseRepository,
    private val itemUserDataDelegate: ItemUserDataDelegate,
    private val musicRepository: MusicRepository,
    private val downloadPermissions: DownloadPermissions,
    private val itemStore: ItemStore,
    private val randomItemDelegate: RandomItemDelegate,
    offlineModeManager: OfflineModeManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())

    val isDownloadAllowedByServer: StateFlow<Boolean> = downloadPermissions.isAllowedByServer

    val canDownloadOnNetwork: StateFlow<Boolean> = downloadPermissions.isAllowedOnNetwork

    val uiState: StateFlow<SearchUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val results = live(state.searchResults)
            val episodes = live(state.episodeResults)
            if (results === state.searchResults && episodes === state.episodeResults) state
            else state.copy(searchResults = results, episodeResults = episodes)
        }

    val isJellyseerrAuthenticated = jellyseerrRepository.isAuthenticated
    val isAudiobookshelfAuthenticated = audiobookshelfRepository.isAuthenticated
    val isOffline: StateFlow<Boolean> = offlineModeManager.isOffline
    val isFetchingRandomItem: StateFlow<Boolean> = randomItemDelegate.isFetching

    private val episodeSelection =
        EpisodeSelection(
            scope = viewModelScope,
            mediaRepository = mediaRepository,
            userDataRepository = userDataRepository,
            itemUserDataDelegate = itemUserDataDelegate,
            downloadRepository = downloadRepository,
            fallbackLoader = { episodeId ->
                authRepository.currentUser.value?.id?.let {
                    databaseRepository.getEpisode(episodeId, it)
                }
            },
            onEpisodeUpdated = { episode ->
                itemStore.applyPatch(
                    episode.id,
                    UserDataPatch(
                        played = episode.played,
                        favorite = episode.favorite,
                        liked = episode.liked,
                        playbackPositionTicks = episode.playbackPositionTicks,
                    ),
                )
            },
        )

    val selectedEpisode: StateFlow<AfinityEpisode?> = episodeSelection.selected

    val selectedEpisodeWatchlistStatus: StateFlow<Boolean> = episodeSelection.watchlistStatus

    val selectedEpisodeDownloadInfo: StateFlow<DownloadInfo?> = episodeSelection.downloadInfo

    private var searchJob: Job? = null
    private var episodeSearchJob: Job? = null
    private var jellyseerrSearchJob: Job? = null
    private var audiobookshelfSearchJob: Job? = null
    private var musicSearchJob: Job? = null
    private var genresJob: Job? = null

    private val searchQueryFlow = MutableSharedFlow<String>(extraBufferCapacity = 1)
    private var lastQueryAt = 0L

    init {
        viewModelScope.launch {
            searchQueryFlow.debounce(300.milliseconds).distinctUntilChanged().collectLatest { query
                ->
                if (query.length >= 2) {
                    runSearchForCurrentFilter()
                }
            }
        }

        viewModelScope.launch {
            appDataRepository.isInitialDataLoaded.collect { isLoaded ->
                if (isLoaded) {
                    loadLibraries()
                    loadGenres()
                    if (_uiState.value.searchQuery.isNotEmpty()) {
                        searchQueryFlow.tryEmit(_uiState.value.searchQuery)
                    }
                } else {
                    _uiState.value = SearchUiState()
                }
            }
        }

        viewModelScope.launch {
            audiobookshelfRepository.currentConfig.collect { config ->
                _uiState.update { it.copy(audiobookshelfImageBase = config?.imageBase) }
            }
        }

        viewModelScope.launch {
            audiobookshelfRepository.getLibrariesFlow().collect { libraries ->
                _uiState.update { state ->
                    state.copy(
                        audiobookshelfLibraries = libraries,
                        selectedAudiobookshelfLibraryId =
                            state.selectedAudiobookshelfLibraryId?.takeIf { selected ->
                                libraries.any { it.id == selected }
                            },
                    )
                }
            }
        }

        viewModelScope.launch {
            mediaChangeManager.mediaChanges.collect { event ->
                val resolved =
                    event.resolveChangedItems(
                        mediaRepository = mediaRepository,
                        heldItem = { id ->
                            uiState.value.searchResults.firstOrNull { it.id == id }
                                ?: uiState.value.episodeResults.firstOrNull { it.id == id }
                                ?: itemStore.get(id) as? AfinityItem
                        },
                    )

                episodeSelection.selected.value?.let { ep ->
                    val freshEpisode = resolved.firstOrNull { it.id == ep.id } as? AfinityEpisode
                    if (freshEpisode != null) {
                        episodeSelection.refresh(freshEpisode)
                    }
                }
                if (resolved.isNotEmpty()) {
                    itemStore.putFrom(event, resolved)
                }
            }
        }
    }

    suspend fun getRandomUnwatchedItem(): AfinityItem? {
        val state = uiState.value
        return randomItemDelegate.getUnwatchedItem(
            itemTypes = state.randomItemTypes,
            libraryId = state.selectedLibrary?.id,
        )
    }

    fun selectEpisode(episode: AfinityEpisode) = episodeSelection.select(episode)

    fun clearSelectedEpisode() = episodeSelection.clear()

    fun toggleEpisodeFavorite(episode: AfinityEpisode) = episodeSelection.toggleFavorite(episode)

    fun toggleEpisodeWatchlist(episode: AfinityEpisode) = episodeSelection.toggleWatchlist(episode)

    fun toggleEpisodeWatched(episode: AfinityEpisode) = episodeSelection.toggleWatched(episode)

    private fun cancelAllSearchJobs() {
        searchJob?.cancel()
        episodeSearchJob?.cancel()
        jellyseerrSearchJob?.cancel()
        audiobookshelfSearchJob?.cancel()
        musicSearchJob?.cancel()
    }

    fun loadLibraries() {
        val libraries = appDataRepository.libraries.value
        _uiState.value = _uiState.value.copy(libraries = libraries)
        Timber.d("Loaded ${libraries.size} libraries")
    }

    fun loadGenres() {
        genresJob?.cancel()
        genresJob = viewModelScope.launch {
            try {
                val selectedLibrary = _uiState.value.selectedLibrary
                val targetLibraries =
                    if (selectedLibrary != null) {
                        listOf(selectedLibrary)
                    } else {
                        _uiState.value.libraries.filter {
                            it.type == CollectionType.Movies ||
                                it.type == CollectionType.TvShows ||
                                it.type == CollectionType.BoxSets ||
                                it.type == CollectionType.Books ||
                                it.type == CollectionType.Mixed
                        }
                    }

                if (targetLibraries.isEmpty()) {
                    _uiState.value = _uiState.value.copy(genres = emptyList())
                    return@launch
                }

                val genres =
                    targetLibraries
                        .map { library ->
                            async {
                                mediaRepository.getGenres(
                                    parentId = library.id,
                                    includeItemTypes = library.type.genreItemTypes(),
                                )
                            }
                        }
                        .awaitAll()
                        .flatten()
                        .distinct()
                        .sorted()

                _uiState.value = _uiState.value.copy(genres = genres)
                Timber.d("Loaded ${genres.size} genres from ${targetLibraries.size} libraries")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e

                Timber.e(e, "Failed to load genres")
                _uiState.value = _uiState.value.copy(genres = emptyList())
            }
        }
    }

    fun loadAudiobookshelfGenres() {
        if (!audiobookshelfRepository.isAuthenticated.value) return

        viewModelScope.launch {
            try {
                var libraries = audiobookshelfRepository.getLibrariesFlow().first()
                if (libraries.isEmpty()) {
                    libraries =
                        audiobookshelfRepository.refreshLibraries().getOrDefault(emptyList())
                }
                val libraryIds = libraries.map { it.id }
                audiobookshelfRepository
                    .getGenres(libraryIds)
                    .fold(
                        onSuccess = { genres ->
                            _uiState.update { it.copy(audiobookshelfGenres = genres) }
                            Timber.d(
                                "Loaded ${genres.size} Audiobookshelf genres across ${libraryIds.size} libraries",
                            )
                        },
                        onFailure = { error ->
                            Timber.e(error, "Failed to load Audiobookshelf genres")
                            _uiState.update { it.copy(audiobookshelfGenres = emptyList()) }
                        },
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load Audiobookshelf genres")
                _uiState.update { it.copy(audiobookshelfGenres = emptyList()) }
            }
        }
    }

    fun refreshResults() {
        if (_uiState.value.searchQuery.trim().length < 2) return
        viewModelScope.launch { runSearchForCurrentFilter() }
    }

    fun onScreenResumed() {
        val query = _uiState.value.searchQuery.trim()
        if (query.length >= 2 && appDataRepository.lastUserDataChangedAt.value > lastQueryAt) {
            searchQueryFlow.tryEmit(query)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)

        if (query.length >= 2) {
            searchQueryFlow.tryEmit(query)
        } else if (query.isEmpty()) {
            cancelAllSearchJobs()
            _uiState.value =
                _uiState.value.copy(
                    searchResults = emptyList(),
                    episodeResults = emptyList(),
                    jellyseerrSearchResults = emptyList(),
                    audiobookshelfSearchResults = emptyList(),
                    musicSearchResults = null,
                    isSearching = false,
                    isEpisodeSearching = false,
                    isAudiobookshelfSearching = false,
                    isJellyseerrSearching = false,
                    isMusicSearching = false,
                )
        }
    }

    fun selectLibrary(library: AfinityCollection?) {
        searchJob?.cancel()

        episodeSearchJob?.cancel()

        _uiState.value =
            _uiState.value.copy(
                selectedLibrary = library,
                selectedFilter = resolveFilterFor(library, _uiState.value.selectedFilter),
                audiobookshelfSearchResults = emptyList(),
                searchResults = emptyList(),
                episodeResults = emptyList(),
            )

        loadGenres()

        runSearchNow()
    }

    fun performSearch() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return

        searchJob?.cancel()

        val selectedLibrary = _uiState.value.selectedLibrary
        val itemTypes =
            when (_uiState.value.selectedFilter) {
                SearchFilter.MOVIES -> listOf("MOVIE")
                SearchFilter.TV_SHOWS -> listOf("SERIES")
                SearchFilter.BOX_SETS -> listOf("BOX_SET")
                SearchFilter.BOOKS -> listOf("BOOK", "AUDIO_BOOK")
                SearchFilter.VIDEOS -> listOf("VIDEO", "MUSIC_VIDEO")
                else ->
                    when (selectedLibrary?.type) {
                        CollectionType.Movies -> listOf("MOVIE", "BOX_SET")
                        CollectionType.TvShows -> listOf("SERIES")
                        CollectionType.BoxSets -> listOf("BOX_SET")
                        CollectionType.Books -> listOf("BOOK", "AUDIO_BOOK")
                        CollectionType.MusicVideos -> listOf("MUSIC_VIDEO")
                        CollectionType.HomeVideos,
                        CollectionType.Photos -> listOf("VIDEO", "PHOTO_ALBUM", "PHOTO")
                        else ->
                            listOf(
                                "MOVIE",
                                "SERIES",
                                "BOX_SET",
                                "BOOK",
                                "AUDIO_BOOK",
                                "VIDEO",
                                "MUSIC_VIDEO",
                                "PHOTO_ALBUM",
                                "PHOTO",
                            )
                    }
            }

        searchJob = viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isSearching = true, searchError = null)
                val results =
                    mediaRepository
                        .getItemsResult(
                            parentId = selectedLibrary?.id,
                            searchTerm = query,
                            includeItemTypes = itemTypes,
                            limit = SEARCH_RESULT_LIMIT,
                            fields = FieldSets.SEARCH_RESULTS,
                            enableImageTypes = listOf("PRIMARY", "BACKDROP", "LOGO"),
                        )
                        .getOrElse { e ->
                            if (e is CancellationException) throw e
                            Timber.e(e, "Failed to perform search")
                            _uiState.value =
                                _uiState.value.copy(
                                    searchResults = emptyList(),
                                    isSearching = false,
                                    searchError =
                                        context.getString(
                                            R.string.error_content_unavailable_server,
                                        ),
                                )
                            return@launch
                        }

                val afinityItems =
                    withContext(Dispatchers.Default) {
                        yield()

                        val baseUrl = mediaRepository.getBaseUrl()
                        val mappedItems =
                            results.items
                                //                                ?.filter {
                                //                                    it.locationType !=
                                //                                        LocationType.VIRTUAL
                                //                                }
                                .mapNotNull { baseItemDto ->
                                    try {
                                        val item = baseItemDto.toAfinityItem(baseUrl)
                                        when (item) {
                                            is AfinityMovie,
                                            is AfinityShow,
                                            is AfinityBoxSet,
                                            is AfinityBook,
                                            is AfinityAudiobook,
                                            is AfinityVideo,
                                            is AfinityMusicVideo,
                                            is AfinityPhoto,
                                            is AfinityPhotoAlbum -> item
                                            else -> null
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Timber.w(e, "Failed to convert item: ${baseItemDto.name}")
                                        null
                                    }
                                }

                        yield()

                        val audiobooks =
                            mappedItems.filterIsInstance<AfinityAudiobook>().groupedIntoBooks()
                        (mappedItems.filterNot { it is AfinityAudiobook } + audiobooks)
                            .sortedByRelevance(query)
                    }

                _uiState.value =
                    _uiState.value.copy(
                        searchResults = afinityItems,
                        isSearching = false,
                        searchError = null,
                    )
                lastQueryAt = System.currentTimeMillis()

                Timber.d("Search completed: ${afinityItems.size} results for '$query'")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e

                Timber.e(e, "Failed to perform search")
                _uiState.value =
                    _uiState.value.copy(
                        searchResults = emptyList(),
                        isSearching = false,
                        searchError = context.getString(R.string.error_content_unavailable_server),
                    )
            }
        }
    }

    fun performEpisodeSearch() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return

        val selectedLibrary = _uiState.value.selectedLibrary
        if (
            selectedLibrary != null &&
                selectedLibrary.type != CollectionType.TvShows &&
                selectedLibrary.type != CollectionType.Mixed
        ) {
            _uiState.update { it.copy(episodeResults = emptyList(), isEpisodeSearching = false) }
            return
        }

        episodeSearchJob?.cancel()
        episodeSearchJob = viewModelScope.launch {
            try {
                _uiState.update { it.copy(isEpisodeSearching = true) }
                val results =
                    mediaRepository.getItems(
                        parentId = selectedLibrary?.id,
                        searchTerm = query,
                        includeItemTypes = listOf("EPISODE"),
                        limit = EPISODE_SEARCH_LIMIT,
                        fields = FieldSets.SEARCH_RESULTS,
                        enableImageTypes = listOf("PRIMARY"),
                    )

                val episodes =
                    withContext(Dispatchers.Default) {
                        yield()

                        val baseUrl = mediaRepository.getBaseUrl()
                        results.items
                            //                            ?.filter {
                            //                                it.locationType !=
                            // LocationType.VIRTUAL
                            //                            }
                            .mapNotNull { baseItemDto ->
                                runCatching { baseItemDto.toAfinityItem(baseUrl) }.getOrNull()
                                    as? AfinityEpisode
                            }
                            .sortedByRelevance(query)
                    }

                _uiState.update { it.copy(episodeResults = episodes, isEpisodeSearching = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e

                Timber.e(e, "Failed to search episodes")
                _uiState.update {
                    it.copy(episodeResults = emptyList(), isEpisodeSearching = false)
                }
            }
        }
    }

    private fun resolveFilterFor(
        library: AfinityCollection?,
        current: SearchFilter,
    ): SearchFilter {
        val allowed =
            when (library?.type) {
                CollectionType.Movies ->
                    listOf(SearchFilter.ALL, SearchFilter.MOVIES, SearchFilter.BOX_SETS)
                CollectionType.TvShows ->
                    listOf(SearchFilter.ALL, SearchFilter.TV_SHOWS, SearchFilter.EPISODES)
                CollectionType.BoxSets -> listOf(SearchFilter.ALL, SearchFilter.BOX_SETS)
                CollectionType.Books -> listOf(SearchFilter.ALL, SearchFilter.BOOKS)
                CollectionType.MusicVideos,
                CollectionType.HomeVideos,
                CollectionType.Photos -> listOf(SearchFilter.ALL, SearchFilter.VIDEOS)
                CollectionType.Music -> listOf(SearchFilter.MUSIC)
                CollectionType.Mixed ->
                    listOf(
                        SearchFilter.ALL,
                        SearchFilter.MOVIES,
                        SearchFilter.TV_SHOWS,
                        SearchFilter.EPISODES,
                    )
                else -> SearchFilter.entries
            }

        return if (current in allowed) current else allowed.first()
    }

    private fun CollectionType?.genreItemTypes(): List<String> =
        when (this) {
            CollectionType.Movies -> listOf("MOVIE", "BOX_SET")
            CollectionType.TvShows -> listOf("SERIES")
            CollectionType.BoxSets -> listOf("BOX_SET")
            CollectionType.Books -> listOf("BOOK")
            CollectionType.MusicVideos -> listOf("MUSIC_VIDEO")
            else -> listOf("MOVIE", "SERIES", "BOX_SET")
        }

    private fun <T : AfinityItem> List<T>.sortedByRelevance(query: String): List<T> {
        val queryLower = query.lowercase()
        return sortedBy { item ->
            val name = item.name.lowercase()
            when {
                name == queryLower -> 0
                name.startsWith(queryLower) -> 1
                name.contains(queryLower) -> 2
                else -> 3
            }
        }
    }

    fun performMusicSearch() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return

        musicSearchJob?.cancel()
        musicSearchJob = viewModelScope.launch {
            try {
                _uiState.update { it.copy(isMusicSearching = true) }
                val libraryId =
                    _uiState.value.selectedLibrary?.takeIf { it.type == CollectionType.Music }?.id
                val results = musicRepository.searchMusic(query, libraryId)
                _uiState.update { it.copy(musicSearchResults = results, isMusicSearching = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(musicSearchResults = null, isMusicSearching = false) }
                Timber.e(e, "Music search failed")
            }
        }
    }

    fun selectFilter(filter: SearchFilter) {
        if (_uiState.value.selectedFilter == filter) return

        cancelAllSearchJobs()
        _uiState.update {
            it.copy(
                selectedFilter = filter,
                selectedLibrary =
                    if (filter == SearchFilter.REQUEST || filter == SearchFilter.AUDIOBOOKS) null
                    else it.selectedLibrary,
                searchResults = emptyList(),
                episodeResults = emptyList(),
                jellyseerrSearchResults = emptyList(),
                audiobookshelfSearchResults = emptyList(),
                musicSearchResults = null,
                isSearching = false,
                isEpisodeSearching = false,
                isJellyseerrSearching = false,
                isAudiobookshelfSearching = false,
                isMusicSearching = false,
            )
        }

        when (filter) {
            SearchFilter.REQUEST -> Unit
            SearchFilter.AUDIOBOOKS -> loadAudiobookshelfGenres()
            else -> loadGenres()
        }

        runSearchNow()
    }

    fun selectAudiobookshelfLibrary(libraryId: String?) {
        if (_uiState.value.selectedAudiobookshelfLibraryId == libraryId) return

        audiobookshelfSearchJob?.cancel()
        _uiState.update {
            it.copy(
                selectedAudiobookshelfLibraryId = libraryId,
                audiobookshelfSearchResults = emptyList(),
                isAudiobookshelfSearching = false,
            )
        }

        runSearchNow()
    }

    fun runSearchNow() {
        if (_uiState.value.searchQuery.trim().length < 2) return

        viewModelScope.launch { runSearchForCurrentFilter() }
    }

    private suspend fun runSearchForCurrentFilter() = coroutineScope {
        when (_uiState.value.selectedFilter) {
            SearchFilter.REQUEST -> performJellyseerrSearch()
            SearchFilter.AUDIOBOOKS -> performAudiobookshelfSearch()
            SearchFilter.MUSIC -> performMusicSearch()
            SearchFilter.EPISODES -> performEpisodeSearch()
            SearchFilter.MOVIES,
            SearchFilter.TV_SHOWS,
            SearchFilter.BOX_SETS,
            SearchFilter.BOOKS,
            SearchFilter.VIDEOS -> performSearch()
            SearchFilter.ALL -> {
                performSearch()
                searchJob?.join()
                launch { performEpisodeSearch() }
                launch { performAudiobookshelfSearch() }
                launch { performJellyseerrSearch() }
                launch { performMusicSearch() }
            }
        }
    }

    fun performAudiobookshelfSearch() {
        if (!audiobookshelfRepository.isAuthenticated.value) return

        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return

        audiobookshelfSearchJob?.cancel()
        audiobookshelfSearchJob = viewModelScope.launch {
            try {
                _uiState.update { it.copy(isAudiobookshelfSearching = true) }

                var libraries = audiobookshelfRepository.getLibrariesFlow().first()
                if (libraries.isEmpty()) {
                    Timber.d("No cached libraries, refreshing from server")
                    libraries =
                        audiobookshelfRepository.refreshLibraries().getOrDefault(emptyList())
                }

                val isFocused = _uiState.value.selectedFilter == SearchFilter.AUDIOBOOKS
                val scopedId = _uiState.value.selectedAudiobookshelfLibraryId
                val targetLibraries =
                    if (isFocused && scopedId != null) {
                        libraries.filter { it.id == scopedId }.ifEmpty { libraries }
                    } else {
                        libraries
                    }
                val limit = if (isFocused) 12 else 6

                Timber.d(
                    "Searching ${targetLibraries.size} libraries (limit $limit): ${targetLibraries.map { it.name }}",
                )

                val results =
                    targetLibraries
                        .map { library ->
                            async {
                                audiobookshelfRepository
                                    .searchLibrary(library.id, query, limit)
                                    .onSuccess { response ->
                                        Timber.d(
                                            "Library '${library.name}': ${response.book?.size ?: 0} books, ${response.podcast?.size ?: 0} podcasts",
                                        )
                                    }
                                    .onFailure {
                                        Timber.w(it, "Search failed for library ${library.name}")
                                    }
                                    .getOrNull()
                            }
                        }
                        .awaitAll()
                        .filterNotNull()

                val items =
                    withContext(Dispatchers.Default) {
                        results
                            .flatMap { response ->
                                val books = response.book?.map { it.libraryItem } ?: emptyList()
                                val podcasts =
                                    response.podcast?.map { it.libraryItem } ?: emptyList()
                                books + podcasts
                            }
                            .distinctBy { it.id }
                    }

                _uiState.update {
                    it.copy(audiobookshelfSearchResults = items, isAudiobookshelfSearching = false)
                }
                Timber.d("Audiobookshelf search completed: ${items.size} results for '$query'")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e

                _uiState.update {
                    it.copy(
                        audiobookshelfSearchResults = emptyList(),
                        isAudiobookshelfSearching = false,
                    )
                }
                Timber.e(e, "Error during Audiobookshelf search")
            }
        }
    }

    fun performJellyseerrSearch() {
        if (!jellyseerrRepository.isAuthenticated.value) return

        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return

        jellyseerrSearchJob?.cancel()
        jellyseerrSearchJob = viewModelScope.launch {
            try {
                _uiState.update { it.copy(isJellyseerrSearching = true) }
                jellyseerrRepository
                    .findMediaByName(query)
                    .fold(
                        onSuccess = { results ->
                            val filteredResults =
                                withContext(Dispatchers.Default) {
                                    results.filter { it.getMediaType() != null }
                                }

                            _uiState.update {
                                it.copy(
                                    jellyseerrSearchResults = filteredResults,
                                    isJellyseerrSearching = false,
                                )
                            }
                            Timber.d("Jellyseerr search completed: ${filteredResults.size} results")
                        },
                        onFailure = { error ->
                            _uiState.update {
                                it.copy(
                                    jellyseerrSearchResults = emptyList(),
                                    isJellyseerrSearching = false,
                                )
                            }
                            Timber.e(error, "Jellyseerr search failed")
                        },
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e

                _uiState.update {
                    it.copy(jellyseerrSearchResults = emptyList(), isJellyseerrSearching = false)
                }
                Timber.e(e, "Error during Jellyseerr search")
            }
        }
    }

    fun toggleTrackFavorite(trackId: UUID) {
        val musicResults = _uiState.value.musicSearchResults ?: return
        val tracks = musicResults.tracks
        val track = tracks.find { it.id == trackId } ?: return
        val newFavorite = !track.favorite
        _uiState.update {
            it.copy(
                musicSearchResults =
                    musicResults.copy(
                        tracks =
                            tracks.map { t ->
                                if (t.id == trackId) t.copy(favorite = newFavorite) else t
                            },
                    ),
            )
        }
        viewModelScope.launch {
            runCatching { musicRepository.setFavorite(trackId, newFavorite) }
                .onSuccess { appDataRepository.updateTrackFavoriteStatus(track, newFavorite) }
                .onFailure { _uiState.update { it.copy(musicSearchResults = musicResults) } }
        }
    }
}

data class SearchUiState(
    val searchQuery: String = "",
    val searchResults: List<AfinityItem> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val episodeResults: List<AfinityEpisode> = emptyList(),
    val isEpisodeSearching: Boolean = false,
    val libraries: List<AfinityCollection> = emptyList(),
    val selectedLibrary: AfinityCollection? = null,
    val selectedFilter: SearchFilter = SearchFilter.ALL,
    val audiobookshelfLibraries: List<Library> = emptyList(),
    val selectedAudiobookshelfLibraryId: String? = null,
    val genres: List<String> = emptyList(),
    val audiobookshelfGenres: List<String> = emptyList(),
    val jellyseerrSearchResults: List<SearchResultItem> = emptyList(),
    val isJellyseerrSearching: Boolean = false,
    val audiobookshelfSearchResults: List<LibraryItem> = emptyList(),
    val isAudiobookshelfSearching: Boolean = false,
    val audiobookshelfImageBase: String? = null,
    val musicSearchResults: MusicSearchResults? = null,
    val isMusicSearching: Boolean = false,
) {
    val isJellyseerrSearchMode: Boolean
        get() = selectedFilter == SearchFilter.REQUEST

    val isAudiobookshelfSearchMode: Boolean
        get() = selectedFilter == SearchFilter.AUDIOBOOKS

    val randomItemTypes: List<String>
        get() {
            val libraryTypes =
                when (selectedLibrary?.type) {
                    null,
                    CollectionType.Mixed -> RandomItemDelegate.PLAYABLE_TYPES
                    CollectionType.Movies -> listOf(RandomItemDelegate.MOVIE_TYPE)
                    CollectionType.TvShows -> listOf(RandomItemDelegate.SERIES_TYPE)
                    else -> emptyList()
                }
            return when (selectedFilter) {
                SearchFilter.ALL -> libraryTypes
                SearchFilter.MOVIES -> libraryTypes.filter { it == RandomItemDelegate.MOVIE_TYPE }
                SearchFilter.TV_SHOWS ->
                    libraryTypes.filter { it == RandomItemDelegate.SERIES_TYPE }
                else -> emptyList()
            }
        }
}

enum class SearchFilter {
    ALL,
    MOVIES,
    TV_SHOWS,
    EPISODES,
    BOX_SETS,
    BOOKS,
    VIDEOS,
    MUSIC,
    REQUEST,
    AUDIOBOOKS,
}
