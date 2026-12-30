package com.makd.afinity.ui.settings.servers

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.database.dao.AudiobookshelfDao
import com.makd.afinity.data.database.dao.JellyseerrDao
import com.makd.afinity.data.database.entities.AudiobookshelfAddressEntity
import com.makd.afinity.data.database.entities.JellyseerrAddressEntity
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.ListeningStats
import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.server.AddressCheck
import com.makd.afinity.data.models.server.ConnectionType
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.models.server.ServerAddress
import com.makd.afinity.data.models.server.ServerStorage
import com.makd.afinity.data.network.UrlCandidates
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.JellyfinRepository
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.data.repository.calendar.CalendarStore
import com.makd.afinity.data.repository.lastfm.LastFmRepository
import com.makd.afinity.data.repository.lastfm.PopularitySource
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.util.Locality
import com.makd.afinity.util.NetworkLocality
import com.makd.afinity.util.isLocalAddress
import com.makd.afinity.util.isTailscaleAddress
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Provider
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import timber.log.Timber

data class ServerManagementState(
    val servers: List<ServerWithUserCount> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val serverToDelete: ServerWithUserCount? = null,
    val detailServer: ServerWithUserCount? = null,
    val detailStats: ServerDetailStats? = null,
    val detailStorage: ServerStorage? = null,
    val statsLoading: Boolean = false,
    val pendingAddress: PendingAddress? = null,
)

enum class PendingAddressKind {
    JELLYSEERR,
    AUDIOBOOKSHELF,
}

data class PendingAddress(
    val kind: PendingAddressKind,
    val serverId: String,
    val userId: String,
    val url: String,
)

data class ServiceStatus(
    val jellyseerrConfigured: Boolean = false,
    val audiobookshelfConfigured: Boolean = false,
    val tmdbConfigured: Boolean = false,
    val mdbListConfigured: Boolean = false,
    val omdbConfigured: Boolean = false,
    val lastFmConfigured: Boolean = false,
    val listenBrainzConfigured: Boolean = false,
    val wikidataEnabled: Boolean = false,
    val subtitleDbEnabled: Boolean = false,
)

data class UserServiceInfo(
    val userId: String,
    val userName: String,
    val serviceStatus: ServiceStatus = ServiceStatus(),
)

data class JellyfinStats(
    val movieCount: Int = 0,
    val seriesCount: Int = 0,
    val episodeCount: Int = 0,
    val boxsetCount: Int = 0,
    val albumCount: Int = 0,
    val songCount: Int = 0,
    val artistCount: Int = 0,
    val musicVideoCount: Int = 0,
    val bookCount: Int = 0,
    val trailerCount: Int = 0,
    val programCount: Int = 0,
    val itemCount: Int = 0,
)

data class JellyseerrStats(
    val user: JellyseerrUser? = null,
    val totalRequests: Int = 0,
    val pendingRequests: Int = 0,
    val approvedRequests: Int = 0,
    val availableRequests: Int = 0,
    val declinedRequests: Int = 0,
    val failedRequests: Int = 0,
)

data class AudiobookshelfStats(
    val libraries: List<Library> = emptyList(),
    val inProgressCount: Int = 0,
    val totalItems: Int = 0,
    val totalDurationHours: Double = 0.0,
    val totalListeningTimeSeconds: Double = 0.0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val finishedCount: Int = 0,
    val activeDays: Int = 0,
    val todaySeconds: Double = 0.0,
    val weekSeconds: Double = 0.0,
    val monthSeconds: Double = 0.0,
)

data class ServerDetailStats(
    val jellyfinStats: JellyfinStats? = null,
    val jellyseerrStats: JellyseerrStats? = null,
    val audiobookshelfStats: AudiobookshelfStats? = null,
)

data class ServerWithUserCount(
    val server: Server,
    val addresses: List<ServerAddress> = emptyList(),
    val userCount: Int,
    val currentUserId: String? = null,
    val currentUserServiceStatus: ServiceStatus = ServiceStatus(),
    val userServices: List<UserServiceInfo> = emptyList(),
    val addressType: ConnectionType = ConnectionType.REMOTE,
    val currentConnectionUrl: String = "",
    val currentConnectionType: ConnectionType = ConnectionType.REMOTE,
    val isActiveServer: Boolean = false,
    val jellyseerrAddresses: List<JellyseerrAddressEntity> = emptyList(),
    val audiobookshelfAddresses: List<AudiobookshelfAddressEntity> = emptyList(),
    val jellyseerrConnectionUrl: String? = null,
    val jellyseerrConnectionType: ConnectionType? = null,
    val audiobookshelfConnectionUrl: String? = null,
    val audiobookshelfConnectionType: ConnectionType? = null,
)

