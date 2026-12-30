package com.makd.afinity.ui.audiobookshelf.item

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteResult
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadInfo
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadStatus
import com.makd.afinity.data.models.audiobookshelf.AbsFeedKind
import com.makd.afinity.data.models.audiobookshelf.AbsFeedTarget
import com.makd.afinity.data.models.audiobookshelf.AbsItemScanResult
import com.makd.afinity.data.models.audiobookshelf.AbsRequestException
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.models.audiobookshelf.AudibleRating
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.models.audiobookshelf.BookChapter
import com.makd.afinity.data.models.audiobookshelf.EpisodeSort
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.ListeningSession
import com.makd.afinity.data.models.audiobookshelf.MediaProgress
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisodeOrder
import com.makd.afinity.data.models.audiobookshelf.PodcastUpNext
import com.makd.afinity.data.models.audiobookshelf.SeriesItem
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.repository.AbsItemFilter
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsDownloadRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.data.websocket.WebSocketState
import com.makd.afinity.navigation.AudiobookshelfItemKey
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import com.makd.afinity.ui.admin.abs.AbsPodcastController
import com.makd.afinity.ui.admin.abs.AbsRssFeedController
import com.makd.afinity.ui.admin.abs.AbsSendEbookController
import com.makd.afinity.ui.admin.abs.AbsShareController
import com.makd.afinity.util.NetworkConnectivityMonitor
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.HttpURLConnection
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel(assistedFactory = AudiobookshelfItemViewModel.Factory::class)
class AudiobookshelfItemViewModel
@AssistedInject
constructor(
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val absDownloadRepository: AbsDownloadRepository,
    private val offlineModeManager: OfflineModeManager,
    private val preferencesRepository: PreferencesRepository,
    private val networkMonitor: NetworkConnectivityMonitor,
    private val playbackManager: AudiobookshelfPlaybackManager,
    private val socketManager: AudiobookshelfSocketManager,
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfPlayer: AudiobookshelfPlayer,
    deviceFeatures: DeviceFeatures,
    rssFeedFactory: AbsRssFeedController.Factory,
    sendEbookFactory: AbsSendEbookController.Factory,
    podcastFactory: AbsPodcastController.Factory,
    shareFactory: AbsShareController.Factory,
    @param:Assisted private val navKey: AudiobookshelfItemKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AudiobookshelfItemKey): AudiobookshelfItemViewModel
    }

    val itemId: String = navKey.itemId

    val rssFeed: AbsRssFeedController =
        rssFeedFactory.create(viewModelScope, AbsFeedTarget(AbsFeedKind.ITEM, navKey.itemId))

    val sendEbook: AbsSendEbookController = sendEbookFactory.create(viewModelScope, navKey.itemId)

    val podcast: AbsPodcastController = podcastFactory.create(viewModelScope, navKey.itemId)

    val share: AbsShareController = shareFactory.create(viewModelScope, navKey.itemId)

    private val _uiState = MutableStateFlow(AudiobookshelfItemUiState())
    val uiState: StateFlow<AudiobookshelfItemUiState> = _uiState.asStateFlow()

    private val _item = MutableStateFlow<LibraryItem?>(null)
    val item: StateFlow<LibraryItem?> = _item.asStateFlow()

    private val _audibleRating = MutableStateFlow<AudibleRating?>(null)
    val audibleRating: StateFlow<AudibleRating?> = _audibleRating.asStateFlow()

    private val _authorDetails = MutableStateFlow<AuthorDetails?>(null)
    val authorDetails: StateFlow<AuthorDetails?> = _authorDetails.asStateFlow()

    private val _listening = MutableStateFlow<ListeningSummary?>(null)
    val listening: StateFlow<ListeningSummary?> = _listening.asStateFlow()

    private val _recommendationRows = MutableStateFlow<List<RecommendationRow>>(emptyList())
    val recommendationRows: StateFlow<List<RecommendationRow>> =
        _recommendationRows
            .combine(audiobookshelfRepository.getAllProgressFlow()) { rows, progressMap ->
                if (rows.isEmpty()) rows
                else
                    rows.map { row ->
                        row.copy(
                            items =
                                row.items.map { entry ->
                                    progressMap[entry.id]?.let {
                                        entry.copy(userMediaProgress = it)
                                    } ?: entry
                                },
                        )
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var authorRequested = false
    private var listeningRequested = false
    private var recommendationsRequested = false

    val progress: StateFlow<MediaProgress?> =
        audiobookshelfRepository
            .getProgressForItemFlow(itemId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val episodeProgressMap: StateFlow<Map<String, MediaProgress>> =
        audiobookshelfRepository
            .getEpisodeProgressMapFlow(itemId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val currentConfig = audiobookshelfRepository.currentConfig

    val isOffline: StateFlow<Boolean> =
        offlineModeManager.isOffline.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            false,
        )

    val canDownload: StateFlow<Boolean> =
        if (deviceFeatures.downloads) {
            preferencesRepository
                .getDownloadWifiOnlyFlow()
                .combine(networkMonitor.isOnWifiFlow) { wifiOnly, onWifi -> !wifiOnly || onWifi }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
        } else {
            MutableStateFlow(false)
        }

    val downloadInfo: StateFlow<AbsDownloadInfo?> =
        absDownloadRepository
            .getActiveDownloadsFlow()
            .combine(absDownloadRepository.getCompletedDownloadsFlow()) { active, completed ->
                (active + completed).find { it.libraryItemId == itemId && it.episodeId == null }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val episodeDownloadMap: StateFlow<Map<String, AbsDownloadInfo>> =
        absDownloadRepository
            .getActiveDownloadsFlow()
            .combine(absDownloadRepository.getCompletedDownloadsFlow()) { active, completed ->
                (active + completed)
                    .filter { it.libraryItemId == itemId && it.episodeId != null }
                    .associateBy { it.episodeId!! }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val detailLayout: StateFlow<DetailLayout?> =
        preferencesRepository
            .getDetailLayoutFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _episodeSort = MutableStateFlow(EpisodeSort.Default)
    val episodeSort: StateFlow<EpisodeSort> = _episodeSort.asStateFlow()

    private val availableEpisodes: StateFlow<List<PodcastEpisode>> =
        combine(
                _uiState.map { it.episodes }.distinctUntilChanged(),
                isOffline,
                episodeDownloadMap,
            ) { episodes, offline, downloads ->
                if (offline) {
                    episodes.filter { downloads[it.id]?.status == AbsDownloadStatus.COMPLETED }
                } else {
                    episodes
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sortedEpisodes: StateFlow<List<PodcastEpisode>> =
        combine(availableEpisodes, _episodeSort) { episodes, sort ->
                PodcastEpisodeOrder.sorted(episodes, sort)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val podcastUpNext: StateFlow<PodcastUpNext> =
        combine(availableEpisodes, episodeProgressMap, _episodeSort, _item) {
                episodes,
                progressMap,
                sort,
                current ->
                PodcastEpisodeOrder.upNext(
                    episodes = episodes,
                    progress = progressMap,
                    sort = sort,
                    isSerial = current.isSerialPodcast(),
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                PodcastUpNext(null, null, null, null),
            )

    fun setEpisodeSort(sort: EpisodeSort) {
        _episodeSort.value = sort
        viewModelScope.launch {
            preferencesRepository.setStringPreference(episodeSortPreferenceKey(), sort.param)
        }
    }

    private fun loadEpisodeSort() {
        viewModelScope.launch {
            EpisodeSort.parse(preferencesRepository.getStringPreference(episodeSortPreferenceKey()))
                ?.let { _episodeSort.value = it }
        }
    }

    private fun episodeSortPreferenceKey() = "abs_episode_sort_$itemId"

    fun startDownload(episodeId: String? = null, volumeId: String? = null) {
        val metadata = _item.value?.media?.metadata
        val title =
            if (episodeId != null) {
                _uiState.value.episodes.find { it.id == episodeId }?.title
            } else {
                metadata?.title
            }
        val authorName = if (episodeId != null) metadata?.title else metadata?.authorName
        val coverUrl =
            currentConfig.value?.imageBase?.let { "${it.trimEnd('/')}/api/items/$itemId/cover" }
        viewModelScope.launch {
            absDownloadRepository
                .startDownload(
                    libraryItemId = itemId,
                    episodeId = episodeId,
                    volumeId = volumeId,
                    title = title.orEmpty(),
                    authorName = authorName,
                    coverUrl = coverUrl,
                )
                .onFailure { Timber.e(it, "Failed to start download") }
        }
    }

    fun cancelDownload(episodeId: String? = null) {
        viewModelScope.launch {
            val info =
                if (episodeId == null) downloadInfo.value else episodeDownloadMap.value[episodeId]
            info?.let {
                absDownloadRepository.cancelDownload(it.id).onFailure { e ->
                    Timber.e(e, "Failed to cancel download")
                }
            }
        }
    }

    fun deleteDownload(episodeId: String? = null) {
        viewModelScope.launch {
            val info =
                if (episodeId == null) downloadInfo.value else episodeDownloadMap.value[episodeId]
            info?.let {
                absDownloadRepository.deleteDownload(it.id).onFailure { e ->
                    Timber.e(e, "Failed to delete download")
                }
            }
        }
    }

    val rights: StateFlow<AbsItemRights> =
        combine(audiobookshelfRepository.currentAccount, isOffline, _item) {
                account,
                offline,
                current ->
                if (offline || account == null || current == null) {
                    AbsItemRights()
                } else {
                    val isAdmin = account.isAdmin == true
                    val canUpdate = account.permissions?.update == true
                    val canDelete = account.permissions?.delete == true
                    val isBook = current.mediaType.lowercase() != "podcast"
                    val hasTracks = !current.media.tracks.isNullOrEmpty()
                    val hasAudio = hasTracks || !current.media.audioFiles.isNullOrEmpty()
                    AbsItemRights(
                        canUseAudioTools = isBook && hasAudio && (isAdmin || canUpdate),
                        canShare = isBook && hasTracks && isAdmin,
                        canUpdate = canUpdate,
                        canDelete = canDelete,
                        canScan = isAdmin && canUpdate && current.isFile != true,
                        canSeeFiles = isBook && (isAdmin || canUpdate || canDelete),
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AbsItemRights())

    private val _adminState = MutableStateFlow(AbsItemAdminState())
    val adminState: StateFlow<AbsItemAdminState> = _adminState.asStateFlow()

    private var isGoneFromServer = false

    init {
        loadEpisodeSort()
        loadItem()
        loadPermissions()
        reloadOnServerChanges()
        closeWhenRemoved()
    }

    private fun closeWhenRemoved() {
        viewModelScope.launch {
            socketManager.events.collect { event ->
                if (event is AbsSocketEvent.ItemRemoved && event.itemId == itemId) {
                    isGoneFromServer = true
                    if (!_adminState.value.isDeleting) markRemoved()
                }
            }
        }
    }

    private fun markRemoved() = _adminState.update {
        it.copy(isRemoved = true, isDeleteOpen = false, isDeleting = false)
    }

    fun scanItem() {
        val title = _item.value?.media?.metadata?.title.orEmpty()
        if (_adminState.value.isScanning || isGoneFromServer) return
        _adminState.update {
            it.copy(
                isScanning = true,
                message = AbsItemMessage(R.string.abs_scan_running_fmt, itemTitle = title),
            )
        }
        viewModelScope.launch {
            val message =
                adminRepository
                    .scanItem(itemId)
                    .fold(
                        onSuccess = { result ->
                            AbsItemMessage(
                                when (result) {
                                    AbsItemScanResult.UPDATED -> R.string.abs_scan_updated
                                    AbsItemScanResult.UP_TO_DATE -> R.string.abs_scan_unchanged
                                    AbsItemScanResult.FAILED -> R.string.abs_scan_failed
                                },
                            )
                        },
                        onFailure = { error ->
                            Timber.w(error, "Item scan failed")
                            AbsItemMessage(
                                R.string.abs_scan_failed,
                                serverText = (error as? AbsRequestException)?.serverMessage,
                            )
                        },
                    )
            _adminState.update { it.copy(isScanning = false, message = message) }
        }
    }

    fun openDelete() = _adminState.update { it.copy(isDeleteOpen = true, deleteErrorRes = null) }

    fun closeDelete() = _adminState.update {
        if (it.isDeleting) it else it.copy(isDeleteOpen = false)
    }

    fun deleteItem(withFiles: Boolean) {
        val target = _item.value ?: return
        if (_adminState.value.isDeleting) return
        _adminState.update { it.copy(isDeleting = true, deleteErrorRes = null) }
        viewModelScope.launch {
            val playback = playbackManager.playbackState.value
            if (playback.sessionId != null && playback.itemId == itemId) {
                audiobookshelfPlayer.releaseAndAwaitFinalSave()
            }
            adminRepository
                .deleteItem(target, withFiles)
                .onSuccess { result ->
                    isGoneFromServer = true
                    val textRes =
                        when (result) {
                            AbsDeleteResult.DELETED -> R.string.admin_delete_success
                            AbsDeleteResult.LEFT_ON_DISK -> R.string.abs_delete_left_on_disk
                        }
                    _adminState.update { it.copy(message = AbsItemMessage(textRes)) }
                    markRemoved()
                }
                .onFailure { error ->
                    Timber.w(error, "Item delete failed")
                    if (error is AbsUnconfirmedException) {
                        _adminState.update {
                            it.copy(
                                isDeleting = false,
                                isDeleteOpen = false,
                                message = AbsItemMessage(R.string.admin_delete_still_running),
                            )
                        }
                        if (isGoneFromServer) markRemoved()
                    } else {
                        val isForbidden =
                            (error as? AbsRequestException)?.status ==
                                HttpURLConnection.HTTP_FORBIDDEN
                        _adminState.update {
                            it.copy(
                                isDeleting = false,
                                deleteErrorRes =
                                    if (isForbidden) R.string.admin_delete_not_allowed
                                    else R.string.admin_delete_failed,
                            )
                        }
                    }
                }
        }
    }

    fun consumeAdminMessage() = _adminState.update { it.copy(message = null) }

    private fun loadPermissions() {
        viewModelScope.launch {
            offlineModeManager.isOffline.first { offline -> !offline }
            if (audiobookshelfRepository.currentAccount.value?.permissions == null) {
                audiobookshelfRepository.refreshCurrentAccount()
            }
        }
    }

    @OptIn(FlowPreview::class)
    private fun reloadOnServerChanges() {
        viewModelScope.launch {
            socketManager.events
                .filter { event ->
                    event is AbsSocketEvent.SeriesChanged ||
                        (event is AbsSocketEvent.ItemsChanged && event.affects(itemId))
                }
                .debounce(RELOAD_DELAY)
                .collect { reloadItem() }
        }
    }

    private suspend fun reloadItem() {
        val before = _item.value ?: return
        if (offlineModeManager.isOffline.value || isGoneFromServer) return
        val updated = audiobookshelfRepository.getItemDetails(itemId).getOrNull() ?: return
        _item.value = updated
        rssFeed.onLoaded(updated.rssFeed)
        podcast.onLoaded(updated)
        _uiState.update {
            it.copy(
                chapters = updated.media.chapters ?: it.chapters,
                episodes = updated.media.episodes ?: it.episodes,
            )
        }

        val oldDetails = before.media.metadata
        val newDetails = updated.media.metadata
        loadSeriesDetails(updated.libraryId, newDetails.series.orEmpty())
        val hasNewAuthors = oldDetails.authors?.map { it.id } != newDetails.authors?.map { it.id }
        if (hasNewAuthors && authorRequested) {
            _authorDetails.value = null
            authorRequested = false
            ensureAuthor()
        }
        val hasNewRows =
            hasNewAuthors ||
                oldDetails.narrators != newDetails.narrators ||
                oldDetails.genres != newDetails.genres
        if (hasNewRows && recommendationsRequested) {
            recommendationsRequested = false
            ensureRecommendations()
        }
    }

    private fun loadItem() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            val offline = offlineModeManager.isOffline.value
            val result =
                if (offline) {
                    audiobookshelfRepository.getCachedItem(itemId)?.let { Result.success(it) }
                        ?: Result.failure(Exception("No network connection"))
                } else {
                    audiobookshelfRepository.getItemDetails(itemId)
                }

            result.fold(
                onSuccess = { item ->
                    _item.value = item
                    rssFeed.onLoaded(item.rssFeed)
                    podcast.onLoaded(item)
                    _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            chapters = item.media.chapters ?: emptyList(),
                            episodes = item.media.episodes ?: emptyList(),
                        )
                    Timber.d("Loaded item: ${item.media.metadata.title}")

                    if (item.mediaType.lowercase() == "podcast") {
                        if (
                            !offline &&
                                socketManager.connectionState.value != WebSocketState.CONNECTED
                        ) {
                            audiobookshelfRepository.refreshProgress()
                        }
                    } else {
                        loadAudibleRating(item, allowNetwork = !offline)
                    }

                    item.media.metadata.series?.let { seriesList ->
                        if (!offline && seriesList.isNotEmpty()) {
                            loadSeriesDetails(item.libraryId, seriesList)
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(isLoading = false, error = error.message)
                    Timber.e(error, "Failed to load item")
                },
            )
        }
    }

    private fun loadAudibleRating(item: LibraryItem, allowNetwork: Boolean) {
        viewModelScope.launch {
            audiobookshelfRepository
                .getAudibleRating(
                    itemId = item.id,
                    asin = item.media.metadata.asin,
                    title = item.media.metadata.title ?: return@launch,
                    authorName = item.media.metadata.authorName,
                    allowNetwork = allowNetwork,
                )
                .onSuccess { rating -> _audibleRating.value = rating }
                .onFailure { e -> Timber.w(e, "Audible rating fetch failed") }
        }
    }

    private fun loadSeriesDetails(libraryId: String, seriesItems: List<SeriesItem>) {
        viewModelScope.launch {
            val loadedSeries = coroutineScope {
                seriesItems
                    .map { seriesItem ->
                        async {
                            audiobookshelfRepository
                                .getSeriesItems(libraryId, seriesItem.id, limit = 4)
                                .fold(
                                    onSuccess = { result ->
                                        SeriesDisplayData(
                                            id = seriesItem.id,
                                            name = seriesItem.name,
                                            totalBooks = result.totalBooks,
                                            bookItems = result.items,
                                        )
                                    },
                                    onFailure = { e ->
                                        Timber.w(
                                            e,
                                            "Failed to load series items: ${seriesItem.name}",
                                        )
                                        _uiState.value.seriesDetails.find {
                                            it.id == seriesItem.id
                                        }
                                    },
                                )
                        }
                    }
                    .awaitAll()
                    .filterNotNull()
            }

            _uiState.update { it.copy(seriesDetails = loadedSeries) }
        }
    }

    fun ensureAuthor() {
        if (authorRequested) return
        val current = _item.value ?: return
        val author = current.media.metadata.authors?.firstOrNull() ?: return
        authorRequested = true
        viewModelScope.launch {
            if (offlineModeManager.isOffline.value) {
                val stored = absDownloadRepository.getDownload(current.id, null)
                _authorDetails.value =
                    AuthorDetails(
                        author = author.copy(description = stored?.authorDescription),
                        titleCount = stored?.authorTitleCount,
                        localImageUrl = stored?.authorImageUrl,
                    )
                authorRequested = false
                return@launch
            }
            val (authorResult, countResult) =
                coroutineScope {
                    val details = async { audiobookshelfRepository.getAuthor(author.id) }
                    val count = async {
                        audiobookshelfRepository.getFilteredLibraryItems(
                            libraryId = current.libraryId,
                            filter = AbsItemFilter.ByAuthor(author.id),
                            limit = 1,
                        )
                    }
                    details.await() to count.await()
                }
            authorResult
                .onSuccess { loaded ->
                    _authorDetails.value =
                        AuthorDetails(author = loaded, titleCount = countResult.getOrNull()?.total)
                }
                .onFailure { authorRequested = false }
        }
    }

    fun ensureListening() {
        if (listeningRequested) return
        val current = _item.value ?: return
        listeningRequested = true
        viewModelScope.launch {
            audiobookshelfRepository
                .getItemListeningSessions(current.id, itemsPerPage = LISTENING_PAGE_SIZE)
                .onSuccess { response ->
                    val sessions = response.sessions
                    if (sessions.isEmpty()) return@onSuccess
                    _listening.value =
                        ListeningSummary(
                            totalListened = sessions.sumOf { it.timeListening },
                            sessionCount = maxOf(response.total, sessions.size),
                            listeningDays = sessions.mapNotNull { it.date }.distinct().size,
                            firstStartedAt = sessions.mapNotNull { it.startedAt }.minOrNull(),
                            lastPlayedAt = sessions.mapNotNull { it.updatedAt }.maxOrNull(),
                            recent =
                                sessions
                                    .sortedByDescending { it.updatedAt ?: 0L }
                                    .take(RECENT_SESSIONS),
                        )
                }
                .onFailure { listeningRequested = false }
        }
    }

    fun ensureRecommendations() {
        if (recommendationsRequested) return
        val current = _item.value ?: return
        recommendationsRequested = true
        val metadata = current.media.metadata
        val author = metadata.authors?.firstOrNull()
        val narrator =
            metadata.narrators
                ?.takeIf { it.size in 1..MAX_NARRATORS_FOR_ROW }
                ?.firstOrNull()
                ?.takeIf { name -> !name.equals(author?.name, ignoreCase = true) }
        val genre = metadata.genres?.firstOrNull()
        val libraryId = current.libraryId

        viewModelScope.launch {
            val (byAuthor, byNarrator, byGenre) =
                coroutineScope {
                    val authorRow = async {
                        author?.let {
                            audiobookshelfRepository.getFilteredLibraryItems(
                                libraryId,
                                AbsItemFilter.ByAuthor(it.id),
                                ROW_LIMIT,
                                collapseSeries = true,
                            )
                        }
                    }
                    val narratorRow = async {
                        narrator?.let {
                            audiobookshelfRepository.getFilteredLibraryItems(
                                libraryId,
                                AbsItemFilter.ByNarrator(it),
                                ROW_LIMIT,
                            )
                        }
                    }
                    val genreRow = async {
                        genre?.let {
                            audiobookshelfRepository.getFilteredLibraryItems(
                                libraryId,
                                AbsItemFilter.ByGenre(it),
                                ROW_LIMIT,
                            )
                        }
                    }
                    Triple(authorRow.await(), narratorRow.await(), genreRow.await())
                }

            val seenIds = mutableSetOf(current.id)
            val seenSeriesIds = metadata.series.orEmpty().mapTo(mutableSetOf()) { it.id }
            val seenSeriesNames = metadata.series.orEmpty().mapTo(mutableSetOf()) { it.name }

            fun List<LibraryItem>.unseen(): List<LibraryItem> {
                val kept = filter { candidate ->
                    val collapsed = candidate.collapsedSeries
                    if (collapsed != null) {
                        collapsed.id !in seenSeriesIds
                    } else {
                        val seriesName = candidate.media.metadata.seriesName
                        candidate.id !in seenIds &&
                            seenSeriesNames.none { seriesName?.startsWith(it) == true }
                    }
                }
                kept.forEach { entry ->
                    seenIds += entry.id
                    entry.collapsedSeries?.let {
                        seenSeriesIds += it.id
                        seenSeriesNames += it.name
                    }
                }
                return kept
            }

            val candidates =
                listOfNotNull(
                    author?.let { Triple(RecommendationRow.Kind.AUTHOR, it.name, byAuthor) },
                    narrator?.let { Triple(RecommendationRow.Kind.NARRATOR, it, byNarrator) },
                    genre?.let { Triple(RecommendationRow.Kind.GENRE, it, byGenre) },
                )
            val rows = candidates.mapNotNull { (kind, subject, result) ->
                result
                    ?.getOrNull()
                    ?.items
                    ?.unseen()
                    ?.takeIf { it.size >= MIN_ROW_ITEMS }
                    ?.let { RecommendationRow(kind, subject, it) }
            }
            if (candidates.isNotEmpty() && candidates.all { it.third?.isFailure != false }) {
                recommendationsRequested = false
            }
            _recommendationRows.value = rows
        }
    }

    val nowPlayingEpisodeId: StateFlow<String?> =
        playbackManager.playbackState
            .map { state ->
                if (state.sessionId != null && state.itemId == itemId) state.episodeId else null
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isThisItemPlaying: StateFlow<Boolean> =
        playbackManager.playbackState
            .map { state ->
                state.sessionId != null && state.itemId == itemId && state.episodeId == null
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun toggleItemFinished() {
        val current = item.value ?: return
        if (isThisItemPlaying.value) return
        val finished = progress.value?.isFinished == true
        val duration = current.media.duration ?: progress.value?.duration ?: 0.0
        viewModelScope.launch {
            audiobookshelfRepository
                .updateProgress(
                    itemId = current.id,
                    episodeId = null,
                    currentTime = if (finished) 0.0 else duration,
                    duration = duration,
                    isFinished = !finished,
                )
                .onFailure { Timber.e(it, "Failed to toggle finished for ${current.id}") }
        }
    }

    fun toggleEpisodeFinished(episode: PodcastEpisode) {
        val current = item.value ?: return
        if (nowPlayingEpisodeId.value == episode.id) return
        val existing = episodeProgressMap.value[episode.id]
        val finished = existing?.isFinished == true
        val duration = episode.duration ?: existing?.duration ?: 0.0
        viewModelScope.launch {
            audiobookshelfRepository
                .updateProgress(
                    itemId = current.id,
                    episodeId = episode.id,
                    currentTime = if (finished) 0.0 else duration,
                    duration = duration,
                    isFinished = !finished,
                )
                .onFailure { Timber.e(it, "Failed to toggle finished for episode ${episode.id}") }
        }
    }

    fun refresh() {
        loadItem()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    private companion object {
        const val ROW_LIMIT = 12
        const val MIN_ROW_ITEMS = 2
        const val MAX_NARRATORS_FOR_ROW = 2
        const val LISTENING_PAGE_SIZE = 50
        const val RECENT_SESSIONS = 5
        val RELOAD_DELAY = 1.seconds
    }
}

fun LibraryItem?.isSerialPodcast(): Boolean =
    this?.media?.metadata?.type.equals("serial", ignoreCase = true)

data class AuthorDetails(
    val author: Author,
    val titleCount: Int?,
    val localImageUrl: String? = null,
)

data class ListeningSummary(
    val totalListened: Double,
    val sessionCount: Int,
    val listeningDays: Int,
    val firstStartedAt: Long?,
    val lastPlayedAt: Long?,
    val recent: List<ListeningSession>,
)

data class RecommendationRow(val kind: Kind, val subject: String, val items: List<LibraryItem>) {
    enum class Kind {
        AUTHOR,
        NARRATOR,
        GENRE,
    }
}

data class SeriesDisplayData(
    val id: String,
    val name: String,
    val totalBooks: Int,
    val bookItems: List<LibraryItem>,
)

data class AudiobookshelfItemUiState(
    val isLoading: Boolean = false,
    val chapters: List<BookChapter> = emptyList(),
    val episodes: List<PodcastEpisode> = emptyList(),
    val seriesDetails: List<SeriesDisplayData> = emptyList(),
    val error: String? = null,
)
