package com.makd.afinity.ui.requests

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.AdminChangeBroadcaster
import com.makd.afinity.data.models.jellyseerr.DiscoverSlider
import com.makd.afinity.data.models.jellyseerr.GenreSliderItem
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.JellyseerrSearchResult
import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.jellyseerr.LanguageProfile
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.Network
import com.makd.afinity.data.models.jellyseerr.PublicSettings
import com.makd.afinity.data.models.jellyseerr.QualityProfile
import com.makd.afinity.data.models.jellyseerr.RequestStatus
import com.makd.afinity.data.models.jellyseerr.RootFolder
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.jellyseerr.ServiceDetailsResponse
import com.makd.afinity.data.models.jellyseerr.ServiceSettings
import com.makd.afinity.data.models.jellyseerr.ServiceTag
import com.makd.afinity.data.models.jellyseerr.Studio
import com.makd.afinity.data.models.jellyseerr.seerrMediaKey
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.util.GenreDuotoneColorGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber

@HiltViewModel
class RequestsViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val jellyseerrRepository: JellyseerrRepository,
    private val adminChangeBroadcaster: AdminChangeBroadcaster,
) : ViewModel() {

    private val _uiState =
        MutableStateFlow(RequestsUiState(isLoading = true, isLoadingDiscover = true))
    val uiState: StateFlow<RequestsUiState> = _uiState.asStateFlow()

    val isAuthenticated = jellyseerrRepository.isAuthenticated

    val isReachable = jellyseerrRepository.isReachable

    fun retryConnection() {
        viewModelScope.launch {
            try {
                jellyseerrRepository.retryConnection()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Jellyseerr retry failed")
            }
        }
    }

    private val _currentUser = MutableStateFlow<JellyseerrUser?>(null)
    val currentUser: StateFlow<JellyseerrUser?> = _currentUser.asStateFlow()
    private var requestsJob: Job? = null

    private val _navigateToItem = MutableSharedFlow<Pair<String, String?>>(extraBufferCapacity = 1)
    val navigateToItem: SharedFlow<Pair<String, String?>> = _navigateToItem.asSharedFlow()

    private val jellyfinIdCache = mutableMapOf<Pair<Int, Boolean>, String>()
    private val fetchingIds = mutableSetOf<Pair<Int, Boolean>>()
    private val prefetchSemaphore = kotlinx.coroutines.sync.Semaphore(4)

    private var discoverScope: CoroutineScope? = null
    private var watchlistJob: Job? = null
    private var watchlistSlider: DiscoverSlider? = null
    private val sectionResults = LinkedHashMap<String, DiscoverSectionContent>()
    private val unfilteredKeys = mutableSetOf<String>()

    private class RowPager(
        val totalPages: Int,
        val fetchPage: suspend (Int) -> Result<JellyseerrSearchResult>,
    )

    private val rowPagers = mutableMapOf<String, RowPager>()
    private val extendedRows = mutableSetOf<String>()
    private var discoverSliders: Map<String, DiscoverSlider> = emptyMap()
    private val pendingSliderKeys = LinkedHashSet<String>()
    private val loadingSliderKeys = mutableSetOf<String>()
    private val extendingKeys = mutableSetOf<String>()
    private val visibleSectionKeys = mutableSetOf<String>()
    private var activeSliderLoads = 0
    private var publicSettingsFailed = false
    private var discoverGeneration = 0
    private var sectionOrder: List<String> = emptyList()

    private var requestsLoadJob: Job? = null
    private var lastRequestsLoadedAt = System.currentTimeMillis()
    private var downloadPollJob: Job? = null

    val downloads = jellyseerrRepository.downloads

    private companion object {
        const val SLIDER_ITEM_LIMIT = 15
        const val SLIDER_MAX_PAGES = 5
        const val DISCOVER_LOAD_PARALLELISM = 4
        const val DISCOVER_LOAD_AHEAD = 4
        const val REQUESTS_REFRESH_INTERVAL_MS = 30_000L
        const val DOWNLOAD_POLL_INTERVAL_MS = 60_000L
    }

    fun resolveAndNavigate(request: JellyseerrRequest) {
        val tmdbId = request.media.tmdbId ?: return
        val mediaType = request.getMediaType() ?: MediaType.MOVIE
        val mappedType = if (mediaType == MediaType.TV) "Series" else "Movie"
        val cacheKey = tmdbId to request.is4k
        val known = request.media.getJellyfinItemId(request.is4k) ?: jellyfinIdCache[cacheKey]
        if (known != null) {
            jellyfinIdCache[cacheKey] = known
            viewModelScope.launch { _navigateToItem.emit(known to mappedType) }
            return
        }
        viewModelScope.launch {
            val result =
                if (mediaType == MediaType.TV) jellyseerrRepository.getTvDetails(tmdbId)
                else jellyseerrRepository.getMovieDetails(tmdbId)
            result.onSuccess { details ->
                val jellyfinId =
                    details.mediaInfo?.getJellyfinItemId(request.is4k) ?: return@onSuccess
                jellyfinIdCache[cacheKey] = jellyfinId
                _navigateToItem.emit(jellyfinId to mappedType)
            }
        }
    }

    private fun prefetchAvailableJellyfinIds(requests: List<JellyseerrRequest>) {
        requests.forEach { req ->
            val statusValue = if (req.is4k) req.media.status4k ?: 1 else req.media.status ?: 1
            val s = MediaStatus.fromValue(statusValue)
            if (s != MediaStatus.AVAILABLE && s != MediaStatus.PARTIALLY_AVAILABLE) return@forEach
            val tmdbId = req.media.tmdbId ?: return@forEach
            val cacheKey = tmdbId to req.is4k
            req.media.getJellyfinItemId(req.is4k)?.let { id ->
                jellyfinIdCache[cacheKey] = id
                return@forEach
            }
            if (!fetchingIds.add(cacheKey)) return@forEach
            val mediaType = req.getMediaType() ?: MediaType.MOVIE
            viewModelScope.launch {
                prefetchSemaphore.withPermit {
                    val result =
                        if (mediaType == MediaType.TV) jellyseerrRepository.getTvDetails(tmdbId)
                        else jellyseerrRepository.getMovieDetails(tmdbId)
                    result.onSuccess { details ->
                        details.mediaInfo?.getJellyfinItemId(req.is4k)?.let {
                            jellyfinIdCache[cacheKey] = it
                        }
                    }
                }
            }
        }
    }

    init {
        viewModelScope.launch {
            combine(jellyseerrRepository.currentSessionId, jellyseerrRepository.isAuthenticated) {
                    sessionId,
                    isAuth ->
                    sessionId to isAuth
                }
                .collect { (sessionId, isAuth) ->
                    if (sessionId != null && isAuth) {
                        loadForSession()
                    } else {
                        _currentUser.value = null
                        requestsJob?.cancel()
                        resetDiscoverState()
                        _uiState.update {
                            it.copy(
                                jellyseerrUrl = null,
                                requests = emptyList(),
                                discoverSections = emptyList(),
                                isLoadingDiscover = false,
                                publicSettings = null,
                            )
                        }
                    }
                }
        }
        viewModelScope.launch { jellyseerrRepository.reconnected.collect { loadForSession() } }
        observeRequestEvents()
        observeWatchlistEvents()
        viewModelScope.launch {
            adminChangeBroadcaster.itemDeleted.collect {
                jellyfinIdCache.clear()
                fetchingIds.clear()
                loadRequests()
                loadDiscoverContent()
            }
        }
    }

    private suspend fun loadForSession() {
        val serverUrl = jellyseerrRepository.getServerUrl()
        _uiState.update { it.copy(jellyseerrUrl = serverUrl) }
        loadCurrentUser()
        observeRequests()
        loadRequests()
        loadDiscoverContent()
    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            jellyseerrRepository
                .getCurrentUser()
                .fold(
                    onSuccess = { user -> _currentUser.value = user },
                    onFailure = { error -> Timber.e(error, "Failed to load current user") },
                )
        }
    }

    private fun loadPublicSettings() {
        publicSettingsFailed = false
        viewModelScope.launch {
            jellyseerrRepository
                .getPublicSettings()
                .onSuccess { settings ->
                    _uiState.update { it.copy(publicSettings = settings) }
                    rowPagers.keys.toList().forEach { key -> extendShortRow(key) }
                }
                .onFailure { publicSettingsFailed = true }
            rebuildSections()
        }
    }

    private fun observeRequests() {
        requestsJob?.cancel()
        requestsJob = viewModelScope.launch {
            try {
                jellyseerrRepository.observeRequests().collect { requests ->
                    _uiState.update {
                        it.copy(
                            requests = requests,
                            isLoading = it.isLoading && requests.isEmpty(),
                        )
                    }
                    prefetchAvailableJellyfinIds(requests)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error observing requests")
            }
        }
    }

    private fun observeRequestEvents() {
        viewModelScope.launch {
            jellyseerrRepository.requestEvents.collect { event ->
                val updatedRequest = event.request
                val updatedMediaInfo =
                    updatedRequest.media.copy(requests = listOfNotNull(updatedRequest))

                val updateItemStatus: (SearchResultItem) -> SearchResultItem = { item ->
                    if (
                        item.id == updatedRequest.media.tmdbId &&
                            item.mediaType == updatedRequest.media.mediaType
                    ) {
                        item.copy(mediaInfo = updatedMediaInfo)
                    } else {
                        item
                    }
                }

                val updateSection: (DiscoverSectionContent) -> DiscoverSectionContent = { section ->
                    if (section is DiscoverSectionContent.MediaRow) {
                        section.copy(items = section.items.map(updateItemStatus))
                    } else {
                        section
                    }
                }

                sectionResults.keys.toList().forEach { key ->
                    sectionResults[key]?.let { sectionResults[key] = updateSection(it) }
                }
                rebuildSections()
            }
        }
    }

    fun onScreenPaused() {
        downloadPollJob?.cancel()
        downloadPollJob = null
    }

    private fun startDownloadPolling() {
        if (downloadPollJob?.isActive == true) return
        downloadPollJob = viewModelScope.launch {
            while (isActive) {
                delay(DOWNLOAD_POLL_INTERVAL_MS)
                val ids = activeDownloadRequestIds()
                if (ids.isEmpty()) continue
                val trackedBefore = downloads.value.keys
                jellyseerrRepository.refreshRequestDownloads(ids)
                if (!downloads.value.keys.containsAll(trackedBefore)) refreshRequestsInBackground()
            }
        }
    }

    private fun activeDownloadRequestIds(): List<Int> {
        val tracked = downloads.value
        if (tracked.isEmpty()) return emptyList()
        return uiState.value.requests
            .filter { RequestStatus.fromValue(it.status) == RequestStatus.APPROVED }
            .filter { request ->
                val key = request.media.seerrMediaKey() ?: return@filter false
                tracked[key]?.lane(request.is4k)?.isNotEmpty() == true
            }
            .distinctBy { it.media.seerrMediaKey() }
            .map { it.id }
    }

    fun onScreenResumed() {
        startDownloadPolling()
        val elapsed = System.currentTimeMillis() - lastRequestsLoadedAt
        if (elapsed < REQUESTS_REFRESH_INTERVAL_MS) return
        if (refreshRequestsInBackground()) refreshWatchlistRow()
    }

    private fun refreshRequestsInBackground(): Boolean {
        if (!jellyseerrRepository.isAuthenticated.value) return false
        if (requestsLoadJob?.isActive == true) return false
        lastRequestsLoadedAt = System.currentTimeMillis()
        requestsLoadJob = viewModelScope.launch {
            jellyseerrRepository.getRequests().onFailure { error ->
                Timber.w(error, "Background requests refresh failed")
            }
        }
        return true
    }

    private fun refreshWatchlistRow() {
        val slider = watchlistSlider ?: return
        val key = sliderKey(slider)
        if (key !in sectionOrder || key in loadingSliderKeys) return
        watchlistJob?.cancel()
        watchlistJob = viewModelScope.launch { loadWatchlistRow(slider) }
    }

    fun onRequestVisible(request: JellyseerrRequest) {
        viewModelScope.launch { jellyseerrRepository.enrichRequestIfNeeded(request) }
    }

    fun loadRequests() {
        lastRequestsLoadedAt = System.currentTimeMillis()
        requestsLoadJob = viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true, error = null) }
                jellyseerrRepository
                    .getRequests()
                    .onSuccess { loaded ->
                        _uiState.update {
                            it.copy(isLoading = false, requests = it.requests.ifEmpty { loaded })
                        }
                    }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error =
                                    error.message
                                        ?: context.getString(R.string.error_requests_load_failed),
                            )
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: context.getString(R.string.error_unknown),
                    )
                }
            }
        }
    }

    fun deleteRequest(requestId: Int) {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isDeletingRequest = true) }
                jellyseerrRepository
                    .deleteRequest(requestId)
                    .fold(
                        onSuccess = {
                            _uiState.update {
                                it.copy(isDeletingRequest = false, selectedRequest = null)
                            }
                        },
                        onFailure = { error ->
                            _uiState.update {
                                it.copy(
                                    isDeletingRequest = false,
                                    error =
                                        context.getString(
                                            R.string.error_request_fail_delete_fmt,
                                            error.message ?: "",
                                        ),
                                )
                            }
                        },
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to delete request")
                _uiState.update {
                    it.copy(
                        isDeletingRequest = false,
                        error = context.getString(R.string.error_request_delete_failed),
                    )
                }
            }
        }
    }

    private suspend fun saveRequestOverrides(): Result<JellyseerrRequest> {
        val state = _uiState.value
        val request =
            state.selectedRequest ?: return Result.failure(IllegalStateException("No request"))
        val tmdbId =
            request.media.tmdbId ?: return Result.failure(IllegalStateException("No media id"))
        val mediaType = request.getMediaType() ?: MediaType.MOVIE
        return jellyseerrRepository.updateRequest(
            requestId = request.id,
            mediaId = tmdbId,
            mediaType = mediaType,
            seasons =
                if (mediaType == MediaType.TV) request.seasons?.map { it.seasonNumber } else null,
            is4k = state.is4kRequested,
            serverId = state.selectedServer?.id,
            profileId = state.selectedProfile?.id,
            rootFolder = state.selectedRootFolder,
            languageProfileId =
                state.selectedLanguageProfile?.id.takeIf { mediaType == MediaType.TV },
            tags = state.selectedTagIds.takeIf { state.availableTags.isNotEmpty() },
        )
    }

    fun approveRequest(requestId: Int) {
        val isFromDialog = _uiState.value.selectedRequest?.id == requestId
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isProcessingRequest = true, requestDialogError = null) }

                if (isFromDialog) {
                    val saved = saveRequestOverrides()
                    if (saved.isFailure) {
                        _uiState.update {
                            it.copy(
                                isProcessingRequest = false,
                                requestDialogError =
                                    context.getString(
                                        R.string.error_request_update_failed_fmt,
                                        saved.exceptionOrNull()?.message.orEmpty(),
                                    ),
                            )
                        }
                        return@launch
                    }
                }

                jellyseerrRepository
                    .approveRequest(requestId)
                    .fold(
                        onSuccess = { updated ->
                            _uiState.update {
                                it.copy(
                                    isProcessingRequest = false,
                                    requests =
                                        it.requests.map { req ->
                                            if (req.id == requestId) updated else req
                                        },
                                    selectedRequest =
                                        if (it.selectedRequest?.id == requestId) updated
                                        else it.selectedRequest,
                                )
                            }
                            dismissManagementDialog()
                            loadRequests()
                        },
                        onFailure = { error ->
                            val message =
                                context.getString(
                                    R.string.error_request_fail_approve_fmt,
                                    error.message ?: "",
                                )
                            _uiState.update {
                                if (isFromDialog) {
                                    it.copy(
                                        isProcessingRequest = false,
                                        requestDialogError = message,
                                    )
                                } else {
                                    it.copy(isProcessingRequest = false, error = message)
                                }
                            }
                        },
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to approve request")
                _uiState.update {
                    it.copy(
                        isProcessingRequest = false,
                        error = context.getString(R.string.error_request_approve_failed),
                    )
                }
            }
        }
    }

    fun updateRequest(requestId: Int) {
        if (_uiState.value.selectedRequest?.id != requestId) return

        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isProcessingRequest = true, requestDialogError = null) }
                saveRequestOverrides()
                    .fold(
                        onSuccess = { updated ->
                            _uiState.update {
                                it.copy(
                                    isProcessingRequest = false,
                                    requests =
                                        it.requests.map { req ->
                                            if (req.id == requestId) updated else req
                                        },
                                    selectedRequest = updated,
                                )
                            }
                            dismissManagementDialog()
                            loadRequests()
                        },
                        onFailure = { error ->
                            _uiState.update {
                                it.copy(
                                    isProcessingRequest = false,
                                    requestDialogError =
                                        context.getString(
                                            R.string.error_request_update_failed_fmt,
                                            error.message ?: "",
                                        ),
                                )
                            }
                        },
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to update request")
                _uiState.update {
                    it.copy(
                        isProcessingRequest = false,
                        error = context.getString(R.string.error_request_update_failed),
                    )
                }
            }
        }
    }

    fun retryRequest(requestId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingRequest = true, requestDialogError = null) }
            jellyseerrRepository
                .retryRequest(requestId)
                .fold(
                    onSuccess = {
                        dismissManagementDialog()
                        loadRequests()
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isProcessingRequest = false,
                                requestDialogError =
                                    context.getString(
                                        R.string.error_request_update_failed_fmt,
                                        error.message.orEmpty(),
                                    ),
                            )
                        }
                    },
                )
        }
    }

    fun declineRequest(requestId: Int) {
        val isFromDialog = _uiState.value.selectedRequest?.id == requestId
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isProcessingRequest = true, requestDialogError = null) }
                jellyseerrRepository
                    .declineRequest(requestId)
                    .fold(
                        onSuccess = { updated ->
                            _uiState.update {
                                it.copy(
                                    isProcessingRequest = false,
                                    requests =
                                        it.requests.map { req ->
                                            if (req.id == requestId) updated else req
                                        },
                                    selectedRequest =
                                        if (it.selectedRequest?.id == requestId) updated
                                        else it.selectedRequest,
                                )
                            }
                        },
                        onFailure = { error ->
                            val message =
                                context.getString(
                                    R.string.error_request_fail_decline_fmt,
                                    error.message ?: "",
                                )
                            _uiState.update {
                                if (isFromDialog) {
                                    it.copy(
                                        isProcessingRequest = false,
                                        requestDialogError = message,
                                    )
                                } else {
                                    it.copy(isProcessingRequest = false, error = message)
                                }
                            }
                        },
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to decline request")
                _uiState.update {
                    it.copy(
                        isProcessingRequest = false,
                        error = context.getString(R.string.error_request_decline_failed),
                    )
                }
            }
        }
    }

    fun selectRequest(request: JellyseerrRequest) {
        Timber.d(
            "JellyseerrDebug: selectRequest called for Request ID: ${request.id}, pre-loading data...",
        )

        _uiState.update { it.copy(isLoadingManagementData = true, requestDialogError = null) }

        val tmdbId = request.media.tmdbId ?: return
        val mediaType = request.getMediaType() ?: MediaType.MOVIE

        viewModelScope.launch {
            val detailsJob = async {
                if (mediaType == MediaType.TV) jellyseerrRepository.getTvDetails(tmdbId)
                else jellyseerrRepository.getMovieDetails(tmdbId)
            }
            val settingsJob = async { jellyseerrRepository.getServiceSettings(mediaType) }

            launch {
                jellyseerrRepository.getRatings(mediaType, tmdbId).onSuccess { ratings ->
                    _uiState.update { state ->
                        val current = state.selectedRequestDetails
                        if (state.selectedRequest?.id != request.id || current == null) state
                        else
                            state.copy(
                                selectedRequestDetails = current.copy(ratingsCombined = ratings),
                            )
                    }
                }
            }

            val detailsResult = detailsJob.await()
            val settingsResult = settingsJob.await()

            var detailsData: MediaDetails? = null
            var finalServers: List<ServiceSettings> = emptyList()
            var matchedServer: ServiceSettings? = null
            var finalProfiles: List<QualityProfile> = emptyList()
            var finalRootFolders: List<RootFolder> = emptyList()
            var selectedProfile: QualityProfile? = null
            var finalRootFolder: String? = request.rootFolder
            var finalIs4k = request.is4k

            detailsResult.onSuccess { detailsData = it }
            val isAnime = mediaType == MediaType.TV && detailsData?.isAnime() == true

            settingsResult.onSuccess { servers ->
                val actualServer = servers.find { it.id == request.serverId }

                if (actualServer != null && actualServer.is4k != finalIs4k) {
                    Timber.w(
                        "JellyseerrDebug: Correction! Request.is4k=$finalIs4k but Server is4k=${actualServer.is4k}. Switching toggle.",
                    )
                    finalIs4k = actualServer.is4k
                }

                val filtered = servers.filter { it.is4k == finalIs4k }
                finalServers = filtered

                matchedServer =
                    actualServer
                        ?: finalServers.firstOrNull { it.isDefault }
                        ?: finalServers.firstOrNull()
            }

            val targetServiceId = request.serverId ?: matchedServer?.id
            if (targetServiceId != null) {
                jellyseerrRepository.getServiceDetails(mediaType, targetServiceId).onSuccess {
                    serviceDetails ->
                    finalProfiles = serviceDetails.profiles
                    finalRootFolders = serviceDetails.rootFolders

                    selectedProfile =
                        if (request.profileId != null) {
                            finalProfiles.find { it.id == request.profileId }
                        } else {
                            finalProfiles.find {
                                it.id == serviceDetails.server?.defaultProfileId(isAnime)
                            }
                        }

                    if (finalRootFolder == null) {
                        finalRootFolder =
                            serviceDetails.server?.defaultDirectory(isAnime)
                                ?: serviceDetails.rootFolders.firstOrNull()?.path
                    }
                }
            }

            val initialServerName = request.serverId?.toString()?.let { "ID: $it" } ?: "Default"
            val initialProfileName = request.profileId?.toString()?.let { "ID: $it" } ?: "Default"

            _uiState.update {
                it.copy(
                    isLoadingManagementData = false,
                    selectedRequest = request,
                    selectedRequestDetails = detailsData,
                    selectedRequestServerName = matchedServer?.name ?: initialServerName,
                    selectedRequestProfileName = selectedProfile?.name ?: initialProfileName,
                    is4kRequested = finalIs4k,
                    availableServers = finalServers,
                    selectedServer = matchedServer,
                    availableProfiles = finalProfiles,
                    selectedProfile = selectedProfile,
                    selectedRootFolder = finalRootFolder,
                    availableRootFolders = finalRootFolders,
                    availableLanguageProfiles = emptyList(),
                    selectedLanguageProfile = null,
                    availableTags = emptyList(),
                    selectedTagIds = emptyList(),
                    isAnimeRequest = isAnime,
                    isLoadingDetails = false,
                    isLoadingServers = false,
                    isLoadingProfiles = false,
                )
            }
        }
    }

    private fun applyServiceDefaults(
        serviceDetails: ServiceDetailsResponse,
        requestedProfileId: Int?,
        keepRootFolder: Boolean,
    ) {
        val isAnime = _uiState.value.isAnimeRequest
        val server = serviceDetails.server
        val profile =
            if (requestedProfileId != null) {
                serviceDetails.profiles.find { it.id == requestedProfileId }
            } else {
                serviceDetails.profiles.find { it.id == server?.defaultProfileId(isAnime) }
            }
        val rootFolder =
            server?.defaultDirectory(isAnime) ?: serviceDetails.rootFolders.firstOrNull()?.path
        val languageProfile =
            serviceDetails.languageProfiles.find {
                it.id == server?.defaultLanguageProfileId(isAnime)
            }
        val tagIds =
            server?.defaultTags(isAnime)?.filter { tagId ->
                serviceDetails.tags.any { tag -> tag.id == tagId }
            } ?: emptyList()

        _uiState.update {
            it.copy(
                availableProfiles = serviceDetails.profiles,
                availableRootFolders = serviceDetails.rootFolders,
                selectedProfile = profile,
                selectedRequestProfileName = profile?.name ?: it.selectedRequestProfileName,
                selectedRootFolder =
                    if (keepRootFolder) it.selectedRootFolder ?: rootFolder else rootFolder,
                availableLanguageProfiles = serviceDetails.languageProfiles,
                selectedLanguageProfile = languageProfile,
                availableTags = serviceDetails.tags,
                selectedTagIds = tagIds,
                isLoadingProfiles = false,
            )
        }
    }

    private suspend fun loadProfilesForService(
        mediaType: MediaType,
        serviceId: Int,
        requestedProfileId: Int?,
    ) {
        jellyseerrRepository
            .getServiceDetails(mediaType, serviceId)
            .fold(
                onSuccess = { serviceDetails ->
                    applyServiceDefaults(
                        serviceDetails,
                        requestedProfileId,
                        keepRootFolder = true,
                    )
                },
                onFailure = { _uiState.update { it.copy(isLoadingProfiles = false) } },
            )
    }

    fun setIs4kRequested(is4k: Boolean) {
        _uiState.update {
            it.copy(
                is4kRequested = is4k,
                selectedServer = null,
                availableProfiles = emptyList(),
                availableRootFolders = emptyList(),
                selectedProfile = null,
                selectedRootFolder = null,
                availableLanguageProfiles = emptyList(),
                selectedLanguageProfile = null,
                availableTags = emptyList(),
                selectedTagIds = emptyList(),
            )
        }
        val mediaType = _uiState.value.selectedRequest?.getMediaType() ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingServers = true) }
            jellyseerrRepository
                .getServiceSettings(mediaType)
                .fold(
                    onSuccess = { servers ->
                        val filtered = servers.filter { it.is4k == is4k }
                        val finalServers = filtered
                        val defaultServer =
                            finalServers.firstOrNull { it.isDefault } ?: finalServers.firstOrNull()

                        _uiState.update {
                            it.copy(
                                availableServers = finalServers,
                                selectedServer = defaultServer,
                                isLoadingServers = false,
                            )
                        }

                        if (defaultServer != null) {
                            loadProfilesForService(mediaType, defaultServer.id, null)
                        }
                    },
                    onFailure = { _uiState.update { it.copy(isLoadingServers = false) } },
                )
        }
    }

    fun selectServer(server: ServiceSettings) {
        _uiState.update {
            it.copy(
                selectedServer = server,
                selectedRootFolder = null,
                selectedProfile = null,
                availableProfiles = emptyList(),
                availableRootFolders = emptyList(),
                availableLanguageProfiles = emptyList(),
                selectedLanguageProfile = null,
                availableTags = emptyList(),
                selectedTagIds = emptyList(),
                isLoadingProfiles = true,
            )
        }
        val mediaType = _uiState.value.selectedRequest?.getMediaType() ?: return
        viewModelScope.launch { loadProfilesForService(mediaType, server.id, null) }
    }

    fun selectProfile(profile: QualityProfile) {
        _uiState.update { it.copy(selectedProfile = profile) }
    }

    fun selectRootFolder(path: String) {
        _uiState.update { it.copy(selectedRootFolder = path) }
    }

    fun dismissManagementDialog() {
        _uiState.update {
            it.copy(
                selectedRequest = null,
                selectedRequestDetails = null,
                selectedRequestServerName = null,
                selectedRequestProfileName = null,
                isLoadingDetails = false,
                isProcessingRequest = false,
                isDeletingRequest = false,
                selectedServer = null,
                selectedProfile = null,
                selectedRootFolder = null,
                availableServers = emptyList(),
                availableProfiles = emptyList(),
                availableRootFolders = emptyList(),
                availableLanguageProfiles = emptyList(),
                selectedLanguageProfile = null,
                availableTags = emptyList(),
                selectedTagIds = emptyList(),
                isAnimeRequest = false,
                requestDialogError = null,
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun loadDiscoverContent() {
        resetDiscoverState()
        _uiState.update { it.copy(isLoadingDiscover = true, discoverSections = emptyList()) }
        if (_uiState.value.publicSettings == null) loadPublicSettings()
        val scope =
            CoroutineScope(
                viewModelScope.coroutineContext +
                    SupervisorJob(viewModelScope.coroutineContext[Job]),
            )
        discoverScope = scope
        scope.launch {
            val sliders =
                jellyseerrRepository
                    .getDiscoverSliders()
                    .getOrNull()
                    ?.filter { it.enabled && isSupportedSlider(it) }
                    ?.sortedBy { it.order }
                    ?.takeIf { it.isNotEmpty() } ?: defaultSliders
            sectionOrder = sliders.map { sliderKey(it) }
            discoverSliders = sliders.associateBy { sliderKey(it) }
            sliders.forEach { slider ->
                val key = sliderKey(slider)
                when (slider.type) {
                    DiscoverSlider.Type.STUDIOS ->
                        sectionResults[key] =
                            DiscoverSectionContent.Studios(key, Studio.getPopularStudios())
                    DiscoverSlider.Type.NETWORKS ->
                        sectionResults[key] =
                            DiscoverSectionContent.Networks(key, Network.getPopularNetworks())
                    else -> {
                        pendingSliderKeys.add(key)
                        loadingSliderKeys.add(key)
                    }
                }
            }
            _uiState.update { it.copy(isLoadingDiscover = false) }
            rebuildSections()
            pumpDiscoverQueue()
        }
    }

    fun onSectionVisible(key: String) {
        if (visibleSectionKeys.add(key)) pumpDiscoverQueue()
    }

    fun onSectionHidden(key: String) {
        visibleSectionKeys.remove(key)
    }

    private fun resetDiscoverState() {
        discoverScope?.cancel()
        discoverScope = null
        watchlistJob?.cancel()
        watchlistSlider = null
        sectionResults.clear()
        unfilteredKeys.clear()
        rowPagers.clear()
        extendedRows.clear()
        discoverSliders = emptyMap()
        pendingSliderKeys.clear()
        loadingSliderKeys.clear()
        extendingKeys.clear()
        activeSliderLoads = 0
        discoverGeneration++
        sectionOrder = emptyList()
    }

    private fun pumpDiscoverQueue() {
        val scope = discoverScope ?: return
        val generation = discoverGeneration
        while (activeSliderLoads < DISCOVER_LOAD_PARALLELISM) {
            val key = nextSliderToLoad() ?: return
            pendingSliderKeys.remove(key)
            val slider = discoverSliders[key]
            if (slider == null) {
                loadingSliderKeys.remove(key)
                continue
            }
            activeSliderLoads++
            scope.launch {
                try {
                    loadSliderContent(slider)
                } finally {
                    if (generation == discoverGeneration) {
                        activeSliderLoads--
                        loadingSliderKeys.remove(key)
                        rebuildSections()
                        pumpDiscoverQueue()
                    }
                }
            }
        }
    }

    private fun nextSliderToLoad(): String? {
        pendingSliderKeys
            .firstOrNull { it in visibleSectionKeys }
            ?.let {
                return it
            }
        val next = pendingSliderKeys.firstOrNull() ?: return null
        val lastVisible = sectionOrder.indexOfLast { it in visibleSectionKeys }
        return next.takeIf { sectionOrder.indexOf(it) <= lastVisible + DISCOVER_LOAD_AHEAD }
    }

    private fun sliderKey(slider: DiscoverSlider) = "slider_${slider.id}_${slider.type}"

    private val defaultSliders =
        listOf(
            DiscoverSlider(id = -10, type = DiscoverSlider.Type.PLEX_WATCHLIST),
            DiscoverSlider(id = -1, type = DiscoverSlider.Type.TRENDING),
            DiscoverSlider(id = -2, type = DiscoverSlider.Type.POPULAR_MOVIES),
            DiscoverSlider(id = -3, type = DiscoverSlider.Type.MOVIE_GENRES),
            DiscoverSlider(id = -4, type = DiscoverSlider.Type.UPCOMING_MOVIES),
            DiscoverSlider(id = -5, type = DiscoverSlider.Type.STUDIOS),
            DiscoverSlider(id = -6, type = DiscoverSlider.Type.POPULAR_TV),
            DiscoverSlider(id = -7, type = DiscoverSlider.Type.TV_GENRES),
            DiscoverSlider(id = -8, type = DiscoverSlider.Type.UPCOMING_TV),
            DiscoverSlider(id = -9, type = DiscoverSlider.Type.NETWORKS),
        )

    private fun isSupportedSlider(slider: DiscoverSlider): Boolean =
        when (slider.type) {
            DiscoverSlider.Type.PLEX_WATCHLIST,
            DiscoverSlider.Type.TRENDING,
            DiscoverSlider.Type.POPULAR_MOVIES,
            DiscoverSlider.Type.MOVIE_GENRES,
            DiscoverSlider.Type.UPCOMING_MOVIES,
            DiscoverSlider.Type.STUDIOS,
            DiscoverSlider.Type.POPULAR_TV,
            DiscoverSlider.Type.TV_GENRES,
            DiscoverSlider.Type.UPCOMING_TV,
            DiscoverSlider.Type.NETWORKS -> true
            DiscoverSlider.Type.TMDB_MOVIE_KEYWORD,
            DiscoverSlider.Type.TMDB_TV_KEYWORD,
            DiscoverSlider.Type.TMDB_SEARCH -> !slider.data.isNullOrBlank()
            DiscoverSlider.Type.TMDB_MOVIE_GENRE,
            DiscoverSlider.Type.TMDB_TV_GENRE,
            DiscoverSlider.Type.TMDB_STUDIO,
            DiscoverSlider.Type.TMDB_NETWORK -> slider.data?.toIntOrNull() != null
            DiscoverSlider.Type.TMDB_MOVIE_STREAMING_SERVICES,
            DiscoverSlider.Type.TMDB_TV_STREAMING_SERVICES ->
                parseStreamingData(slider.data) != null
            else -> false
        }

    private suspend fun loadSliderContent(slider: DiscoverSlider) {
        val key = sliderKey(slider)
        when (slider.type) {
            DiscoverSlider.Type.PLEX_WATCHLIST -> {
                watchlistSlider = slider
                loadWatchlistRow(slider)
            }
            DiscoverSlider.Type.TRENDING ->
                publishPagedRow(key, slider, FilterType.TRENDING) { page ->
                    jellyseerrRepository.getTrending(page = page)
                }
            DiscoverSlider.Type.POPULAR_MOVIES ->
                publishPagedRow(key, slider, FilterType.POPULAR_MOVIES) { page ->
                    jellyseerrRepository.getDiscoverMovies(page = page)
                }
            DiscoverSlider.Type.UPCOMING_MOVIES ->
                publishPagedRow(key, slider, FilterType.UPCOMING_MOVIES) { page ->
                    jellyseerrRepository.getUpcomingMovies(page = page)
                }
            DiscoverSlider.Type.POPULAR_TV ->
                publishPagedRow(key, slider, FilterType.POPULAR_TV) { page ->
                    jellyseerrRepository.getDiscoverTv(page = page)
                }
            DiscoverSlider.Type.UPCOMING_TV ->
                publishPagedRow(key, slider, FilterType.UPCOMING_TV) { page ->
                    jellyseerrRepository.getUpcomingTv(page = page)
                }
            DiscoverSlider.Type.MOVIE_GENRES ->
                jellyseerrRepository.getMovieGenreSlider().onSuccess { genres ->
                    if (genres.isNotEmpty()) {
                        publishSection(
                            DiscoverSectionContent.MovieGenres(
                                key,
                                genres,
                                buildGenreBackdrops(genres),
                            ),
                        )
                    }
                }
            DiscoverSlider.Type.TV_GENRES ->
                jellyseerrRepository.getTvGenreSlider().onSuccess { genres ->
                    if (genres.isNotEmpty()) {
                        publishSection(
                            DiscoverSectionContent.TvGenres(
                                key,
                                genres,
                                buildGenreBackdrops(genres),
                            ),
                        )
                    }
                }
            DiscoverSlider.Type.TMDB_MOVIE_KEYWORD ->
                publishPagedRow(key, slider, FilterType.KEYWORD_MOVIE, slider.data) { page ->
                    jellyseerrRepository.getDiscoverMovies(page = page, keywords = slider.data)
                }
            DiscoverSlider.Type.TMDB_TV_KEYWORD ->
                publishPagedRow(key, slider, FilterType.KEYWORD_TV, slider.data) { page ->
                    jellyseerrRepository.getDiscoverTv(page = page, keywords = slider.data)
                }
            DiscoverSlider.Type.TMDB_MOVIE_GENRE -> {
                val genreId = slider.data?.toIntOrNull() ?: return
                publishPagedRow(key, slider, FilterType.GENRE_MOVIE, viewAllId = genreId) { page ->
                    jellyseerrRepository.getMoviesByGenre(genreId, page = page)
                }
            }
            DiscoverSlider.Type.TMDB_TV_GENRE -> {
                val genreId = slider.data?.toIntOrNull() ?: return
                publishPagedRow(key, slider, FilterType.GENRE_TV, viewAllId = genreId) { page ->
                    jellyseerrRepository.getTvByGenre(genreId, page = page)
                }
            }
            DiscoverSlider.Type.TMDB_STUDIO -> {
                val studioId = slider.data?.toIntOrNull() ?: return
                publishPagedRow(key, slider, FilterType.STUDIO, viewAllId = studioId) { page ->
                    jellyseerrRepository.getMoviesByStudio(studioId, page = page)
                }
            }
            DiscoverSlider.Type.TMDB_NETWORK -> {
                val networkId = slider.data?.toIntOrNull() ?: return
                publishPagedRow(key, slider, FilterType.NETWORK, viewAllId = networkId) { page ->
                    jellyseerrRepository.getTvByNetwork(networkId, page = page)
                }
            }
            DiscoverSlider.Type.TMDB_SEARCH ->
                publishMediaRow(key, slider, FilterType.SEARCH, viewAllData = slider.data) {
                    jellyseerrRepository.searchMedia(slider.data.orEmpty())
                }
            DiscoverSlider.Type.TMDB_MOVIE_STREAMING_SERVICES -> {
                val (region, providers) = parseStreamingData(slider.data) ?: return
                publishPagedRow(key, slider, FilterType.STREAMING_MOVIE, slider.data) { page ->
                    jellyseerrRepository.getDiscoverMovies(
                        page = page,
                        watchRegion = region,
                        watchProviders = providers,
                    )
                }
            }
            DiscoverSlider.Type.TMDB_TV_STREAMING_SERVICES -> {
                val (region, providers) = parseStreamingData(slider.data) ?: return
                publishPagedRow(key, slider, FilterType.STREAMING_TV, slider.data) { page ->
                    jellyseerrRepository.getDiscoverTv(
                        page = page,
                        watchRegion = region,
                        watchProviders = providers,
                    )
                }
            }
        }
    }

    val watchlistArtwork = jellyseerrRepository.watchlistArtwork

    fun onWatchlistItemVisible(item: SearchResultItem) {
        jellyseerrRepository.loadWatchlistArtwork(item)
    }

    private suspend fun loadWatchlistRow(slider: DiscoverSlider) {
        publishMediaRow(
            key = sliderKey(slider),
            slider = slider,
            viewAllType = FilterType.WATCHLIST,
            applyHideAvailable = false,
            removeWhenEmpty = true,
        ) {
            jellyseerrRepository.getWatchlist(limit = SLIDER_ITEM_LIMIT)
        }
    }

    private fun observeWatchlistEvents() {
        viewModelScope.launch {
            jellyseerrRepository.watchlistEvents.collect {
                val slider = watchlistSlider ?: return@collect
                if (sliderKey(slider) !in sectionOrder) return@collect
                watchlistJob?.cancel()
                watchlistJob = launch { loadWatchlistRow(slider) }
            }
        }
    }

    private suspend fun publishMediaRow(
        key: String,
        slider: DiscoverSlider,
        viewAllType: FilterType?,
        viewAllId: Int = 0,
        viewAllData: String? = null,
        applyHideAvailable: Boolean = true,
        removeWhenEmpty: Boolean = false,
        fetch: suspend () -> Result<JellyseerrSearchResult>,
    ) {
        fetch().onSuccess { result ->
            if (applyHideAvailable) unfilteredKeys.remove(key) else unfilteredKeys.add(key)
            val items = result.results.filter { it.getMediaType() != null }
            if (items.isNotEmpty()) {
                publishSection(
                    DiscoverSectionContent.MediaRow(
                        key = key,
                        sliderType = slider.type,
                        customTitle = slider.title?.takeIf { it.isNotBlank() },
                        items = items,
                        viewAllType = viewAllType,
                        viewAllId = viewAllId,
                        viewAllData = viewAllData,
                    ),
                )
            } else if (removeWhenEmpty) {
                removeSection(key)
            }
        }
    }

    private suspend fun publishPagedRow(
        key: String,
        slider: DiscoverSlider,
        viewAllType: FilterType?,
        viewAllData: String? = null,
        viewAllId: Int = 0,
        fetchPage: suspend (Int) -> Result<JellyseerrSearchResult>,
    ) {
        var totalPages = 1
        publishMediaRow(key, slider, viewAllType, viewAllId, viewAllData) {
            fetchPage(1).onSuccess { totalPages = it.totalPages }
        }
        if (totalPages > 1 && sectionResults[key] != null) {
            rowPagers[key] = RowPager(totalPages, fetchPage)
            extendShortRow(key)
        }
    }

    private fun isRowShort(key: String): Boolean {
        val row = sectionResults[key] as? DiscoverSectionContent.MediaRow ?: return false
        return visibleRowItems(key, row.items, _uiState.value.publicSettings).size <
            SLIDER_ITEM_LIMIT
    }

    private fun extendShortRow(key: String) {
        if (key in extendedRows) return
        val pager = rowPagers[key] ?: return
        if (!isRowShort(key)) return
        extendedRows.add(key)
        extendingKeys.add(key)
        val generation = discoverGeneration
        val lastPage = minOf(pager.totalPages, SLIDER_MAX_PAGES)
        viewModelScope.launch {
            try {
                for (page in 2..lastPage) {
                    val next = pager.fetchPage(page).getOrNull() ?: return@launch
                    if (generation != discoverGeneration) return@launch
                    val current =
                        sectionResults[key] as? DiscoverSectionContent.MediaRow ?: return@launch
                    val seen = current.items.mapTo(HashSet()) { it.mediaType to it.id }
                    val extra =
                        next.results.filter {
                            it.getMediaType() != null && (it.mediaType to it.id) !in seen
                        }
                    if (extra.isNotEmpty()) {
                        publishSection(current.copy(items = current.items + extra))
                    }
                    if (!isRowShort(key)) return@launch
                }
            } finally {
                if (generation == discoverGeneration) {
                    extendingKeys.remove(key)
                    rebuildSections()
                }
            }
        }
    }

    private fun publishSection(section: DiscoverSectionContent) {
        sectionResults[section.key] = section
        rebuildSections()
    }

    private fun removeSection(key: String) {
        if (sectionResults.remove(key) == null) return
        rebuildSections()
    }

    private fun rebuildSections() {
        _uiState.update { it.copy(discoverSections = visibleSections(it.publicSettings)) }
    }

    private fun visibleSections(settings: PublicSettings?): List<DiscoverSectionContent> {
        val settingsKnown = settings != null || publicSettingsFailed
        return sectionOrder.mapNotNull { key ->
            val busy = key in loadingSliderKeys || key in extendingKeys
            when (val section = sectionResults[key]) {
                is DiscoverSectionContent.MediaRow -> {
                    val items = visibleRowItems(key, section.items, settings)
                    when {
                        !settingsKnown && key !in unfilteredKeys -> pendingSection(key)
                        items.isNotEmpty() -> section.copy(items = items)
                        busy -> pendingSection(key)
                        else -> null
                    }
                }
                null -> if (busy) pendingSection(key) else null
                else -> section
            }
        }
    }

    private fun pendingSection(key: String): DiscoverSectionContent.Pending? {
        val slider = discoverSliders[key] ?: return null
        return DiscoverSectionContent.Pending(
            key = key,
            sliderType = slider.type,
            customTitle = slider.title?.takeIf { it.isNotBlank() },
        )
    }

    private fun visibleRowItems(
        key: String,
        items: List<SearchResultItem>,
        settings: PublicSettings?,
    ): List<SearchResultItem> {
        val hideAvailable = settings?.hideAvailable == true && key !in unfilteredKeys
        val filtered = if (hideAvailable) items.filterNot { it.isAvailableOrPartial() } else items
        return filtered.take(SLIDER_ITEM_LIMIT)
    }

    private fun buildGenreBackdrops(genres: List<GenreSliderItem>): Map<Int, String> {
        val usedPaths = mutableSetOf<String>()
        return buildMap {
            genres.forEachIndexed { index, genre ->
                val path =
                    genre.backdrops?.firstOrNull { it !in usedPaths }
                        ?: genre.backdrops?.firstOrNull()
                if (path != null) {
                    usedPaths.add(path)
                    put(
                        genre.id,
                        "${GenreDuotoneColorGenerator.getDuotoneFilterUrlByIndex(index)}$path",
                    )
                }
            }
        }
    }
}

data class RequestsUiState(
    val jellyseerrUrl: String? = null,
    val requests: List<JellyseerrRequest> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingManagementData: Boolean = false,
    val isDeletingRequest: Boolean = false,
    val isProcessingRequest: Boolean = false,
    val error: String? = null,
    val discoverSections: List<DiscoverSectionContent> = emptyList(),
    val isLoadingDiscover: Boolean = false,
    val is4kRequested: Boolean = false,
    val availableServers: List<ServiceSettings> = emptyList(),
    val selectedServer: ServiceSettings? = null,
    val availableProfiles: List<QualityProfile> = emptyList(),
    val selectedProfile: QualityProfile? = null,
    val selectedRootFolder: String? = null,
    val isLoadingServers: Boolean = false,
    val isLoadingProfiles: Boolean = false,
    val selectedRequest: JellyseerrRequest? = null,
    val selectedRequestDetails: MediaDetails? = null,
    val isLoadingDetails: Boolean = false,
    val selectedRequestServerName: String? = null,
    val selectedRequestProfileName: String? = null,
    val availableRootFolders: List<RootFolder> = emptyList(),
    val isAnimeRequest: Boolean = false,
    val requestDialogError: String? = null,
    val publicSettings: PublicSettings? = null,
    val availableLanguageProfiles: List<LanguageProfile> = emptyList(),
    val selectedLanguageProfile: LanguageProfile? = null,
    val availableTags: List<ServiceTag> = emptyList(),
    val selectedTagIds: List<Int> = emptyList(),
)

sealed class DiscoverSectionContent {
    abstract val key: String

    data class Pending(override val key: String, val sliderType: Int, val customTitle: String?) :
        DiscoverSectionContent()

    data class MediaRow(
        override val key: String,
        val sliderType: Int,
        val customTitle: String?,
        val items: List<SearchResultItem>,
        val viewAllType: FilterType?,
        val viewAllId: Int = 0,
        val viewAllData: String? = null,
    ) : DiscoverSectionContent()

    data class MovieGenres(
        override val key: String,
        val genres: List<GenreSliderItem>,
        val backdrops: Map<Int, String>,
    ) : DiscoverSectionContent()

    data class TvGenres(
        override val key: String,
        val genres: List<GenreSliderItem>,
        val backdrops: Map<Int, String>,
    ) : DiscoverSectionContent()

    data class Studios(override val key: String, val studios: List<Studio>) :
        DiscoverSectionContent()

    data class Networks(override val key: String, val networks: List<Network>) :
        DiscoverSectionContent()
}

internal fun parseStreamingData(data: String?): Pair<String, String>? {
    val parts = data?.split(",", limit = 2) ?: return null
    if (parts.size < 2 || parts[0].isBlank() || parts[1].isBlank()) return null
    return parts[0] to parts[1]
}
