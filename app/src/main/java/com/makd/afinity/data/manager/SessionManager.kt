package com.makd.afinity.data.manager

import com.makd.afinity.data.image.ImageRef
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.models.user.User
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.server.AddressResolutionResult
import com.makd.afinity.data.repository.server.ServerAddressResolver
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.di.NetworkModule
import com.makd.afinity.di.ProberClient
import com.makd.afinity.util.forUser
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import org.jellyfin.sdk.api.operations.LibraryApi
import org.jellyfin.sdk.api.operations.UserApi
import org.jellyfin.sdk.api.sockets.DefaultSocketApi
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.UserConfiguration
import org.jellyfin.sdk.model.api.UserDto
import timber.log.Timber

enum class UnreachableReason {
    NO_ROUTE,
    ALL_ADDRESSES_FAILED,
    PERMISSION_REQUIRED,
}

data class Session(
    val serverId: String,
    val userId: UUID,
    val serverUrl: String,
    val user: User? = null,
    val server: Server? = null,
    val isAdmin: Boolean? = null,
    val canAccessLiveTv: Boolean? = null,
    val canDownload: Boolean? = null,
    val canDeleteMedia: Boolean? = null,
    val canManageLiveTv: Boolean? = null,
    val canManageCollections: Boolean? = null,
    val canManageSubtitles: Boolean? = null,
    val hasSubtitleProvider: Boolean? = null,
    val userConfiguration: UserConfiguration? = null,
) {
    val imageBase: String
        get() = ImageRef.jellyfinBase(serverId)
}

