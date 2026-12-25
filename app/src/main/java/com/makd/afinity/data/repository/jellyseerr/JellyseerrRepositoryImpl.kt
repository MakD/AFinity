package com.makd.afinity.data.repository.jellyseerr

import com.makd.afinity.data.database.AfinityDatabase
import com.makd.afinity.data.database.entities.JellyseerrAddressEntity
import com.makd.afinity.data.database.entities.JellyseerrConfigEntity
import com.makd.afinity.data.database.entities.JellyseerrDiscoverFilterEntity
import com.makd.afinity.data.database.entities.JellyseerrRequestEntity
import com.makd.afinity.data.database.entities.SeerrArtworkEntity
import com.makd.afinity.data.manager.AdminChangeBroadcaster
import com.makd.afinity.data.models.jellyseerr.CollectionDetails
import com.makd.afinity.data.models.jellyseerr.CreateRequestBody
import com.makd.afinity.data.models.jellyseerr.DiscoverFilterOptions
import com.makd.afinity.data.models.jellyseerr.DiscoverSlider
import com.makd.afinity.data.models.jellyseerr.Genre
import com.makd.afinity.data.models.jellyseerr.GenreSliderItem
import com.makd.afinity.data.models.jellyseerr.JellyfinLoginRequest
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.JellyseerrSearchResult
import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.jellyseerr.LoginRequest
import com.makd.afinity.data.models.jellyseerr.LoginResponse
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.MediaDownloads
import com.makd.afinity.data.models.jellyseerr.MediaInfo
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.PersonCombinedCreditsResponse
import com.makd.afinity.data.models.jellyseerr.PublicSettings
import com.makd.afinity.data.models.jellyseerr.QuickConnectAuthenticateRequest
import com.makd.afinity.data.models.jellyseerr.QuickConnectInitiateResponse
import com.makd.afinity.data.models.jellyseerr.RatingsCombined
import com.makd.afinity.data.models.jellyseerr.RequestCounts
import com.makd.afinity.data.models.jellyseerr.RequestStatus
import com.makd.afinity.data.models.jellyseerr.RequestUser
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.jellyseerr.SeerrLanguage
import com.makd.afinity.data.models.jellyseerr.SeerrMediaKey
import com.makd.afinity.data.models.jellyseerr.ServiceDetailsResponse
import com.makd.afinity.data.models.jellyseerr.ServiceSettings
import com.makd.afinity.data.models.jellyseerr.SonarrSeries
import com.makd.afinity.data.models.jellyseerr.TmdbCompanySearchResponse
import com.makd.afinity.data.models.jellyseerr.TmdbKeyword
import com.makd.afinity.data.models.jellyseerr.TmdbKeywordSearchResponse
import com.makd.afinity.data.models.jellyseerr.UserQuotaResponse
import com.makd.afinity.data.models.jellyseerr.WatchProviderDetails
import com.makd.afinity.data.models.jellyseerr.WatchProviderRegion
import com.makd.afinity.data.models.jellyseerr.WatchlistAddBody
import com.makd.afinity.data.models.jellyseerr.WatchlistEvent
import com.makd.afinity.data.models.jellyseerr.WatchlistItem
import com.makd.afinity.data.models.jellyseerr.seerrArtworkKey
import com.makd.afinity.data.models.jellyseerr.seerrMediaKey
import com.makd.afinity.data.models.jellyseerr.withArtwork
import com.makd.afinity.data.models.server.AddressCheck
import com.makd.afinity.data.network.JellyseerrApiService
import com.makd.afinity.data.network.SeerrCookieJar
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.RequestEvent
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.util.NetworkConnectivityMonitor
import com.makd.afinity.util.retryHomeAddress
import dagger.Lazy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import retrofit2.Response
import timber.log.Timber

