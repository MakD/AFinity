package com.makd.afinity.ui.requests

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.jellyseerr.LanguageProfile
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.Permissions
import com.makd.afinity.data.models.jellyseerr.PublicSettings
import com.makd.afinity.data.models.jellyseerr.QualityProfile
import com.makd.afinity.data.models.jellyseerr.RatingsCombined
import com.makd.afinity.data.models.jellyseerr.RootFolder
import com.makd.afinity.data.models.jellyseerr.ServiceDetailsResponse
import com.makd.afinity.data.models.jellyseerr.ServiceSettings
import com.makd.afinity.data.models.jellyseerr.ServiceTag
import com.makd.afinity.data.models.jellyseerr.SonarrSeries
import com.makd.afinity.data.models.jellyseerr.UserQuotaResponse
import com.makd.afinity.data.models.jellyseerr.hasPermission
import com.makd.afinity.data.repository.JellyseerrRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel
class SeerrRequestDialogViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val jellyseerrRepository: JellyseerrRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SeerrRequestDialogUiState())
    val uiState: StateFlow<SeerrRequestDialogUiState> = _uiState.asStateFlow()

    private val _currentUser = MutableStateFlow<JellyseerrUser?>(null)
    val currentUser: StateFlow<JellyseerrUser?> = _currentUser.asStateFlow()

    private val _publicSettings = MutableStateFlow<PublicSettings?>(null)
    val publicSettings: StateFlow<PublicSettings?> = _publicSettings.asStateFlow()

    private var lastServiceDetails: ServiceDetailsResponse? = null

    init {
        viewModelScope.launch {
            combine(jellyseerrRepository.currentSessionId, jellyseerrRepository.isAuthenticated) {
                    sessionId,
                    isAuth ->
                    sessionId to isAuth
                }
                .collect { (sessionId, isAuth) ->
                    if (sessionId != null && isAuth) {
                        loadCurrentUser()
                        loadPublicSettings()
                    } else {
                        _currentUser.value = null
                        dismissRequestDialog()
                        _publicSettings.value = null
                    }
                }
        }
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

    private suspend fun refreshCurrentUser() {
        jellyseerrRepository.getCurrentUser().onSuccess { user -> _currentUser.value = user }
    }

    private fun loadPublicSettings() {
        viewModelScope.launch {
            jellyseerrRepository.getPublicSettings().onSuccess { settings ->
                _publicSettings.value = settings
            }
        }
    }

    private fun refreshUserQuota() {
        val userId = _uiState.value.selectedRequestUser?.id ?: _currentUser.value?.id ?: return
        viewModelScope.launch {
            jellyseerrRepository.getUserQuota(userId).onSuccess { quota ->
                _uiState.update {
                    val activeUserId = it.selectedRequestUser?.id ?: _currentUser.value?.id
                    if (activeUserId == userId) it.copy(userQuota = quota) else it
                }
            }
        }
    }

    private fun loadRequestableUsers() {
        val current = _currentUser.value ?: return
        if (
            !current.hasPermission(Permissions.MANAGE_REQUESTS) &&
                !current.hasPermission(Permissions.MANAGE_USERS)
        )
            return
        viewModelScope.launch {
            jellyseerrRepository.getUsers().onSuccess { users ->
                _uiState.update {
                    it.copy(
                        availableUsers = users,
                        selectedRequestUser =
                            it.selectedRequestUser
                                ?: users.firstOrNull { user -> user.id == current.id }
                                ?: current,
                    )
                }
            }
        }
    }

    fun selectLanguageProfile(profile: LanguageProfile) {
        _uiState.update { it.copy(selectedLanguageProfile = profile) }
    }

    fun toggleTag(tagId: Int) {
        _uiState.update {
            it.copy(
                selectedTagIds =
                    if (tagId in it.selectedTagIds) it.selectedTagIds - tagId
                    else it.selectedTagIds + tagId,
            )
        }
    }

    fun selectRequestUser(user: JellyseerrUser) {
        _uiState.update { it.copy(selectedRequestUser = user) }
        refreshUserQuota()
    }

    fun selectTvdbCandidate(candidate: SonarrSeries) {
        _uiState.update { it.copy(selectedTvdbId = candidate.tvdbId) }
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
                    lastServiceDetails = serviceDetails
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
            val pending = it.pendingRequest
            val laneDisabled = if (is4k) it.disabledSeasons4k else it.disabledSeasonsHd
            val switchSeasons =
                pending?.mediaType == MediaType.TV &&
                    !it.isFetchingTvDetails &&
                    it.showRequestDialog
            it.copy(
                is4kRequested = is4k,
                disabledSeasons = if (switchSeasons) laneDisabled else it.disabledSeasons,
                selectedSeasons =
                    if (switchSeasons) {
                        initialSeasons(
                            pending.seasonNumbers.filter { season -> season !in laneDisabled },
                            it.preselectedSeasons,
                        )
                    } else {
                        it.selectedSeasons
                    },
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
        val mediaType = _uiState.value.pendingRequest?.mediaType ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingServers = true) }
            jellyseerrRepository
                .getServiceSettings(mediaType)
                .fold(
                    onSuccess = { servers ->
                        val finalServers = servers.filter { it.is4k == is4k }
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
        val mediaType = _uiState.value.pendingRequest?.mediaType ?: return
        viewModelScope.launch { loadProfilesForService(mediaType, server.id, null) }
    }

    fun selectProfile(profile: QualityProfile) {
        _uiState.update { it.copy(selectedProfile = profile) }
    }

    fun selectRootFolder(path: String) {
        _uiState.update { it.copy(selectedRootFolder = path) }
    }

    fun showSeasonRequest(show: MediaDetails, season: Int) {
        showRequestDialog(
            tmdbId = show.id,
            mediaType = MediaType.TV,
            title = show.title ?: show.name ?: "",
            posterUrl = show.getPosterUrl(),
            existingStatus = show.mediaInfo?.laneStatus(is4k = false),
            existingStatus4k = show.mediaInfo?.laneStatus(is4k = true),
            knownDetails = show,
            preselectSeasons = listOf(season),
        )
    }

    fun showRequestDialog(
        tmdbId: Int,
        mediaType: MediaType,
        title: String,
        posterUrl: String?,
        availableSeasons: Int = 0,
        existingStatus: MediaStatus? = null,
        existingStatus4k: MediaStatus? = null,
        is4k: Boolean = false,
        knownDetails: MediaDetails? = null,
        preselectSeasons: List<Int>? = null,
    ) {
        _uiState.update {
            it.copy(
                showRequestDialog = true,
                isFetchingTvDetails = true,
                pendingRequest =
                    PendingRequest(
                        tmdbId,
                        mediaType,
                        title,
                        posterUrl,
                        availableSeasons,
                        existingStatus,
                        existingStatus4k,
                    ),
                selectedSeasons = emptyList(),
                preselectedSeasons = preselectSeasons,
                disabledSeasons = emptyList(),
                disabledSeasonsHd = emptyList(),
                disabledSeasons4k = emptyList(),
                is4kLaneBlocked = false,
                tvdbCandidates = emptyList(),
                selectedTvdbId = null,
                availableUsers = emptyList(),
                selectedRequestUser = null,
                isAnimeRequest = false,
                requestDialogError = null,
            )
        }
        lastServiceDetails = null
        setIs4kRequested(is4k)

        viewModelScope.launch {
            val authJob = async { refreshCurrentUser() }
            val detailsJob = async {
                when {
                    knownDetails != null -> Result.success(knownDetails)
                    mediaType == MediaType.TV -> jellyseerrRepository.getTvDetails(tmdbId)
                    else -> jellyseerrRepository.getMovieDetails(tmdbId)
                }
            }
            authJob.await()
            refreshUserQuota()
            loadRequestableUsers()
            val detailsResult = detailsJob.await()

            val isStillCurrent = { state: SeerrRequestDialogUiState ->
                state.showRequestDialog && state.pendingRequest?.tmdbId == tmdbId
            }

            detailsResult.fold(
                onSuccess = { details ->
                    val seasonNumbers =
                        if (mediaType == MediaType.TV) {
                            details.requestableSeasonNumbers(
                                includeSpecials =
                                    _publicSettings.value?.enableSpecialEpisodes == true,
                            )
                        } else {
                            emptyList()
                        }
                    val seasonCount = seasonNumbers.size
                    val mediaInfo = details.mediaInfo
                    val disabledHd = mediaInfo?.blockedSeasons(is4k = false).orEmpty()
                    val disabled4k = mediaInfo?.blockedSeasons(is4k = true).orEmpty()
                    val fourKLaneBlocked =
                        if (mediaType == MediaType.TV) {
                            seasonNumbers.isNotEmpty() && seasonNumbers.all { it in disabled4k }
                        } else {
                            mediaInfo?.canRequestLane(is4k = true) == false
                        }

                    _uiState.update { state ->
                        if (!isStillCurrent(state)) state
                        else {
                            val laneDisabled = if (state.is4kRequested) disabled4k else disabledHd
                            val selectableSeasons =
                                initialSeasons(
                                    seasonNumbers.filter { it !in laneDisabled },
                                    state.preselectedSeasons,
                                )
                            state.copy(
                                isFetchingTvDetails = false,
                                pendingRequest =
                                    PendingRequest(
                                        tmdbId,
                                        mediaType,
                                        details.title ?: details.name ?: title,
                                        details.getPosterUrl(),
                                        seasonCount,
                                        mediaInfo?.laneStatus(is4k = false) ?: existingStatus,
                                        mediaInfo?.laneStatus(is4k = true) ?: existingStatus4k,
                                        details.getBackdropUrl(),
                                        details.tagline,
                                        details.overview,
                                        details.releaseDate ?: details.firstAirDate,
                                        details.runtime,
                                        details.voteAverage,
                                        details.getCertification(),
                                        details.originalLanguage,
                                        details.getDirector(),
                                        details.getGenreNames(),
                                        details.ratingsCombined,
                                        seasonNumbers,
                                    ),
                                selectedSeasons = selectableSeasons,
                                disabledSeasons = laneDisabled,
                                disabledSeasonsHd = disabledHd,
                                disabledSeasons4k = disabled4k,
                                is4kLaneBlocked = fourKLaneBlocked,
                                isAnimeRequest = mediaType == MediaType.TV && details.isAnime(),
                            )
                        }
                    }
                    if (mediaType == MediaType.TV && details.isAnime()) {
                        lastServiceDetails?.let { cached ->
                            if (isStillCurrent(_uiState.value)) {
                                applyServiceDefaults(cached, null, keepRootFolder = false)
                            }
                        }
                    }
                    if (mediaType == MediaType.TV && details.externalIds?.tvdbId == null) {
                        launch {
                            jellyseerrRepository.sonarrLookup(tmdbId).onSuccess { results ->
                                val candidates = results.filter { it.tvdbId > 0 }.take(6)
                                _uiState.update { state ->
                                    if (!isStillCurrent(state)) state
                                    else
                                        state.copy(
                                            tvdbCandidates = candidates,
                                            selectedTvdbId = candidates.firstOrNull()?.tvdbId,
                                        )
                                }
                            }
                        }
                    }
                },
                onFailure = { error ->
                    Timber.w(error, "Failed to fetch details")
                    _uiState.update { state ->
                        if (!isStillCurrent(state)) state
                        else
                            state.copy(
                                isFetchingTvDetails = false,
                                selectedSeasons =
                                    if (mediaType == MediaType.TV && availableSeasons > 0)
                                        (1..availableSeasons).toList()
                                    else emptyList(),
                                disabledSeasons = emptyList(),
                            )
                    }
                },
            )
        }
    }

    fun confirmRequest() {
        val pending = _uiState.value.pendingRequest ?: return
        val state = _uiState.value
        if (pending.mediaType == MediaType.TV && state.isFetchingTvDetails) return
        val seasons =
            if (pending.mediaType == MediaType.TV) state.selectedSeasons.takeIf { it.isNotEmpty() }
            else null
        if (isOverQuota(pending.mediaType, seasons?.size ?: 0, state.userQuota)) return
        createRequest(pending.tmdbId, pending.mediaType, seasons)
    }

    private fun createRequest(mediaId: Int, mediaType: MediaType, seasons: List<Int>?) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingRequest = true, requestDialogError = null) }
            jellyseerrRepository
                .createRequest(
                    mediaId = mediaId,
                    mediaType = mediaType,
                    seasons = seasons,
                    is4k = state.is4kRequested,
                    serverId = state.selectedServer?.id,
                    profileId = state.selectedProfile?.id,
                    rootFolder = state.selectedRootFolder,
                    tvdbId = state.selectedTvdbId.takeIf { mediaType == MediaType.TV },
                    languageProfileId =
                        state.selectedLanguageProfile?.id.takeIf { mediaType == MediaType.TV },
                    tags = state.selectedTagIds.takeIf { state.availableTags.isNotEmpty() },
                    userId = state.selectedRequestUser?.id?.takeIf { it != _currentUser.value?.id },
                )
                .fold(
                    onSuccess = {
                        _uiState.update { it.copy(isCreatingRequest = false) }
                        dismissRequestDialog()
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isCreatingRequest = false,
                                requestDialogError =
                                    context.getString(
                                        R.string.error_request_create_failed_fmt,
                                        error.message.orEmpty(),
                                    ),
                            )
                        }
                    },
                )
        }
    }

    private fun isOverQuota(
        mediaType: MediaType,
        seasonCount: Int,
        quota: UserQuotaResponse?,
    ): Boolean {
        quota ?: return false
        return when (mediaType) {
            MediaType.MOVIE -> quota.movie.hasLimit() && (quota.movie.remaining ?: 0) <= 0
            MediaType.TV -> quota.tv.hasLimit() && seasonCount > (quota.tv.remaining ?: 0)
        }
    }

    fun dismissRequestDialog() {
        lastServiceDetails = null
        _uiState.update { SeerrRequestDialogUiState(isCreatingRequest = it.isCreatingRequest) }
    }

    private fun initialSeasons(laneSeasons: List<Int>, preselect: List<Int>?): List<Int> {
        if (preselect == null || _publicSettings.value?.partialRequestsEnabled == false) {
            return laneSeasons
        }
        return laneSeasons.filter { it in preselect }.ifEmpty { laneSeasons }
    }

    fun setSelectedSeasons(seasons: List<Int>) {
        _uiState.update { state ->
            val tvQuota = state.userQuota?.tv
            val expanding = seasons.size > state.selectedSeasons.size
            val blocked =
                tvQuota != null &&
                    tvQuota.hasLimit() &&
                    expanding &&
                    seasons.size > (tvQuota.remaining ?: 0)
            if (blocked) state else state.copy(selectedSeasons = seasons)
        }
    }
}