@HiltViewModel
class ServerManagementViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val sessionManager: SessionManager,
    private val offlineModeManager: OfflineModeManager,
    private val databaseRepository: DatabaseRepository,
    private val jellyseerrDao: JellyseerrDao,
    private val audiobookshelfDao: AudiobookshelfDao,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val preferencesRepository: PreferencesRepository,
    private val authRepository: AuthRepository,
    private val serverRepository: ServerRepository,
    private val jellyseerrRepositoryProvider: Provider<JellyseerrRepository>,
    private val audiobookshelfRepositoryProvider: Provider<AudiobookshelfRepository>,
    private val jellyfinRepositoryProvider: Provider<JellyfinRepository>,
    private val networkLocality: NetworkLocality,
    private val lastFmRepository: LastFmRepository,
    private val calendarStore: CalendarStore,
) : ViewModel() {

    private val _state = MutableStateFlow(ServerManagementState())
    val state: StateFlow<ServerManagementState> = _state.asStateFlow()

    val isAdmin: StateFlow<Boolean?> =
        sessionManager.currentSession
            .map { it?.isAdmin }
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                sessionManager.currentSession.value?.isAdmin,
            )

    val isAudiobookshelfAdmin: StateFlow<Boolean> = flow {
        emitAll(audiobookshelfRepositoryProvider.get().currentAccount)
    }
        .map { it?.isAdmin == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val isAudiobookshelfReachable: StateFlow<Boolean> = flow {
        emitAll(audiobookshelfRepositoryProvider.get().isReachable)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private var storageJob: Job? = null

    val isOffline: StateFlow<Boolean> =
        offlineModeManager.isOffline.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        loadServers()
        viewModelScope.launch {
            sessionManager.currentSession.drop(1).collect { _ -> reloadAndRefreshDetail() }
        }
        viewModelScope.launch {
            lastFmRepository.keyStatusVersion.drop(1).collect { _ -> reloadAndRefreshDetail() }
        }
        viewModelScope.launch {
            sessionManager.currentSession.collectLatest { _ -> lastFmRepository.checkKeys() }
        }
    }

    fun loadServers() {
        viewModelScope.launch {
            try {
                _state.value = _state.value.copy(isLoading = true, error = null)
                loadServersInternal()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error loading servers")
                _state.value =
                    _state.value.copy(
                        error = e.message ?: context.getString(R.string.error_load_servers_failed),
                        isLoading = false,
                    )
            }
        }
    }

    private fun classifyAddress(address: String): ConnectionType {
        return when {
            isTailscaleAddress(address) -> ConnectionType.TAILSCALE
            isLocalAddress(address) -> ConnectionType.LOCAL
            else -> ConnectionType.REMOTE
        }
    }

    private suspend fun resolveLiveAddress(address: String): ConnectionType {
        return when (networkLocality.resolve(address)) {
            Locality.ON_LINK -> ConnectionType.LOCAL
            Locality.TAILSCALE -> ConnectionType.TAILSCALE
            Locality.TUNNELLED -> ConnectionType.VPN
            Locality.PUBLIC -> ConnectionType.REMOTE
            Locality.UNKNOWN -> classifyAddress(address)
        }
    }

    fun showDeleteConfirmation(serverWithUserCount: ServerWithUserCount) {
        _state.value = _state.value.copy(serverToDelete = serverWithUserCount)
    }

    fun hideDeleteConfirmation() {
        _state.value = _state.value.copy(serverToDelete = null)
    }

    fun deleteServer(serverId: String) {
        viewModelScope.launch {
            try {
                _state.value =
                    _state.value.copy(isLoading = true, error = null, serverToDelete = null)

                val currentSession = sessionManager.currentSession.value
                if (currentSession?.serverId == serverId) {
                    _state.value =
                        _state.value.copy(
                            error = context.getString(R.string.error_delete_active_server),
                            isLoading = false,
                        )
                    return@launch
                }

                withContext(NonCancellable) {
                    securePreferencesRepository
                        .getAllServerUserTokens()
                        .filter { it.serverId == serverId }
                        .forEach { token ->
                            authRepository.revokeToken(serverId, token.userId).onFailure {
                                Timber.w(it, "Failed to revoke token for ${token.userId}")
                            }
                        }

                    databaseRepository.deleteServer(serverId)
                    databaseRepository.clearServerData(serverId)
                    calendarStore.deleteServer(serverId)
                    securePreferencesRepository.clearAllServerTokens(serverId)
                }
                loadServers()

                Timber.d("Server deleted successfully: $serverId")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error deleting server")
                _state.value =
                    _state.value.copy(
                        error = e.message ?: context.getString(R.string.error_delete_server_failed),
                        isLoading = false,
                    )
            }
        }
    }

    fun deleteAddress(addressId: UUID) {
        viewModelScope.launch {
            try {
                databaseRepository.deleteServerAddress(addressId)
                reloadAndRefreshDetail()
                Timber.d("Server address deleted: $addressId")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error deleting server address")
                _state.value = _state.value.copy(error = e.message)
            }
        }
    }

    fun setPrimaryAddress(serverId: String, newPrimaryAddress: String) {
        viewModelScope.launch {
            try {
                val server = databaseRepository.getServer(serverId) ?: return@launch
                val oldPrimary = server.address
                if (oldPrimary != newPrimaryAddress) {
                    val oldExists = databaseRepository.getServerAddressByUrl(serverId, oldPrimary)
                    if (oldExists == null) {
                        databaseRepository.insertServerAddress(
                            ServerAddress(
                                id = UUID.randomUUID(),
                                serverId = serverId,
                                address = oldPrimary,
                            ),
                        )
                    }
                }
                databaseRepository.updateServer(server.copy(address = newPrimaryAddress))
                reloadAndRefreshDetail()
                Timber.d("Primary address updated for server $serverId: $newPrimaryAddress")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error setting primary address")
                _state.value = _state.value.copy(error = e.message)
            }
        }
    }

    fun showServerDetail(serverWithUserCount: ServerWithUserCount) {
        _state.value =
            _state.value.copy(
                detailServer = serverWithUserCount,
                detailStats = ServerDetailStats(),
                detailStorage = null,
                statsLoading = serverWithUserCount.isActiveServer,
            )
        storageJob?.cancel()
        if (serverWithUserCount.isActiveServer) {
            loadDetailStats(serverWithUserCount)
            loadDetailStorage(serverWithUserCount.server.id)
        }
    }

    fun hideServerDetail() {
        storageJob?.cancel()
        _state.value =
            _state.value.copy(detailServer = null, detailStats = null, detailStorage = null)
    }

    private fun loadDetailStorage(serverId: String) {
        storageJob = viewModelScope.launch {
            if (isAdmin.first { it != null } != true) return@launch
            jellyfinRepositoryProvider.get().getServerStorageFlow(serverId).collect { storage ->
                _state.value = _state.value.copy(detailStorage = storage)
            }
        }
    }

    private fun loadDetailStats(serverWithCount: ServerWithUserCount) {
        val status = serverWithCount.currentUserServiceStatus
        val serverId = serverWithCount.server.id

        viewModelScope.launch {
            try {
                val jellyfinRepository = jellyfinRepositoryProvider.get()
                jellyfinRepository.getLibraryStatsFlow(serverId).collect { freshJellyfinStats ->
                    val currentStats = _state.value.detailStats ?: ServerDetailStats()

                    _state.value =
                        _state.value.copy(
                            detailStats = currentStats.copy(jellyfinStats = freshJellyfinStats),
                            statsLoading = false,
                        )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error loading Jellyfin stats")
                _state.value = _state.value.copy(statsLoading = false)
            }
        }

        if (status.jellyseerrConfigured) {
            viewModelScope.launch {
                try {
                    val stats = loadJellyseerrStats()
                    val currentStats = _state.value.detailStats ?: ServerDetailStats()
                    _state.value =
                        _state.value.copy(detailStats = currentStats.copy(jellyseerrStats = stats))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Error loading Jellyseerr stats")
                }
            }
        }

        if (status.audiobookshelfConfigured) {
            viewModelScope.launch {
                try {
                    val stats = loadAudiobookshelfStats()
                    val currentStats = _state.value.detailStats ?: ServerDetailStats()
                    _state.value =
                        _state.value.copy(
                            detailStats = currentStats.copy(audiobookshelfStats = stats),
                        )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Error loading Audiobookshelf stats")
                }
            }
        }
    }

    private suspend fun loadJellyseerrStats(): JellyseerrStats {
        val jellyseerrRepository = jellyseerrRepositoryProvider.get()
        return try {
            val user = jellyseerrRepository.getCurrentUser().getOrNull()
            val counts = jellyseerrRepository.getRequestCounts().getOrNull()
            JellyseerrStats(
                user = user,
                totalRequests = counts?.total ?: 0,
                pendingRequests = counts?.pending ?: 0,
                approvedRequests = counts?.approved ?: 0,
                availableRequests = counts?.completed ?: 0,
                declinedRequests = counts?.declined ?: 0,
                failedRequests = counts?.failed ?: 0,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load Jellyseerr stats")
            JellyseerrStats()
        }
    }

    private suspend fun loadAudiobookshelfStats(): AudiobookshelfStats {
        val absRepository = audiobookshelfRepositoryProvider.get()
        return try {
            val libraryList = absRepository.refreshLibraries().getOrDefault(emptyList())
            val libraries = libraryList.map { lib ->
                val stats = absRepository.getLibraryStats(lib.id).getOrNull()
                if (stats != null) lib.copy(stats = stats) else lib
            }
            val inProgress = absRepository.getInProgressItemsFlow().first()
            val totalItems = libraries.sumOf { it.stats?.totalItems ?: 0 }
            val totalDurationSec = libraries.sumOf { it.stats?.totalDuration ?: 0.0 }
            val allProgress = absRepository.getAllProgressFlow().first()
            val finishedCount = allProgress.values.count { it.isFinished }
            val listeningStats = absRepository.getListeningStats().getOrNull()
            val dailyMap = listeningStats?.let { extractDailySeconds(it) } ?: emptyMap()

            AudiobookshelfStats(
                libraries = libraries,
                inProgressCount = inProgress.size,
                totalItems = totalItems,
                totalDurationHours = totalDurationSec / 3600.0,
                totalListeningTimeSeconds = listeningStats?.totalTime ?: 0.0,
                currentStreak = calculateCurrentStreak(dailyMap),
                longestStreak = calculateLongestStreak(dailyMap),
                finishedCount = finishedCount,
                activeDays = dailyMap.count { it.value > 0 },
                todaySeconds = todaySeconds(dailyMap),
                weekSeconds = periodSeconds(dailyMap, 7),
                monthSeconds = periodSeconds(dailyMap, 30),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load Audiobookshelf stats")
            AudiobookshelfStats()
        }
    }

    private fun extractDailySeconds(stats: ListeningStats): Map<String, Double> {
        val rawMap = stats.dayListeningMap ?: stats.days ?: return emptyMap()
        return rawMap.mapValues { (_, value) ->
            when (value) {
                is JsonPrimitive -> value.doubleOrNull ?: 0.0
                is JsonObject -> {
                    val time = value["timeListening"]
                    (time as? JsonPrimitive)?.doubleOrNull
                        ?: (value["totalTime"] as? JsonPrimitive)?.doubleOrNull
                        ?: 0.0
                }
                else -> 0.0
            }
        }
    }

    private fun todaySeconds(dailyMap: Map<String, Double>): Double {
        val today = java.time.LocalDate.now().toString()
        return dailyMap[today] ?: 0.0
    }

    private fun periodSeconds(dailyMap: Map<String, Double>, days: Int): Double {
        val now = java.time.LocalDate.now()
        return (0 until days).sumOf { i -> dailyMap[now.minusDays(i.toLong()).toString()] ?: 0.0 }
    }

    private fun calculateCurrentStreak(dailyMap: Map<String, Double>): Int {
        val now = java.time.LocalDate.now()
        val startOffset = if ((dailyMap[now.toString()] ?: 0.0) > 0) 0 else 1
        var streak = 0
        for (i in startOffset until 365) {
            if ((dailyMap[now.minusDays(i.toLong()).toString()] ?: 0.0) > 0) {
                streak++
            } else break
        }
        return streak
    }

    private fun calculateLongestStreak(dailyMap: Map<String, Double>): Int {
        val sorted =
            dailyMap.keys
                .filter { (dailyMap[it] ?: 0.0) > 0 }
                .mapNotNull { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
                .sorted()
        if (sorted.isEmpty()) return 0
        var longest = 1
        var current = 1
        for (i in 1 until sorted.size) {
            if (sorted[i].toEpochDay() - sorted[i - 1].toEpochDay() == 1L) {
                current++
                if (current > longest) longest = current
            } else {
                current = 1
            }
        }
        return longest
    }

    fun deleteJellyseerrAddress(addressId: UUID) {
        viewModelScope.launch {
            try {
                jellyseerrDao.deleteAddress(addressId)
                reloadAndRefreshDetail()
                Timber.d("Jellyseerr address deleted: $addressId")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error deleting Jellyseerr address")
                _state.value = _state.value.copy(error = e.message)
            }
        }
    }

    fun deleteAudiobookshelfAddress(addressId: UUID) {
        viewModelScope.launch {
            try {
                audiobookshelfDao.deleteAddress(addressId)
                reloadAndRefreshDetail()
                Timber.d("Audiobookshelf address deleted: $addressId")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error deleting Audiobookshelf address")
                _state.value = _state.value.copy(error = e.message)
            }
        }
    }

    fun addJellyseerrAddress(serverId: String, address: String) {
        viewModelScope.launch {
            try {
                val currentSession = sessionManager.currentSession.value ?: return@launch
                if (currentSession.serverId != serverId) return@launch

                _state.value = _state.value.copy(isLoading = true, error = null)

                val candidateUrls = UrlCandidates.jellyseerr(address)

                var validUrl: String? = null
                val repository = jellyseerrRepositoryProvider.get()

                for (url in candidateUrls) {
                    if (repository.verifyServer(url) != null) {
                        validUrl = url
                        break
                    }
                }

                if (validUrl == null) {
                    _state.value =
                        _state.value.copy(
                            error = context.getString(R.string.error_verify_jellyseerr_failed),
                            isLoading = false,
                        )
                    return@launch
                }

                val userId = currentSession.userId.toString()
                val existing = jellyseerrDao.getAddressByUrl(serverId, userId, validUrl)
                if (existing != null) {
                    _state.value =
                        _state.value.copy(
                            error = context.getString(R.string.error_address_already_exists),
                            isLoading = false,
                        )
                    return@launch
                }

                when (repository.verifyAddressIdentity(validUrl)) {
                    AddressCheck.DIFFERENT_SERVER -> {
                        _state.value =
                            _state.value.copy(
                                error =
                                    context.getString(R.string.error_address_different_jellyseerr),
                                isLoading = false,
                            )
                        return@launch
                    }
                    AddressCheck.INDETERMINATE -> {
                        _state.value =
                            _state.value.copy(
                                pendingAddress =
                                    PendingAddress(
                                        kind = PendingAddressKind.JELLYSEERR,
                                        serverId = serverId,
                                        userId = userId,
                                        url = validUrl,
                                    ),
                                isLoading = false,
                            )
                        return@launch
                    }
                    AddressCheck.SAME_SERVER -> Unit
                }

                insertJellyseerrAddress(serverId, userId, validUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error adding Jellyseerr address")
                _state.value = _state.value.copy(error = e.message, isLoading = false)
            }
        }
    }

    fun addAudiobookshelfAddress(serverId: String, address: String) {
        viewModelScope.launch {
            try {
                val currentSession = sessionManager.currentSession.value ?: return@launch
                if (currentSession.serverId != serverId) return@launch

                _state.value = _state.value.copy(isLoading = true, error = null)

                val candidateUrls = UrlCandidates.audiobookshelf(address)

                var validUrl: String? = null
                val repository = audiobookshelfRepositoryProvider.get()

                for (url in candidateUrls) {
                    if (repository.verifyServer(url)) {
                        validUrl = url
                        break
                    }
                }

                if (validUrl == null) {
                    _state.value =
                        _state.value.copy(
                            error = context.getString(R.string.error_verify_audiobookshelf_failed),
                            isLoading = false,
                        )
                    return@launch
                }

                val userId = currentSession.userId.toString()
                val existing = audiobookshelfDao.getAddressByUrl(serverId, userId, validUrl)
                if (existing != null) {
                    _state.value =
                        _state.value.copy(
                            error = context.getString(R.string.error_address_already_exists),
                            isLoading = false,
                        )
                    return@launch
                }

                when (repository.verifyAddressIdentity(validUrl)) {
                    AddressCheck.DIFFERENT_SERVER -> {
                        _state.value =
                            _state.value.copy(
                                error =
                                    context.getString(
                                        R.string.error_address_different_audiobookshelf,
                                    ),
                                isLoading = false,
                            )
                        return@launch
                    }
                    AddressCheck.INDETERMINATE -> {
                        _state.value =
                            _state.value.copy(
                                pendingAddress =
                                    PendingAddress(
                                        kind = PendingAddressKind.AUDIOBOOKSHELF,
                                        serverId = serverId,
                                        userId = userId,
                                        url = validUrl,
                                    ),
                                isLoading = false,
                            )
                        return@launch
                    }
                    AddressCheck.SAME_SERVER -> Unit
                }

                insertAudiobookshelfAddress(serverId, userId, validUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error adding Audiobookshelf address")
                _state.value = _state.value.copy(error = e.message, isLoading = false)
            }
        }
    }

    private suspend fun insertJellyseerrAddress(serverId: String, userId: String, url: String) {
        jellyseerrDao.insertAddress(
            JellyseerrAddressEntity(
                id = UUID.randomUUID(),
                jellyfinServerId = serverId,
                jellyfinUserId = userId,
                address = url,
            ),
        )
        reloadAndRefreshDetail()
        Timber.d("Jellyseerr address added: $url")
    }

    private suspend fun insertAudiobookshelfAddress(
        serverId: String,
        userId: String,
        url: String,
    ) {
        audiobookshelfDao.insertAddress(
            AudiobookshelfAddressEntity(
                id = UUID.randomUUID(),
                jellyfinServerId = serverId,
                jellyfinUserId = userId,
                address = url,
            ),
        )
        reloadAndRefreshDetail()
        Timber.d("Audiobookshelf address added: $url")
    }

    fun confirmPendingAddress() {
        val pending = _state.value.pendingAddress ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(pendingAddress = null, isLoading = true)
            try {
                when (pending.kind) {
                    PendingAddressKind.JELLYSEERR ->
                        insertJellyseerrAddress(pending.serverId, pending.userId, pending.url)
                    PendingAddressKind.AUDIOBOOKSHELF ->
                        insertAudiobookshelfAddress(pending.serverId, pending.userId, pending.url)
                }
                _state.value = _state.value.copy(isLoading = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error adding unverified address")
                _state.value = _state.value.copy(error = e.message, isLoading = false)
            }
        }
    }

    fun dismissPendingAddress() {
        _state.value = _state.value.copy(pendingAddress = null)
    }

    private suspend fun reloadAndRefreshDetail() {
        val detailServerId = _state.value.detailServer?.server?.id
        loadServersInternal()
        if (detailServerId != null) {
            val updated = _state.value.servers.find { it.server.id == detailServerId }
            _state.value = _state.value.copy(detailServer = updated)
        }
    }

    private suspend fun loadServersInternal() {
        val currentSession = sessionManager.currentSession.value
        val currentBaseUrl = serverRepository.currentBaseUrl.value
        val servers = databaseRepository.getAllServers()
        val serversWithCounts = servers.map { server ->
            val users = databaseRepository.getUsersForServer(server.id)
            val addresses =
                databaseRepository.getServerAddresses(server.id).filter {
                    it.address != server.address
                }
            val isActive = currentSession?.serverId == server.id

            val currentUserId = currentSession?.userId?.toString()

            val userServicesList = users.map { user ->
                val userId = user.id.toString()
                val hasJellyseerr = jellyseerrDao.getConfig(server.id, userId) != null
                val hasAudiobookshelf = audiobookshelfDao.getConfig(server.id, userId) != null
                val hasTmdb =
                    !securePreferencesRepository.getTmdbApiKey(server.id, userId).isNullOrBlank()
                val hasMdbList =
                    !securePreferencesRepository.getMdbListApiKey(server.id, userId).isNullOrBlank()
                val hasOmdb =
                    !securePreferencesRepository.getOmdbApiKey(server.id, userId).isNullOrBlank()
                val hasLastFm =
                    !securePreferencesRepository
                        .getLastFmApiKey(server.id, userId)
                        .isNullOrBlank() &&
                        !securePreferencesRepository.isPopularityKeyRefused(
                            server.id,
                            userId,
                            PopularitySource.LAST_FM,
                        )
                val hasListenBrainz =
                    !securePreferencesRepository
                        .getListenBrainzToken(server.id, userId)
                        .isNullOrBlank() &&
                        !securePreferencesRepository.isPopularityKeyRefused(
                            server.id,
                            userId,
                            PopularitySource.LISTENBRAINZ,
                        )
                val wikidataOn = preferencesRepository.getWikidataEnabled(server.id, userId)
                val subtitleDbOn = preferencesRepository.getSubtitleDbEnabled(server.id, userId)

                UserServiceInfo(
                    userId = userId,
                    userName = user.name,
                    serviceStatus =
                        ServiceStatus(
                            jellyseerrConfigured = hasJellyseerr,
                            audiobookshelfConfigured = hasAudiobookshelf,
                            tmdbConfigured = hasTmdb,
                            mdbListConfigured = hasMdbList,
                            omdbConfigured = hasOmdb,
                            lastFmConfigured = hasLastFm,
                            listenBrainzConfigured = hasListenBrainz,
                            wikidataEnabled = wikidataOn,
                            subtitleDbEnabled = subtitleDbOn,
                        ),
                )
            }
            val activeUserId = if (isActive) currentUserId else null
            val allJellyseerrAddresses =
                if (activeUserId != null) {
                    jellyseerrDao.getAddresses(server.id, activeUserId).distinctBy { it.address }
                } else emptyList()
            val allAudiobookshelfAddresses =
                if (activeUserId != null) {
                    audiobookshelfDao.getAddresses(server.id, activeUserId).distinctBy {
                        it.address
                    }
                } else emptyList()

            val currentUserStatus =
                if (isActive && currentUserId != null) {
                    userServicesList.find { it.userId == currentUserId }?.serviceStatus
                        ?: ServiceStatus()
                } else {
                    ServiceStatus(
                        jellyseerrConfigured =
                            userServicesList.any { it.serviceStatus.jellyseerrConfigured },
                        audiobookshelfConfigured =
                            userServicesList.any { it.serviceStatus.audiobookshelfConfigured },
                        tmdbConfigured = userServicesList.any { it.serviceStatus.tmdbConfigured },
                        mdbListConfigured =
                            userServicesList.any { it.serviceStatus.mdbListConfigured },
                        omdbConfigured = userServicesList.any { it.serviceStatus.omdbConfigured },
                        lastFmConfigured =
                            userServicesList.any { it.serviceStatus.lastFmConfigured },
                        listenBrainzConfigured =
                            userServicesList.any { it.serviceStatus.listenBrainzConfigured },
                        wikidataEnabled = userServicesList.any { it.serviceStatus.wikidataEnabled },
                        subtitleDbEnabled =
                            userServicesList.any { it.serviceStatus.subtitleDbEnabled },
                    )
                }
            val connectionUrl =
                if (isActive && currentBaseUrl.isNotBlank()) {
                    currentBaseUrl
                } else {
                    server.address
                }

            val jellyseerrUrl =
                if (isActive && currentUserStatus.jellyseerrConfigured) {
                    securePreferencesRepository.getCachedJellyseerrServerUrl()
                } else null
            val audiobookshelfUrl =
                if (isActive && currentUserStatus.audiobookshelfConfigured) {
                    securePreferencesRepository.getCachedAudiobookshelfServerUrl()
                } else null

            ServerWithUserCount(
                server = server,
                addresses = addresses,
                userCount = users.size,
                currentUserId = currentUserId,
                currentUserServiceStatus = currentUserStatus,
                userServices = userServicesList,
                addressType = classifyAddress(server.address),
                currentConnectionUrl = connectionUrl,
                currentConnectionType =
                    if (isActive) offlineModeManager.connectionType.value
                    else classifyAddress(connectionUrl),
                isActiveServer = isActive,
                jellyseerrAddresses = allJellyseerrAddresses,
                audiobookshelfAddresses = allAudiobookshelfAddresses,
                jellyseerrConnectionUrl = jellyseerrUrl,
                jellyseerrConnectionType = jellyseerrUrl?.let { resolveLiveAddress(it) },
                audiobookshelfConnectionUrl = audiobookshelfUrl,
                audiobookshelfConnectionType = audiobookshelfUrl?.let { resolveLiveAddress(it) },
            )
        }

        _state.value = _state.value.copy(servers = serversWithCounts, isLoading = false)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }
}