@Singleton
class JellyseerrRepositoryImpl
@Inject
constructor(
    private val apiService: Lazy<JellyseerrApiService>,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val seerrCookieJar: SeerrCookieJar,
    private val database: AfinityDatabase,
    private val networkConnectivityMonitor: NetworkConnectivityMonitor,
    private val addressResolver: JellyseerrAddressResolver,
    private val adminChangeBroadcaster: AdminChangeBroadcaster,
    private val seerrImageProxy: SeerrImageProxy,
    @ApplicationScope private val repositoryScope: CoroutineScope,
    baseOkHttpClient: OkHttpClient,
) : JellyseerrRepository {

    private val identityClient =
        baseOkHttpClient
            .newBuilder()
            .cache(null)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()

    private val jellyseerrDao = database.jellyseerrDao()

    private val _isAuthenticated = MutableStateFlow(false)
    override val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _isReachable = MutableStateFlow(true)
    override val isReachable: StateFlow<Boolean> = _isReachable.asStateFlow()

    private val _reconnected = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val reconnected: SharedFlow<Unit> = _reconnected.asSharedFlow()

    override suspend fun retryConnection() {
        val (serverId, userId) = activeContext ?: return
        setActiveJellyfinSession(serverId, userId)
    }

    override suspend fun recheckConnection() {
        sessionSwitchMutex.withLock { if (!_isReachable.value) refreshAddressLocked() }
    }

    private suspend fun followNetworkChange() {
        if (!networkConnectivityMonitor.isCurrentlyConnected()) return
        val context = activeContext ?: return
        if (sessionSwitchMutex.withLock { refreshAddressLocked() } != false) return

        delay(UNREACHABLE_CONFIRM_DELAY_MS.milliseconds)
        if (!networkConnectivityMonitor.isCurrentlyConnected()) return
        sessionSwitchMutex.withLock {
            if (activeContext == context && refreshAddressLocked() == false) {
                Timber.w("Jellyseerr: No address answers after the network change")
                _isReachable.value = false
            }
        }
    }

    private suspend fun returnToHomeAddress(): Boolean {
        val (serverId, userId) = activeContext ?: return false
        val current = securePreferencesRepository.getCachedJellyseerrServerUrl() ?: return false
        val owner = userId.toString()
        val config = jellyseerrDao.getConfig(serverId, owner) ?: return false
        if (!addressResolver.hasHomeAddress(serverId, owner, config.serverUrl, current)) {
            return false
        }
        return withContext(NonCancellable) {
            sessionSwitchMutex.withLock { refreshAddressLocked(homeOnly = true) } == true
        }
    }

    private suspend fun refreshAddressLocked(homeOnly: Boolean = false): Boolean? {
        if (!_isAuthenticated.value) return null
        val context = activeContext ?: return null
        val (serverId, userId) = context
        val config = jellyseerrDao.getConfig(serverId, userId.toString()) ?: return null
        val result = addressResolver.resolveAddress(serverId, userId.toString(), config.serverUrl)
        if (activeContext != context) return null
        if (result !is JellyseerrAddressResult.Success) return false
        if (homeOnly && !addressResolver.isHomeAddress(result.address)) return null

        if (result.address != securePreferencesRepository.getCachedJellyseerrServerUrl()) {
            Timber.d("Jellyseerr: Switching to ${result.address}")
            securePreferencesRepository.updateCachedJellyseerrServerUrl(result.address)
        }
        if (!_isReachable.value) {
            Timber.d("Jellyseerr: Reachable again at ${result.address}")
            _isReachable.value = true
            _reconnected.tryEmit(Unit)
        }
        return true
    }

    private val _currentSessionId = MutableStateFlow<String?>(null)
    override val currentSessionId: StateFlow<String?> = _currentSessionId.asStateFlow()

    private val _requestEvents = MutableSharedFlow<RequestEvent>()
    override val requestEvents: SharedFlow<RequestEvent> = _requestEvents.asSharedFlow()

    private val _watchlistEvents = MutableSharedFlow<WatchlistEvent>(extraBufferCapacity = 8)
    override val watchlistEvents: SharedFlow<WatchlistEvent> = _watchlistEvents.asSharedFlow()

    private val _watchlistArtwork = MutableStateFlow<Map<String, SearchResultItem>>(emptyMap())
    override val watchlistArtwork: StateFlow<Map<String, SearchResultItem>> =
        _watchlistArtwork.asStateFlow()
    private val artworkInFlight = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    private val _downloads = MutableStateFlow<Map<SeerrMediaKey, MediaDownloads>>(emptyMap())
    override val downloads: StateFlow<Map<SeerrMediaKey, MediaDownloads>> = _downloads.asStateFlow()

    @Volatile private var activeContext: Pair<String, UUID>? = null

    @Volatile
    private var cachedPublicSettings: PublicSettings? = null
        set(value) {
            field = value
            seerrImageProxy.setEnabled(value?.cacheImages == true)
        }

    private val publicSettingsJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val seerrJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    companion object {
        private const val CACHE_VALIDITY_MS = 5 * 60 * 1000L
        private const val MAX_REQUESTS = 1000
        private const val DOWNLOAD_POLL_PARALLELISM = 4
        private const val UNREACHABLE_CONFIRM_DELAY_MS = 4_000L
    }

    private fun seerrErrorMessage(response: Response<*>): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        val message = raw?.let {
            runCatching {
                seerrJson.parseToJsonElement(it).jsonObject["message"]?.jsonPrimitive?.contentOrNull
            }
                .getOrNull()
        }
        return message?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code()}"
    }

    private suspend fun <T> seerrResult(
        errorMessage: String,
        call: suspend (JellyseerrApiService) -> Response<T>,
    ): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response = call(apiService.get())
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Result.success(body)
                } else {
                    Result.failure(Exception("$errorMessage: ${seerrErrorMessage(response)}"))
                }
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, errorMessage)
                Result.failure(e)
            }
        }

    init {
        repositoryScope.launch {
            adminChangeBroadcaster.itemDeleted.collect { event ->
                if (isAuthenticated.value) {
                    deleteMediaAndRequestsForJellyfinItem(event.itemId, event.tmdbId, event.isMovie)
                }
            }
        }

        repositoryScope.launch {
            networkConnectivityMonitor.settledNetworkChanges.collectLatest {
                try {
                    followNetworkChange()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Jellyseerr: Failed to re-resolve address on network change")
                }
            }
        }

        repositoryScope.launch {
            combine(
                    _currentSessionId,
                    _isAuthenticated,
                    _isReachable,
                    networkConnectivityMonitor.settledNetworkChanges.onStart { emit(Unit) },
                ) { sessionId, authenticated, reachable, _ ->
                    sessionId != null && authenticated && reachable
                }
                .collectLatest { connected ->
                    if (connected) retryHomeAddress("Jellyseerr") { returnToHomeAddress() }
                }
        }
    }

    override suspend fun verifyServer(url: String): PublicSettings? {
        return withContext(Dispatchers.IO) {
            val base = url.trim().removeSuffix("/").removeSuffix("/api/v1/status").removeSuffix("/")
            fetchPublicSettings(base)
        }
    }

    private fun fetchPublicSettings(baseUrl: String): PublicSettings? {
        return try {
            val request =
                okhttp3.Request.Builder().url("$baseUrl/api/v1/settings/public").get().build()
            identityClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body.string()
                publicSettingsJson.decodeFromString<PublicSettings>(body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.d("Jellyseerr public settings fetch failed for $baseUrl: ${e.message}")
            null
        }
    }

    private fun fetchInstanceId(baseUrl: String): String? =
        fetchPublicSettings(baseUrl)?.instanceId?.takeIf { it.isNotBlank() }

    override suspend fun verifyAddressIdentity(url: String): AddressCheck {
        return withContext(Dispatchers.IO) {
            val candidateBase = url.trim().removeSuffix("/")
            val currentBase =
                securePreferencesRepository
                    .getCachedJellyseerrServerUrl()
                    ?.trim()
                    ?.removeSuffix("/")
                    ?.takeIf { it.isNotBlank() }

            if (currentBase != null) {
                val currentIdAsync = async { fetchInstanceId(currentBase) }
                val candidateId = fetchInstanceId(candidateBase)
                val currentId = currentIdAsync.await()
                if (currentId != null && candidateId != null) {
                    return@withContext if (currentId == candidateId) AddressCheck.SAME_SERVER
                    else AddressCheck.DIFFERENT_SERVER
                }
            }

            verifyAddressIdentityByCredential(candidateBase)
        }
    }

    private suspend fun verifyAddressIdentityByCredential(url: String): AddressCheck {
        return withContext(Dispatchers.IO) {
            try {
                val currentUserId =
                    getCurrentUser().getOrNull()?.id
                        ?: return@withContext AddressCheck.INDETERMINATE
                val rawCookie =
                    securePreferencesRepository.getCachedJellyseerrCookie()
                        ?: return@withContext AddressCheck.INDETERMINATE

                val base = url.trim().removeSuffix("/")
                val httpUrl =
                    "$base/api/v1/auth/me".toHttpUrlOrNull()
                        ?: return@withContext AddressCheck.INDETERMINATE
                val cookie =
                    okhttp3.Cookie.parse(httpUrl, rawCookie)
                        ?: return@withContext AddressCheck.INDETERMINATE

                val request =
                    okhttp3.Request.Builder()
                        .url(httpUrl)
                        .header("Cookie", "${cookie.name}=${cookie.value}")
                        .get()
                        .build()

                identityClient.newCall(request).execute().use { response ->
                    if (response.code == 401 || response.code == 403) {
                        return@use AddressCheck.DIFFERENT_SERVER
                    }
                    if (!response.isSuccessful) return@use AddressCheck.INDETERMINATE
                    val body = response.body.string()
                    val id =
                        Json.parseToJsonElement(body).jsonObject["id"]?.jsonPrimitive?.intOrNull
                    when (id) {
                        null -> AddressCheck.INDETERMINATE
                        currentUserId -> AddressCheck.SAME_SERVER
                        else -> AddressCheck.DIFFERENT_SERVER
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.d("Jellyseerr identity check failed for $url: ${e.message}")
                AddressCheck.INDETERMINATE
            }
        }
    }

    private val sessionSwitchMutex = Mutex()

    override suspend fun setActiveJellyfinSession(serverId: String, userId: UUID) =
        sessionSwitchMutex.withLock {
            switchSessionLocked(serverId, userId)
        }

    private suspend fun switchSessionLocked(serverId: String, userId: UUID) {
        Timber.d("Switching Jellyseerr context to Server: $serverId, User: $userId")
        _isAuthenticated.value = false
        cachedPublicSettings = null
        securePreferencesRepository.clearActiveJellyseerrCache()
        seerrCookieJar.setSession("${serverId}_$userId")
        _downloads.value = emptyMap()
        val context = serverId to userId
        activeContext = context
        _currentSessionId.value = "${serverId}_$userId"

        val hasAuth = securePreferencesRepository.switchJellyseerrContext(serverId, userId)
        val config = jellyseerrDao.getConfig(serverId, userId.toString())
        if (activeContext != context) {
            if (activeContext == null) securePreferencesRepository.clearActiveJellyseerrCache()
            return
        }

        if (hasAuth && config?.isLoggedIn == true) {
            if (networkConnectivityMonitor.isCurrentlyConnected()) {
                try {
                    val result =
                        addressResolver.resolveAddress(
                            serverId,
                            userId.toString(),
                            config.serverUrl,
                        )
                    if (activeContext != context) {
                        if (activeContext == null) {
                            securePreferencesRepository.clearActiveJellyseerrCache()
                        }
                        return
                    }
                    _isReachable.value = result is JellyseerrAddressResult.Success
                    if (
                        result is JellyseerrAddressResult.Success &&
                            result.address != config.serverUrl
                    ) {
                        Timber.d(
                            "Jellyseerr: Resolved to ${result.address} (config: ${config.serverUrl})",
                        )
                        securePreferencesRepository.updateCachedJellyseerrServerUrl(result.address)
                    } else if (result is JellyseerrAddressResult.NoRoute) {
                        Timber.w(
                            "Jellyseerr: No route from this network to ${result.attemptedAddresses}",
                        )
                    } else if (result is JellyseerrAddressResult.AllFailed) {
                        Timber.w("Jellyseerr: All addresses failed: ${result.attemptedAddresses}")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Jellyseerr: Address resolution failed, using config URL")
                }
            }
            if (activeContext != context) {
                if (activeContext == null) securePreferencesRepository.clearActiveJellyseerrCache()
                return
            }
            _isAuthenticated.value = true
        }

        Timber.d("Jellyseerr Context Switched. Authenticated: ${_isAuthenticated.value}")
    }

    override fun clearCachedSettings() {
        cachedPublicSettings = null
    }

    override fun clearActiveSession() {
        activeContext = null
        cachedPublicSettings = null
        lastSyncedRequestsEtag.clear()
        _downloads.value = emptyMap()
        _currentSessionId.value = null
        seerrCookieJar.setSession(null)
        securePreferencesRepository.clearActiveJellyseerrCache()
        _isAuthenticated.value = false
        Timber.d("Jellyseerr active session cleared")
    }

    override suspend fun login(
        email: String,
        password: String,
        useJellyfinAuth: Boolean,
    ): Result<JellyseerrUser> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext
                    ?: return@withContext Result.failure(Exception("No active Jellyfin session"))

            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val response =
                    if (useJellyfinAuth) {
                        val jellyfinRequest =
                            JellyfinLoginRequest(
                                username = email,
                                password = password,
                                email = email.lowercase(),
                            )
                        apiService.get().loginJellyfin(jellyfinRequest)
                    } else {
                        val localRequest = LoginRequest(email, password)
                        apiService.get().loginLocal(localRequest)
                    }

                persistSession(response, currentServerId, currentUserId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Jellyseerr login failed")
                Result.failure(e)
            }
        }
    }

    override suspend fun initiateQuickConnect(): Result<QuickConnectInitiateResponse> {
        return withContext(Dispatchers.IO) {
            if (activeContext == null) {
                return@withContext Result.failure(Exception("No active Jellyfin session"))
            }

            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val response = apiService.get().initiateQuickConnect()
                val body = response.body()

                if (response.isSuccessful && body != null) {
                    Result.success(body)
                } else {
                    val errorMsg =
                        "Quick Connect initiate failed: ${response.code()} - ${response.message()}"
                    Timber.e(errorMsg)
                    Result.failure(JellyseerrLoginException(response.code(), errorMsg))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Jellyseerr Quick Connect initiate failed")
                Result.failure(e)
            }
        }
    }

    override suspend fun authenticateQuickConnect(secret: String): Result<JellyseerrUser> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext
                    ?: return@withContext Result.failure(Exception("No active Jellyfin session"))

            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val response =
                    apiService
                        .get()
                        .authenticateQuickConnect(QuickConnectAuthenticateRequest(secret))

                persistSession(response, currentServerId, currentUserId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Jellyseerr Quick Connect authentication failed")
                Result.failure(e)
            }
        }
    }

    private suspend fun persistSession(
        response: Response<LoginResponse>,
        currentServerId: String,
        currentUserId: UUID,
    ): Result<JellyseerrUser> {
        val loginResponse = response.body()
        if (!response.isSuccessful || loginResponse == null) {
            val errorMsg = "Login failed: ${response.code()} - ${response.message()}"
            Timber.e(errorMsg)
            return Result.failure(JellyseerrLoginException(response.code(), errorMsg))
        }

        if (activeContext != (currentServerId to currentUserId)) {
            Timber.w("Jellyfin session changed during Jellyseerr sign-in, discarding result")
            return Result.failure(Exception("Jellyfin session changed during sign-in"))
        }

        val serverUrl = securePreferencesRepository.getJellyseerrServerUrl() ?: ""
        val cookies =
            response.headers()["Set-Cookie"]
                ?: serverUrl.toHttpUrlOrNull()?.host?.let { seerrCookieJar.sessionCookieHeader(it) }

        if (cookies.isNullOrBlank()) {
            Timber.e("Jellyseerr login returned no session cookie")
            return Result.failure(Exception("Login failed: server did not return a session cookie"))
        }

        securePreferencesRepository.saveJellyseerrAuthForUser(
            jellyfinServerId = currentServerId,
            jellyfinUserId = currentUserId,
            url = serverUrl,
            cookie = cookies,
            username = loginResponse.username ?: loginResponse.email ?: "User",
        )

        val existingConfig = jellyseerrDao.getConfig(currentServerId, currentUserId.toString())
        if (
            existingConfig != null &&
                existingConfig.serverUrl != serverUrl &&
                existingConfig.serverUrl.isNotBlank()
        ) {
            val oldExists =
                jellyseerrDao.getAddressByUrl(
                    currentServerId,
                    currentUserId.toString(),
                    existingConfig.serverUrl,
                )
            if (oldExists == null) {
                jellyseerrDao.insertAddress(
                    JellyseerrAddressEntity(
                        id = UUID.randomUUID(),
                        jellyfinServerId = currentServerId,
                        jellyfinUserId = currentUserId.toString(),
                        address = existingConfig.serverUrl,
                    ),
                )
            }
        }
        if (serverUrl.isNotBlank()) {
            val newExists =
                jellyseerrDao.getAddressByUrl(
                    currentServerId,
                    currentUserId.toString(),
                    serverUrl,
                )
            if (newExists == null) {
                jellyseerrDao.insertAddress(
                    JellyseerrAddressEntity(
                        id = UUID.randomUUID(),
                        jellyfinServerId = currentServerId,
                        jellyfinUserId = currentUserId.toString(),
                        address = serverUrl,
                    ),
                )
            }
        }

        jellyseerrDao.saveConfig(
            JellyseerrConfigEntity(
                jellyfinServerId = currentServerId,
                jellyfinUserId = currentUserId.toString(),
                serverUrl = serverUrl,
                isLoggedIn = true,
                username = loginResponse.username,
                userId = loginResponse.id,
                permissions = loginResponse.permissions,
            ),
        )

        _isAuthenticated.value = true

        val user =
            JellyseerrUser(
                id = loginResponse.id,
                email = loginResponse.email,
                username = loginResponse.username,
                displayName = loginResponse.displayName,
                permissions = loginResponse.permissions,
                avatar = loginResponse.avatar,
                requestCount = loginResponse.requestCount,
                movieQuotaLimit = loginResponse.movieQuotaLimit,
                movieQuotaDays = loginResponse.movieQuotaDays,
                tvQuotaLimit = loginResponse.tvQuotaLimit,
                tvQuotaDays = loginResponse.tvQuotaDays,
            )

        Timber.d("Jellyseerr login successful for user: ${user.username}")
        return Result.success(user)
    }

    override suspend fun logout(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))

            try {
                if (hasValidConfiguration() && networkConnectivityMonitor.isCurrentlyConnected()) {
                    try {
                        apiService.get().logout()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to logout from server, continuing with local cleanup")
                    }
                }

                securePreferencesRepository.clearJellyseerrAuthForUser(
                    currentServerId,
                    currentUserId,
                )
                jellyseerrDao.clearConfig(currentServerId, currentUserId.toString())

                jellyseerrDao.clearAllRequests(currentServerId, currentUserId.toString())
                lastSyncedRequestsEtag.remove("${currentServerId}_$currentUserId")
                _downloads.value = emptyMap()

                jellyseerrDao.clearDiscoverFilterState(currentServerId, currentUserId.toString())

                securePreferencesRepository.clearActiveJellyseerrCache()
                seerrCookieJar.clearAll()

                cachedPublicSettings = null
                _isAuthenticated.value = false
                Timber.d("Jellyseerr logout successful")
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Jellyseerr logout failed")
                Result.failure(e)
            }
        }
    }

    override suspend fun getCurrentUser(): Result<JellyseerrUser> {
        return withContext(Dispatchers.IO) {
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val requestContext = activeContext
                val response = apiService.get().getCurrentUser()
                if (response.isSuccessful && response.body() != null)
                    Result.success(response.body()!!)
                else {
                    if (isSeerrAuthRejection(response)) handleSessionExpired(requestContext)
                    Result.failure(Exception("Failed to get current user: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get current user")
                Result.failure(e)
            }
        }
    }

    private fun isSeerrAuthRejection(response: Response<*>): Boolean {
        if (response.code() != 401 && response.code() != 403) return false
        val raw = runCatching { response.errorBody()?.string() }.getOrNull() ?: return false
        return runCatching {
                val body = seerrJson.parseToJsonElement(raw).jsonObject
                "error" in body || "message" in body
            }
            .getOrDefault(false)
    }

    private suspend fun handleSessionExpired(requestContext: Pair<String, UUID>?) {
        val (serverId, userId) = requestContext ?: return
        if (activeContext != requestContext || !_isAuthenticated.value) return
        Timber.w("Jellyseerr session rejected by the server, signing out locally")
        jellyseerrDao.getConfig(serverId, userId.toString())?.let { config ->
            jellyseerrDao.saveConfig(config.copy(isLoggedIn = false))
        }
        seerrCookieJar.clearAll()
        _isAuthenticated.value = false
    }

    override suspend fun isLoggedIn(): Boolean = _isAuthenticated.value

    override suspend fun getPublicSettings(forceRefresh: Boolean): Result<PublicSettings> {
        return withContext(Dispatchers.IO) {
            val cached = cachedPublicSettings
            if (cached != null && !forceRefresh) {
                return@withContext Result.success(cached)
            }
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response = apiService.get().getPublicSettings()
                if (response.isSuccessful && response.body() != null) {
                    val settings = response.body()!!
                    cachedPublicSettings = settings
                    Result.success(settings)
                } else {
                    Result.failure(
                        Exception("Failed to get public settings: ${response.message()}"),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get Jellyseerr public settings")
                Result.failure(e)
            }
        }
    }

    override suspend fun getUserQuota(userId: Int): Result<UserQuotaResponse> {
        return withContext(Dispatchers.IO) {
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response = apiService.get().getUserQuota(userId)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(Exception("Failed to get user quota: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get Jellyseerr user quota")
                Result.failure(e)
            }
        }
    }

    override suspend fun getUsers(take: Int): Result<List<JellyseerrUser>> {
        return seerrResult("Failed to get users") { api -> api.getUsers(take) }.map { it.results }
    }

    override suspend fun getPersonCombinedCredits(
        personId: Int,
    ): Result<PersonCombinedCreditsResponse> {
        return seerrResult("Failed to get person credits") { api ->
            api.getPersonCombinedCredits(personId)
        }
    }

    override suspend fun getCollection(collectionId: Int): Result<CollectionDetails> {
        return seerrResult("Failed to get collection") { api -> api.getCollection(collectionId) }
    }

    override suspend fun getRecommendations(
        mediaType: MediaType,
        tmdbId: Int,
        page: Int,
    ): Result<JellyseerrSearchResult> {
        return seerrResult("Failed to get recommendations") { api ->
            when (mediaType) {
                MediaType.MOVIE -> api.getMovieRecommendations(tmdbId, page)
                MediaType.TV -> api.getTvRecommendations(tmdbId, page)
            }
        }
    }

    override suspend fun getSimilar(
        mediaType: MediaType,
        tmdbId: Int,
        page: Int,
    ): Result<JellyseerrSearchResult> {
        return seerrResult("Failed to get similar") { api ->
            when (mediaType) {
                MediaType.MOVIE -> api.getMovieSimilar(tmdbId, page)
                MediaType.TV -> api.getTvSimilar(tmdbId, page)
            }
        }
    }

    override suspend fun sonarrLookup(tmdbId: Int): Result<List<SonarrSeries>> {
        return seerrResult("Sonarr lookup failed") { api -> api.sonarrLookup(tmdbId) }
    }

    override suspend fun setServerUrl(url: String) {
        withContext(Dispatchers.IO) {
            securePreferencesRepository.saveJellyseerrServerUrl(url)
            activeContext?.let { (serverId, userId) ->
                val (_, cookie, username) =
                    securePreferencesRepository.getJellyseerrAuthForUser(serverId, userId)
                if (!cookie.isNullOrBlank()) {
                    securePreferencesRepository.saveJellyseerrAuthForUser(
                        serverId,
                        userId,
                        url,
                        cookie,
                        username ?: "",
                    )
                }
            }
        }
    }

    override suspend fun getServerUrl(): String? {
        return withContext(Dispatchers.IO) { securePreferencesRepository.getJellyseerrServerUrl() }
    }

    override suspend fun hasValidConfiguration(): Boolean {
        return withContext(Dispatchers.IO) {
            !securePreferencesRepository.getJellyseerrServerUrl().isNullOrBlank()
        }
    }

    override suspend fun getAllKnownAddresses(): List<String> =
        withContext(Dispatchers.IO) { jellyseerrDao.getAllAddressStrings() }

    override suspend fun createRequest(
        mediaId: Int,
        mediaType: MediaType,
        seasons: List<Int>?,
        is4k: Boolean,
        serverId: Int?,
        profileId: Int?,
        rootFolder: String?,
        tvdbId: Int?,
        languageProfileId: Int?,
        tags: List<Int>?,
        userId: Int?,
    ): Result<JellyseerrRequest> {
        return withContext(Dispatchers.IO) {
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val requestBody =
                    CreateRequestBody(
                        tmdbId = mediaId,
                        mediaType = mediaType.toApiString(),
                        seasons = seasons,
                        is4k = is4k,
                        serverId = serverId,
                        profileId = profileId,
                        rootFolder = rootFolder,
                        tvdbId = tvdbId,
                        languageProfileId = languageProfileId,
                        tags = tags,
                        userId = userId,
                    )
                val response = apiService.get().createRequest(requestBody)
                val responseBody = response.body()

                if (response.isSuccessful && responseBody != null) {
                    if (!responseBody.containsKey("id")) {
                        val message =
                            responseBody["message"]?.jsonPrimitive?.contentOrNull
                                ?: "HTTP ${response.code()}"
                        Timber.w("Seerr accepted the request without creating one: $message")
                        return@withContext Result.failure(Exception(message))
                    }
                    val request =
                        seerrJson.decodeFromJsonElement(
                            JellyseerrRequest.serializer(),
                            responseBody,
                        )

                    val latestRequest =
                        try {
                            val fetchResponse = apiService.get().getRequestById(request.id)
                            if (fetchResponse.isSuccessful && fetchResponse.body() != null)
                                fetchResponse.body()!!
                            else request
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            request
                        }

                    cacheRequest(latestRequest)
                    recordDownloads(listOf(latestRequest.media))
                    _requestEvents.emit(RequestEvent(latestRequest))
                    Result.success(latestRequest)
                } else {
                    val errorMsg = seerrErrorMessage(response)
                    Timber.e("Failed to create request: ${response.code()} $errorMsg")
                    Result.failure(Exception(errorMsg))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to create Jellyseerr request")
                Result.failure(e)
            }
        }
    }

    override suspend fun getRequests(
        take: Int,
        skip: Int,
        filter: String?,
    ): Result<List<JellyseerrRequest>> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))

            try {
                if (networkConnectivityMonitor.isCurrentlyConnected()) {
                    try {
                        val response = apiService.get().getRequests(take, skip, filter)
                        if (response.isSuccessful && response.body() != null) {
                            val body = response.body()!!
                            val totalResults = body.pageInfo.results
                            val fetched = body.results.toMutableList()
                            val isFullSync = skip == 0 && filter == null
                            val fitsOnePage = totalResults <= body.results.size
                            val contextKey = "${currentServerId}_$currentUserId"
                            val etag = response.headers()["ETag"]
                            if (
                                isFullSync &&
                                    fitsOnePage &&
                                    etag != null &&
                                    response.raw().networkResponse?.code == 304 &&
                                    lastSyncedRequestsEtag[contextKey] == etag &&
                                    jellyseerrDao
                                        .getAllRequests(currentServerId, currentUserId.toString())
                                        .first()
                                        .size == totalResults
                            ) {
                                recordDownloads(fetched.map { it.media })
                                return@withContext Result.success(fetched.distinctBy { it.id })
                            }
                            if (isFullSync) {
                                while (fetched.size < totalResults && fetched.size < MAX_REQUESTS) {
                                    val nextPage =
                                        apiService
                                            .get()
                                            .getRequests(take, fetched.size, filter)
                                            .takeIf { it.isSuccessful }
                                            ?.body()
                                            ?.results
                                    if (nextPage.isNullOrEmpty()) break
                                    fetched += nextPage
                                }
                            }
                            val baseRequests = fetched.distinctBy { it.id }
                            recordDownloads(baseRequests.map { it.media })

                            val existingById =
                                jellyseerrDao
                                    .getAllRequests(currentServerId, currentUserId.toString())
                                    .first()
                                    .associateBy { it.id }

                            val mergedEntities = baseRequests.map { request ->
                                val base =
                                    request.toEntity(currentServerId, currentUserId.toString())
                                val existing = existingById[base.id]
                                if (existing == null) base
                                else
                                    base.copy(
                                        title =
                                            base.title.takeUnless { it == "Unknown" }
                                                ?: existing.title,
                                        mediaTitle = base.mediaTitle ?: existing.mediaTitle,
                                        mediaName = base.mediaName ?: existing.mediaName,
                                        posterPath = base.posterPath ?: existing.posterPath,
                                        mediaBackdropPath =
                                            base.mediaBackdropPath ?: existing.mediaBackdropPath,
                                        mediaReleaseDate =
                                            base.mediaReleaseDate ?: existing.mediaReleaseDate,
                                        mediaFirstAirDate =
                                            base.mediaFirstAirDate ?: existing.mediaFirstAirDate,
                                        requestedByName =
                                            base.requestedByName ?: existing.requestedByName,
                                        requestedByAvatar =
                                            base.requestedByAvatar ?: existing.requestedByAvatar,
                                        mediaAddedAt = base.mediaAddedAt ?: existing.mediaAddedAt,
                                        jellyfinMediaId =
                                            base.jellyfinMediaId ?: existing.jellyfinMediaId,
                                        jellyfinMediaId4k =
                                            base.jellyfinMediaId4k ?: existing.jellyfinMediaId4k,
                                    )
                            }

                            val isCompleteSync = isFullSync && fetched.size >= totalResults
                            val staleIds =
                                if (isCompleteSync) {
                                    val fetchedIds = mergedEntities.map { it.id }.toSet()
                                    existingById.keys.filterNot { it in fetchedIds }
                                } else emptyList()
                            jellyseerrDao.syncRequests(
                                mergedEntities,
                                staleIds,
                                currentServerId,
                                currentUserId.toString(),
                            )

                            if (isCompleteSync) {
                                if (fitsOnePage && etag != null) {
                                    lastSyncedRequestsEtag[contextKey] = etag
                                } else {
                                    lastSyncedRequestsEtag.remove(contextKey)
                                }
                            }

                            return@withContext Result.success(baseRequests)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to fetch from network, falling back to cache")
                    }
                }

                val cachedList =
                    jellyseerrDao.getAllRequests(currentServerId, currentUserId.toString()).first()
                if (cachedList.isNotEmpty()) {
                    Result.success(cachedList.map { it.toJellyseerrRequest() })
                } else {
                    Result.failure(Exception("No cached data available"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get Jellyseerr requests")
                Result.failure(e)
            }
        }
    }

    override suspend fun getRequestCounts(): Result<RequestCounts> {
        return withContext(Dispatchers.IO) {
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val api = apiService.get()
                val responses = coroutineScope {
                    listOf(null, "pending", "approved", "completed", "failed")
                        .map { filter -> async { api.getRequests(take = 1, filter = filter) } }
                        .awaitAll()
                }
                val (total, pending, approved, completed, failed) =
                    responses.map { response ->
                        response.body()?.takeIf { response.isSuccessful }?.pageInfo?.results
                            ?: return@withContext Result.failure(
                                Exception("Failed to count requests: ${response.message()}"),
                            )
                    }
                Result.success(RequestCounts(total, pending, approved, completed, failed))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to count Jellyseerr requests")
                Result.failure(e)
            }
        }
    }

    private val enrichingRequestIds = java.util.concurrent.ConcurrentHashMap<Int, Boolean>()
    private val lastSyncedRequestsEtag = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun recordDownloads(media: List<MediaInfo?>) {
        _downloads.update { current ->
            val next = current.toMutableMap()
            media.forEach { info ->
                val key = info?.seerrMediaKey() ?: return@forEach
                val entry = MediaDownloads(info.downloadStatus, info.downloadStatus4k)
                if (entry.isEmpty) next.remove(key) else next[key] = entry
            }
            if (next == current) current else next
        }
    }

    override suspend fun refreshRequestDownloads(requestIds: Collection<Int>) {
        if (requestIds.isEmpty() || !networkConnectivityMonitor.isCurrentlyConnected()) return
        val gate = Semaphore(DOWNLOAD_POLL_PARALLELISM)
        coroutineScope {
            requestIds.distinct().forEach { id ->
                launch { gate.withPermit { getRequestById(id) } }
            }
        }
    }

    override suspend fun enrichRequestIfNeeded(request: JellyseerrRequest) {
        val (currentServerId, currentUserId) = activeContext ?: return
        val tmdbId = request.media.tmdbId ?: return
        if (!networkConnectivityMonitor.isCurrentlyConnected()) return
        if (enrichingRequestIds.putIfAbsent(request.id, true) != null) return

        try {
            val cached =
                jellyseerrDao.getRequestById(
                    request.id,
                    currentServerId,
                    currentUserId.toString(),
                ) ?: return
            if (cached.posterPath != null && cached.title != "Unknown") return

            val detailsResponse =
                when (request.media.mediaType.lowercase()) {
                    "movie" -> apiService.get().getMovieDetails(tmdbId)
                    "tv" -> apiService.get().getTvDetails(tmdbId)
                    else -> null
                }

            if (detailsResponse?.isSuccessful == true && detailsResponse.body() != null) {
                if (activeContext != (currentServerId to currentUserId)) return
                val details = detailsResponse.body()!!
                val enriched =
                    request
                        .copy(
                            media =
                                request.media.copy(
                                    title = details.title,
                                    name = details.name,
                                    posterPath = details.posterPath,
                                    backdropPath = details.backdropPath,
                                    releaseDate = details.releaseDate,
                                    firstAirDate = details.firstAirDate,
                                ),
                        )
                        .toEntity(currentServerId, currentUserId.toString())
                jellyseerrDao.insertRequest(enriched)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to enrich request ${request.id}")
        } finally {
            enrichingRequestIds.remove(request.id)
        }
    }

    override fun observeRequests(): Flow<List<JellyseerrRequest>> {
        val (serverId, userId) = activeContext ?: return flowOf(emptyList())
        return jellyseerrDao
            .getAllRequests(serverId, userId.toString())
            .map { entities -> entities.map { it.toJellyseerrRequest() } }
            .flowOn(Dispatchers.Default)
    }

    override suspend fun getRequestById(requestId: Int): Result<JellyseerrRequest> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getRequestById(requestId)
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    recordDownloads(listOf(body.media))
                    Result.success(body)
                } else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun deleteRequest(requestId: Int): Result<Unit> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))
            try {
                val response = apiService.get().deleteRequest(requestId)
                if (response.isSuccessful) {
                    jellyseerrDao.deleteRequest(
                        requestId,
                        currentServerId,
                        currentUserId.toString(),
                    )
                    Result.success(Unit)
                } else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun deleteMediaAndRequestsForJellyfinItem(
        jellyfinItemId: String,
        tmdbId: Int?,
        isMovie: Boolean?,
    ): Result<Unit> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))
            try {
                val api = apiService.get()

                val requestsToDelete = mutableSetOf<Int>()
                var targetMediaId: Int? = null

                val cleanJellyfinId = jellyfinItemId.replace("-", "").lowercase(Locale.ROOT)
                val mediaType = isMovie?.let { if (it) "movie" else "tv" }

                // 1. Check cached requests in DB
                try {
                    val cachedRequests =
                        jellyseerrDao
                            .getAllRequests(currentServerId, currentUserId.toString())
                            .first()
                    cachedRequests.forEach { reqEntity ->
                        if (
                            tmdbId != null &&
                                mediaType != null &&
                                reqEntity.tmdbId == tmdbId &&
                                reqEntity.mediaType == mediaType
                        ) {
                            requestsToDelete.add(reqEntity.id)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Error checking cached requests for deletion")
                }

                // 2. Fetch remote requests list
                try {
                    val remoteRequestsRes = api.getRequests(take = 1000)
                    if (remoteRequestsRes.isSuccessful) {
                        remoteRequestsRes.body()?.results?.forEach { req ->
                            val jId =
                                req.media.jellyfinMediaId?.replace("-", "")?.lowercase(Locale.ROOT)
                            val jId4k =
                                req.media.jellyfinMediaId4k
                                    ?.replace("-", "")
                                    ?.lowercase(Locale.ROOT)
                            if (
                                cleanJellyfinId == jId ||
                                    cleanJellyfinId == jId4k ||
                                    (tmdbId != null &&
                                        mediaType != null &&
                                        req.media.tmdbId == tmdbId &&
                                        req.media.mediaType == mediaType)
                            ) {
                                requestsToDelete.add(req.id)
                                if (req.media.id > 0) {
                                    targetMediaId = req.media.id
                                }
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Error fetching remote requests for deletion check")
                }

                // 3. Lookup mediaDetails if targetMediaId wasn't found from requests but tmdbId is
                // known
                if (targetMediaId == null && tmdbId != null && isMovie != null) {
                    try {
                        val detailsRes =
                            if (isMovie) api.getMovieDetails(tmdbId) else api.getTvDetails(tmdbId)
                        if (detailsRes.isSuccessful) {
                            detailsRes.body()?.mediaInfo?.let { mediaInfo ->
                                if (mediaInfo.id > 0) {
                                    targetMediaId = mediaInfo.id
                                }
                                mediaInfo.requests?.forEach { req -> requestsToDelete.add(req.id) }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Error fetching media details for TMDB $tmdbId")
                    }
                }

                if (requestsToDelete.isEmpty() && targetMediaId == null) {
                    return@withContext Result.success(Unit)
                }

                // 4. Delete requests in Jellyseerr server and local DB
                requestsToDelete.forEach { requestId ->
                    try {
                        api.deleteRequest(requestId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to delete request $requestId in Jellyseerr")
                    }
                    jellyseerrDao.deleteRequest(
                        requestId,
                        currentServerId,
                        currentUserId.toString(),
                    )
                }

                // 5. Delete media in Jellyseerr server
                targetMediaId?.let { mediaId ->
                    try {
                        val mediaDelRes = api.deleteMedia(mediaId)
                        Timber.d(
                            "Delete media $mediaId in Jellyseerr response: ${mediaDelRes.code()}",
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to delete media $mediaId in Jellyseerr")
                    }
                }

                // 6. Trigger availability sync in Jellyseerr server
                try {
                    api.runJob("availability-sync")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to run availability-sync job in Jellyseerr")
                }

                // 7. Refresh requests
                getRequests()

                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error deleting media and requests in Jellyseerr for $jellyfinItemId")
                Result.failure(e)
            }
        }
    }

    override suspend fun approveRequest(requestId: Int): Result<JellyseerrRequest> =
        approveOrRetry(requestId) { api -> api.approveRequest(requestId) }

    override suspend fun retryRequest(requestId: Int): Result<JellyseerrRequest> =
        approveOrRetry(requestId) { api -> api.retryRequest(requestId) }

    private suspend fun approveOrRetry(
        requestId: Int,
        call: suspend (JellyseerrApiService) -> Response<JellyseerrRequest>,
    ): Result<JellyseerrRequest> {
        return withContext(Dispatchers.IO) {
            try {
                val response = call(apiService.get())

                if (response.isSuccessful && response.body() != null) {
                    var req = response.body()!!
                    val (currentServerId, currentUserId) =
                        activeContext ?: return@withContext Result.failure(Exception("No session"))
                    val existingEntity =
                        jellyseerrDao.getRequestById(
                            requestId,
                            currentServerId,
                            currentUserId.toString(),
                        )

                    req =
                        req.copy(
                            status = RequestStatus.APPROVED.value,
                            media =
                                req.media.copy(
                                    status = MediaStatus.PROCESSING.value,
                                    title =
                                        if (req.media.title.isNullOrBlank())
                                            existingEntity?.mediaTitle
                                        else req.media.title,
                                    name =
                                        if (req.media.name.isNullOrBlank())
                                            existingEntity?.mediaName
                                        else req.media.name,
                                    posterPath = req.media.posterPath ?: existingEntity?.posterPath,
                                    backdropPath =
                                        req.media.backdropPath ?: existingEntity?.mediaBackdropPath,
                                    releaseDate =
                                        req.media.releaseDate ?: existingEntity?.mediaReleaseDate,
                                    firstAirDate =
                                        req.media.firstAirDate ?: existingEntity?.mediaFirstAirDate,
                                ),
                        )

                    cacheRequest(req)
                    Result.success(req)
                } else Result.failure(Exception(seerrErrorMessage(response)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun updateRequest(
        requestId: Int,
        mediaId: Int,
        mediaType: MediaType,
        seasons: List<Int>?,
        is4k: Boolean,
        serverId: Int?,
        profileId: Int?,
        rootFolder: String?,
        languageProfileId: Int?,
        tags: List<Int>?,
    ): Result<JellyseerrRequest> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))

            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val current =
                    apiService.get().getRequestById(requestId).let { response ->
                        if (response.isSuccessful) response.body()
                        else
                            return@withContext Result.failure(
                                Exception(seerrErrorMessage(response)),
                            )
                    }

                val requestBody =
                    CreateRequestBody(
                        tmdbId = mediaId,
                        mediaType = mediaType.toApiString(),
                        seasons = seasons ?: current?.seasons?.map { it.seasonNumber },
                        is4k = is4k,
                        serverId = serverId ?: current?.serverId,
                        profileId = profileId ?: current?.profileId,
                        rootFolder = rootFolder ?: current?.rootFolder,
                        languageProfileId = languageProfileId ?: current?.languageProfileId,
                        tags = tags ?: current?.tags,
                    )

                val response = apiService.get().updateRequest(requestId, requestBody)
                val responseBody = response.body()

                if (response.isSuccessful && responseBody != null) {
                    if (!responseBody.containsKey("id")) {
                        val message =
                            responseBody["message"]?.jsonPrimitive?.contentOrNull
                                ?: "HTTP ${response.code()}"
                        Timber.w("Seerr accepted the update without applying it: $message")
                        return@withContext Result.failure(Exception(message))
                    }
                    var updatedRequest =
                        seerrJson.decodeFromJsonElement(
                            JellyseerrRequest.serializer(),
                            responseBody,
                        )
                    val existingEntity =
                        jellyseerrDao.getRequestById(
                            requestId,
                            currentServerId,
                            currentUserId.toString(),
                        )
                    updatedRequest =
                        updatedRequest.copy(
                            media =
                                updatedRequest.media.copy(
                                    title =
                                        if (!updatedRequest.media.title.isNullOrBlank())
                                            updatedRequest.media.title
                                        else existingEntity?.mediaTitle,
                                    name =
                                        if (!updatedRequest.media.name.isNullOrBlank())
                                            updatedRequest.media.name
                                        else existingEntity?.mediaName,
                                    posterPath =
                                        updatedRequest.media.posterPath
                                            ?: existingEntity?.posterPath,
                                    backdropPath =
                                        updatedRequest.media.backdropPath
                                            ?: existingEntity?.mediaBackdropPath,
                                    releaseDate =
                                        updatedRequest.media.releaseDate
                                            ?: existingEntity?.mediaReleaseDate,
                                    firstAirDate =
                                        updatedRequest.media.firstAirDate
                                            ?: existingEntity?.mediaFirstAirDate,
                                ),
                        )

                    cacheRequest(updatedRequest)
                    _requestEvents.emit(RequestEvent(updatedRequest))
                    Result.success(updatedRequest)
                } else {
                    Result.failure(Exception(seerrErrorMessage(response)))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to update Jellyseerr request")
                Result.failure(e)
            }
        }
    }

    override suspend fun declineRequest(requestId: Int): Result<JellyseerrRequest> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().declineRequest(requestId)
                if (response.isSuccessful && response.body() != null) {
                    var req = response.body()!!
                    val (serverId, userId) =
                        activeContext ?: return@withContext Result.failure(Exception("No session"))
                    val existingEntity =
                        jellyseerrDao.getRequestById(requestId, serverId, userId.toString())
                    req =
                        req.copy(
                            status = RequestStatus.DECLINED.value,
                            media =
                                req.media.copy(
                                    title =
                                        if (req.media.title.isNullOrBlank())
                                            existingEntity?.mediaTitle
                                        else req.media.title,
                                    name =
                                        if (req.media.name.isNullOrBlank())
                                            existingEntity?.mediaName
                                        else req.media.name,
                                    posterPath = req.media.posterPath ?: existingEntity?.posterPath,
                                    backdropPath =
                                        req.media.backdropPath ?: existingEntity?.mediaBackdropPath,
                                    releaseDate =
                                        req.media.releaseDate ?: existingEntity?.mediaReleaseDate,
                                    firstAirDate =
                                        req.media.firstAirDate ?: existingEntity?.mediaFirstAirDate,
                                ),
                        )

                    cacheRequest(req)
                    Result.success(req)
                } else Result.failure(Exception(seerrErrorMessage(response)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun searchMedia(query: String, page: Int): Result<JellyseerrSearchResult> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().search(query, page)
                if (response.isSuccessful && response.body() != null)
                    Result.success(response.body()!!)
                else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getMovieDetails(movieId: Int): Result<MediaDetails> {
        return withContext(Dispatchers.IO) {
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val response = apiService.get().getMovieDetails(movieId)
                val body = response.body()

                if (response.isSuccessful && body != null) {
                    recordDownloads(listOf(body.mediaInfo))
                    Result.success(body)
                } else {
                    Result.failure(Exception("Failed to get movie details: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get movie details for ID: $movieId")
                Result.failure(e)
            }
        }
    }

    override suspend fun getTvDetails(tvId: Int): Result<MediaDetails> {
        return seerrResult("Failed to get TV details") { api -> api.getTvDetails(tvId) }
            .onSuccess { recordDownloads(listOf(it.mediaInfo)) }
    }

    override suspend fun getWatchlist(page: Int, limit: Int?): Result<JellyseerrSearchResult> =
        seerrResult("Failed to get watchlist") { api -> api.getWatchlist(page) }
            .map { response ->
                val items =
                    response.results
                        .mapNotNull { entry ->
                            entry.mediaTypeOrNull()?.let { type ->
                                SearchResultItem(
                                    id = entry.tmdbId,
                                    mediaType = type.toApiString(),
                                    title = entry.title,
                                    mediaInfo = entry.media,
                                )
                            }
                        }
                        .distinctBy { it.mediaType to it.id }
                        .let { if (limit != null) it.take(limit) else it }
                loadStoredArtwork(items)
                val artwork = _watchlistArtwork.value
                JellyseerrSearchResult(
                    page = response.page,
                    totalPages = response.totalPages,
                    totalResults = response.totalResults,
                    results = items.map { it.withArtwork(artwork) },
                )
            }

    override fun loadWatchlistArtwork(item: SearchResultItem) {
        if (item.posterPath != null) return
        val type = item.getMediaType() ?: return
        val key = seerrArtworkKey(item.mediaType, item.id)
        if (key in _watchlistArtwork.value) return
        if (artworkInFlight.putIfAbsent(key, true) != null) return
        repositoryScope.launch {
            try {
                val details =
                    if (type == MediaType.TV) getTvDetails(item.id) else getMovieDetails(item.id)
                details.onSuccess { rememberWatchlistArtwork(it, type) }
            } finally {
                artworkInFlight.remove(key)
            }
        }
    }

    override fun rememberWatchlistArtwork(details: MediaDetails, mediaType: MediaType) {
        val artwork = details.toSearchResultItem(mediaType).copy(mediaInfo = null)
        val key = seerrArtworkKey(artwork.mediaType, artwork.id)
        _watchlistArtwork.update { it + (key to artwork) }
        repositoryScope.launch {
            try {
                jellyseerrDao.saveArtwork(
                    SeerrArtworkEntity(
                        key = key,
                        tmdbId = artwork.id,
                        mediaType = artwork.mediaType,
                        title = artwork.title ?: artwork.name,
                        posterPath = artwork.posterPath,
                        backdropPath = artwork.backdropPath,
                        releaseDate = artwork.releaseDate,
                        firstAirDate = artwork.firstAirDate,
                        voteAverage = artwork.voteAverage,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to save Seerr artwork for $key")
            }
        }
    }

    private suspend fun loadStoredArtwork(items: List<SearchResultItem>) {
        val known = _watchlistArtwork.value
        val missing = items.map { seerrArtworkKey(it.mediaType, it.id) }.filter { it !in known }
        if (missing.isEmpty()) return
        try {
            val freshSince = System.currentTimeMillis() - SeerrArtworkEntity.MAX_AGE_MS
            val stored =
                withContext(Dispatchers.IO) { jellyseerrDao.getArtwork(missing, freshSince) }
            if (stored.isEmpty()) return
            _watchlistArtwork.update { current ->
                current + stored.associate { entity -> entity.key to entity.toSearchResultItem() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to read stored Seerr artwork")
        }
    }

    private fun SeerrArtworkEntity.toSearchResultItem(): SearchResultItem =
        SearchResultItem(
            id = tmdbId,
            mediaType = mediaType,
            title = title,
            posterPath = posterPath,
            backdropPath = backdropPath,
            releaseDate = releaseDate,
            firstAirDate = firstAirDate,
            voteAverage = voteAverage,
        )

    override suspend fun addToWatchlist(
        tmdbId: Int,
        mediaType: MediaType,
        title: String,
    ): Result<Unit> =
        watchlistWrite("Failed to add to watchlist", alreadyDoneCode = 409) { api ->
                api.addToWatchlist(WatchlistAddBody(tmdbId, mediaType.toApiString(), title))
            }
            .onSuccess { _watchlistEvents.emit(WatchlistEvent(tmdbId, mediaType, true)) }

    override suspend fun removeFromWatchlist(tmdbId: Int, mediaType: MediaType): Result<Unit> =
        watchlistWrite("Failed to remove from watchlist", alreadyDoneCode = 404) { api ->
                api.removeFromWatchlist(tmdbId, mediaType.toApiString())
            }
            .onSuccess { _watchlistEvents.emit(WatchlistEvent(tmdbId, mediaType, false)) }

    private fun WatchlistItem.mediaTypeOrNull(): MediaType? = runCatching {
        MediaType.fromApiString(mediaType)
    }
        .getOrNull()

    private suspend fun watchlistWrite(
        errorMessage: String,
        alreadyDoneCode: Int,
        call: suspend (JellyseerrApiService) -> Response<*>,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response = call(apiService.get())
                if (response.isSuccessful || response.code() == alreadyDoneCode) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("$errorMessage: ${seerrErrorMessage(response)}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, errorMessage)
                Result.failure(e)
            }
        }

    override suspend fun getRatings(mediaType: MediaType, tmdbId: Int): Result<RatingsCombined> {
        return withContext(Dispatchers.IO) {
            try {
                when (mediaType) {
                    MediaType.MOVIE -> {
                        val response = apiService.get().getMovieRatingsCombined(tmdbId)
                        if (response.isSuccessful && response.body() != null) {
                            Result.success(response.body()!!)
                        } else {
                            Result.failure(
                                Exception("Failed to get ratings: ${response.message()}"),
                            )
                        }
                    }
                    MediaType.TV -> {
                        val response = apiService.get().getTvRatings(tmdbId)
                        if (response.isSuccessful && response.body() != null) {
                            Result.success(RatingsCombined(rt = response.body()!!, imdb = null))
                        } else {
                            Result.failure(
                                Exception("Failed to get ratings: ${response.message()}"),
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to fetch ratings for $mediaType $tmdbId")
                Result.failure(e)
            }
        }
    }

    override suspend fun findMediaByName(
        name: String,
        mediaType: MediaType?,
    ): Result<List<SearchResultItem>> {
        return searchMedia(name, 1).map { searchResult ->
            if (mediaType != null) searchResult.results.filter { it.getMediaType() == mediaType }
            else searchResult.results
        }
    }

    override suspend fun getTrending(
        page: Int,
        limit: Int?,
        mediaType: String?,
        timeWindow: String?,
    ): Result<JellyseerrSearchResult> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getTrending(page, mediaType, timeWindow)
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    Result.success(
                        if (limit != null) body.copy(results = body.results.take(limit)) else body,
                    )
                } else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getDiscoverSliders(): Result<List<DiscoverSlider>> {
        return withContext(Dispatchers.IO) {
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response = apiService.get().getDiscoverSliders()
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(
                        Exception("Failed to get discover sliders: ${response.message()}"),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get Jellyseerr discover sliders")
                Result.failure(e)
            }
        }
    }

    override suspend fun getDiscoverMovies(
        page: Int,
        sortBy: String,
        studio: Int?,
        limit: Int?,
        keywords: String?,
        watchRegion: String?,
        watchProviders: String?,
        filterOptions: DiscoverFilterOptions,
    ): Result<JellyseerrSearchResult> {
        return withContext(Dispatchers.IO) {
            try {
                val response =
                    apiService
                        .get()
                        .getDiscoverMovies(
                            page = page,
                            sortBy = sortBy,
                            studio = studio ?: filterOptions.studioId,
                            genre =
                                filterOptions.genreIds
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString(","),
                            keywords =
                                keywords
                                    ?: filterOptions.keywordIds
                                        .takeIf { it.isNotEmpty() }
                                        ?.joinToString(","),
                            excludeKeywords =
                                filterOptions.excludeKeywordIds
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString(","),
                            watchRegion = watchRegion ?: filterOptions.watchRegion,
                            watchProviders =
                                watchProviders
                                    ?: filterOptions.watchProviderIds
                                        .takeIf { it.isNotEmpty() }
                                        ?.joinToString("|"),
                            primaryReleaseDateGte = filterOptions.releaseDateGte,
                            primaryReleaseDateLte = filterOptions.releaseDateLte,
                            withRuntimeGte = filterOptions.runtimeGte,
                            withRuntimeLte = filterOptions.runtimeLte,
                            voteAverageGte = filterOptions.voteAverageGte,
                            voteAverageLte = filterOptions.voteAverageLte,
                            voteCountGte = filterOptions.voteCountGte,
                            voteCountLte = filterOptions.voteCountLte,
                            certificationCountry =
                                if (filterOptions.certification.isNotEmpty()) "US" else null,
                            certification =
                                filterOptions.certification
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString("|"),
                            language =
                                filterOptions.originalLanguages
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString("|"),
                        )
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    Result.success(
                        if (limit != null) body.copy(results = body.results.take(limit)) else body,
                    )
                } else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getDiscoverTv(
        page: Int,
        sortBy: String,
        network: Int?,
        limit: Int?,
        keywords: String?,
        watchRegion: String?,
        watchProviders: String?,
        filterOptions: DiscoverFilterOptions,
    ): Result<JellyseerrSearchResult> {
        return withContext(Dispatchers.IO) {
            try {
                val response =
                    apiService
                        .get()
                        .getDiscoverTv(
                            page = page,
                            sortBy = sortBy,
                            network = network,
                            genre =
                                filterOptions.genreIds
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString(","),
                            keywords =
                                keywords
                                    ?: filterOptions.keywordIds
                                        .takeIf { it.isNotEmpty() }
                                        ?.joinToString(","),
                            excludeKeywords =
                                filterOptions.excludeKeywordIds
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString(","),
                            watchRegion = watchRegion ?: filterOptions.watchRegion,
                            watchProviders =
                                watchProviders
                                    ?: filterOptions.watchProviderIds
                                        .takeIf { it.isNotEmpty() }
                                        ?.joinToString("|"),
                            firstAirDateGte = filterOptions.releaseDateGte,
                            firstAirDateLte = filterOptions.releaseDateLte,
                            withRuntimeGte = filterOptions.runtimeGte,
                            withRuntimeLte = filterOptions.runtimeLte,
                            voteAverageGte = filterOptions.voteAverageGte,
                            voteAverageLte = filterOptions.voteAverageLte,
                            voteCountGte = filterOptions.voteCountGte,
                            voteCountLte = filterOptions.voteCountLte,
                            status =
                                filterOptions.tvStatus
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString("|"),
                            certificationCountry =
                                if (filterOptions.certification.isNotEmpty()) "US" else null,
                            certification =
                                filterOptions.certification
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString("|"),
                            language =
                                filterOptions.originalLanguages
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString("|"),
                        )
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    Result.success(
                        if (limit != null) body.copy(results = body.results.take(limit)) else body,
                    )
                } else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getUpcomingMovies(page: Int, limit: Int?): Result<JellyseerrSearchResult> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getUpcomingMovies(page)
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    Result.success(
                        if (limit != null) body.copy(results = body.results.take(limit)) else body,
                    )
                } else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getUpcomingTv(page: Int, limit: Int?): Result<JellyseerrSearchResult> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getUpcomingTv(page)
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    Result.success(
                        if (limit != null) body.copy(results = body.results.take(limit)) else body,
                    )
                } else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getMoviesByStudio(
        studioId: Int,
        page: Int,
    ): Result<JellyseerrSearchResult> = getDiscoverMovies(page, studio = studioId)

    override suspend fun getTvByNetwork(networkId: Int, page: Int): Result<JellyseerrSearchResult> =
        getDiscoverTv(page, network = networkId)

    override suspend fun getMovieGenreSlider(): Result<List<GenreSliderItem>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getMovieGenreSlider()
                if (response.isSuccessful && response.body() != null)
                    Result.success(response.body()!!)
                else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getTvGenreSlider(): Result<List<GenreSliderItem>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getTvGenreSlider()
                if (response.isSuccessful && response.body() != null)
                    Result.success(response.body()!!)
                else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getMovieGenres(): Result<List<Genre>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getMovieGenres()
                if (response.isSuccessful && response.body() != null)
                    Result.success(response.body()!!)
                else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getTvGenres(): Result<List<Genre>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getTvGenres()
                if (response.isSuccessful && response.body() != null)
                    Result.success(response.body()!!)
                else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getMoviesByGenre(
        genreId: Int,
        page: Int,
        sortBy: String,
        filterOptions: DiscoverFilterOptions,
    ): Result<JellyseerrSearchResult> =
        getDiscoverMovies(
            page = page,
            sortBy = sortBy,
            filterOptions = filterOptions.copy(genreIds = listOf(genreId)),
        )

    override suspend fun getTvByGenre(
        genreId: Int,
        page: Int,
        sortBy: String,
        filterOptions: DiscoverFilterOptions,
    ): Result<JellyseerrSearchResult> =
        getDiscoverTv(
            page = page,
            sortBy = sortBy,
            filterOptions = filterOptions.copy(genreIds = listOf(genreId)),
        )

    override suspend fun getWatchProviderRegions(): Result<List<WatchProviderRegion>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getWatchProviderRegions()
                if (response.isSuccessful && response.body() != null)
                    Result.success(response.body()!!)
                else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getMovieWatchProviders(
        watchRegion: String,
    ): Result<List<WatchProviderDetails>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getMovieWatchProviders(watchRegion)
                if (response.isSuccessful && response.body() != null)
                    Result.success(
                        response.body()!!.sortedBy { it.displayPriority ?: Int.MAX_VALUE },
                    )
                else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getTvWatchProviders(
        watchRegion: String,
    ): Result<List<WatchProviderDetails>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().getTvWatchProviders(watchRegion)
                if (response.isSuccessful && response.body() != null)
                    Result.success(
                        response.body()!!.sortedBy { it.displayPriority ?: Int.MAX_VALUE },
                    )
                else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getKeyword(keywordId: Int): Result<TmdbKeyword> =
        seerrResult("Failed to get keyword") { api -> api.getKeyword(keywordId) }

    override suspend fun searchCompanies(query: String): Result<TmdbCompanySearchResponse> =
        seerrResult("Failed to search studios") { api -> api.searchCompanies(query) }

    @Volatile private var cachedLanguages: List<SeerrLanguage>? = null

    override suspend fun getLanguages(): Result<List<SeerrLanguage>> {
        cachedLanguages?.let {
            return Result.success(it)
        }
        return seerrResult("Failed to get languages") { api -> api.getLanguages() }
            .onSuccess { cachedLanguages = it }
    }

    override suspend fun searchKeywords(
        query: String,
        page: Int,
    ): Result<TmdbKeywordSearchResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.get().searchKeywords(query, page)
                if (response.isSuccessful && response.body() != null)
                    Result.success(response.body()!!)
                else Result.failure(Exception("Failed"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getDiscoverFilterState(
        contextKey: String,
    ): Pair<String, DiscoverFilterOptions>? {
        return withContext(Dispatchers.IO) {
            val (serverId, userId) = activeContext ?: return@withContext null
            try {
                val entity =
                    jellyseerrDao.getDiscoverFilterState(serverId, userId.toString(), contextKey)
                        ?: return@withContext null
                val options = Json.decodeFromString<DiscoverFilterOptions>(entity.filterOptionsJson)
                entity.sortBy to options
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to load discover filter state for $contextKey")
                null
            }
        }
    }

    override suspend fun saveDiscoverFilterState(
        contextKey: String,
        sortBy: String,
        filterOptions: DiscoverFilterOptions,
    ) {
        withContext(Dispatchers.IO) {
            val (serverId, userId) = activeContext ?: return@withContext
            try {
                jellyseerrDao.saveDiscoverFilterState(
                    JellyseerrDiscoverFilterEntity(
                        jellyfinServerId = serverId,
                        jellyfinUserId = userId.toString(),
                        filterContextKey = contextKey,
                        sortBy = sortBy,
                        filterOptionsJson = Json.encodeToString(filterOptions),
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to save discover filter state for $contextKey")
            }
        }
    }

    override suspend fun getServiceSettings(mediaType: MediaType): Result<List<ServiceSettings>> {
        return withContext(Dispatchers.IO) {
            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response =
                    when (mediaType) {
                        MediaType.MOVIE -> apiService.get().getRadarrSettings()
                        MediaType.TV -> apiService.get().getSonarrSettings()
                    }
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(
                        Exception("Failed to get service settings: ${response.message()}"),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get service settings")
                Result.failure(e)
            }
        }
    }

    override suspend fun getServiceDetails(
        mediaType: MediaType,
        serviceId: Int,
    ): Result<ServiceDetailsResponse> {
        return seerrResult("Failed to get service details") { api ->
            when (mediaType) {
                MediaType.MOVIE -> api.getRadarrDetails(serviceId)
                MediaType.TV -> api.getSonarrDetails(serviceId)
            }
        }
    }

    private suspend fun cacheRequest(request: JellyseerrRequest) {
        val (serverId, userId) = activeContext ?: return
        try {
            val entity = request.toEntity(serverId, userId.toString())
            jellyseerrDao.insertRequest(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to cache request")
        }
    }

    private fun JellyseerrRequest.toEntity(
        serverId: String,
        userId: String,
    ): JellyseerrRequestEntity {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        val seasonsJsonString =
            if (seasons != null) {
                Json.encodeToString(seasons)
            } else null
        return JellyseerrRequestEntity(
            id = id,
            jellyfinServerId = serverId,
            jellyfinUserId = userId,
            status = status,
            mediaType = media.mediaType,
            tmdbId = media.tmdbId,
            tvdbId = media.tvdbId,
            title = media.title ?: media.name ?: "Unknown",
            posterPath = media.posterPath,
            requestedAt =
                try {
                    dateFormat.parse(createdAt)?.time ?: System.currentTimeMillis()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    System.currentTimeMillis()
                },
            updatedAt =
                try {
                    dateFormat.parse(updatedAt)?.time ?: System.currentTimeMillis()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    System.currentTimeMillis()
                },
            mediaAddedAt =
                media.mediaAddedAt?.let {
                    try {
                        dateFormat.parse(it)?.time
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                },
            jellyfinMediaId = media.jellyfinMediaId,
            jellyfinMediaId4k = media.jellyfinMediaId4k,
            requestedByName = requestedBy.displayName,
            requestedByAvatar = requestedBy.avatar,
            mediaTitle = media.title,
            mediaName = media.name,
            mediaBackdropPath = media.backdropPath,
            mediaReleaseDate = media.releaseDate,
            mediaFirstAirDate = media.firstAirDate,
            mediaStatus = media.status,
            mediaStatus4k = media.status4k,
            is4k = is4k,
            serverId = this.serverId,
            profileId = profileId,
            rootFolder = rootFolder,
            seasonsJson = seasonsJsonString,
        )
    }

    private fun JellyseerrRequestEntity.toJellyseerrRequest(): JellyseerrRequest {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        val seasonsList =
            if (seasonsJson != null) {
                try {
                    Json.decodeFromString<
                        List<com.makd.afinity.data.models.jellyseerr.SeasonRequest>,
                    >(
                        seasonsJson,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            } else null
        return JellyseerrRequest(
            id = id,
            status = status,
            media =
                MediaInfo(
                    id = 0,
                    mediaType = mediaType,
                    tmdbId = tmdbId,
                    tvdbId = tvdbId,
                    status = mediaStatus,
                    status4k = mediaStatus4k,
                    mediaAddedAt = mediaAddedAt?.let { dateFormat.format(Date(it)) },
                    jellyfinMediaId = jellyfinMediaId,
                    jellyfinMediaId4k = jellyfinMediaId4k,
                    title = mediaTitle,
                    name = mediaName,
                    posterPath = posterPath,
                    backdropPath = mediaBackdropPath,
                    releaseDate = mediaReleaseDate,
                    firstAirDate = mediaFirstAirDate,
                ),
            requestedBy = RequestUser(0, requestedByName, requestedByAvatar),
            modifiedBy = null,
            createdAt = dateFormat.format(Date(requestedAt)),
            updatedAt = dateFormat.format(Date(updatedAt)),
            seasons = seasonsList,
            is4k = is4k,
            serverId = serverId,
            profileId = profileId,
            rootFolder = rootFolder,
        )
    }
}