data class SeerrRequestDialogUiState(
    val showRequestDialog: Boolean = false,
    val pendingRequest: PendingRequest? = null,
    val isCreatingRequest: Boolean = false,
    val requestDialogError: String? = null,
    val isFetchingTvDetails: Boolean = false,
    val selectedSeasons: List<Int> = emptyList(),
    val preselectedSeasons: List<Int>? = null,
    val disabledSeasons: List<Int> = emptyList(),
    val disabledSeasonsHd: List<Int> = emptyList(),
    val disabledSeasons4k: List<Int> = emptyList(),
    val is4kLaneBlocked: Boolean = false,
    val is4kRequested: Boolean = false,
    val availableServers: List<ServiceSettings> = emptyList(),
    val selectedServer: ServiceSettings? = null,
    val availableProfiles: List<QualityProfile> = emptyList(),
    val selectedProfile: QualityProfile? = null,
    val availableRootFolders: List<RootFolder> = emptyList(),
    val selectedRootFolder: String? = null,
    val isLoadingServers: Boolean = false,
    val isLoadingProfiles: Boolean = false,
    val availableLanguageProfiles: List<LanguageProfile> = emptyList(),
    val selectedLanguageProfile: LanguageProfile? = null,
    val availableTags: List<ServiceTag> = emptyList(),
    val selectedTagIds: List<Int> = emptyList(),
    val availableUsers: List<JellyseerrUser> = emptyList(),
    val selectedRequestUser: JellyseerrUser? = null,
    val tvdbCandidates: List<SonarrSeries> = emptyList(),
    val selectedTvdbId: Int? = null,
    val isAnimeRequest: Boolean = false,
    val userQuota: UserQuotaResponse? = null,
)

data class PendingRequest(
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val posterUrl: String?,
    val availableSeasons: Int = 0,
    val existingStatus: MediaStatus? = null,
    val existingStatus4k: MediaStatus? = null,
    val backdropUrl: String? = null,
    val tagline: String? = null,
    val overview: String? = null,
    val releaseDate: String? = null,
    val runtime: Int? = null,
    val voteAverage: Double? = null,
    val certification: String? = null,
    val originalLanguage: String? = null,
    val director: String? = null,
    val genres: List<String> = emptyList(),
    val ratingsCombined: RatingsCombined? = null,
    val seasonNumbers: List<Int> = emptyList(),
)
