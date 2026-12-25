package com.makd.afinity.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.makd.afinity.R
import com.makd.afinity.data.audiobooks.AudiobookDownloadStore
import com.makd.afinity.data.books.BookMetadataStore
import com.makd.afinity.data.manager.Connectivity
import com.makd.afinity.data.manager.DownloadPermissions
import com.makd.afinity.data.manager.MediaChangeManager
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.UnreachableReason
import com.makd.afinity.data.manager.resolveTargetItem
import com.makd.afinity.data.models.CollectionSlide
import com.makd.afinity.data.models.CustomSectionCardStyle
import com.makd.afinity.data.models.GenreItem
import com.makd.afinity.data.models.GenreType
import com.makd.afinity.data.models.HeroContentSource
import com.makd.afinity.data.models.HomeRow
import com.makd.afinity.data.models.HomeSectionContent
import com.makd.afinity.data.models.HomeSectionDescriptor
import com.makd.afinity.data.models.HomeSectionType
import com.makd.afinity.data.models.HomeThemeSchedule
import com.makd.afinity.data.models.MovieSection
import com.makd.afinity.data.models.PersonFromMovieSection
import com.makd.afinity.data.models.PersonSection
import com.makd.afinity.data.models.ThemedRow
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadInfo
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.franchise.FranchiseCard
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityCollection
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityStudio
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.ContinueWatchingOrder
import com.makd.afinity.data.models.media.groupedIntoBooks
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsDownloadRepository
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.data.repository.curated.CuratedListRepository
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.download.JellyfinDownloadRepository
import com.makd.afinity.data.repository.home.HomeLayoutPreferencesRepository
import com.makd.afinity.data.repository.home.HomeLayoutSync
import com.makd.afinity.data.repository.home.HomeSectionsRepository
import com.makd.afinity.data.repository.home.HomeThemedRows
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.data.repository.watchpath.WatchPathCard
import com.makd.afinity.data.storage.StorageLocationProvider
import com.makd.afinity.data.store.ItemProjection
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.data.workers.HomeDataReloadWorker
import com.makd.afinity.ui.components.EpisodeSelection
import com.makd.afinity.ui.item.delegates.ItemUserDataDelegate
import com.makd.afinity.ui.item.delegates.RandomItemDelegate
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.utils.IntentUtils
import com.makd.afinity.util.requireServerNetwork
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class HomeViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val appDataRepository: AppDataRepository,
    private val userDataRepository: UserDataRepository,
    private val databaseRepository: DatabaseRepository,
    private val downloadRepository: DownloadRepository,
    private val absDownloadRepository: AbsDownloadRepository,
    private val storageLocationProvider: StorageLocationProvider,
    private val offlineModeManager: OfflineModeManager,
    private val authRepository: AuthRepository,
    private val mediaRepository: MediaRepository,
    private val mediaChangeManager: MediaChangeManager,
    private val itemUserDataDelegate: ItemUserDataDelegate,
    private val homeSectionsRepository: HomeSectionsRepository,
    private val homeThemedRows: HomeThemedRows,
    private val homeLayoutPreferencesRepository: HomeLayoutPreferencesRepository,
    private val downloadPermissions: DownloadPermissions,
    private val itemStore: ItemStore,
    private val bookMetadataStore: BookMetadataStore,
    private val audiobookDownloadStore: AudiobookDownloadStore,
    private val homeLayoutSync: HomeLayoutSync,
    private val curatedListRepository: CuratedListRepository,
    private val randomItemDelegate: RandomItemDelegate,
    private val serverRepository: ServerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())

    val isDownloadAllowedByServer: StateFlow<Boolean> = downloadPermissions.isAllowedByServer

    val canDownloadOnNetwork: StateFlow<Boolean> = downloadPermissions.isAllowedOnNetwork

    val uiState: StateFlow<HomeUiState> =
        itemStore.project(viewModelScope, _uiState) { state -> projectHome(state) }

    val isFetchingRandomItem: StateFlow<Boolean> = randomItemDelegate.isFetching

    private var libraryContentReloadJob: Job? = null
    private var secondaryLoadJob: Job? = null
    private var trailerJob: Job? = null

    private var lastHomeRefreshedAt = 0L

    init {
        viewModelScope.launch {
            var hasEverLoaded = false
            appDataRepository.isInitialDataLoaded.collect { isLoaded ->
                if (!isLoaded) {
                    if (!hasEverLoaded) return@collect
                    Timber.d(
                        "Data cleared detected (Session Switch/Clear), resetting HomeViewModel UI state",
                    )
                    secondaryLoadJob?.cancel()
                    _uiState.update {
                        HomeUiState(
                            heroCarouselItems = appDataRepository.heroCarouselItems.value,
                            heroLoaded = appDataRepository.heroLoaded.value,
                            heroSettings = appDataRepository.heroSettings.value,
                            mergeContinueWatchingNextUp = it.mergeContinueWatchingNextUp,
                            continueWatchingOrder = it.continueWatchingOrder,
                            combineLibrarySections = it.combineLibrarySections,
                            hiddenRows = it.hiddenRows,
                            isOffline = it.isOffline,
                            offlineReason = it.offlineReason,
                            filledRows = homeSectionsRepository.filledRows.value,
                        )
                    }
                } else {
                    hasEverLoaded = true
                    _uiState.update { it.copy(isLoading = false) }
                    secondaryLoadJob?.cancel()
                    secondaryLoadJob = launch {
                        if (!offlineModeManager.isOffline.first()) {
                            homeSectionsRepository.restoreCachedLayout()
                        }
                        withTimeoutOrNull(ESSENTIALS_WAIT_MS.milliseconds) {
                            appDataRepository.homeEssentialsReady.first { it }
                        }
                        Timber.d(
                            "Home essentials ready: triggering secondary content load (Studios, Genres, Recs)",
                        )
                        launch { loadUpcomingEpisodes() }
                        loadCombinedGenres()
                        if (!offlineModeManager.isOffline.first()) {
                            homeSectionsRepository.ensureLayout()
                            curatedListRepository.prepare()
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            appDataRepository.heroCarouselItems.collect { heroItems ->
                _uiState.update { it.copy(heroCarouselItems = heroItems) }
            }
        }

        viewModelScope.launch {
            appDataRepository.heroLoaded.collect { loaded ->
                _uiState.update { it.copy(heroLoaded = loaded) }
            }
        }

        viewModelScope.launch {
            appDataRepository.heroSettings.collect { settings ->
                _uiState.update { it.copy(heroSettings = settings) }
            }
        }

        viewModelScope.launch {
            mediaRepository.getContinueWatchingFlow().collect { items ->
                lastHomeRefreshedAt = System.currentTimeMillis()
                _uiState.update { it.copy(continueWatching = items.distinctItems()) }
            }
        }

        viewModelScope.launch {
            mediaRepository.continueReading.collect { books ->
                _uiState.update { it.copy(continueReading = books.distinctItems()) }
            }
        }

        viewModelScope.launch {
            mediaRepository.continueListening.collect { books ->
                _uiState.update { it.copy(continueListening = books.distinctItems()) }
            }
        }

        viewModelScope.launch {
            appDataRepository.loadedPlaybackRows.collect { rows ->
                _uiState.update { it.copy(loadedPlaybackRows = rows) }
            }
        }

        viewModelScope.launch {
            appDataRepository.latestBookSections.collect { sections ->
                _uiState.update {
                    it.copy(
                        latestBookSections = sections.distinctSections(),
                        bookLibraryIds = sections.mapTo(HashSet()) { (library, _) -> library.id },
                    )
                }
            }
        }

        viewModelScope.launch {
            appDataRepository.latestAudiobookSections.collect { sections ->
                _uiState.update { it.copy(latestAudiobookSections = sections.distinctSections()) }
            }
        }

        viewModelScope.launch {
            appDataRepository.latestHomeVideoSections.collect { sections ->
                _uiState.update { it.copy(latestHomeVideoSections = sections.distinctSections()) }
            }
        }

        viewModelScope.launch {
            appDataRepository.latestMusicVideoSections.collect { sections ->
                val musicVideoSections = sections.mapNotNull { (library, items) ->
                    items
                        .filterIsInstance<AfinityMusicVideo>()
                        .distinctItems()
                        .takeIf { it.isNotEmpty() }
                        ?.let { library to it }
                }
                _uiState.update { it.copy(latestMusicVideoSections = musicVideoSections) }
            }
        }

        viewModelScope.launch {
            mediaRepository.getNextUpFlow().collect { items ->
                _uiState.update { it.copy(nextUp = items.distinctItems(), nextUpLoaded = true) }
            }
        }

        viewModelScope.launch {
            appDataRepository.latestMovies.collect { latestMovies ->
                _uiState.update { it.copy(latestMovies = latestMovies.unplayedForDisplay()) }
            }
        }

        viewModelScope.launch {
            appDataRepository.latestTvSeries.collect { latestTvSeries ->
                _uiState.update { it.copy(latestTvSeries = latestTvSeries.unplayedForDisplay()) }
            }
        }

        viewModelScope.launch {
            appDataRepository.getCombineLibrarySectionsFlow().collect { combine ->
                _uiState.update { it.copy(combineLibrarySections = combine) }
            }
        }

        viewModelScope.launch {
            appDataRepository
                .getCombineLibrarySectionsFlow()
                .distinctUntilChanged()
                .drop(1)
                .collect { appDataRepository.reloadHomeData() }
        }

        viewModelScope.launch {
            appDataRepository.getHomeSortByDateAddedFlow().distinctUntilChanged().drop(1).collect {
                appDataRepository.reloadHomeData()
            }
        }

        viewModelScope.launch {
            appDataRepository.getMergeContinueWatchingNextUpFlow().collect { merge ->
                _uiState.update { it.copy(mergeContinueWatchingNextUp = merge) }
            }
        }

        viewModelScope.launch {
            mediaRepository.continueWatchingOrder.collect { order ->
                _uiState.update { it.copy(continueWatchingOrder = order) }
            }
        }

        viewModelScope.launch {
            combine(
                    appDataRepository.getMergeContinueWatchingNextUpFlow(),
                    appDataRepository.getNextUpMaxDaysFlow(),
                    ::Pair,
                )
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    if (!offlineModeManager.isOffline.first()) {
                        mediaRepository.invalidateNextUpCache()
                    }
                }
        }

        viewModelScope.launch {
            mediaChangeManager.libraryMetadataChanges.collect { event ->
                if (offlineModeManager.isOffline.first()) return@collect
                homeSectionsRepository.refreshCustomSections(event.reason)
            }
        }

        viewModelScope.launch {
            appDataRepository.separateMovieLibrarySections.collect { sections ->
                _uiState.update {
                    it.copy(separateMovieLibrarySections = sectionsForDisplay(sections))
                }
            }
        }

        viewModelScope.launch {
            appDataRepository.libraries.collect { libs ->
                _uiState.update { it.copy(libraries = libs) }
            }
        }

        viewModelScope.launch {
            appDataRepository.separateTvLibrarySections.collect { sections ->
                _uiState.update {
                    it.copy(separateTvLibrarySections = sectionsForDisplay(sections))
                }
            }
        }

        viewModelScope.launch {
            appDataRepository.separateMixedLibrarySections.collect { sections ->
                _uiState.update {
                    it.copy(separateMixedLibrarySections = sectionsForDisplay(sections))
                }
            }
        }

        viewModelScope.launch {
            combine(homeSectionsRepository.layout, homeSectionsRepository.content) { layout, content
                    ->
                    layout.mapNotNull { descriptor ->
                        descriptor.toHomeSection(content[descriptor.key])
                    }
                }
                .distinctUntilChanged()
                .collect { sections -> _uiState.update { it.copy(combinedSections = sections) } }
        }

        viewModelScope.launch {
            combine(homeSectionsRepository.pinnedLayout, homeSectionsRepository.content) {
                    layout,
                    content ->
                    layout.mapNotNull { descriptor ->
                        descriptor.toHomeSection(content[descriptor.key])
                    }
                }
                .distinctUntilChanged()
                .collect { sections -> _uiState.update { it.copy(pinnedSections = sections) } }
        }

        viewModelScope.launch {
            homeSectionsRepository.watchAgain.collect { items ->
                _uiState.update { it.copy(watchAgain = items) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.watchAgainLoaded.collect { loaded ->
                _uiState.update { it.copy(watchAgainLoaded = loaded) }
            }
        }

        viewModelScope.launch {
            homeThemedRows.seasonal.collect { row ->
                _uiState.update { it.copy(seasonalRow = row) }
            }
        }

        viewModelScope.launch {
            homeThemedRows.weekend.collect { row ->
                _uiState.update { it.copy(weekendRow = row) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.popularStudios.collect { studios ->
                _uiState.update { it.copy(popularStudios = studios) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.popularStudiosLoaded.collect { loaded ->
                _uiState.update { it.copy(popularStudiosLoaded = loaded) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.criticsChoice.collect { items ->
                _uiState.update { it.copy(highestRated = items) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.franchises.collect { cards ->
                _uiState.update { it.copy(franchises = cards) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.criticsChoiceLoaded.collect { loaded ->
                _uiState.update { it.copy(highestRatedLoaded = loaded) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.franchisesLoaded.collect { loaded ->
                _uiState.update { it.copy(franchisesLoaded = loaded) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.watchPaths.collect { cards ->
                _uiState.update { it.copy(watchPaths = cards) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.watchPathsLoaded.collect { loaded ->
                _uiState.update { it.copy(watchPathsLoaded = loaded) }
            }
        }

        viewModelScope.launch {
            homeSectionsRepository.filledRows.collect { rows ->
                _uiState.update { it.copy(filledRows = rows) }
            }
        }

        viewModelScope.launch {
            homeLayoutPreferencesRepository.hiddenRows.collect { hidden ->
                _uiState.update { it.copy(hiddenRows = hidden) }
            }
        }

        viewModelScope.launch {
            appDataRepository.genreMovies.collect { genreMovies ->
                val ordered = genreMovies.mapValues { (genre, movies) ->
                    homeSectionsRepository
                        .presentationOrder("genre_movie_$genre", movies)
                        .take(HOME_GENRE_ROW_SIZE)
                }
                _uiState.update { it.copy(genreMovies = ordered) }
            }
        }

        viewModelScope.launch {
            appDataRepository.genreShows.collect { genreShows ->
                val ordered = genreShows.mapValues { (genre, shows) ->
                    homeSectionsRepository
                        .presentationOrder("genre_show_$genre", shows)
                        .take(HOME_GENRE_ROW_SIZE)
                }
                _uiState.update { it.copy(genreShows = ordered) }
            }
        }

        viewModelScope.launch {
            combine(
                    appDataRepository.initialLoadFailed,
                    appDataRepository.libraries,
                    offlineModeManager.isOffline,
                ) { failed, libs, offline ->
                    failed && libs.isEmpty() && !offline
                }
                .distinctUntilChanged()
                .collect { showError ->
                    _uiState.update {
                        it.copy(
                            error =
                                if (showError) context.getString(R.string.home_load_failed)
                                else null,
                            isLoading = if (showError) false else it.isLoading,
                        )
                    }
                }
        }

        viewModelScope.launch {
            serverRepository.currentBaseUrl
                .filter { it.isNotBlank() }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    if (!appDataRepository.isInitialDataLoaded.value) return@collect
                    if (_uiState.value.upcomingEpisodes.isEmpty()) launch { loadUpcomingEpisodes() }
                    if (appDataRepository.combinedGenres.value.isEmpty()) {
                        launch { loadCombinedGenres() }
                    }
                }
        }

        viewModelScope.launch {
            var wasOffline = false
            offlineModeManager.connectivity
                .map { it != Connectivity.Online }
                .distinctUntilChanged()
                .collectLatest { isOffline ->
                    if (isOffline) {
                        wasOffline = true
                    } else if (wasOffline) {
                        serverRepository.awaitSettledAddress()
                        wasOffline = false
                        scheduleHomeDataReload()
                        reloadDiscoveryAfterReconnect()
                    }
                }
        }

        viewModelScope.launch {
            offlineModeManager.connectivity.collect { connectivity ->
                val isOffline = connectivity != Connectivity.Online
                Timber.d("Offline mode changed: $isOffline")
                _uiState.update {
                    it.copy(
                        isOffline = isOffline,
                        offlineReason = (connectivity as? Connectivity.ServerUnreachable)?.reason,
                        offlineContentLoaded = if (isOffline) it.offlineContentLoaded else false,
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(offlineModeManager.isOffline, authRepository.currentUser) { isOffline, user ->
                    isOffline to user?.id
                }
                .distinctUntilChanged()
                .flatMapLatest { (isOffline, userId) ->
                    if (isOffline && userId != null) {
                        combine(
                                downloadRepository.getCompletedDownloadsFlow(),
                                absDownloadRepository.getCompletedDownloadsFlow(),
                                databaseRepository.getAllMusicTracksFlowByUser(userId),
                                databaseRepository.getAllUserDataFlow(userId),
                            ) { _, _, _, _ ->
                                userId
                            }
                            .debounce(300.milliseconds)
                    } else {
                        flowOf()
                    }
                }
                .collect { userId -> loadDownloadedContent(userId) }
        }

        viewModelScope.launch {
            mediaChangeManager.mediaChanges.collect { event ->
                val targetItem =
                    event.resolveTargetItem(
                        mediaRepository = mediaRepository,
                        heldItem = { id ->
                            uiState.value.heldItemById(id) ?: itemStore.get(id) as? AfinityItem
                        },
                    )

                var parentShowItem: AfinityItem? = null
                val trueSeriesId =
                    event.seriesId
                        ?: (targetItem as? AfinityEpisode)?.seriesId
                        ?: (targetItem as? AfinitySeason)?.seriesId
                if (
                    !event.isContentChange && trueSeriesId != null && trueSeriesId != targetItem?.id
                ) {
                    parentShowItem = event.parentItem?.takeIf { it.id == trueSeriesId }
                    if (parentShowItem == null) {
                        try {
                            parentShowItem = mediaRepository.getItemById(trueSeriesId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(
                                e,
                                "Failed to resolve parent show for home patch: $trueSeriesId",
                            )
                        }
                    }
                }

                targetItem?.let { item -> homeSectionsRepository.updateItem(item) }

                val isPlayed = (targetItem?.played == true) || (event.userData?.played == true)
                val idToRemove = targetItem?.id ?: event.itemId
                if (isPlayed) {
                    _uiState.update { state ->
                        state.copy(
                            continueWatching = state.continueWatching.removingItem(idToRemove),
                            continueReading = state.continueReading.removingItem(idToRemove),
                            continueListening =
                                state.continueListening.filterNot {
                                    it.id == idToRemove && !it.isGrouped
                                },
                            nextUp = state.nextUp.removingItem(idToRemove),
                            latestMovies = state.latestMovies.removingItem(idToRemove),
                        )
                    }
                }

                parentShowItem?.let { show ->
                    homeSectionsRepository.updateItem(show)
                    itemStore.put(show)
                }
            }
        }

        viewModelScope.launch {
            mediaChangeManager.libraryContentChanges.collect { event ->
                Timber.d("HomeViewModel received library content change: ${event.reason}")
                libraryContentReloadJob?.cancel()
                libraryContentReloadJob = launch {
                    delay(2.seconds)
                    coroutineScope {
                        launch { loadCombinedGenres() }
                        launch { loadUpcomingEpisodes() }
                    }
                    if (!offlineModeManager.isOffline.first()) {
                        homeSectionsRepository.refreshContent(event.reason)
                    }
                }
            }
        }
    }

    private fun <T : AfinityItem> List<T>.unplayedForDisplay(): List<T> = filter {
        !it.played
    }
        .distinctItems()
        .take(AppDataRepository.LATEST_DISPLAYED)

    private fun <T : AfinityItem> List<T>.distinctItems(): List<T> {
        val seen = HashSet<UUID>(size)
        return if (all { seen.add(it.id) }) this else distinctBy { it.id }
    }

    private fun <T : AfinityItem> List<Pair<AfinityCollection, List<T>>>.distinctSections():
        List<Pair<AfinityCollection, List<T>>> = map { (library, items) ->
        library to items.distinctItems()
    }

    private fun <T : AfinityItem> sectionsForDisplay(
        sections: List<Pair<AfinityCollection, List<T>>>,
    ): List<Pair<AfinityCollection, List<T>>> = sections.mapNotNull { (library, items) ->
        val visible = items.unplayedForDisplay()
        if (visible.isEmpty()) null else library to visible
    }

    private fun <T : AfinityItem> List<T>.removingItem(id: UUID): List<T> =
        if (none { it.id == id }) this else filter { it.id != id }

    fun onSectionVisible(key: String) {
        homeSectionsRepository.onSectionVisible(key)
    }

    fun onSectionHidden(key: String) {
        homeSectionsRepository.onSectionHidden(key)
    }

    fun retryInitialLoad() {
        appDataRepository.retryInitialLoad()
    }

    private suspend fun loadDownloadedContent(userId: UUID) {
        try {
            Timber.d("Loading downloaded content for user: $userId")

            val completedDownloads = downloadRepository.getCompletedDownloadsFlow().first()
            val downloadedItemIds = completedDownloads.map { it.itemId }.toSet()
            val mountedVolumeIds = storageLocationProvider.mountedVolumeIds()
            val volumeByItemId = completedDownloads.associate { it.itemId to it.storageVolumeId }
            fun isItemUnavailable(itemId: UUID): Boolean {
                val volumeId = volumeByItemId[itemId] ?: return false
                return volumeId !in mountedVolumeIds
            }

            val downloadedMovies =
                databaseRepository.getAllMovies(userId).filter { movie ->
                    movie.id in downloadedItemIds
                }

            val allShows = databaseRepository.getAllShows(userId)
            val downloadedShows = allShows.filter { show ->
                show.seasons.any { season ->
                    season.episodes.any { episode -> episode.id in downloadedItemIds }
                }
            }

            val downloadedVideos: List<AfinityItem> =
                (databaseRepository.getAllVideos(userId) +
                        databaseRepository.getAllMusicVideos(userId))
                    .filter { video -> video.id in downloadedItemIds }
                    .sortedBy { it.name.lowercase() }

            Timber.d(
                "Found ${downloadedMovies.size} movies, ${downloadedShows.size} shows and ${downloadedVideos.size} videos with downloads",
            )

            val offlineContinueWatching = mutableListOf<AfinityItem>()

            downloadedMovies.forEach { movie ->
                if (movie.playbackPositionTicks > 0 && !movie.played) {
                    offlineContinueWatching.add(movie)
                }
            }

            downloadedVideos.forEach { video ->
                if (video.playbackPositionTicks > 0 && !video.played) {
                    offlineContinueWatching.add(video)
                }
            }

            allShows.forEach { show ->
                show.seasons.forEach { season ->
                    season.episodes.forEach { episode ->
                        if (
                            episode.playbackPositionTicks > 0 &&
                                !episode.played &&
                                episode.id in downloadedItemIds
                        ) {
                            offlineContinueWatching.add(episode)
                        }
                    }
                }
            }

            val sortedOfflineContinueWatching = offlineContinueWatching.sortedByDescending { item ->
                item.playbackPositionTicks
            }

            Timber.d(
                "Found ${sortedOfflineContinueWatching.size} items to continue watching offline",
            )

            val offlineNextUp = mutableListOf<AfinityEpisode>()
            downloadedShows.forEach { show ->
                val downloadedEpisodes =
                    show.seasons
                        .flatMap { season -> season.episodes }
                        .filter { it.id in downloadedItemIds && !isItemUnavailable(it.id) }
                        .sortedWith(compareBy({ it.parentIndexNumber }, { it.indexNumber }))
                val hasInProgress = downloadedEpisodes.any {
                    it.playbackPositionTicks > 0 && !it.played
                }
                if (!hasInProgress) {
                    downloadedEpisodes
                        .firstOrNull { !it.played && it.playbackPositionTicks == 0L }
                        ?.let { offlineNextUp.add(it) }
                }
            }

            Timber.d("Found ${offlineNextUp.size} next up episodes offline")

            val absCompleted = absDownloadRepository.getCompletedDownloadsFlow().first()
            val downloadedAudiobooks = absCompleted.filter { it.mediaType == "book" }
            val downloadedPodcastEpisodes =
                absCompleted
                    .filter { it.mediaType == "podcast" }
                    .groupBy { it.libraryItemId }
                    .map { (_, episodes) ->
                        val rep = episodes.maxByOrNull { it.updatedAt }!!
                        val count = episodes.size
                        rep.copy(
                            title = rep.authorName?.takeIf { it.isNotBlank() } ?: rep.title,
                            authorName =
                                context.resources.getQuantityString(
                                    R.plurals.episodes_downloaded_fmt,
                                    count,
                                    count,
                                ),
                        )
                    }

            val unavailableMovieIds =
                downloadedMovies.map { it.id }.filter { isItemUnavailable(it) }.toSet()
            val unavailableShowIds =
                downloadedShows
                    .filter { show ->
                        val downloadedEpisodeIds =
                            show.seasons
                                .flatMap { season -> season.episodes }
                                .map { it.id }
                                .filter { it in downloadedItemIds }
                        downloadedEpisodeIds.isNotEmpty() &&
                            downloadedEpisodeIds.all { isItemUnavailable(it) }
                    }
                    .map { it.id }
                    .toSet()
            val unavailableVideoIds =
                downloadedVideos.map { it.id }.filter { isItemUnavailable(it) }.toSet()
            val unavailableDownloadIds =
                unavailableMovieIds + unavailableShowIds + unavailableVideoIds

            val downloadedMusicTracks =
                databaseRepository.getAllMusicTracksByUser(userId).filter {
                    it.localFilePath != null
                }
            val downloadedTrackAlbumIds = downloadedMusicTracks.mapNotNull { it.albumId }.toSet()
            val downloadedMusicAlbums =
                databaseRepository.getAllMusicAlbumsByUser(userId).filter {
                    it.id in downloadedTrackAlbumIds
                }

            val downloadedBooks =
                completedDownloads
                    .filter { it.itemType == JellyfinDownloadRepository.BOOK_ITEM_TYPE }
                    .sortedByDescending { it.updatedAt }
                    .mapNotNull { bookMetadataStore.downloaded(it.itemId, userId)?.book }

            val downloadedJellyfinAudiobooks =
                audiobookDownloadStore.downloadedParts().groupedIntoBooks().sortedBy {
                    it.name.lowercase()
                }

            val offlineContinueReading =
                downloadedBooks
                    .filter { !it.played && it.playbackPositionTicks > 0 }
                    .sortedByDescending { it.lastPlayedDate }
            val offlineContinueListening =
                downloadedJellyfinAudiobooks
                    .filter { !it.played && it.playbackPositionTicks > 0 }
                    .sortedByDescending { it.lastPlayedDate }

            _uiState.update {
                it.copy(
                    downloadedMovies = downloadedMovies.distinctItems(),
                    downloadedShows = downloadedShows.distinctItems(),
                    downloadedVideos = downloadedVideos.distinctItems(),
                    downloadedBooks = downloadedBooks.distinctItems(),
                    downloadedJellyfinAudiobooks = downloadedJellyfinAudiobooks.distinctItems(),
                    offlineContinueWatching = sortedOfflineContinueWatching.distinctItems(),
                    offlineNextUp = offlineNextUp.distinctItems(),
                    offlineContinueReading = offlineContinueReading.distinctItems(),
                    offlineContinueListening = offlineContinueListening.distinctItems(),
                    downloadedAudiobooks = downloadedAudiobooks,
                    downloadedPodcastEpisodes = downloadedPodcastEpisodes,
                    downloadedMusicAlbums = downloadedMusicAlbums,
                    downloadedMusicTracks = downloadedMusicTracks,
                    unavailableDownloadIds = unavailableDownloadIds,
                    offlineContentLoaded = true,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load downloaded content")
        }
    }

    private val episodeSelection =
        EpisodeSelection(
            scope = viewModelScope,
            mediaRepository = mediaRepository,
            userDataRepository = userDataRepository,
            itemUserDataDelegate = itemUserDataDelegate,
            downloadRepository = downloadRepository,
            isOffline = { offlineModeManager.isOffline.first() },
        )

    val selectedEpisode: StateFlow<AfinityEpisode?> = episodeSelection.selected

    val selectedEpisodeWatchlistStatus: StateFlow<Boolean> = episodeSelection.watchlistStatus

    val selectedEpisodeDownloadInfo: StateFlow<DownloadInfo?> = episodeSelection.downloadInfo

    fun selectEpisode(episode: AfinityEpisode) = episodeSelection.select(episode)

    fun clearSelectedEpisode() = episodeSelection.clear()

    suspend fun getRandomUnwatchedItem(): AfinityItem? = randomItemDelegate.getUnwatchedItem()

    fun toggleEpisodeFavorite(episode: AfinityEpisode) = episodeSelection.toggleFavorite(episode)

    fun toggleEpisodeWatchlist(episode: AfinityEpisode) = episodeSelection.toggleWatchlist(episode)

    fun toggleEpisodeWatched(episode: AfinityEpisode) = episodeSelection.toggleWatched(episode)

    fun onPlayTrailerClick(context: Context, item: AfinityItem, onError: (Int) -> Unit) {
        Timber.d("Play trailer clicked: ${item.name}")
        if (trailerJob?.isActive == true) return
        val trailerUrl =
            when (item) {
                is AfinityMovie -> item.trailer
                is AfinityShow -> item.trailer
                is AfinityVideo -> item.trailer
                else -> null
            }
        trailerJob = viewModelScope.launch {
            val localTrailer =
                if (offlineModeManager.isCurrentlyOffline()) {
                    null
                } else {
                    withTimeoutOrNull(LOCAL_TRAILER_LOOKUP_TIMEOUT_MS.milliseconds) {
                        mediaRepository.getLocalTrailers(item.id).firstOrNull()
                    }
                }
            if (localTrailer != null && PlayerLauncher.launchTrailer(context, localTrailer)) {
                return@launch
            }
            IntentUtils.openYouTubeUrl(context, trailerUrl, onError)
        }
    }

    private fun reloadDiscoveryAfterReconnect() {
        if (!appDataRepository.isInitialDataLoaded.value) return
        homeThemedRows.recheck()
        if (homeSectionsRepository.layout.value.isNotEmpty()) return
        viewModelScope.launch {
            homeSectionsRepository.restoreCachedLayout()
            if (appDataRepository.combinedGenres.value.isEmpty()) loadCombinedGenres()
            if (!offlineModeManager.isOffline.first()) homeSectionsRepository.ensureLayout()
        }
    }

    private suspend fun loadCombinedGenres() {
        if (offlineModeManager.isOffline.first()) return
        try {
            appDataRepository.loadCombinedGenres()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load combined genres")
        }
    }

    private suspend fun loadUpcomingEpisodes() {
        try {
            if (offlineModeManager.isOffline.first()) {
                _uiState.update { it.copy(upcomingLoaded = true) }
                return
            }
            val upcoming = mediaRepository.getUpcomingEpisodes(limit = 24)
            _uiState.update {
                it.copy(upcomingEpisodes = upcoming.distinctItems(), upcomingLoaded = true)
            }
            homeSectionsRepository.recordRowFilled(
                HomeRow.UPCOMING_EPISODES,
                filled = upcoming.isNotEmpty(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.update { it.copy(upcomingLoaded = true) }
            Timber.e(e, "Failed to load upcoming episodes")
        }
    }

    fun onScreenResumed() {
        if (appDataRepository.lastUserDataChangedAt.value > lastHomeRefreshedAt) {
            viewModelScope.launch {
                appDataRepository.refreshPlaybackSections()
                lastHomeRefreshedAt = System.currentTimeMillis()
            }
        }
    }

    suspend fun keepThemedRowsCurrent() {
        while (true) {
            if (!offlineModeManager.isCurrentlyOffline()) homeThemedRows.recheck()
            delay(HomeThemeSchedule.untilNextChange(ZonedDateTime.now()))
        }
    }

    suspend fun checkHomeLayoutWhileShown() {
        while (true) {
            viewModelScope.launch { homeLayoutSync.check() }
            delay(HOME_LAYOUT_CHECK_INTERVAL)
        }
    }

    private fun scheduleHomeDataReload() {
        val request =
            OneTimeWorkRequestBuilder<HomeDataReloadWorker>()
                .setConstraints(Constraints.Builder().requireServerNetwork().build())
                .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
                .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_HOME_RELOAD, ExistingWorkPolicy.REPLACE, request)

        Timber.d("HomeDataReloadWorker scheduled")
    }

    companion object {
        private const val WORK_HOME_RELOAD = "home_data_reload"
        private const val ESSENTIALS_WAIT_MS = 15_000L
        private const val LOCAL_TRAILER_LOOKUP_TIMEOUT_MS = 3_000L
        private val HOME_LAYOUT_CHECK_INTERVAL = 5.minutes
    }
}

sealed interface HomeSection {
    val key: String

    data class Pending(
        override val key: String,
        val title: String,
        val cardStyle: CustomSectionCardStyle,
    ) : HomeSection

    data class Person(override val key: String, val section: PersonSection) : HomeSection

    data class Movie(override val key: String, val section: MovieSection) : HomeSection

    data class PersonFromMovie(override val key: String, val section: PersonFromMovieSection) :
        HomeSection

    data class Genre(override val key: String, val genreItem: GenreItem) : HomeSection

    data class Spotlight(
        override val key: String,
        val title: String,
        val items: List<AfinityItem>,
    ) : HomeSection

    data class Items(
        override val key: String,
        val title: String,
        val items: List<AfinityItem>,
        val cardStyle: CustomSectionCardStyle = CustomSectionCardStyle.PORTRAIT,
        val customSectionId: String? = null,
    ) : HomeSection

    data class Ranked(override val key: String, val title: String, val items: List<AfinityItem>) :
        HomeSection

    data class CollectionProgress(
        override val key: String,
        val title: String,
        val slides: List<CollectionSlide>,
    ) : HomeSection
}

private fun HomeSectionDescriptor.toHomeSection(content: HomeSectionContent?): HomeSection? =
    when (type) {
        HomeSectionType.GENRE_MOVIE ->
            HomeSection.Genre(key, GenreItem(genreName ?: title, GenreType.MOVIE))
        HomeSectionType.GENRE_SHOW ->
            HomeSection.Genre(key, GenreItem(genreName ?: title, GenreType.SHOW))
        else ->
            when (content) {
                null ->
                    HomeSection.Pending(
                        key = key,
                        title = title,
                        cardStyle =
                            when (type) {
                                HomeSectionType.SPOTLIGHT_GENRE_MOVIE,
                                HomeSectionType.SPOTLIGHT_GENRE_SHOW,
                                HomeSectionType.SPOTLIGHT_STUDIO,
                                HomeSectionType.SPOTLIGHT_BOXSET,
                                HomeSectionType.FINISH_COLLECTIONS ->
                                    CustomSectionCardStyle.SPOTLIGHT
                                HomeSectionType.CUSTOM ->
                                    cardStyle?.let {
                                        runCatching { CustomSectionCardStyle.valueOf(it) }
                                            .getOrNull()
                                    } ?: CustomSectionCardStyle.PORTRAIT
                                else -> CustomSectionCardStyle.PORTRAIT
                            },
                    )
                HomeSectionContent.Empty,
                HomeSectionContent.Unavailable -> null
                is HomeSectionContent.Person -> HomeSection.Person(key, content.section)
                is HomeSectionContent.Movie -> HomeSection.Movie(key, content.section)
                is HomeSectionContent.PersonFromMovie ->
                    HomeSection.PersonFromMovie(key, content.section)
                is HomeSectionContent.Spotlight -> HomeSection.Spotlight(key, title, content.items)
                is HomeSectionContent.RankedItems -> HomeSection.Ranked(key, title, content.items)
                is HomeSectionContent.CollectionProgress ->
                    HomeSection.CollectionProgress(key, title, content.slides)
                is HomeSectionContent.Items ->
                    HomeSection.Items(
                        key = key,
                        title = title,
                        items = content.items,
                        cardStyle =
                            cardStyle?.let {
                                runCatching { CustomSectionCardStyle.valueOf(it) }.getOrNull()
                            } ?: CustomSectionCardStyle.PORTRAIT,
                        customSectionId = customSectionId?.takeIf { supportsFullList },
                    )
            }
    }

data class HomeUiState(
    val heroCarouselItems: List<AfinityItem> = emptyList(),
    val heroLoaded: Boolean = false,
    val heroSettings: HeroContentSource = HeroContentSource(),
    val continueWatching: List<AfinityItem> = emptyList(),
    val continueReading: List<AfinityBook> = emptyList(),
    val latestBookSections: List<Pair<AfinityCollection, List<AfinityBook>>> = emptyList(),
    val bookLibraryIds: Set<UUID> = emptySet(),
    val continueListening: List<AfinityAudiobook> = emptyList(),
    val latestAudiobookSections: List<Pair<AfinityCollection, List<AfinityAudiobook>>> =
        emptyList(),
    val latestHomeVideoSections: List<Pair<AfinityCollection, List<AfinityItem>>> = emptyList(),
    val latestMusicVideoSections: List<Pair<AfinityCollection, List<AfinityMusicVideo>>> =
        emptyList(),
    val offlineContinueWatching: List<AfinityItem> = emptyList(),
    val nextUp: List<AfinityEpisode> = emptyList(),
    val offlineNextUp: List<AfinityEpisode> = emptyList(),
    val offlineContinueReading: List<AfinityBook> = emptyList(),
    val offlineContinueListening: List<AfinityAudiobook> = emptyList(),
    val mergeContinueWatchingNextUp: Boolean = false,
    val continueWatchingOrder: ContinueWatchingOrder = ContinueWatchingOrder(),
    val upcomingEpisodes: List<AfinityEpisode> = emptyList(),
    val latestMovies: List<AfinityMovie> = emptyList(),
    val latestTvSeries: List<AfinityShow> = emptyList(),
    val combinedSections: List<HomeSection> = emptyList(),
    val pinnedSections: List<HomeSection> = emptyList(),
    val seasonalRow: ThemedRow = ThemedRow(),
    val weekendRow: ThemedRow = ThemedRow(),
    val watchAgain: List<AfinityItem> = emptyList(),
    val watchAgainLoaded: Boolean = false,
    val highestRated: List<AfinityItem> = emptyList(),
    val highestRatedLoaded: Boolean = false,
    val franchises: List<FranchiseCard> = emptyList(),
    val franchisesLoaded: Boolean = false,
    val watchPaths: List<WatchPathCard> = emptyList(),
    val watchPathsLoaded: Boolean = false,
    val filledRows: Set<HomeRow> = emptySet(),
    val popularStudios: List<AfinityStudio> = emptyList(),
    val popularStudiosLoaded: Boolean = false,
    val nextUpLoaded: Boolean = false,
    val loadedPlaybackRows: Set<HomeRow> = emptySet(),
    val upcomingLoaded: Boolean = false,
    val hiddenRows: Set<HomeRow> = emptySet(),
    val genreMovies: Map<String, List<AfinityMovie>> = emptyMap(),
    val genreShows: Map<String, List<AfinityShow>> = emptyMap(),
    val downloadedMovies: List<AfinityMovie> = emptyList(),
    val downloadedShows: List<AfinityShow> = emptyList(),
    val downloadedVideos: List<AfinityItem> = emptyList(),
    val downloadedBooks: List<AfinityBook> = emptyList(),
    val downloadedJellyfinAudiobooks: List<AfinityAudiobook> = emptyList(),
    val downloadedAudiobooks: List<AbsDownloadInfo> = emptyList(),
    val downloadedPodcastEpisodes: List<AbsDownloadInfo> = emptyList(),
    val downloadedMusicAlbums: List<AfinityAlbum> = emptyList(),
    val downloadedMusicTracks: List<AfinityTrack> = emptyList(),
    val unavailableDownloadIds: Set<UUID> = emptySet(),
    val offlineContentLoaded: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val combineLibrarySections: Boolean = false,
    val libraries: List<AfinityCollection> = emptyList(),
    val separateMovieLibrarySections: List<Pair<AfinityCollection, List<AfinityMovie>>> =
        emptyList(),
    val separateTvLibrarySections: List<Pair<AfinityCollection, List<AfinityShow>>> = emptyList(),
    val separateMixedLibrarySections: List<Pair<AfinityCollection, List<AfinityItem>>> =
        emptyList(),
    val isOffline: Boolean = false,
    val offlineReason: UnreachableReason? = null,
)

fun ItemProjection.projectHome(state: HomeUiState): HomeUiState {
    val hero = live(state.heroCarouselItems)
    val continueW = live(state.continueWatching)
    val continueR = live(state.continueReading)
    val bookSections = liveNested(state.latestBookSections, { it.second }, { p, l -> p.first to l })
    val continueL = live(state.continueListening)
    val audiobookSections =
        liveNested(state.latestAudiobookSections, { it.second }, { p, l -> p.first to l })
    val homeVideoSections =
        liveNested(state.latestHomeVideoSections, { it.second }, { p, l -> p.first to l })
    val musicVideoSections =
        liveNested(state.latestMusicVideoSections, { it.second }, { p, l -> p.first to l })
    val next = live(state.nextUp)
    val upcoming = live(state.upcomingEpisodes)
    val movies = live(state.latestMovies)
    val shows = live(state.latestTvSeries)
    val seasonal = live(state.seasonalRow.items)
    val weekend = live(state.weekendRow.items)
    val again = live(state.watchAgain)
    val rated = live(state.highestRated)
    val genreM = liveValues(state.genreMovies)
    val genreS = liveValues(state.genreShows)
    val movieSections =
        liveNested(state.separateMovieLibrarySections, { it.second }, { p, l -> p.first to l })
    val showSections =
        liveNested(state.separateTvLibrarySections, { it.second }, { p, l -> p.first to l })
    val mixedSections =
        liveNested(state.separateMixedLibrarySections, { it.second }, { p, l -> p.first to l })
    val combined =
        liveNested(state.combinedSections, { it.sectionItems() }, { s, l -> s.withSectionItems(l) })
    val pinned =
        liveNested(state.pinnedSections, { it.sectionItems() }, { s, l -> s.withSectionItems(l) })
    val paths =
        liveNested(
            state.watchPaths,
            { listOfNotNull(it.backdropItem) },
            { card, items -> card.copy(backdropItem = items.firstOrNull() ?: card.backdropItem) },
        )

    val unchanged =
        hero === state.heroCarouselItems &&
            continueW === state.continueWatching &&
            continueR === state.continueReading &&
            bookSections === state.latestBookSections &&
            continueL === state.continueListening &&
            audiobookSections === state.latestAudiobookSections &&
            homeVideoSections === state.latestHomeVideoSections &&
            musicVideoSections === state.latestMusicVideoSections &&
            next === state.nextUp &&
            upcoming === state.upcomingEpisodes &&
            movies === state.latestMovies &&
            shows === state.latestTvSeries &&
            seasonal === state.seasonalRow.items &&
            weekend === state.weekendRow.items &&
            again === state.watchAgain &&
            rated === state.highestRated &&
            genreM === state.genreMovies &&
            genreS === state.genreShows &&
            movieSections === state.separateMovieLibrarySections &&
            showSections === state.separateTvLibrarySections &&
            mixedSections === state.separateMixedLibrarySections &&
            combined === state.combinedSections &&
            pinned === state.pinnedSections &&
            paths === state.watchPaths
    if (unchanged) return state

    return state.copy(
        heroCarouselItems = hero,
        continueWatching = continueW,
        continueReading = continueR,
        latestBookSections = bookSections,
        continueListening = continueL,
        latestAudiobookSections = audiobookSections,
        latestHomeVideoSections = homeVideoSections,
        latestMusicVideoSections = musicVideoSections,
        nextUp = next,
        upcomingEpisodes = upcoming,
        latestMovies = movies,
        latestTvSeries = shows,
        seasonalRow = state.seasonalRow.copy(items = seasonal),
        weekendRow = state.weekendRow.copy(items = weekend),
        watchAgain = again,
        highestRated = rated,
        genreMovies = genreM,
        genreShows = genreS,
        separateMovieLibrarySections = movieSections,
        separateTvLibrarySections = showSections,
        separateMixedLibrarySections = mixedSections,
        combinedSections = combined,
        pinnedSections = pinned,
        watchPaths = paths,
    )
}

private fun HomeSection.sectionItems(): List<AfinityItem> =
    when (this) {
        is HomeSection.Person -> section.items
        is HomeSection.Movie -> section.recommendedItems
        is HomeSection.PersonFromMovie -> section.items
        is HomeSection.Spotlight -> items
        is HomeSection.Items -> items
        is HomeSection.Ranked -> items
        is HomeSection.CollectionProgress -> slides.flatMap { listOf(it.boxSet, it.next) }
        is HomeSection.Pending,
        is HomeSection.Genre -> emptyList()
    }

@Suppress("UNCHECKED_CAST")
private fun HomeSection.withSectionItems(items: List<AfinityItem>): HomeSection =
    when (this) {
        is HomeSection.Person -> copy(section = section.copy(items = items))
        is HomeSection.Movie ->
            copy(section = section.copy(recommendedItems = items as List<AfinityMovie>))
        is HomeSection.PersonFromMovie -> copy(section = section.copy(items = items))
        is HomeSection.Spotlight -> copy(items = items)
        is HomeSection.Items -> copy(items = items)
        is HomeSection.Ranked -> copy(items = items)
        is HomeSection.CollectionProgress ->
            if (items.size != slides.size * 2) {
                this
            } else {
                copy(
                    slides =
                        slides.mapIndexed { index, slide ->
                            slide.copy(
                                boxSet = items[index * 2] as? AfinityBoxSet ?: slide.boxSet,
                                next = items[index * 2 + 1],
                            )
                        },
                )
            }
        is HomeSection.Pending,
        is HomeSection.Genre -> this
    }

fun HomeUiState.heldItemById(id: UUID): AfinityItem? =
    continueWatching.firstOrNull { it.id == id }
        ?: nextUp.firstOrNull { it.id == id }
        ?: upcomingEpisodes.firstOrNull { it.id == id }
        ?: latestMovies.firstOrNull { it.id == id }
        ?: latestTvSeries.firstOrNull { it.id == id }
        ?: seasonalRow.items.firstOrNull { it.id == id }
        ?: weekendRow.items.firstOrNull { it.id == id }
        ?: watchAgain.firstOrNull { it.id == id }
        ?: highestRated.firstOrNull { it.id == id }
        ?: heroCarouselItems.firstOrNull { it.id == id }
        ?: separateMovieLibrarySections.firstNotNullOfOrNull { (_, movies) ->
            movies.firstOrNull { it.id == id }
        }
        ?: separateTvLibrarySections.firstNotNullOfOrNull { (_, shows) ->
            shows.firstOrNull { it.id == id }
        }
        ?: separateMixedLibrarySections.firstNotNullOfOrNull { (_, items) ->
            items.firstOrNull { it.id == id }
        }

private const val HOME_GENRE_ROW_SIZE = 20
