package com.makd.afinity.ui.audiobookshelf.libraries

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.MediaProgress
import com.makd.afinity.data.repository.AudiobookshelfConfig
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.data.websocket.WebSocketState
import com.makd.afinity.navigation.AudiobookshelfLibraryKey
import com.makd.afinity.ui.admin.abs.AbsLibraryController
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectIndexed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

private data class AbsItemQuery(
    val sort: AbsSortState<AbsItemSort>,
    val filters: AbsFilters,
    val ignorePrefix: Boolean,
    val orderVersion: Int,
)

@HiltViewModel(assistedFactory = AudiobookshelfLibraryViewModel.Factory::class)
class AudiobookshelfLibraryViewModel
@AssistedInject
constructor(
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
    private val preferencesRepository: PreferencesRepository,
    adminFactory: AbsLibraryController.Factory,
    @param:Assisted private val navKey: AudiobookshelfLibraryKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AudiobookshelfLibraryKey): AudiobookshelfLibraryViewModel
    }

    val libraryId: String = navKey.libraryId
    val libraryName: String = navKey.libraryName

    val admin: AbsLibraryController = adminFactory.create(viewModelScope, navKey.libraryId)

    val currentConfig: StateFlow<AudiobookshelfConfig?> = audiobookshelfRepository.currentConfig

    private val _isRefreshing = MutableStateFlow(true)

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    private val _selectedLetter = MutableStateFlow<String?>(null)
    val selectedLetter: StateFlow<String?> = _selectedLetter.asStateFlow()

    private val _sort = MutableStateFlow(AbsSortState(AbsItemSort.TITLE))
    val sort: StateFlow<AbsSortState<AbsItemSort>> = _sort.asStateFlow()

    private val _filters = MutableStateFlow(AbsFilters())
    val filters: StateFlow<AbsFilters> = _filters.asStateFlow()

    private val ignorePrefix = MutableStateFlow(false)

    private val orderVersion = MutableStateFlow(0)

    private val items: StateFlow<List<LibraryItem>> =
        audiobookshelfRepository
            .getLibraryItemsFlow(libraryId)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isPodcastLibrary: StateFlow<Boolean> =
        items
            .map { list -> list.firstOrNull()?.mediaType == "podcast" }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val filterOptions: StateFlow<AbsFilterOptions> =
        items
            .map(::buildAbsFilterOptions)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AbsFilterOptions())

    val isLoading: StateFlow<Boolean> =
        combine(items, _isRefreshing) { loaded, refreshing -> refreshing && loaded.isEmpty() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val progressMap: StateFlow<Map<String, MediaProgress>> =
        audiobookshelfRepository
            .getAllProgressFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val query =
        combine(_sort, _filters, ignorePrefix, orderVersion) { sort, filters, prefix, version ->
            AbsItemQuery(sort, filters, prefix, version)
        }

    val display: StateFlow<AbsDisplay<LibraryItem>> =
        combine(items, _selectedLetter, progressMap, query) { loaded, letter, progress, query ->
                val byLetter =
                    if (letter == null) {
                        loaded
                    } else {
                        loaded.filter { item ->
                            val firstChar =
                                item.media.metadata.title?.firstOrNull()?.uppercase() ?: ""
                            if (letter == "#") {
                                firstChar.isNotEmpty() && !firstChar[0].isLetter()
                            } else {
                                firstChar == letter
                            }
                        }
                    }
                val isPodcast = loaded.firstOrNull()?.mediaType == "podcast"
                val sort =
                    if (query.sort.sort.availableFor(isPodcast)) query.sort
                    else AbsSortState(AbsItemSort.TITLE)
                AbsDisplay(
                    items =
                        enrichItems(byLetter, progress)
                            .filteredForAbs(query.filters, startedPodcastIds(progress))
                            .sortedForAbs(sort, query.ignorePrefix),
                    orderVersion = query.orderVersion,
                    letter = letter,
                )
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AbsDisplay())

    init {
        viewModelScope.launch(Dispatchers.Default) {
            val socketLive = socketManager.connectionState.value == WebSocketState.CONNECTED
            refreshItems(force = !socketLive)
        }
        viewModelScope.launch {
            try {
                _sort.value =
                    decodeAbsSort(preferencesRepository.getAbsSort(libraryId), AbsItemSort.TITLE)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to load Audiobookshelf sort for $libraryId")
            }
        }
        viewModelScope.launch(Dispatchers.Default) {
            audiobookshelfRepository.observeSortingIgnorePrefix().collectIndexed { index, value ->
                ignorePrefix.value = value
                if (index > 0) refreshItems(force = true)
            }
        }
    }

    fun retry() {
        if (_isRefreshing.value) return
        _isRefreshing.value = true
        viewModelScope.launch(Dispatchers.Default) { refreshItems(force = true) }
    }

    private suspend fun refreshItems(force: Boolean) {
        val error =
            audiobookshelfRepository.refreshLibraryItems(libraryId, force = force).exceptionOrNull()
        if (error != null) {
            Timber.e(error, "Failed to load items for library $libraryId")
        }
        _loadFailed.value =
            error != null &&
                audiobookshelfRepository.getLibraryItemsFlow(libraryId).first().isEmpty()
        _isRefreshing.value = false
    }

    fun onLetterSelected(letter: String) {
        _selectedLetter.value = if (_selectedLetter.value == letter) null else letter
    }

    fun clearLetterFilter() {
        _selectedLetter.value = null
    }

    fun setSort(sort: AbsItemSort, descending: Boolean) {
        val current = _sort.value
        if (current.sort == sort && current.descending == descending) return
        val state = AbsSortState(sort, descending, randomSeed = Random.nextLong())
        _sort.value = state
        orderVersion.update { it + 1 }
        viewModelScope.launch {
            try {
                preferencesRepository.setAbsSort(libraryId, state.encode())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to save Audiobookshelf sort for $libraryId")
            }
        }
    }

    fun setFilters(filters: AbsFilters) {
        if (_filters.value == filters) return
        _filters.value = filters
        orderVersion.update { it + 1 }
    }

    fun clearFilters() {
        setFilters(AbsFilters())
    }

    private fun enrichItems(
        items: List<LibraryItem>,
        progressMap: Map<String, MediaProgress>,
    ): List<LibraryItem> {
        if (progressMap.isEmpty()) return items
        return items.map { item ->
            if (item.userMediaProgress != null) item
            else progressMap[item.id]?.let { item.copy(userMediaProgress = it) } ?: item
        }
    }
}
