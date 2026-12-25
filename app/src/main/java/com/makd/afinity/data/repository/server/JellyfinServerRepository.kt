package com.makd.afinity.data.repository.server

import android.content.Context
import android.os.SystemClock
import com.makd.afinity.data.discovery.AfinityServiceTypes
import com.makd.afinity.data.discovery.LocalServiceDiscovery
import com.makd.afinity.data.manager.ConnectionFailureSignal
import com.makd.afinity.data.manager.MediaRefreshBus
import com.makd.afinity.data.manager.RefreshTrigger
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.manager.UnreachableReason
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.network.UrlCandidates
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.di.NetworkModule
import com.makd.afinity.di.ProberClient
import com.makd.afinity.player.VideoPlayerPresence
import com.makd.afinity.util.LocalNetworkPermission
import com.makd.afinity.util.NetworkConnectivityMonitor
import com.makd.afinity.util.retryHomeAddress
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.operations.SystemApi
import timber.log.Timber

@OptIn(FlowPreview::class)
@Singleton
class JellyfinServerRepository
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val jellyfin: Jellyfin,
    @param:ProberClient private val proberJellyfin: Jellyfin,
    private val apiClient: ApiClient,
    private val sessionManagerProvider: Provider<SessionManager>,
    private val databaseRepository: DatabaseRepository,
    private val networkConnectivityMonitor: NetworkConnectivityMonitor,
    private val localServiceDiscovery: LocalServiceDiscovery,
    private val localNetworkPermission: LocalNetworkPermission,
    private val serverAddressResolverProvider: Provider<ServerAddressResolver>,
    private val connectionFailureSignal: ConnectionFailureSignal,
    private val mediaRefreshBus: MediaRefreshBus,
    private val videoPlayerPresence: VideoPlayerPresence,
    @ApplicationScope private val scope: CoroutineScope,
) : ServerRepository {

    private val sessionManager: SessionManager
        get() = sessionManagerProvider.get()

    private val serverAddressResolver: ServerAddressResolver
        get() = serverAddressResolverProvider.get()

    private val _currentBaseUrl = MutableStateFlow("")
    override val currentBaseUrl: StateFlow<String> = _currentBaseUrl.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _currentServer = MutableStateFlow<Server?>(null)
    override val currentServer: StateFlow<Server?> = _currentServer.asStateFlow()

    private val _unsupportedServerVersion = MutableStateFlow<String?>(null)
    override val unsupportedServerVersion: StateFlow<String?> =
        _unsupportedServerVersion.asStateFlow()

    private val reconnectMutex = Mutex()

    private val isResolvingAddress = MutableStateFlow(false)

    private val verifiedNetworkGeneration =
        MutableStateFlow(networkConnectivityMonitor.networkGeneration.value)

    init {
        scope.launch {
            sessionManager.currentSession.collect { session ->
                if (session != null) {
                    try {
                        val server = databaseRepository.getServer(session.serverId)
                        if (server != null) {
                            _currentServer.value = server
                            _currentBaseUrl.value = session.serverUrl
                            _isConnected.value = sessionManager.isServerReachable.value
                            Timber.d(
                                "JellyfinServerRepository: Updated current server to ${server.name} (${server.id}). Connected: ${_isConnected.value}",
                            )
                        } else {
                            Timber.w(
                                "JellyfinServerRepository: Session changed but server ${session.serverId} not found in database",
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "JellyfinServerRepository: Failed to load server for session")
                    }
                } else {
                    _currentServer.value = null
                    _currentBaseUrl.value = ""
                    _isConnected.value = false
                    Timber.d("JellyfinServerRepository: Session cleared, current server reset")
                }
            }
        }
        scope.launch {
            networkConnectivityMonitor.networkGeneration
                .filter { it != verifiedNetworkGeneration.value }
                .onEach { lastDisruptionAt = SystemClock.elapsedRealtime() }
                .debounce(NetworkConnectivityMonitor.NETWORK_SETTLE_TIME)
                .collectLatest { generation ->
                    val verification = verify()
                    verifiedNetworkGeneration.value = generation
                    if (verification == Verification.RECOVERED) notifyRecovered()
                }
        }
        scope.launch {
            connectionFailureSignal.events.collect {
                if (!sessionManager.isServerReachable.value) return@collect
                Timber.d("Request failed at connection level, verifying server reachability")
                when (verify()) {
                    Verification.RECOVERED -> notifyRecovered()
                    Verification.REACHABLE -> if (recentlyDisrupted()) notifyRecovered()
                    Verification.UNREACHABLE,
                    Verification.SKIPPED -> Unit
                }
                delay(FAILURE_VERIFY_COOLDOWN_MS.milliseconds)
            }
        }
        scope.launch {
            combine(
                    sessionManager.isServerReachable,
                    networkConnectivityMonitor.isNetworkAvailable,
                    sessionManager.currentSession,
                ) { reachable, networkAvailable, session ->
                    !reachable && networkAvailable && session != null
                }
                .distinctUntilChanged()
                .collectLatest { shouldRecover ->
                    if (!shouldRecover) return@collectLatest
                    var delayMs = RECONNECT_INITIAL_DELAY_MS
                    while (
                        currentCoroutineContext().isActive &&
                            !sessionManager.isServerReachable.value
                    ) {
                        if (
                            networkConnectivityMonitor.isCurrentlyConnected() &&
                                tryResolveAndConnect()
                        ) {
                            break
                        }
                        delay(delayMs.milliseconds)
                        delayMs = (delayMs * 2).coerceAtMost(RECONNECT_MAX_DELAY_MS)
                    }
                }
        }
        scope.launch {
            combine(
                    sessionManager.currentSession
                        .map { it?.serverId to it?.serverUrl }
                        .distinctUntilChanged(),
                    sessionManager.isServerReachable,
                    networkConnectivityMonitor.settledNetworkChanges.onStart { emit(Unit) },
                ) { (serverId, _), reachable, _ ->
                    serverId != null && reachable
                }
                .collectLatest { connected ->
                    if (connected) retryHomeAddress("Jellyfin") { returnToHomeAddress() }
                }
        }
    }

    private suspend fun returnToHomeAddress(): Boolean {
        videoPlayerPresence.awaitClosed()
        val session = sessionManager.currentSession.value ?: return false
        if (!serverAddressResolver.hasHomeAddress(session.serverId, session.serverUrl)) return false
        return withContext(NonCancellable) { tryResolveAndConnect(homeOnly = true) }
    }

    @Volatile
    private var lastUnreachableReason: UnreachableReason = UnreachableReason.ALL_ADDRESSES_FAILED

    private suspend fun tryResolveAndConnect(
        homeOnly: Boolean = false,
    ): Boolean = reconnectMutex.withLock {
        val session = sessionManager.currentSession.value ?: return@withLock false
        if (_currentBaseUrl.value.isBlank()) return@withLock false
        val serverId = session.serverId
        isResolvingAddress.value = true
        try {
            val result = serverAddressResolver.resolveAddress(serverId)
            if (sessionManager.currentSession.value?.serverId != serverId) {
                Timber.d("Session changed during re-resolution, discarding result for $serverId")
                return@withLock false
            }
            if (homeOnly) {
                val movesHome =
                    result is AddressResolutionResult.Success &&
                        serverAddressResolver.isHomeAddress(result.address)
                if (!movesHome || videoPlayerPresence.isOpen) return@withLock false
            }
            when (result) {
                is AddressResolutionResult.Success -> {
                    sessionManager.setServerReachable(true)
                    if (result.address != _currentBaseUrl.value) {
                        Timber.d(
                            "Reconnected: updating URL from ${_currentBaseUrl.value} to ${result.address}",
                        )
                        setBaseUrl(result.address)
                        sessionManager.updateSessionUrl(result.address)
                    }
                    true
                }
                is AddressResolutionResult.PermissionRequired -> {
                    Timber.w("Re-resolution blocked: local network permission missing")
                    lastUnreachableReason = UnreachableReason.PERMISSION_REQUIRED
                    false
                }

                is AddressResolutionResult.NoRoute -> {
                    Timber.w("Re-resolution skipped: no address is reachable from this network")
                    lastUnreachableReason = UnreachableReason.NO_ROUTE
                    false
                }
                is AddressResolutionResult.AllFailed -> {
                    Timber.w("Re-resolution failed for all addresses")
                    lastUnreachableReason = UnreachableReason.ALL_ADDRESSES_FAILED
                    false
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to re-resolve server address")
            false
        } finally {
            isResolvingAddress.value = false
        }
    }

    override suspend fun awaitSettledAddress() {
        combine(
                networkConnectivityMonitor.networkGeneration,
                verifiedNetworkGeneration,
                isResolvingAddress,
            ) { current, verified, isResolving ->
                current == verified && !isResolving
            }
            .first { it }
    }

    private suspend fun confirmUnreachable(serverId: String): Boolean {
        if (!sessionManager.isServerReachable.value) return false
        delay(UNREACHABLE_CONFIRM_DELAY_MS.milliseconds)
        if (!networkConnectivityMonitor.isCurrentlyConnected()) return false
        if (sessionManager.currentSession.value?.serverId != serverId) return false
        if (!sessionManager.isServerReachable.value) return false
        if (tryResolveAndConnect()) return true
        if (sessionManager.currentSession.value?.serverId != serverId) return false
        Timber.w("Sustained re-resolution failure, marking server unreachable")
        sessionManager.setServerReachable(false, lastUnreachableReason)
        return false
    }

    private enum class Verification {
        REACHABLE,
        RECOVERED,
        UNREACHABLE,
        SKIPPED,
    }

    private suspend fun verify(): Verification {
        val session = sessionManager.currentSession.value ?: return Verification.SKIPPED
        if (_currentBaseUrl.value.isBlank()) return Verification.SKIPPED
        if (!networkConnectivityMonitor.isCurrentlyConnected()) return Verification.SKIPPED
        if (tryResolveAndConnect()) return Verification.REACHABLE
        return if (confirmUnreachable(session.serverId)) Verification.RECOVERED
        else Verification.UNREACHABLE
    }

    @Volatile private var lastRecoveryResyncAt = -RECOVERY_RESYNC_MIN_INTERVAL_MS

    @Volatile private var lastDisruptionAt = -DISRUPTION_WINDOW_MS

    private fun recentlyDisrupted(): Boolean =
        SystemClock.elapsedRealtime() - lastDisruptionAt < DISRUPTION_WINDOW_MS

    private fun notifyRecovered() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRecoveryResyncAt < RECOVERY_RESYNC_MIN_INTERVAL_MS) return
        lastRecoveryResyncAt = now
        Timber.d("Server reachable again after failed requests, resyncing content")
        mediaRefreshBus.emit(RefreshTrigger.USER_DATA_CHANGED)
        mediaRefreshBus.emit(RefreshTrigger.CONTENT_RESYNC)
    }

    override suspend fun forceReconnect(): Boolean = tryResolveAndConnect()

    override suspend fun verifyReachability(): Boolean {
        lastDisruptionAt = SystemClock.elapsedRealtime()
        return when (verify()) {
            Verification.REACHABLE -> true
            Verification.RECOVERED -> {
                notifyRecovered()
                true
            }
            Verification.UNREACHABLE,
            Verification.SKIPPED -> sessionManager.isServerReachable.value
        }
    }

    override fun getBaseUrl(): String {
        return apiClient.baseUrl ?: ""
    }

    override suspend fun setBaseUrl(baseUrl: String) {
        try {
            apiClient.update(baseUrl = baseUrl)

            _currentBaseUrl.value = baseUrl
            _isConnected.value = sessionManager.isServerReachable.value
            _unsupportedServerVersion.value = null

            Timber.d("Updated base URL to: $baseUrl")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to set base URL: $baseUrl")
            throw e
        }
    }

    override fun discoverServersFlow(): Flow<List<Server>> = channelFlow {
        val discoveredServers = LinkedHashMap<String, Server>()
        val discoveryMutex = Mutex()

        send(emptyList())

        suspend fun addServer(server: Server, source: String) {
            val key = server.address.trimEnd('/')
            if (key.isBlank()) return
            val snapshot = discoveryMutex.withLock {
                if (discoveredServers.containsKey(key)) {
                    null
                } else {
                    discoveredServers[key] = server
                    discoveredServers.values.toList()
                }
            }
            if (snapshot != null) {
                Timber.d("Discovered server via $source: ${server.name} at ${server.address}")
                send(snapshot)
            }
        }

        if (localNetworkPermission.isSatisfied()) {
            launch {
                try {
                    withTimeoutOrNull(BROADCAST_DISCOVERY_TIMEOUT_MS.milliseconds) {
                        jellyfin.discovery
                            .discoverLocalServers(timeout = 5000, maxServers = 10)
                            .collect { serverInfo ->
                                addServer(
                                    Server(
                                        id = serverInfo.id,
                                        name = serverInfo.name,
                                        version = null,
                                        address = serverInfo.address,
                                    ),
                                    "broadcast",
                                )
                            }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Broadcast server discovery failed")
                }
            }
        }

        launch {
            try {
                localServiceDiscovery
                    .discover(AfinityServiceTypes.JELLYFIN, timeoutMs = 5000)
                    .collect { services ->
                        services.forEach { service ->
                            addServer(
                                Server(
                                    id = UUID.randomUUID().toString(),
                                    name = service.name,
                                    version = null,
                                    address = service.url,
                                ),
                                "mdns",
                            )
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "mDNS server discovery failed")
            }
        }
    }

    override suspend fun testServerConnection(serverAddress: String): ServerConnectionResult {
        return withContext(Dispatchers.IO) {
            val urlsToTry = UrlCandidates.jellyfin(serverAddress)

            var lastException: Exception? = null

            for (url in urlsToTry) {
                try {
                    val testClient = jellyfin.createApi(baseUrl = url)
                    val systemApi = SystemApi(testClient)
                    val response = systemApi.getPublicSystemInfo()
                    val systemInfo = response.content

                    if (!ServerVersionSupport.isSupported(systemInfo.version)) {
                        Timber.w(
                            "Rejecting server at $url: version ${systemInfo.version} is below ${ServerVersionSupport.minimum}",
                        )
                        return@withContext ServerConnectionResult.Error(
                            ServerVersionSupport.unsupportedMessage(context, systemInfo.version),
                        )
                    }
                    val server =
                        Server(
                            id = systemInfo.id ?: UUID.randomUUID().toString(),
                            name = systemInfo.serverName ?: "Jellyfin Server",
                            version = systemInfo.version,
                            address = url,
                        )
                    return@withContext ServerConnectionResult.Success(
                        server = server,
                        serverAddress = url,
                        version = systemInfo.version ?: "Unknown",
                        isQuickConnectEnabled = systemInfo.startupWizardCompleted == true,
                    )
                } catch (e: ApiClientException) {
                    lastException = e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastException = e
                }
            }

            if (
                localNetworkPermission.mayExplainFailure(
                    urlsToTry,
                    networkConnectivityMonitor.isOnLocalNetwork(),
                )
            ) {
                Timber.w(
                    "Server test failed and local network permission is not granted for $serverAddress",
                )
                return@withContext ServerConnectionResult.LocalNetworkPermissionRequired
            }

            if (lastException is ApiClientException) {
                Timber.e(lastException, "API error testing server connection")
                ServerConnectionResult.Error(
                    "Server error: ${lastException.message ?: "Unknown API error"}",
                )
            } else {
                Timber.e(lastException, "Network error testing server connection")
                ServerConnectionResult.Error(
                    "Failed to connect: ${lastException?.message ?: "Check server address and network connection"}",
                )
            }
        }
    }

    override suspend fun pingServer(address: String, timeoutMs: Long): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val result =
                    withTimeoutOrNull(timeoutMs.milliseconds) {
                        val testClient = proberJellyfin.createApi(baseUrl = address)
                        val systemApi = SystemApi(testClient)
                        systemApi.getPingSystem()
                        true
                    }
                result == true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.d("Ping failed for $address: ${e.message}")
                false
            }
        }
    }

    override suspend fun fetchServerId(address: String, timeoutMs: Long): String? {
        return withContext(Dispatchers.IO) {
            try {
                withTimeoutOrNull(timeoutMs.milliseconds) {
                    val testClient =
                        proberJellyfin.createApi(
                            baseUrl = address,
                            httpClientOptions = NetworkModule.PROBE_HTTP_OPTIONS,
                        )
                    SystemApi(testClient).getPublicSystemInfo().content.id
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.d("Server id check failed for $address: ${e.message}")
                null
            }
        }
    }

    override suspend fun getServerInfo(): Server? {
        return withContext(Dispatchers.IO) {
            try {
                val systemApi = SystemApi(apiClient)
                val response = systemApi.getPublicSystemInfo()
                val systemInfo = response.content

                Server(
                    id = systemInfo.id ?: UUID.randomUUID().toString(),
                    name = systemInfo.serverName ?: "Jellyfin Server",
                    version = systemInfo.version,
                    address = _currentBaseUrl.value,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get server info")
                null
            }
        }
    }

    override suspend fun refreshServerInfo() {
        withContext(Dispatchers.IO) {
            try {
                val systemApi = SystemApi(apiClient)
                val response = systemApi.getPublicSystemInfo()
                val systemInfo = response.content

                val serverId =
                    systemInfo.id
                        ?: _currentServer.value?.id
                        ?: sessionManager.currentSession.value?.serverId
                        ?: UUID.randomUUID().toString()

                val serverName = systemInfo.serverName ?: "Jellyfin Server"
                val serverVersion = systemInfo.version
                val serverAddress = _currentBaseUrl.value

                val existing = databaseRepository.getServer(serverId)
                val serverToPersist =
                    if (existing != null) {
                        existing.copy(
                            name = existing.name.ifBlank { serverName },
                            version = serverVersion ?: existing.version,
                        )
                    } else {
                        Server(
                            id = serverId,
                            name = serverName,
                            version = serverVersion,
                            address = serverAddress,
                        )
                    }

                databaseRepository.insertServer(serverToPersist)
                sessionManager.updateSessionServer(serverToPersist)
                _currentServer.value = serverToPersist
                _isConnected.value = true
                _unsupportedServerVersion.value =
                    if (ServerVersionSupport.isSupported(systemInfo.version)) {
                        null
                    } else {
                        Timber.e(
                            "Connected server is Jellyfin ${systemInfo.version}, below the required ${ServerVersionSupport.minimum}",
                        )
                        systemInfo.version
                    }
                Timber.d("Server info refreshed and persisted: ${serverToPersist.name}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh server info")
            }
        }
    }

    override fun isConnectedToServer(): Boolean = _isConnected.value

    override fun getCurrentServer(): Server? = _currentServer.value

    override fun disconnect() {
        _isConnected.value = false
        _currentServer.value = null
        _currentBaseUrl.value = ""
        _unsupportedServerVersion.value = null
    }

    override fun buildImageUrl(
        itemId: String,
        imageType: String,
        imageIndex: Int,
        tag: String?,
        maxWidth: Int?,
        maxHeight: Int?,
        quality: Int?,
    ): String {
        val imageBase = sessionManager.currentSession.value?.imageBase ?: return ""

        val params = mutableListOf<String>()

        if (maxWidth != null) params.add("maxWidth=$maxWidth")
        if (maxHeight != null) params.add("maxHeight=$maxHeight")
        if (quality != null) params.add("quality=$quality")
        if (tag != null) params.add("tag=$tag")

        val queryString = if (params.isNotEmpty()) "?${params.joinToString("&")}" else ""

        return "$imageBase/Items/$itemId/Images/$imageType/$imageIndex$queryString"
    }

    sealed class ServerConnectionResult {
        data class Success(
            val server: Server,
            val serverAddress: String,
            val version: String,
            val isQuickConnectEnabled: Boolean,
        ) : ServerConnectionResult()

        data class Error(val message: String) : ServerConnectionResult()

        data object LocalNetworkPermissionRequired : ServerConnectionResult()
    }

    private companion object {
        const val RECONNECT_INITIAL_DELAY_MS = 2_000L
        const val RECONNECT_MAX_DELAY_MS = 120_000L
        const val UNREACHABLE_CONFIRM_DELAY_MS = 4_000L
        const val FAILURE_VERIFY_COOLDOWN_MS = 5_000L
        const val RECOVERY_RESYNC_MIN_INTERVAL_MS = 30_000L
        const val DISRUPTION_WINDOW_MS = 60_000L
        const val BROADCAST_DISCOVERY_TIMEOUT_MS = 5_000L
    }
}
