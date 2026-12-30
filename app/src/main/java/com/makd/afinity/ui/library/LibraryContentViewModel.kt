package com.makd.afinity.ui.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.cachedIn
import androidx.paging.filter
import com.makd.afinity.R
import com.makd.afinity.data.manager.AdminChangeBroadcaster
import com.makd.afinity.data.manager.AdminChangeKind
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.manager.DownloadPermissions
import com.makd.afinity.data.manager.MediaChangeManager
import com.makd.afinity.data.manager.putFrom
import com.makd.afinity.data.manager.resolveChangedItems
import com.makd.afinity.data.models.CustomHomeSection
import com.makd.afinity.data.models.CustomSectionItemType
import com.makd.afinity.data.models.CustomSectionSourceType
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.BookLibraryComposition
import com.makd.afinity.data.models.media.LibraryFilterOptions
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.galleryItemTypes
import com.makd.afinity.data.paging.JellyfinItemsPagingSource
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.home.CustomHomeSectionsRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.data.store.withUserDataOverlay
import com.makd.afinity.navigation.CustomSectionContentKey
import com.makd.afinity.navigation.FolderContentKey
import com.makd.afinity.navigation.LibraryContentKey
import com.makd.afinity.navigation.LibraryContentSource
import com.makd.afinity.navigation.StudioContentKey
import com.makd.afinity.ui.components.EpisodeSelection
import com.makd.afinity.ui.item.delegates.ItemUserDataDelegate
import com.makd.afinity.util.ItemIds
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = LibraryContentViewModel.Factory::class)
class LibraryContentViewModel
@AssistedInject
constructor(
    @param:ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val appDataRepository: AppDataRepository,
    private val adminChangeBroadcaster: AdminChangeBroadcaster,
    private val mediaChangeManager: MediaChangeManager,
    private val preferencesRepository: PreferencesRepository,
    private val customHomeSectionsRepository: CustomHomeSectionsRepository,
    private val downloadRepository: DownloadRepository,
    private val userDataRepository: UserDataRepository,
    private val itemUserDataDelegate: ItemUserDataDelegate,
    private val downloadPermissions: DownloadPermissions,
    private val itemStore: ItemStore,
    private val deviceFeatures: DeviceFeatures,
    selectionFactory: LibrarySelectionController.Factory,
    @param:Assisted private val navKey: LibraryContentSource,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: LibraryContentSource): LibraryContentViewModel
    }

    val selection: LibrarySelectionController = selectionFactory.create(viewModelScope)

    val isDownloadAllowedByServer: StateFlow<Boolean> = downloadPermissions.isAllowedByServer

    val canDownloadOnNetwork: StateFlow<Boolean> = downloadPermissions.isAllowedOnNetwork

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

    fun selectEpisode(episode: AfinityEpisode) = episodeSelection.select(episode)

    fun clearSelectedEpisode() = episodeSelection.clear()

    fun toggleEpisodeFavorite(episode: AfinityEpisode) = episodeSelection.toggleFavorite(episode)

    fun toggleEpisodeWatchlist(episode: AfinityEpisode) = episodeSelection.toggleWatchlist(episode)

    fun toggleEpisodeWatched(episode: AfinityEpisode) = episodeSelection.toggleWatched(episode)

    private val libraryId: String? = (navKey as? LibraryContentKey)?.libraryId
    private val libraryName: String? = (navKey as? LibraryContentKey)?.libraryName
    private val studioName: String? = (navKey as? StudioContentKey)?.studioName
    private val sectionId: String? = (navKey as? CustomSectionContentKey)?.sectionId
    private val folderId: String? = (navKey as? FolderContentKey)?.folderId
    private val folderName: String? = (navKey as? FolderContentKey)?.folderName
    private val browseParentId: UUID? = (folderId ?: libraryId)?.let { UUID.fromString(it) }
    private val isGalleryFolder: Boolean = (navKey as? FolderContentKey)?.gallery ?: false
    private var isMixedLibrary = false

    private var customSection: CustomHomeSection? = null
    private var sectionParentId: UUID? = null
    private var sectionStudios: List<String> = emptyList()
    private var sectionItemTypes: List<String>? = null
    private var currentLibraryPagingSource: PagingSource<*, AfinityItem>? = null
    private var bookComposition: BookLibraryComposition? = null

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val filtersKey = "library_filters_${libraryId ?: studioName ?: "content"}"
    private val sortKey = "library_sort_${libraryId ?: studioName ?: "content"}"

    private val _uiState =
        MutableStateFlow(
            LibraryContentUiState(
                libraryId = libraryId?.let { UUID.fromString(it) },
                libraryName =
                    folderName ?: (libraryName ?: studioName ?: "Content").replace("%2F", "/"),
                isStudioMode = studioName != null,
                filtersLocked = sectionId != null || folderId != null,
            ),
        )
    val uiState: StateFlow<LibraryContentUiState> = _uiState.asStateFlow()

    private var pagingCacheJob: Job? = null

    private fun newPagingCacheScope(): CoroutineScope {
        pagingCacheJob?.cancel()
        val job = SupervisorJob(viewModelScope.coroutineContext[Job])
        pagingCacheJob = job
        return CoroutineScope(viewModelScope.coroutineContext + job)
    }

    private fun applyUpdatesToPagingFlow(
        baseFlow: Flow<PagingData<AfinityItem>>,
    ): Flow<PagingData<AfinityItem>> {
        val cacheScope = newPagingCacheScope()
        return baseFlow
            .cachedIn(cacheScope)
            .withUserDataOverlay(appDataRepository.userDataOverlay, itemStore)
            .combine(removedItemIds) { pagingData, removed ->
                pagingData.filter { item ->
                    item.id !in removed && matchesStatusFilters(item, currentFilters)
                }
            }
            .cachedIn(cacheScope)
    }

    private fun refreshItems() {
        currentLibraryPagingSource?.invalidate() ?: loadItems()
    }

    private fun removesDeletedItemsLocally(): Boolean = libraryType != CollectionType.BoxSets

    private fun String.toItemUuid(): UUID? =
        ItemIds.canonical(this)?.let { canonical ->
            try {
                UUID.fromString(canonical)
            } catch (_: IllegalArgumentException) {
                null
            }
        }

    private fun markRemoved(rawIds: List<String>) {
        val ids = rawIds.mapNotNull { it.toItemUuid() }.toSet()
        if (ids.isEmpty()) return
        removedItemIds.update { it + ids }
        selection.forget(ids)
    }

    private fun matchesStatusFilters(item: AfinityItem, filters: LibraryFilters): Boolean {
        val requiredPlayed =
            when {
                filters.played && !filters.unplayed -> true
                filters.unplayed && !filters.played -> false
                else -> null
            }
        if (requiredPlayed != null && item.played != requiredPlayed) return false
        if (filters.favorites && !item.favorite) return false
        if (filters.watchlist && !item.liked) return false
        return true
    }

    private val _pagingData = MutableStateFlow<Flow<PagingData<AfinityItem>>>(emptyFlow())
    val pagingData: StateFlow<Flow<PagingData<AfinityItem>>> = _pagingData.asStateFlow()

    private val removedItemIds = MutableStateFlow<Set<UUID>>(emptySet())

    private var currentSortBy = SortBy.NAME

    private var currentSortDescending = false

    var savedGridIndex: Int = 0
    var savedGridOffset: Int = 0

    private var libraryType: CollectionType? = null

    private var filterOptionsJob: Job? = null
    private var libraryChangeRefreshJob: Job? = null

    private var currentFilters = LibraryFilters()

    init {
        viewModelScope.launch {
            appDataRepository.isInitialDataLoaded.collect { isLoaded ->
                if (isLoaded) {
                    loadLibraryContent()
                } else {
                    selection.end()
                    filterOptionsJob?.cancel()
                    filterOptionsJob = null
                    _uiState.update {
                        it.copy(
                            isLoading = true,
                            error = null,
                            userProfileImageUrl = null,
                            filterOptions = LibraryFilterOptions(),
                            isLoadingFilterOptions = false,
                        )
                    }
                    pagingCacheJob?.cancel()
                    pagingCacheJob = null
                    _pagingData.value = emptyFlow()
                }
            }
        }
        viewModelScope.launch {
            appDataRepository.userProfileImageUrl.collect { url ->
                _uiState.update { it.copy(userProfileImageUrl = url) }
            }
        }
        viewModelScope.launch {
            appDataRepository.userName.collect { name ->
                _uiState.update { it.copy(userName = name) }
            }
        }
        viewModelScope.launch {
            adminChangeBroadcaster.changes.collect { change ->
                if (change.kind == AdminChangeKind.METADATA) refreshItems()
            }
        }

        viewModelScope.launch {
            adminChangeBroadcaster.itemDeleted.collect { event ->
                markRemoved(listOf(event.itemId))
                val isMovieOrSeries = event.isMovie != null
                if (!isMovieOrSeries || !removesDeletedItemsLocally()) refreshItems()
            }
        }

        viewModelScope.launch {
            appDataRepository.lastResyncAt.drop(1).collect {
                val source = currentLibraryPagingSource as? JellyfinItemsPagingSource
                if (source != null && !source.hasChangedSinceLoad()) {
                    Timber.d("Content resync — $libraryName unchanged, keeping loaded pages")
                    return@collect
                }
                Timber.d("Content resync — refreshing $libraryName")
                refreshItems()
            }
        }

        viewModelScope.launch { mediaChangeManager.itemsRemoved.collect { markRemoved(it) } }

        viewModelScope.launch {
            mediaChangeManager.itemsAdded.collect { rawIds ->
                val ids = rawIds.mapNotNull { it.toItemUuid() }.toSet()
                if (ids.isNotEmpty()) removedItemIds.update { it - ids }
            }
        }

        viewModelScope.launch {
            mediaChangeManager.libraryContentChanges.collect { event ->
                if (event.removalOnly && removesDeletedItemsLocally()) {
                    Timber.d("Library content changed (${event.reason}) — removed in $libraryName")
                    return@collect
                }
                libraryChangeRefreshJob?.cancel()
                libraryChangeRefreshJob = launch {
                    delay(2.seconds)
                    Timber.d("Library content changed (${event.reason}) — refreshing $libraryName")
                    refreshItems()
                }
            }
        }

        viewModelScope.launch {
            mediaChangeManager.libraryMetadataChanges.collect { event ->
                val source = currentLibraryPagingSource as? JellyfinItemsPagingSource
                if (source?.hasTotalChanged() == true) {
                    Timber.d("Item total changed (${event.reason}) — refreshing $libraryName")
                    refreshItems()
                }
            }
        }

        viewModelScope.launch {
            mediaChangeManager.mediaChanges.collect { event ->
                val resolved =
                    event.resolveChangedItems(
                        mediaRepository = mediaRepository,
                        heldItem = { id -> itemStore.get(id) as? AfinityItem },
                    )
                if (resolved.isNotEmpty()) {
                    itemStore.putFrom(event, resolved)
                }
            }
        }
    }

    private suspend fun determineLibraryType(): CollectionType {
        if (studioName != null) {
            Timber.d("Studio mode: using Mixed collection type")
            return CollectionType.Mixed
        }

        if (folderId != null) {
            return CollectionType.Mixed
        }

        return try {
            val library =
                mediaRepository.libraries.first().find { it.id.toString() == libraryId }
                    ?: mediaRepository.getLibraries().find { it.id.toString() == libraryId }
            Timber.d("Library '$libraryName' has type: ${library?.type}")
            isMixedLibrary = library?.type == CollectionType.Mixed
            library?.type ?: CollectionType.Mixed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to determine library type, falling back to name detection")
            val name = libraryName ?: ""
            when {
                name.contains("TV", ignoreCase = true) ||
                    name.contains("Shows", ignoreCase = true) ||
                    name.contains("Series", ignoreCase = true) -> CollectionType.TvShows

                name.contains("Movie", ignoreCase = true) -> CollectionType.Movies
                else -> CollectionType.Mixed
            }
        }
    }

    private fun loadItems() {
        val type = libraryType ?: return
        _pagingData.value = applyUpdatesToPagingFlow(itemsFlow(type, letter = null))
    }

    private fun itemsFlow(
        type: CollectionType,
        letter: String?,
    ): Flow<PagingData<AfinityItem>> {
        val composition = bookComposition
        if (composition != null && composition != BookLibraryComposition.BOOKS) {
            return mediaRepository.getBookLibraryPaging(
                parentId = browseParentId,
                composition = composition,
                sortBy = currentSortBy,
                sortDescending = currentSortDescending,
                filters = currentFilters,
                nameStartsWith = if (letter == "#") "0" else letter,
                onSourceCreated = { source -> currentLibraryPagingSource = source },
            )
        }
        return mediaRepository.getItemsPaging(
            parentId = sectionParentId ?: browseParentId,
            libraryType = type,
            sortBy = currentSortBy,
            sortDescending = currentSortDescending,
            filters = currentFilters,
            nameStartsWith = letter.takeUnless { it == "#" },
            nameLessThan = "A".takeIf { letter == "#" },
            studioNames = sectionStudios.ifEmpty { listOfNotNull(studioName) },
            includeItemTypes = browseItemTypes(),
            recursive = !isFolderBrowse(),
            placeholders = !isGallery(),
            onSourceCreated = { source -> currentLibraryPagingSource = source },
        )
    }

    private suspend fun detectBookComposition(): BookLibraryComposition =
        mediaRepository.getBookLibraryCompositionResult(browseParentId).getOrElse { e ->
            Timber.w(e, "Could not detect what $libraryName holds; showing books and audiobooks")
            BookLibraryComposition.MIXED
        }

    private fun isFolderBrowse(): Boolean = folderId != null || isMixedLibrary

    private fun isGallery(): Boolean = isGalleryFolder || libraryType in CollectionType.gallery

    private fun browseItemTypes(): List<String>? =
        when {
            isGalleryFolder -> GALLERY_FOLDER_ITEM_TYPES
            isFolderBrowse() -> FOLDER_ITEM_TYPES
            libraryType in CollectionType.gallery -> galleryItemTypes(currentFilters.formats)
            else -> sectionItemTypes
        }

    private fun sectionLibraryType(): CollectionType {
        val types = customSection?.itemTypes.orEmpty()
        return when (types.singleOrNull()) {
            CustomSectionItemType.MOVIE -> CollectionType.Movies
            CustomSectionItemType.SERIES -> CollectionType.TvShows
            CustomSectionItemType.BOX_SET -> CollectionType.BoxSets
            else -> CollectionType.Mixed
        }
    }

    private suspend fun resolveCustomSection(id: String): CustomHomeSection? {
        val section = customHomeSectionsRepository.get(id)
        if (section == null) {
            Timber.w("Custom section $id no longer exists")
            return null
        }
        customSection = section

        val sourceId =
            if (section.sourceType.usesItemIds) {
                runCatching { UUID.fromString(section.primarySourceValue.orEmpty()) }.getOrNull()
            } else null

        sectionParentId = sourceId
        sectionStudios =
            if (section.sourceType == CustomSectionSourceType.STUDIO) section.sourceValues
            else emptyList()
        sectionItemTypes = section.includeItemTypes.takeIf { it.isNotEmpty() }

        currentFilters =
            when (section.sourceType) {
                CustomSectionSourceType.GENRE ->
                    section.filters.copy(genres = section.filters.genres + section.sourceValues)
                CustomSectionSourceType.TAG ->
                    section.filters.copy(tags = section.filters.tags + section.sourceValues)
                else -> section.filters
            }
        currentSortBy = section.sortBy
        currentSortDescending = section.sortDescending
        return section
    }

    private fun loadLibraryContent() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            try {
                val section = sectionId?.let { resolveCustomSection(it) }
                if (sectionId != null && section == null) {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            error = context.getString(R.string.error_content_unavailable_server),
                        )
                    return@launch
                }

                val type = if (section != null) sectionLibraryType() else determineLibraryType()
                libraryType = type
                bookComposition =
                    if (type == CollectionType.Books && section == null && !isFolderBrowse()) {
                        detectBookComposition()
                    } else {
                        null
                    }

                if (section == null) {
                    val sort = loadPersistedSort()
                    currentSortBy = sort.sortBy
                    currentSortDescending = sort.descending
                    currentFilters =
                        if (isFolderBrowse()) LibraryFilters() else loadPersistedFilters()
                    if (
                        bookComposition != BookLibraryComposition.MIXED &&
                            type !in CollectionType.gallery
                    ) {
                        currentFilters = currentFilters.copy(formats = emptySet())
                    }
                }

                _uiState.value =
                    _uiState.value.copy(
                        libraryName = section?.title ?: _uiState.value.libraryName,
                        libraryType = type,
                        bookComposition = bookComposition,
                        booksUnsupported =
                            !deviceFeatures.books &&
                                bookComposition == BookLibraryComposition.BOOKS,
                        isGallery = isGallery(),
                        filtersLocked = sectionId != null || isFolderBrowse(),
                        currentSortBy = currentSortBy,
                        currentSortDescending = currentSortDescending,
                        currentFilters = currentFilters,
                        isLoading = false,
                    )

                loadItems()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load library content")
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        error = context.getString(R.string.error_content_unavailable_server),
                    )
            }
        }
    }

    private suspend fun loadPersistedFilters(): LibraryFilters =
        preferencesRepository.getStringPreference(filtersKey)?.let { stored ->
            runCatching { json.decodeFromString(LibraryFilters.serializer(), stored) }.getOrNull()
        } ?: LibraryFilters()

    private suspend fun loadPersistedSort(): LibrarySort =
        preferencesRepository.getStringPreference(sortKey)?.let { stored ->
            runCatching { json.decodeFromString(LibrarySort.serializer(), stored) }.getOrNull()
        }
            ?: LibrarySort(
                sortBy = preferencesRepository.getDefaultSortBy(),
                descending = preferencesRepository.getSortDescending(),
            )

    fun ensureFilterOptionsLoaded() {
        if (sectionId != null || filterOptionsJob?.isActive == true) return
        if (_uiState.value.filterOptions != LibraryFilterOptions()) return

        filterOptionsJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingFilterOptions = true)
            try {
                val type = libraryType ?: determineLibraryType()
                val options =
                    mediaRepository.getFilterOptions(
                        parentId = browseParentId,
                        libraryType = type,
                        includeItemTypes =
                            when (bookComposition) {
                                BookLibraryComposition.AUDIOBOOKS -> listOf("AUDIO_BOOK")
                                BookLibraryComposition.MIXED -> listOf("BOOK", "AUDIO_BOOK")
                                else -> emptyList()
                            },
                    )
                _uiState.value = _uiState.value.copy(filterOptions = options)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load filter options")
            } finally {
                _uiState.value = _uiState.value.copy(isLoadingFilterOptions = false)
            }
        }
    }

    fun updateFilters(filters: LibraryFilters) {
        if (sectionId != null) return
        if (currentFilters != filters) {
            currentFilters = filters
            _uiState.value = _uiState.value.copy(currentFilters = currentFilters)
            viewModelScope.launch {
                preferencesRepository.setStringPreference(
                    filtersKey,
                    if (filters.isEmpty) null
                    else json.encodeToString(LibraryFilters.serializer(), filters),
                )
            }
            if (_uiState.value.selectedLetter != null) {
                scrollToLetterInternal(_uiState.value.selectedLetter!!)
            } else {
                loadItems()
            }
        }
    }

    fun updateSort(sortBy: SortBy, descending: Boolean) {
        if (currentSortBy != sortBy || currentSortDescending != descending) {
            currentSortBy = sortBy
            currentSortDescending = descending
            if (sectionId == null) {
                viewModelScope.launch {
                    preferencesRepository.setStringPreference(
                        sortKey,
                        json.encodeToString(
                            LibrarySort.serializer(),
                            LibrarySort(sortBy, descending),
                        ),
                    )
                }
            }
            val letter = _uiState.value.selectedLetter.takeIf { sortBy == SortBy.NAME }
            _uiState.value =
                _uiState.value.copy(
                    currentSortBy = currentSortBy,
                    currentSortDescending = currentSortDescending,
                    selectedLetter = letter,
                )
            if (letter != null) scrollToLetterInternal(letter) else loadItems()
        }
    }

    fun resolveVideoPlayback(video: AfinityVideo, onResolved: (String, Long) -> Unit) {
        viewModelScope.launch {
            val detailed =
                try {
                    mediaRepository.getItemById(video.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load video ${video.id}")
                    null
                } ?: video
            val mediaSourceId = detailed.sources.firstOrNull()?.id
            if (mediaSourceId == null) {
                Timber.w("Video has no playable source: ${video.name}")
                return@launch
            }
            onResolved(mediaSourceId, detailed.playbackPositionTicks / 10000)
        }
    }

    fun scrollToLetter(letter: String) {
        if (_uiState.value.selectedLetter == letter) {
            clearLetterFilter()
            return
        }
        scrollToLetterInternal(letter)
    }

    private fun scrollToLetterInternal(letter: String) {
        viewModelScope.launch {
            try {
                val type = libraryType ?: return@launch

                _uiState.value = _uiState.value.copy(selectedLetter = letter)

                _pagingData.value = applyUpdatesToPagingFlow(itemsFlow(type, letter = letter))

                Timber.d("Alphabet scroll: Created new paging source for letter '$letter'")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to scroll to letter $letter")
            }
        }
    }

    fun clearLetterFilter() {
        _uiState.value = _uiState.value.copy(selectedLetter = null)
        loadItems()
    }
}

data class LibraryContentUiState(
    val libraryId: UUID?,
    val libraryName: String,
    val libraryType: CollectionType? = null,
    val bookComposition: BookLibraryComposition? = null,
    val booksUnsupported: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val userProfileImageUrl: String? = null,
    val userName: String? = null,
    val currentSortBy: SortBy = SortBy.NAME,
    val currentSortDescending: Boolean = false,
    val currentFilters: LibraryFilters = LibraryFilters(),
    val filterOptions: LibraryFilterOptions = LibraryFilterOptions(),
    val isLoadingFilterOptions: Boolean = false,
    val isStudioMode: Boolean = false,
    val selectedLetter: String? = null,
    val filtersLocked: Boolean = false,
    val isGallery: Boolean = false,
)

@Serializable private data class LibrarySort(val sortBy: SortBy, val descending: Boolean)

private val FOLDER_ITEM_TYPES = listOf("FOLDER", "MOVIE", "SERIES", "VIDEO")

private val GALLERY_FOLDER_ITEM_TYPES = listOf("FOLDER", "PHOTO_ALBUM", "PHOTO", "VIDEO")
