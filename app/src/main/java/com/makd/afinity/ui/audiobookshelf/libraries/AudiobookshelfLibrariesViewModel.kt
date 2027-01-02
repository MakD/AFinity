package com.makd.afinity.ui.audiobookshelf.libraries

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.models.audiobookshelf.AudiobookshelfSeries
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.MediaProgress
import com.makd.afinity.data.models.audiobookshelf.PersonalizedSection
import com.makd.afinity.data.models.audiobookshelf.PersonalizedView
import com.makd.afinity.data.models.audiobookshelf.mediaProgressKey
import com.makd.afinity.data.repository.AudiobookshelfConfig
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsGenreRowsStore
import com.makd.afinity.data.repository.audiobookshelf.AbsGenreScope
import com.makd.afinity.data.repository.audiobookshelf.AbsRewindStore
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.data.websocket.WebSocketState
import com.makd.afinity.ui.audiobookshelf.rewind.RewindBannerState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import timber.log.Timber

@HiltViewModel
class AudiobookshelfLibrariesViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
    private val genreRowsStore: AbsGenreRowsStore,
    private val rewindStore: AbsRewindStore,
    private val deviceFeatures: DeviceFeatures,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(AudiobookshelfLibrariesUiState())
    val uiState: StateFlow<AudiobookshelfLibrariesUiState> = _uiState.asStateFlow()
    private var refreshJob: Job? = null
    private var shelfRefreshJob: Job? = null
    private var fullRefreshJob: Job? = null

    val libraries: StateFlow<List<Library>> =
        audiobookshelfRepository
            .getLibrariesFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentConfig: StateFlow<AudiobookshelfConfig?> = audiobookshelfRepository.currentConfig

    val isAuthenticated = audiobookshelfRepository.isAuthenticated

    val isReachable = audiobookshelfRepository.isReachable

    fun retryConnection() {
        viewModelScope.launch {
            try {
                audiobookshelfRepository.retryConnection()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Audiobookshelf retry failed")
            }
        }
    }

    private val _personalizedSections = MutableStateFlow<List<PersonalizedSection>>(emptyList())
    private val hiddenEntries = MutableStateFlow(HiddenContinueEntries())
    private val rewindInfo = MutableStateFlow<RewindInfo?>(null)
    private var rewindJob: Job? = null

    val rewindBanner: StateFlow<RewindBannerState?> =
        combine(rewindInfo, rewindStore.dismissed) { info, dismissed ->
                info?.let {
                    RewindBannerState(
                        year = it.year,
                        hours = it.hours,
                        coverUrls = it.coverUrls,
                        dismissed = rewindStore.dismissKey(it.absUserId, it.year) in dismissed,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private val _events = MutableSharedFlow<AbsHomeEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<AbsHomeEvent> = _events.asSharedFlow()
    private val genreLayout = MutableStateFlow<List<String>>(emptyList())
    private val genreItems = MutableStateFlow<Map<String, List<LibraryItem>>>(emptyMap())
    private val genreLoadsInFlight = mutableSetOf<String>()
    private var genreScope: AbsGenreScope? = null
    private var genreLayoutJob: Job? = null

    private val genreSections =
        combine(genreLayout, genreItems) { layout, items ->
            layout.mapNotNull { genre ->
                val loaded = items[genre]
                when {
                    loaded == null ->
                        PersonalizedSection(
                            id = GENRE_SECTION_PREFIX + genre,
                            label = genre,
                            items = emptyList(),
                            isPending = true,
                        )
                    loaded.isEmpty() -> null
                    else ->
                        PersonalizedSection(
                            id = GENRE_SECTION_PREFIX + genre,
                            label = genre,
                            items = loaded,
                        )
                }
            }
        }

    private val progressMap: StateFlow<Map<String, MediaProgress>> =
        audiobookshelfRepository
            .getAllProgressFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val episodeProgressMap: StateFlow<Map<String, MediaProgress>> =
        audiobookshelfRepository
            .getEpisodeProgressFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val personalizedSections: StateFlow<List<PersonalizedSection>> =
        combine(
                _personalizedSections,
                genreSections,
                progressMap,
                episodeProgressMap,
                hiddenEntries,
            ) { personalized, genres, progress, episodeProgress, hidden ->
                (personalized + genres).mapNotNull { section ->
                    val visible = hidden.visibleItems(section)
                    if (visible.isEmpty() && section.items.isNotEmpty()) return@mapNotNull null
                    val enriched = enrichItems(visible, progress, episodeProgress)
                    if (section.id == "continue-listening") {
                        section.copy(
                            items =
                                enriched.sortedByDescending {
                                    it.userMediaProgress?.lastUpdate ?: 0L
                                },
                        )
                    } else {
                        section.copy(items = enriched)
                    }
                }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            audiobookshelfRepository.currentSessionId.collect { sessionId ->
                if (sessionId != cachedSessionId) {
                    _personalizedSections.value = emptyList()
                    hiddenEntries.value = HiddenContinueEntries()
                    rewindJob?.cancel()
                    rewindInfo.value = null
                    resetGenreRows()
                    lastFullRefreshAt = 0L
                    cachedSessionId = sessionId
                }

                if (sessionId != null && audiobookshelfRepository.isAuthenticated.value) {
                    refreshLibraries()
                }
            }
        }

        viewModelScope.launch {
            var wasAuthenticated = false
            audiobookshelfRepository.isAuthenticated.collect { authenticated ->
                if (!wasAuthenticated && authenticated) {
                    refreshLibraries()
                }
                wasAuthenticated = authenticated
            }
        }

        viewModelScope.launch {
            audiobookshelfRepository.reconnected.collect {
                refreshJob?.cancel()
                refreshLibraries(force = true)
            }
        }

        viewModelScope.launch {
            socketManager.events.collect { event ->
                when (event) {
                    AbsSocketEvent.ProgressChanged -> scheduleShelfRefresh()
                    is AbsSocketEvent.ItemsChanged,
                    AbsSocketEvent.SeriesChanged -> scheduleFullRefresh()
                    AbsSocketEvent.AuthorsChanged,
                    is AbsSocketEvent.ItemRemoved,
                    is AbsSocketEvent.FeedChanged,
                    is AbsSocketEvent.ShareChanged -> Unit
                }
            }
        }

        viewModelScope.launch {
            genreRowsStore.cleared.collect {
                resetGenreRows()
                val activeLibraries = libraries.value
                if (activeLibraries.isNotEmpty()) ensureGenreLayout(activeLibraries)
            }
        }
    }

    private fun scheduleShelfRefresh() {
        shelfRefreshJob?.cancel()
        shelfRefreshJob = viewModelScope.launch {
            delay(2.seconds)
            val activeLibraries = libraries.value
            if (activeLibraries.isNotEmpty()) {
                refreshContinueListening(activeLibraries)
            }
        }
    }

    private fun scheduleFullRefresh() {
        fullRefreshJob?.cancel()
        fullRefreshJob = viewModelScope.launch {
            delay(2.seconds)
            refreshLibraries(force = true)
        }
    }

    fun refreshLibraries(force: Boolean = false) {
        if (refreshJob?.isActive == true) return

        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, error = null) }
            val cachedLibraries =
                withTimeoutOrNull(200.milliseconds) { libraries.first { it.isNotEmpty() } }
                    ?: libraries.value

            val refreshLibrariesDeferred =
                async(Dispatchers.IO) { audiobookshelfRepository.refreshLibraries() }

            val activeLibraries = cachedLibraries.ifEmpty {
                refreshLibrariesDeferred.await().getOrNull() ?: emptyList()
            }

            if (activeLibraries.isNotEmpty()) {
                val cachedViews = audiobookshelfRepository.personalizedCache.value
                val hasCachedSections = activeLibraries.all { cachedViews.containsKey(it.id) }
                if (hasCachedSections) {
                    _personalizedSections.value =
                        withContext(Dispatchers.Default) { buildSectionsFromViews(cachedViews) }
                    _uiState.update { it.copy(isRefreshing = false) }
                }

                ensureGenreLayout(activeLibraries)
                ensureRewindBanner()

                val cooldownMs =
                    if (socketManager.connectionState.value == WebSocketState.CONNECTED) {
                        SOCKET_CONNECTED_COOLDOWN_MS
                    } else {
                        FULL_REFRESH_COOLDOWN_MS
                    }
                val withinCooldown =
                    !force && System.currentTimeMillis() - lastFullRefreshAt < cooldownMs
                if (withinCooldown && hasCachedSections) {
                    refreshContinueListening(activeLibraries)
                } else {
                    lastFullRefreshAt = System.currentTimeMillis()
                    launch(Dispatchers.IO) { audiobookshelfRepository.refreshProgress() }
                    fetchPersonalizedIncrementally(libraryList = activeLibraries)
                }
                _uiState.update { it.copy(isRefreshing = false) }
            } else {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        error = context.getString(R.string.error_abs_no_libraries),
                    )
                }
            }
        }
    }

    private suspend fun fetchPersonalizedIncrementally(libraryList: List<Library>) =
        coroutineScope {
            val stateMutex = Mutex()
            val viewsByLibrary = mutableMapOf<String, List<PersonalizedView>>()

            suspend fun record(libraryId: String, views: List<PersonalizedView>) {
                stateMutex.withLock {
                    viewsByLibrary[libraryId] = views
                    val ordered = linkedMapOf<String, List<PersonalizedView>>()
                    for (library in libraryList) {
                        viewsByLibrary[library.id]?.let { ordered[library.id] = it }
                    }
                    val sections = buildSectionsFromViews(ordered)
                    if (sections.isNotEmpty()) {
                        _personalizedSections.value = sections
                        _uiState.update { it.copy(isRefreshing = false) }
                    }
                }
            }

            libraryList.forEach { library ->
                launch(Dispatchers.IO) {
                    audiobookshelfRepository
                        .getPersonalized(library.id)
                        .onSuccess { views -> record(library.id, views) }
                        .onFailure { error ->
                            Timber.e(
                                error,
                                "Failed to load personalized data for library ${library.id}",
                            )
                        }
                }
            }
        }

    private suspend fun refreshContinueListening(libraryList: List<Library>) = coroutineScope {
        val results =
            libraryList
                .map { library ->
                    async(Dispatchers.IO) {
                        audiobookshelfRepository
                            .getPersonalized(libraryId = library.id)
                            .getOrNull()
                            ?.let { library.id to it }
                    }
                }
                .awaitAll()
                .filterNotNull()
                .toMap()
        if (results.isEmpty()) return@coroutineScope

        val freshSections = buildSectionsFromViews(results)
        if (freshSections.isEmpty()) return@coroutineScope
        val freshById = freshSections.associateBy { it.id }

        _personalizedSections.update { current ->
            if (current.isEmpty()) {
                freshSections
            } else {
                val existingIds = current.map { it.id }.toSet()
                val missing = freshSections.filterNot { it.id in existingIds }
                missing + current.map { section -> freshById[section.id] ?: section }
            }
        }
    }

    private fun buildSectionsFromViews(
        viewsByLibrary: Map<String, List<PersonalizedView>>,
    ): List<PersonalizedSection> {
        val allSections = mutableMapOf<String, PersonalizedSection>()
        for ((_, views) in viewsByLibrary) {
            for (view in views) {
                if (view.type == "authors") continue
                if (view.type == "series") {
                    val series =
                        view.entities.mapNotNull { element ->
                            try {
                                json.decodeFromJsonElement(
                                    AudiobookshelfSeries.serializer(),
                                    element,
                                )
                            } catch (e: Exception) {
                                null
                            }
                        }
                    if (series.isEmpty()) continue
                    val existing = allSections[view.id]
                    allSections[view.id] =
                        existing?.copy(series = (existing.series + series).distinctBy { it.id })
                            ?: PersonalizedSection(
                                id = view.id,
                                label = view.label,
                                items = emptyList(),
                                series = series.distinctBy { it.id },
                            )
                    continue
                }
                val items =
                    view.entities.mapNotNull { element ->
                        try {
                            json.decodeFromJsonElement(LibraryItem.serializer(), element)
                        } catch (e: Exception) {
                            null
                        }
                    }
                if (items.isEmpty()) continue
                val existing = allSections[view.id]
                if (existing != null) {
                    allSections[view.id] =
                        existing.copy(
                            items =
                                (existing.items + items).distinctBy {
                                    it.id to it.recentEpisode?.id
                                },
                        )
                } else {
                    allSections[view.id] =
                        PersonalizedSection(
                            id = view.id,
                            label = view.label,
                            items = items.distinctBy { it.id to it.recentEpisode?.id },
                        )
                }
            }
        }
        return allSections.values.toList()
    }

    private fun ensureGenreLayout(libraryList: List<Library>) {
        val absUserId = currentConfig.value?.absUserId ?: return
        val scope = AbsGenreScope(absUserId, libraryList.map { it.id })
        val layoutReady = genreLayout.value.isNotEmpty() || genreLayoutJob?.isActive == true
        if (scope == genreScope && layoutReady) return
        resetGenreRows()
        genreScope = scope
        genreLayoutJob = viewModelScope.launch {
            try {
                val layout =
                    withContext(Dispatchers.IO) {
                        genreRowsStore.cachedLayout(scope)?.shuffled()
                            ?: genreRowsStore.buildLayout(scope)
                    }
                if (layout != null && genreScope == scope) genreLayout.value = layout
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load genre rows")
            }
        }
    }

    fun onGenreRowVisible(sectionId: String) {
        if (!sectionId.startsWith(GENRE_SECTION_PREFIX)) return
        val genre = sectionId.removePrefix(GENRE_SECTION_PREFIX)
        val scope = genreScope ?: return
        if (genre in genreItems.value || !genreLoadsInFlight.add(genre)) return
        viewModelScope.launch {
            val items =
                try {
                    withContext(Dispatchers.IO) { genreRowsStore.items(scope, genre) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load items for genre '$genre'")
                    null
                } finally {
                    genreLoadsInFlight.remove(genre)
                }
            if (genreScope != scope) return@launch
            genreItems.update { it + (genre to items.orEmpty()) }
            if (items != null && items.isEmpty()) {
                try {
                    withContext(Dispatchers.IO) { genreRowsStore.removeGenre(scope, genre) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to drop empty genre '$genre'")
                }
            }
        }
    }

    private fun resetGenreRows() {
        genreLayoutJob?.cancel()
        genreLayoutJob = null
        genreScope = null
        genreLoadsInFlight.clear()
        genreLayout.value = emptyList()
        genreItems.value = emptyMap()
    }

    private fun ensureRewindBanner() {
        if (!deviceFeatures.yearInReview) return
        val config = currentConfig.value ?: return
        val year = rewindStore.seasonYear()
        if (year == null) {
            rewindInfo.value = null
            return
        }
        val current = rewindInfo.value
        if (current != null && current.absUserId == config.absUserId && current.year == year) return
        if (rewindJob?.isActive == true) return
        rewindJob = viewModelScope.launch {
            rewindStore.stats(config.absUserId, year).collect { result ->
                val stats = result.getOrNull() ?: return@collect
                val hours = (stats.totalListeningTime / 3600).toInt()
                if (hours < 1 || currentConfig.value?.absUserId != config.absUserId) {
                    return@collect
                }
                rewindInfo.value =
                    RewindInfo(
                        absUserId = config.absUserId,
                        year = year,
                        hours = hours,
                        coverUrls =
                            (stats.booksWithCovers + stats.finishedBooksWithCovers).distinct().map {
                                "${config.imageBase}/api/items/$it/cover?width=$REWIND_COVER_PX"
                            },
                    )
            }
        }
    }

    fun dismissRewindBanner() {
        val info = rewindInfo.value ?: return
        rewindStore.dismissBanner(info.absUserId, info.year)
    }

    fun removeFromContinueListening(item: LibraryItem) {
        val key = continueListeningKey(item)
        hiddenEntries.update { it.copy(itemKeys = it.itemKeys + key) }
        viewModelScope.launch {
            audiobookshelfRepository
                .setContinueListeningHidden(item.id, item.recentEpisode?.id, hidden = true)
                .onSuccess {
                    _events.emit(
                        AbsHomeEvent.RemovedFromContinueListening(
                            undo = { restoreToContinueListening(item) },
                        ),
                    )
                    refreshContinueListening(libraries.value)
                    val stillListed =
                        _personalizedSections.value.any { section ->
                            section.id == CONTINUE_LISTENING_ID &&
                                section.items.any { continueListeningKey(it) == key }
                        }
                    if (!stillListed) {
                        hiddenEntries.update { it.copy(itemKeys = it.itemKeys - key) }
                    }
                }
                .onFailure {
                    hiddenEntries.update { it.copy(itemKeys = it.itemKeys - key) }
                    _events.emit(AbsHomeEvent.UpdateFailed)
                }
        }
    }

    private fun restoreToContinueListening(item: LibraryItem) {
        val key = continueListeningKey(item)
        viewModelScope.launch {
            audiobookshelfRepository
                .setContinueListeningHidden(item.id, item.recentEpisode?.id, hidden = false)
                .onSuccess {
                    hiddenEntries.update { it.copy(itemKeys = it.itemKeys - key) }
                    refreshContinueListening(libraries.value)
                }
                .onFailure { _events.emit(AbsHomeEvent.UpdateFailed) }
        }
    }

    fun hideSeriesFromContinueSeries(item: LibraryItem) {
        val seriesId = item.media.metadata.series?.firstOrNull()?.id ?: return
        hiddenEntries.update { it.copy(seriesIds = it.seriesIds + seriesId) }
        viewModelScope.launch {
            audiobookshelfRepository
                .setSeriesContinueListeningHidden(seriesId, hidden = true)
                .onSuccess {
                    _events.emit(
                        AbsHomeEvent.SeriesHidden(undo = { restoreSeries(seriesId) }),
                    )
                    refreshContinueListening(libraries.value)
                    val stillListed =
                        _personalizedSections.value.any { section ->
                            section.id == CONTINUE_SERIES_ID &&
                                section.items.any { it.continueSeriesId() == seriesId }
                        }
                    if (!stillListed) {
                        hiddenEntries.update { it.copy(seriesIds = it.seriesIds - seriesId) }
                    }
                }
                .onFailure {
                    hiddenEntries.update { it.copy(seriesIds = it.seriesIds - seriesId) }
                    _events.emit(AbsHomeEvent.UpdateFailed)
                }
        }
    }

    private fun restoreSeries(seriesId: String) {
        viewModelScope.launch {
            audiobookshelfRepository
                .setSeriesContinueListeningHidden(seriesId, hidden = false)
                .onSuccess {
                    hiddenEntries.update { it.copy(seriesIds = it.seriesIds - seriesId) }
                    refreshContinueListening(libraries.value)
                }
                .onFailure { _events.emit(AbsHomeEvent.UpdateFailed) }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    companion object {
        const val CONTINUE_LISTENING_ID = "continue-listening"
        const val CONTINUE_SERIES_ID = "continue-series"
        private const val GENRE_SECTION_PREFIX = "genre_"
        private const val REWIND_COVER_PX = 160
        private const val FULL_REFRESH_COOLDOWN_MS = 30_000L
        private const val SOCKET_CONNECTED_COOLDOWN_MS = 5 * 60_000L
        @Volatile private var lastFullRefreshAt = 0L
        @Volatile private var cachedSessionId: String? = null
    }

    private fun enrichItems(
        items: List<LibraryItem>,
        progressMap: Map<String, MediaProgress>,
        episodeProgressMap: Map<String, MediaProgress>,
    ): List<LibraryItem> {
        return items.map { item ->
            val episodeId = item.recentEpisode?.id
            if (episodeId != null) {
                val episodeProgress = episodeProgressMap[mediaProgressKey(item.id, episodeId)]
                if (item.userMediaProgress != episodeProgress) {
                    item.copy(userMediaProgress = episodeProgress)
                } else {
                    item
                }
            } else if (item.userMediaProgress != null) {
                item
            } else {
                progressMap[item.id]?.let { item.copy(userMediaProgress = it) } ?: item
            }
        }
    }
}

data class AudiobookshelfLibrariesUiState(
    val isRefreshing: Boolean = true,
    val error: String? = null,
)

sealed interface AbsHomeEvent {
    data class RemovedFromContinueListening(val undo: () -> Unit) : AbsHomeEvent

    data class SeriesHidden(val undo: () -> Unit) : AbsHomeEvent

    data object UpdateFailed : AbsHomeEvent
}

private data class RewindInfo(
    val absUserId: String,
    val year: Int,
    val hours: Int,
    val coverUrls: List<String>,
)

private data class HiddenContinueEntries(
    val itemKeys: Set<String> = emptySet(),
    val seriesIds: Set<String> = emptySet(),
) {
    fun visibleItems(section: PersonalizedSection): List<LibraryItem> =
        when {
            section.id == AudiobookshelfLibrariesViewModel.CONTINUE_LISTENING_ID &&
                itemKeys.isNotEmpty() ->
                section.items.filterNot { continueListeningKey(it) in itemKeys }
            section.id == AudiobookshelfLibrariesViewModel.CONTINUE_SERIES_ID &&
                seriesIds.isNotEmpty() ->
                section.items.filterNot { it.continueSeriesId() in seriesIds }
            else -> section.items
        }
}

private fun continueListeningKey(item: LibraryItem): String =
    "${item.id}_${item.recentEpisode?.id.orEmpty()}"

internal fun LibraryItem.continueSeriesId(): String? = media.metadata.series?.firstOrNull()?.id