@Singleton
class SessionManager
@Inject
constructor(
    private val serverRepository: ServerRepository,
    private val databaseRepository: DatabaseRepository,
    private val securePrefsRepository: SecurePreferencesRepository,
    private val jellyseerrRepository: JellyseerrRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val serverAddressResolver: ServerAddressResolver,
    private val jellyfin: Jellyfin,
    private val deviceInfo: DeviceInfo,
    @param:ProberClient private val proberJellyfin: Jellyfin,
    @ApplicationScope private val sessionScope: CoroutineScope,
) {
    private var backgroundClient: Pair<String, ApiClient>? = null

    private val _currentSession = MutableStateFlow<Session?>(null)
    val currentSession: StateFlow<Session?> = _currentSession.asStateFlow()

    private val _isServerReachable = MutableStateFlow(true)
    val isServerReachable: StateFlow<Boolean> = _isServerReachable.asStateFlow()

    private val _unreachableReason = MutableStateFlow<UnreachableReason?>(null)
    val unreachableReason: StateFlow<UnreachableReason?> = _unreachableReason.asStateFlow()

    private val _needsLocalNetworkPermission = MutableStateFlow(false)
    val needsLocalNetworkPermission: StateFlow<Boolean> = _needsLocalNetworkPermission.asStateFlow()

    fun clearLocalNetworkPermissionPrompt() {
        _needsLocalNetworkPermission.value = false
    }

    /**
     * True while switchUser() is replacing the session. currentSession is overwritten in place
     * during a switch (never nulled), so isAuthenticated never toggles false->true on its own; UI
     * layers that need to react to an account switch should observe this instead.
     */
    private val _isSwitchingSession = MutableStateFlow(false)
    val isSwitchingSession: StateFlow<Boolean> = _isSwitchingSession.asStateFlow()
    private val switchingCallCount = AtomicInteger(0)

    private val apiClients = ConcurrentHashMap<String, ApiClient>()
    private val sessionMutex = Mutex()

    init {
        sessionScope.launch {
            _isServerReachable
                .drop(1)
                .filter { reachable -> reachable }
                .collect { recheckLinkedServices() }
        }
    }

    private suspend fun recheckLinkedServices() = coroutineScope {
        launch {
            try {
                jellyseerrRepository.recheckConnection()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to recheck Jellyseerr connection")
            }
        }
        launch {
            try {
                audiobookshelfRepository.recheckConnection()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to recheck Audiobookshelf connection")
            }
        }
    }

    private fun clientKey(serverId: String, userId: UUID): String = "$serverId|$userId"

    suspend fun startSession(
        serverUrl: String,
        serverId: String,
        userId: UUID,
        accessToken: String,
        urlPreValidated: Boolean = false,
        beforeCommit: suspend () -> Unit = {},
    ): Result<Unit> = sessionMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val user = databaseRepository.getUser(userId)
                val server = databaseRepository.getServer(serverId)

                val sawUnauthorized = AtomicBoolean(false)
                val probedUser = AtomicReference<UserDto?>(null)
                val acceptSlowServer: (String) -> Boolean = { address ->
                    Timber.w("$address is the right server but slow to check the sign-in")
                    !sawUnauthorized.get()
                }
                val validator: suspend (String) -> Boolean = { address ->
                    try {
                        val tempClient =
                            proberJellyfin
                                .createApi(
                                    baseUrl = address,
                                    httpClientOptions = NetworkModule.PROBE_HTTP_OPTIONS,
                                )
                                .also { it.update(accessToken = accessToken) }
                        val response =
                            withTimeoutOrNull(3.seconds) { UserApi(tempClient).getCurrentUser() }
                        if (response == null) {
                            acceptSlowServer(address)
                        } else {
                            probedUser.compareAndSet(null, response.content)
                            true
                        }
                    } catch (e: InvalidStatusException) {
                        if (e.status == 401) sawUnauthorized.set(true)
                        false
                    } catch (_: TimeoutException) {
                        acceptSlowServer(address)
                    } catch (_: Exception) {
                        false
                    }
                }

                val resolved =
                    if (urlPreValidated) {
                        ResolvedAddress(serverUrl)
                    } else
                        try {
                            val result =
                                serverAddressResolver.resolveAddress(
                                    serverId = serverId,
                                    identityTimeoutMs = 3000L,
                                    validator = validator,
                                )
                            if (result is AddressResolutionResult.Success) {
                                Timber.d(
                                    "Resolved server address: ${result.address} (saved: $serverUrl)",
                                )
                                ResolvedAddress(result.address)
                            } else if (sawUnauthorized.get()) {
                                Timber.e("Token rejected by server during address resolution (401)")
                                return@withContext Result.failure(InvalidStatusException(401, null))
                            } else {
                                val reason =
                                    when (result) {
                                        is AddressResolutionResult.PermissionRequired -> {
                                            Timber.w(
                                                "Local network permission missing, cannot reach ${result.attemptedAddresses}",
                                            )
                                            _needsLocalNetworkPermission.value = true
                                            UnreachableReason.PERMISSION_REQUIRED
                                        }

                                        is AddressResolutionResult.NoRoute -> {
                                            Timber.w(
                                                "No route from this network to ${result.attemptedAddresses}, starting in offline mode",
                                            )
                                            UnreachableReason.NO_ROUTE
                                        }

                                        else -> {
                                            Timber.w(
                                                "Address resolution failed, starting in offline mode. Saved URL: $serverUrl",
                                            )
                                            UnreachableReason.ALL_ADDRESSES_FAILED
                                        }
                                    }
                                ResolvedAddress(serverUrl, reason)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.w(
                                e,
                                "Address resolution error, starting in offline mode. Saved URL: $serverUrl",
                            )
                            ResolvedAddress(serverUrl, UnreachableReason.ALL_ADDRESSES_FAILED)
                        }
                val resolvedUrl = resolved.url

                beforeCommit()
                setServerReachable(resolved.unreachableReason == null, resolved.unreachableReason)
                serverRepository.setBaseUrl(resolvedUrl)

                val apiClient = getOrCreateApiClient(serverId, userId, resolvedUrl)
                apiClient.update(baseUrl = resolvedUrl, accessToken = accessToken)
                apiClient.notifySocketCredentialsChanged()

                securePrefsRepository.saveAuthenticationData(
                    accessToken = accessToken,
                    userId = userId,
                    serverId = serverId,
                    serverUrl = resolvedUrl,
                    username = user?.name ?: "User",
                )

                if (user != null) {
                    securePrefsRepository.saveServerUserToken(
                        serverId = serverId,
                        userId = userId,
                        accessToken = accessToken,
                        username = user.name,
                        serverUrl = resolvedUrl,
                    )
                }

                _currentSession.value =
                    Session(
                        serverId = serverId,
                        userId = userId,
                        serverUrl = resolvedUrl,
                        user = user,
                        server = server,
                        isAdmin = user?.isAdmin == true,
                        canAccessLiveTv = user?.canAccessLiveTv,
                        canDownload = user?.canDownload,
                        canManageCollections = user?.isAdmin == true,
                    )

                securePrefsRepository.saveActiveSession(serverId, userId, resolvedUrl)

                sessionScope.launch {
                    val active = _currentSession.value
                    if (active?.serverId != serverId || active.userId != userId) {
                        Timber.d("Session changed before linking services, skipping")
                        return@launch
                    }
                    launch {
                        try {
                            jellyseerrRepository.setActiveJellyfinSession(serverId, userId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to link Jellyseerr session")
                        }
                    }
                    launch {
                        try {
                            audiobookshelfRepository.setActiveJellyfinSession(serverId, userId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to link Audiobookshelf session")
                        }
                    }
                }

                sessionScope.launch {
                    try {
                        val probed = probedUser.get()
                        if (probed == null && !_isServerReachable.value) {
                            Timber.d("Server unreachable, keeping cached user policy")
                            return@launch
                        }
                        val userDto = probed ?: UserApi(apiClient).getCurrentUser().content
                        val isAdmin = userDto.policy?.isAdministrator == true
                        val canAccessLiveTv = userDto.policy?.enableLiveTvAccess
                        val canManageLiveTv = userDto.policy?.enableLiveTvManagement
                        val canManageCollections =
                            isAdmin || userDto.policy?.enableCollectionManagement == true
                        val canManageSubtitles =
                            isAdmin || userDto.policy?.enableSubtitleManagement == true
                        val canDownload = userDto.policy?.enableContentDownloading
                        val canDeleteMedia =
                            userDto.policy?.let { policy ->
                                policy.enableContentDeletion ||
                                    !policy.enableContentDeletionFromFolders.isNullOrEmpty() ||
                                    policy.enableCollectionManagement
                            }

                        val refreshedUser =
                            user?.let { existing ->
                                existing.copy(
                                    name = userDto.name ?: existing.name,
                                    primaryImageTag = userDto.primaryImageTag,
                                    isAdmin = isAdmin,
                                    canAccessLiveTv = canAccessLiveTv,
                                    canDownload = canDownload,
                                )
                            }
                                ?: User(
                                    id = userDto.id,
                                    name = userDto.name ?: "",
                                    serverId = serverId,
                                    primaryImageTag = userDto.primaryImageTag,
                                    isAdmin = isAdmin,
                                    canAccessLiveTv = canAccessLiveTv,
                                    canDownload = canDownload,
                                )
                        databaseRepository.insertUser(refreshedUser)

                        val current = _currentSession.value
                        if (current?.serverId == serverId && current.userId == userId) {
                            _currentSession.value =
                                current.copy(
                                    isAdmin = isAdmin,
                                    canAccessLiveTv = canAccessLiveTv,
                                    canDownload = canDownload,
                                    canDeleteMedia = canDeleteMedia,
                                    canManageLiveTv = canManageLiveTv,
                                    canManageCollections = canManageCollections,
                                    canManageSubtitles = canManageSubtitles,
                                    user = refreshedUser,
                                    userConfiguration = userDto.configuration,
                                )
                        }
                        Timber.d(
                            "Admin status refreshed from policy: isAdmin=$isAdmin, canDownload=$canDownload",
                        )
                        if (canManageSubtitles) {
                            refreshSubtitleProvider(apiClient, serverId, userId)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to refresh user policy; using cached isAdmin")
                    }
                }

                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to start session")
                Result.failure(e)
            }
        }
    }

    private suspend fun refreshSubtitleProvider(
        apiClient: ApiClient,
        serverId: String,
        userId: UUID,
    ) {
        val hasProvider =
            try {
                LibraryApi(apiClient).getLibraryOptionsInfo().content.subtitleFetchers.isNotEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to check for a subtitle provider")
                return
            }
        val current = _currentSession.value
        if (current?.serverId == serverId && current.userId == userId) {
            _currentSession.value = current.copy(hasSubtitleProvider = hasProvider)
        }
    }

    fun setServerReachable(reachable: Boolean, reason: UnreachableReason? = null) {
        _isServerReachable.value = reachable
        _unreachableReason.value = if (reachable) null else reason
    }

    suspend fun updateCurrentUserImageTag(userId: UUID, imageTag: String?) {
        val current = _currentSession.value ?: return
        val user = current.user ?: return
        if (current.userId != userId || user.primaryImageTag == imageTag) return

        val updated = user.copy(primaryImageTag = imageTag)
        databaseRepository.insertUser(updated)

        val latest = _currentSession.value
        if (latest?.serverId == current.serverId && latest.userId == userId) {
            _currentSession.value = latest.copy(user = updated)
        }
    }

    suspend fun updateSessionUrl(newUrl: String) {
        val current = _currentSession.value ?: return
        if (current.serverUrl == newUrl) return

        _currentSession.value = current.copy(serverUrl = newUrl)
        apiClients[clientKey(current.serverId, current.userId)]?.update(baseUrl = newUrl)
        securePrefsRepository.saveActiveSession(current.serverId, current.userId, newUrl)

        Timber.d("Session URL updated: $newUrl")
    }

    fun updateSessionServer(server: Server) {
        val current = _currentSession.value ?: return
        if (current.serverId == server.id) {
            _currentSession.value = current.copy(server = server)
            Timber.d("Session server updated: ${server.name}")
        }
    }

    suspend fun getOrRestoreApiClient(serverId: String, userId: UUID): ApiClient? {
        _currentSession.value?.let { session ->
            if (session.serverId == serverId && session.userId == userId) {
                apiClients[clientKey(serverId, session.userId)]?.let {
                    return it
                }
            }
        }

        databaseRepository.getServer(serverId) ?: return null
        val tokens = securePrefsRepository.getAllServerUserTokens()
        val tokenInfo =
            tokens.find { it.serverId == serverId && it.userId == userId } ?: return null

        apiClients[clientKey(serverId, tokenInfo.userId)]?.let {
            return it
        }

        Timber.d("Restoring ApiClient for background work: Server $serverId")
        val address =
            when (val result = serverAddressResolver.resolveAddress(serverId)) {
                is AddressResolutionResult.Success -> result.address
                is AddressResolutionResult.PermissionRequired -> {
                    _needsLocalNetworkPermission.value = true
                    tokenInfo.serverUrl
                }
                is AddressResolutionResult.NoRoute,
                is AddressResolutionResult.AllFailed -> tokenInfo.serverUrl
            }
        val client = getOrCreateApiClient(serverId, tokenInfo.userId, address)
        client.update(baseUrl = address, accessToken = tokenInfo.accessToken)
        client.notifySocketCredentialsChanged()
        return client
    }

    suspend fun getDetachedApiClient(serverId: String, userId: UUID): ApiClient? {
        val session = _currentSession.value
        if (session?.serverId == serverId && session.userId == userId) {
            apiClients[clientKey(serverId, userId)]?.let {
                return it
            }
        }

        databaseRepository.getServer(serverId) ?: return null
        val tokenInfo =
            securePrefsRepository.getAllServerUserTokens().find {
                it.serverId == serverId && it.userId == userId
            } ?: return null

        val address =
            when (val result = serverAddressResolver.resolveAddress(serverId)) {
                is AddressResolutionResult.Success -> result.address
                is AddressResolutionResult.PermissionRequired -> {
                    _needsLocalNetworkPermission.value = true
                    tokenInfo.serverUrl
                }
                is AddressResolutionResult.NoRoute,
                is AddressResolutionResult.AllFailed -> tokenInfo.serverUrl
            }

        return jellyfin
            .createApi(
                baseUrl = address,
                deviceInfo = deviceInfo.forUser(userId),
                httpClientOptions = NetworkModule.JELLYFIN_HTTP_OPTIONS,
            )
            .also { it.update(accessToken = tokenInfo.accessToken) }
    }

    suspend fun switchUser(
        serverId: String,
        userId: UUID,
        beforeCommit: suspend () -> Unit = {},
    ): Result<Unit> {
        val token =
            securePrefsRepository.getServerUserToken(serverId, userId)
                ?: return Result.failure(
                    IllegalStateException("No token found for user $userId on server $serverId"),
                )
        val serverUrl =
            securePrefsRepository
                .getAllServerUserTokens()
                .find { it.serverId == serverId && it.userId == userId }
                ?.serverUrl
                ?: return Result.failure(
                    IllegalStateException("Could not find Server URL for target user"),
                )

        val isCommitting = AtomicBoolean(false)
        return try {
            startSession(
                serverUrl = serverUrl,
                serverId = serverId,
                userId = userId,
                accessToken = token,
                beforeCommit = {
                    beforeCommit()
                    isCommitting.set(true)
                    switchingCallCount.incrementAndGet()
                    _isSwitchingSession.value = true
                },
            )
        } finally {
            if (isCommitting.get() && switchingCallCount.decrementAndGet() == 0) {
                _isSwitchingSession.value = false
            }
        }
    }

    suspend fun logout() = sessionMutex.withLock {
        if (_currentSession.value == null) {
            Timber.w("No session to logout from")
            return@withLock
        }

        securePrefsRepository.clearActiveSession()
        jellyseerrRepository.clearActiveSession()
        audiobookshelfRepository.clearActiveSession()
        _currentSession.value = null
        securePrefsRepository.clearAuthenticationData()
        apiClients.clear()

        Timber.d("Logged out successfully (token kept for re-login)")
    }

    private fun ApiClient.notifySocketCredentialsChanged() {
        val socket = webSocket as? DefaultSocketApi ?: return
        socket.notifyApiClientUpdate()
        Timber.d("Notified websocket of credential change")
    }

    private fun getOrCreateApiClient(
        serverId: String,
        userId: UUID,
        serverUrl: String,
    ): ApiClient {
        val key = clientKey(serverId, userId)
        val existingClient = apiClients[key]
        if (existingClient != null) {
            if (existingClient.baseUrl != serverUrl) {
                existingClient.update(baseUrl = serverUrl)
            }
            return existingClient
        }

        Timber.d("Creating NEW ApiClient for server: $serverId user: $userId baseUrl: $serverUrl")
        val newClient =
            jellyfin.createApi(
                baseUrl = serverUrl,
                deviceInfo = deviceInfo.forUser(userId),
                httpClientOptions = NetworkModule.JELLYFIN_HTTP_OPTIONS,
            )
        apiClients[key] = newClient
        return newClient
    }

    fun getCurrentApiClient(): ApiClient? {
        val session = _currentSession.value ?: return null
        return apiClients[clientKey(session.serverId, session.userId)]
    }

    @Synchronized
    fun getBackgroundApiClient(): ApiClient? {
        val session = _currentSession.value ?: return null
        val primary = apiClients[clientKey(session.serverId, session.userId)] ?: return null
        val key =
            "${
                clientKey(
                    session.serverId,
                    session.userId,
                )
            }|${primary.baseUrl}|${primary.accessToken}"
        backgroundClient?.let { (cachedKey, client) -> if (cachedKey == key) return client }
        return try {
            jellyfin
                .createApi(
                    baseUrl = primary.baseUrl,
                    accessToken = primary.accessToken,
                    deviceInfo = deviceInfo.forUser(session.userId),
                    httpClientOptions = NetworkModule.BACKGROUND_HTTP_OPTIONS,
                )
                .also { backgroundClient = key to it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to build background ApiClient, using session client")
            primary
        }
    }

    private class ResolvedAddress(
        val url: String,
        val unreachableReason: UnreachableReason? = null,
    )
}
