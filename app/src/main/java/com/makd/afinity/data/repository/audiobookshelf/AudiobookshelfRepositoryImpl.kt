@file:OptIn(ExperimentalCoroutinesApi::class)

package com.makd.afinity.data.repository.audiobookshelf

import android.os.Build
import com.makd.afinity.BuildConfig
import com.makd.afinity.data.database.AfinityDatabase
import com.makd.afinity.data.database.dao.AudibleRatingDao
import com.makd.afinity.data.database.entities.AudibleRatingEntity
import com.makd.afinity.data.database.entities.AudiobookshelfAddressEntity
import com.makd.afinity.data.database.entities.AudiobookshelfBookmarkEntity
import com.makd.afinity.data.database.entities.AudiobookshelfConfigEntity
import com.makd.afinity.data.database.entities.AudiobookshelfItemEntity
import com.makd.afinity.data.database.entities.AudiobookshelfLibraryEntity
import com.makd.afinity.data.database.entities.AudiobookshelfProgressEntity
import com.makd.afinity.data.image.ImageRef
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_PLAYER
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadStatus
import com.makd.afinity.data.models.audiobookshelf.AbsEreader
import com.makd.afinity.data.models.audiobookshelf.AbsPasswordSignInOffException
import com.makd.afinity.data.models.audiobookshelf.AbsYearStats
import com.makd.afinity.data.models.audiobookshelf.AudibleRating
import com.makd.afinity.data.models.audiobookshelf.AudioTrack
import com.makd.afinity.data.models.audiobookshelf.AudiobookshelfSeries
import com.makd.afinity.data.models.audiobookshelf.AudiobookshelfUser
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.models.audiobookshelf.BatchLocalSessionRequest
import com.makd.afinity.data.models.audiobookshelf.BookChapter
import com.makd.afinity.data.models.audiobookshelf.Bookmark
import com.makd.afinity.data.models.audiobookshelf.BookmarkRequest
import com.makd.afinity.data.models.audiobookshelf.ContinueListeningVisibilityRequest
import com.makd.afinity.data.models.audiobookshelf.DeviceInfo
import com.makd.afinity.data.models.audiobookshelf.EpisodeProgressUpdate
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.LibraryItemsResponse
import com.makd.afinity.data.models.audiobookshelf.LibraryStats
import com.makd.afinity.data.models.audiobookshelf.ListeningSessionsResponse
import com.makd.afinity.data.models.audiobookshelf.ListeningStats
import com.makd.afinity.data.models.audiobookshelf.LocalSessionData
import com.makd.afinity.data.models.audiobookshelf.LoginRequest
import com.makd.afinity.data.models.audiobookshelf.Media
import com.makd.afinity.data.models.audiobookshelf.MediaMetadata
import com.makd.afinity.data.models.audiobookshelf.MediaProgress
import com.makd.afinity.data.models.audiobookshelf.MediaProgressSyncData
import com.makd.afinity.data.models.audiobookshelf.PersonalizedView
import com.makd.afinity.data.models.audiobookshelf.PlaybackSession
import com.makd.afinity.data.models.audiobookshelf.PlaybackSessionRequest
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import com.makd.afinity.data.models.audiobookshelf.ProgressUpdateRequest
import com.makd.afinity.data.models.audiobookshelf.SearchResponse
import com.makd.afinity.data.models.audiobookshelf.UserPermissions
import com.makd.afinity.data.models.audiobookshelf.mediaProgressKey
import com.makd.afinity.data.models.server.AddressCheck
import com.makd.afinity.data.network.AudiobookshelfApiService
import com.makd.afinity.data.network.AudnexusApiService
import com.makd.afinity.data.repository.AbsItemFilter
import com.makd.afinity.data.repository.AbsSessionNotFoundException
import com.makd.afinity.data.repository.AudiobookshelfAccount
import com.makd.afinity.data.repository.AudiobookshelfConfig
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.FilteredItemsResult
import com.makd.afinity.data.repository.ItemWithProgress
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.SeriesItemsResult
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.util.NetworkConnectivityMonitor
import com.makd.afinity.util.preferPublicAddress
import com.makd.afinity.util.retryHomeAddress
import dagger.Lazy
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import timber.log.Timber

private const val SAME_AUDIO_SECONDS = 1.0

@Singleton
class AudiobookshelfRepositoryImpl
@Inject
constructor(
    private val apiService: Lazy<AudiobookshelfApiService>,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val database: AfinityDatabase,
    private val networkConnectivityMonitor: NetworkConnectivityMonitor,
    private val addressResolver: AudiobookshelfAddressResolver,
    private val absSyncScheduler: AbsProgressSyncScheduler,
    private val audnexusApiService: AudnexusApiService,
    private val audibleRatingDao: AudibleRatingDao,
    private val preferencesRepository: PreferencesRepository,
    @ApplicationScope private val repositoryScope: CoroutineScope,
    baseOkHttpClient: OkHttpClient,
) : AudiobookshelfRepository {

    private val identityClient =
        baseOkHttpClient
            .newBuilder()
            .cache(null)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()

    private suspend fun canReachServer(): Boolean =
        !preferencesRepository.getOfflineMode() && networkConnectivityMonitor.isCurrentlyConnected()

    private val audiobookshelfDao = database.audiobookshelfDao()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private suspend fun <T> absResult(
        errorMessage: String,
        call: suspend (AudiobookshelfApiService) -> retrofit2.Response<T>,
    ): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response = call(apiService.get())
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Result.success(body)
                } else {
                    Result.failure(Exception("$errorMessage: ${response.message()}"))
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

    private val _isAuthenticated = MutableStateFlow(false)
    override val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _isReachable = MutableStateFlow(true)
    override val isReachable: StateFlow<Boolean> = _isReachable.asStateFlow()

    private val _reconnected = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val reconnected: SharedFlow<Unit> = _reconnected.asSharedFlow()

    override suspend fun retryConnection() {
        val (serverId, userId) = activeContext ?: return
        _isAuthenticated.value = false
        setActiveJellyfinSession(serverId, userId)
    }

    override suspend fun recheckConnection() {
        sessionSwitchMutex.withLock { if (!_isReachable.value) refreshAddressLocked() }
    }

    private suspend fun followNetworkChange() {
        val context = activeContext ?: return
        if (sessionSwitchMutex.withLock { refreshAddressLocked() } != false) return

        delay(UNREACHABLE_CONFIRM_DELAY_MS.milliseconds)
        sessionSwitchMutex.withLock {
            if (activeContext == context && refreshAddressLocked() == false) {
                Timber.w("Audiobookshelf: No address answers after the network change")
                _isReachable.value = false
            }
        }
    }

    private suspend fun returnToHomeAddress(): Boolean {
        val (serverId, userId) = activeContext ?: return false
        val current = securePreferencesRepository.getCachedAudiobookshelfServerUrl() ?: return false
        val owner = userId.toString()
        val config = audiobookshelfDao.getConfig(serverId, owner) ?: return false
        if (!addressResolver.hasHomeAddress(serverId, owner, config.serverUrl, current)) {
            return false
        }
        return withContext(NonCancellable) {
            sessionSwitchMutex.withLock { refreshAddressLocked(homeOnly = true) } == true
        }
    }

    private suspend fun refreshAddressLocked(homeOnly: Boolean = false): Boolean? {
        if (!_isAuthenticated.value || !canReachServer()) return null
        val context = activeContext ?: return null
        val (serverId, userId) = context
        val config = audiobookshelfDao.getConfig(serverId, userId.toString()) ?: return null
        val result = addressResolver.resolveAddress(serverId, userId.toString(), config.serverUrl)
        if (activeContext != context) return null
        if (result !is AudiobookshelfAddressResult.Success) return false
        if (homeOnly && !addressResolver.isHomeAddress(result.address)) return null

        if (result.address != securePreferencesRepository.getCachedAudiobookshelfServerUrl()) {
            Timber.d("Audiobookshelf: Switching to ${result.address}")
            securePreferencesRepository.updateCachedAudiobookshelfServerUrl(result.address)
            _currentConfig.value = _currentConfig.value?.copy(serverUrl = result.address)
        }
        if (!_isReachable.value) {
            Timber.d("Audiobookshelf: Reachable again at ${result.address}")
            _isReachable.value = true
            _reconnected.tryEmit(Unit)
        }
        return true
    }

    private val _personalizedCache =
        MutableStateFlow<Map<String, List<PersonalizedView>>>(emptyMap())
    override val personalizedCache: StateFlow<Map<String, List<PersonalizedView>>> =
        _personalizedCache.asStateFlow()

    private val _currentSessionId = MutableStateFlow<String?>(null)
    override val currentSessionId: StateFlow<String?> = _currentSessionId.asStateFlow()

    private val _currentConfig = MutableStateFlow<AudiobookshelfConfig?>(null)
    override val currentConfig: StateFlow<AudiobookshelfConfig?> = _currentConfig.asStateFlow()

    private val _currentAccount = MutableStateFlow<AudiobookshelfAccount?>(null)
    override val currentAccount: StateFlow<AudiobookshelfAccount?> = _currentAccount.asStateFlow()

    @Volatile private var cachedBookmarksSignature: Int? = null
    @Volatile private var lastUnresolvedInProgressIds: Set<String> = emptySet()
    @Volatile private var openServerSessionId: String? = null
    private val ownClosedSessionIds: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val _activeContextFlow = MutableStateFlow<Pair<String, UUID>?>(null)
    private var activeContext: Pair<String, UUID>?
        get() = _activeContextFlow.value
        set(value) {
            _activeContextFlow.value = value
        }

    init {
        securePreferencesRepository.onAbsAuthInvalidated = {
            _isAuthenticated.value = false
            Timber.d("Audiobookshelf auth invalidated by token refresh failure")
        }

        repositoryScope.launch {
            preferencesRepository
                .getOfflineModeFlow()
                .distinctUntilChanged()
                .drop(1)
                .filter { offline -> !offline }
                .collect {
                    val (serverId, userId) = activeContext ?: return@collect
                    if (!_isAuthenticated.value) return@collect
                    absSyncScheduler.scheduleSync(serverId, userId)
                }
        }

        repositoryScope.launch {
            networkConnectivityMonitor.settledNetworkChanges.collectLatest {
                try {
                    followNetworkChange()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Audiobookshelf: Failed to re-resolve address on network change")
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
                    if (connected) retryHomeAddress("Audiobookshelf") { returnToHomeAddress() }
                }
        }
    }

    override val currentActiveContext: Pair<String, UUID>?
        get() = activeContext

    private var pendingServerUrl: String? = null

    @Volatile private var sortingIgnorePrefix: Pair<Pair<String, UUID>, Boolean>? = null
    private val sortingRulesChangedAt = MutableStateFlow(0L)

    companion object {
        private const val CACHE_VALIDITY_MS = 5 * 60 * 1000L
        private const val LIBRARY_ITEMS_TTL_MS = 15 * 60 * 1000L
        private val AUDIBLE_PROVIDER_REGIONS =
            setOf("ca", "uk", "au", "fr", "de", "jp", "it", "in", "es")
        private const val ENRICHMENT_TTL_MS = 15 * 60 * 1000L
        private const val ENRICHMENT_CACHE_MAX_ENTRIES = 64
        private const val LOGOUT_SERVER_TIMEOUT_MS = 5_000L
        private const val HTTP_NOT_FOUND = 404
        private const val UNREACHABLE_CONFIRM_DELAY_MS = 4_000L
    }

    private data class EnrichmentEntry(val fetchedAt: Long, val value: Any)

    private val enrichmentCache = ConcurrentHashMap<String, EnrichmentEntry>()

    override suspend fun verifyServer(url: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                var cleanUrl = url.trim().removeSuffix("/")
                if (cleanUrl.endsWith("/api", ignoreCase = true)) {
                    cleanUrl = cleanUrl.dropLast(4).removeSuffix("/")
                }
                if (!cleanUrl.endsWith("/ping", ignoreCase = true)) {
                    cleanUrl = "$cleanUrl/ping"
                }

                val request = okhttp3.Request.Builder().url(cleanUrl).get().build()

                identityClient.newCall(request).execute().use { it.isSuccessful }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.d("Audiobookshelf server verification failed for $url: ${e.message}")
                false
            }
        }
    }

    override suspend fun verifyAddressIdentity(url: String): AddressCheck {
        return withContext(Dispatchers.IO) {
            try {
                val token =
                    securePreferencesRepository.getCachedAudiobookshelfToken()
                        ?: return@withContext AddressCheck.INDETERMINATE
                val currentUserId =
                    apiService.get().getMe().body()?.id
                        ?: return@withContext AddressCheck.INDETERMINATE

                var base = url.trim().removeSuffix("/")
                if (base.endsWith("/api", ignoreCase = true)) {
                    base = base.dropLast(4).removeSuffix("/")
                }

                val request =
                    okhttp3.Request.Builder()
                        .url("$base/api/me")
                        .header("Authorization", "Bearer $token")
                        .get()
                        .build()

                identityClient.newCall(request).execute().use { response ->
                    if (response.code == 401 || response.code == 403) {
                        return@use AddressCheck.DIFFERENT_SERVER
                    }
                    if (!response.isSuccessful) return@use AddressCheck.INDETERMINATE
                    val body = response.body.string()
                    val id =
                        Json.parseToJsonElement(body).jsonObject["id"]?.jsonPrimitive?.contentOrNull
                    when (id) {
                        null -> AddressCheck.INDETERMINATE
                        currentUserId -> AddressCheck.SAME_SERVER
                        else -> AddressCheck.DIFFERENT_SERVER
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.d("Audiobookshelf identity check failed for $url: ${e.message}")
                AddressCheck.INDETERMINATE
            }
        }
    }

    private val sessionSwitchMutex = Mutex()

    override suspend fun setActiveJellyfinSession(serverId: String, userId: UUID) {
        sessionSwitchMutex.withLock { switchSessionLocked(serverId, userId) }
        if (
            _isAuthenticated.value &&
                _isReachable.value &&
                _currentAccount.value?.permissions == null
        ) {
            refreshCurrentAccount()
        }
    }

    private suspend fun switchSessionLocked(serverId: String, userId: UUID) {
        val requested = serverId to userId
        val currentContext = activeContext
        if (
            currentContext != null &&
                currentContext.first == serverId &&
                currentContext.second == userId &&
                _isAuthenticated.value
        ) {
            Timber.d("Already in Audiobookshelf context for Server: $serverId, User: $userId")
            return
        }

        Timber.d("Switching Audiobookshelf context to Server: $serverId, User: $userId")
        _isAuthenticated.value = false
        _currentConfig.value = null
        _currentAccount.value = null
        clearPersonalizedCache()
        cachedBookmarksSignature = null
        activeContext = serverId to userId
        _currentSessionId.value = "${serverId}_$userId"

        val hasAuth = securePreferencesRepository.switchAudiobookshelfContext(serverId, userId)
        val config = audiobookshelfDao.getConfig(serverId, userId.toString())
        if (activeContext != requested) {
            if (activeContext == null) securePreferencesRepository.clearActiveAudiobookshelfCache()
            Timber.d("Audiobookshelf context changed during switch to $serverId; aborting")
            return
        }

        if (hasAuth && config?.isLoggedIn == true) {
            var activeUrl = config.serverUrl
            if (canReachServer()) {
                try {
                    val result =
                        addressResolver.resolveAddress(
                            serverId,
                            userId.toString(),
                            config.serverUrl,
                        )
                    _isReachable.value = result is AudiobookshelfAddressResult.Success
                    if (
                        result is AudiobookshelfAddressResult.Success &&
                            result.address != config.serverUrl
                    ) {
                        Timber.d(
                            "Audiobookshelf: Resolved to ${result.address} (config: ${config.serverUrl})",
                        )
                        securePreferencesRepository.updateCachedAudiobookshelfServerUrl(
                            result.address,
                        )
                        activeUrl = result.address
                    } else if (result is AudiobookshelfAddressResult.NoRoute) {
                        Timber.w(
                            "Audiobookshelf: No route from this network to ${result.attemptedAddresses}",
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Audiobookshelf: Address resolution failed, using config URL")
                }
            }

            if (activeContext != requested) {
                if (activeContext == null) {
                    securePreferencesRepository.clearActiveAudiobookshelfCache()
                }
                Timber.d("Audiobookshelf context changed during switch to $serverId; aborting")
                return
            }
            _currentAccount.value =
                AudiobookshelfAccount(absUserId = config.absUserId, userType = config.userType)
            _currentConfig.value =
                AudiobookshelfConfig(
                    serverUrl = activeUrl,
                    absUserId = config.absUserId,
                    username = config.username,
                    imageBase = ImageRef.audiobookshelfBase(serverId, userId.toString()),
                )
            _isAuthenticated.value = true
            absSyncScheduler.scheduleSync(serverId, userId)
            Timber.d(
                "Audiobookshelf authenticated via context switch — pending progress sync scheduled",
            )
        }

        Timber.d("Audiobookshelf Context Switched. Authenticated: ${_isAuthenticated.value}")
    }

    override fun clearPersonalizedCache() {
        _personalizedCache.value = emptyMap()
    }

    override fun clearActiveSession() {
        activeContext = null
        cachedBookmarksSignature = null
        lastUnresolvedInProgressIds = emptySet()
        _currentSessionId.value = null
        securePreferencesRepository.clearActiveAudiobookshelfCache()
        _isAuthenticated.value = false
        _currentConfig.value = null
        _currentAccount.value = null
        clearPersonalizedCache()
        pendingServerUrl = null
        Timber.d("Audiobookshelf active session cleared")
    }

    override suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
    ): Result<AudiobookshelfUser> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext
                    ?: return@withContext Result.failure(Exception("No active Jellyfin session"))

            try {
                if (!networkConnectivityMonitor.isCurrentlyConnected()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                pendingServerUrl = serverUrl
                securePreferencesRepository.saveAudiobookshelfAuthForUser(
                    jellyfinServerId = currentServerId,
                    jellyfinUserId = currentUserId,
                    serverUrl = serverUrl,
                    accessToken = "",
                    absUserId = "",
                    username = username,
                )

                val loginRequest = LoginRequest(username, password)
                val response = apiService.get().login(loginRequest)

                if (response.isSuccessful && response.body() != null) {
                    val loginResponse = response.body()!!
                    val user = loginResponse.user
                    val token =
                        user.accessToken
                            ?: user.token
                            ?: return@withContext Result.failure(Exception("No token received"))
                    val refreshToken = user.refreshToken

                    securePreferencesRepository.saveAudiobookshelfAuthForUser(
                        jellyfinServerId = currentServerId,
                        jellyfinUserId = currentUserId,
                        serverUrl = serverUrl,
                        accessToken = token,
                        absUserId = user.id,
                        username = user.username,
                        refreshToken = refreshToken,
                    )
                    val existingConfig =
                        audiobookshelfDao.getConfig(currentServerId, currentUserId.toString())
                    if (
                        existingConfig != null &&
                            existingConfig.serverUrl != serverUrl &&
                            existingConfig.serverUrl.isNotBlank()
                    ) {
                        val oldExists =
                            audiobookshelfDao.getAddressByUrl(
                                currentServerId,
                                currentUserId.toString(),
                                existingConfig.serverUrl,
                            )
                        if (oldExists == null) {
                            audiobookshelfDao.insertAddress(
                                AudiobookshelfAddressEntity(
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
                            audiobookshelfDao.getAddressByUrl(
                                currentServerId,
                                currentUserId.toString(),
                                serverUrl,
                            )
                        if (newExists == null) {
                            audiobookshelfDao.insertAddress(
                                AudiobookshelfAddressEntity(
                                    id = UUID.randomUUID(),
                                    jellyfinServerId = currentServerId,
                                    jellyfinUserId = currentUserId.toString(),
                                    address = serverUrl,
                                ),
                            )
                        }
                    }

                    audiobookshelfDao.insertConfig(
                        AudiobookshelfConfigEntity(
                            jellyfinServerId = currentServerId,
                            jellyfinUserId = currentUserId.toString(),
                            serverUrl = serverUrl,
                            absUserId = user.id,
                            username = user.username,
                            isLoggedIn = true,
                            lastSync = System.currentTimeMillis(),
                            userType = user.type,
                        ),
                    )
                    _currentAccount.value =
                        AudiobookshelfAccount(
                            absUserId = user.id,
                            userType = user.type,
                            serverVersion = loginResponse.serverSettings?.version,
                            permissions = user.permissions,
                            ereaders = loginResponse.ereaders,
                        )

                    _isAuthenticated.value = true
                    absSyncScheduler.scheduleSync(currentServerId, currentUserId)
                    Timber.d(
                        "Audiobookshelf authenticated via login — pending progress sync scheduled",
                    )
                    _currentConfig.value =
                        AudiobookshelfConfig(
                            serverUrl = serverUrl,
                            absUserId = user.id,
                            username = user.username,
                            imageBase =
                                ImageRef.audiobookshelfBase(
                                    currentServerId,
                                    currentUserId.toString(),
                                ),
                        )

                    user.mediaProgress?.let { progressList ->
                        progressList.forEach { progress -> cacheProgress(progress) }
                    }

                    Timber.d("Audiobookshelf login successful for user: ${user.username}")
                    Result.success(user)
                } else {
                    val errorMsg = "Login failed: ${response.code()} - ${response.message()}"
                    Timber.e(errorMsg)
                    val isPasswordOff = isPasswordSignInOff()
                    pendingServerUrl = null
                    Result.failure(
                        if (isPasswordOff) AbsPasswordSignInOffException() else Exception(errorMsg),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Audiobookshelf login failed")
                pendingServerUrl = null
                Result.failure(e)
            }
        }
    }

    private suspend fun isPasswordSignInOff(): Boolean =
        try {
            apiService.get().getServerStatus().body()?.allowsPassword == false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to read the Audiobookshelf sign-in methods")
            false
        }

    override suspend fun logout(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))

            try {
                if (canReachServer()) {
                    withTimeoutOrNull(LOGOUT_SERVER_TIMEOUT_MS) {
                        flushBeforeLogout(currentServerId, currentUserId)
                    }
                }

                securePreferencesRepository.clearAudiobookshelfAuthForUser(
                    currentServerId,
                    currentUserId,
                )

                audiobookshelfDao.deleteConfig(currentServerId, currentUserId.toString())
                audiobookshelfDao.deleteAllLibraries(currentServerId, currentUserId.toString())
                audiobookshelfDao.deleteAllItems(currentServerId, currentUserId.toString())
                audiobookshelfDao.deleteSyncedProgress(currentServerId, currentUserId.toString())

                _isAuthenticated.value = false
                _currentConfig.value = null
                _currentAccount.value = null
                pendingServerUrl = null

                Timber.d("Audiobookshelf logout successful")
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Audiobookshelf logout failed")
                Result.failure(e)
            }
        }
    }

    private suspend fun flushBeforeLogout(serverId: String, userId: UUID) {
        syncPendingProgress(serverId, userId).onFailure {
            Timber.w(it, "Pending progress not flushed before logout")
        }
        syncPendingBookmarks()
        try {
            val response =
                apiService
                    .get()
                    .logout(securePreferencesRepository.getCachedAudiobookshelfRefreshToken())
            if (!response.isSuccessful) {
                Timber.w("Audiobookshelf server logout returned ${response.code()}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Audiobookshelf server logout failed")
        }
    }

    override suspend fun validateToken(): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val response = apiService.get().authorize()
                if (response.isSuccessful && response.body() != null) {
                    Result.success(true)
                } else {
                    _isAuthenticated.value = false
                    Result.success(false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Token validation failed")
                Result.failure(e)
            }
        }
    }

    override fun observeSortingIgnorePrefix(): Flow<Boolean> = sortingRulesChangedAt.map {
        getSortingIgnorePrefix()
    }

    override fun onSortingRulesChanged() {
        sortingIgnorePrefix = null
        sortingRulesChangedAt.value = System.currentTimeMillis()
    }

    override suspend fun reloadAfterRestore() {
        val (serverId, userId) = activeContext ?: return
        refreshCurrentAccount()
        onSortingRulesChanged()
        enrichmentCache.clear()
        clearPersonalizedCache()
        withContext(Dispatchers.IO) {
            try {
                val restored = fetchProgressList()
                if (restored != null && activeContext == serverId to userId) {
                    restored.forEach { cacheProgress(it) }
                    audiobookshelfDao.deleteSyncedProgressExcept(
                        serverId = serverId,
                        userId = userId.toString(),
                        keptIds = restored.map { "${it.libraryItemId}_${it.episodeId ?: ""}" },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to reload Audiobookshelf progress after a restore")
            }
        }
        cachedBookmarksSignature = null
        refreshBookmarks()
        refreshLibraries()
    }

    private suspend fun getSortingIgnorePrefix(): Boolean {
        val context = activeContext ?: return false
        sortingIgnorePrefix?.let { (cachedFor, value) -> if (cachedFor == context) return value }
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) return@withContext false
                val response = apiService.get().authorize()
                val value =
                    response.body()?.serverSettings?.sortingIgnorePrefix ?: return@withContext false
                sortingIgnorePrefix = context to value
                value
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to read Audiobookshelf sorting settings")
                false
            }
        }
    }

    override suspend fun getServerUrl(): String? {
        return pendingServerUrl ?: _currentConfig.value?.serverUrl
    }

    override suspend fun hasValidConfiguration(): Boolean {
        return _isAuthenticated.value && _currentConfig.value != null
    }

    override suspend fun getAllKnownAddresses(): List<String> =
        withContext(Dispatchers.IO) { audiobookshelfDao.getAllAddressStrings() }

    override suspend fun getShareAddress(): String? {
        val (serverId, userId) = activeContext ?: return null
        val current = _currentConfig.value?.serverUrl ?: return null
        val saved =
            withContext(Dispatchers.IO) {
                audiobookshelfDao.getAddresses(serverId, userId.toString()).map { it.address }
            }
        return preferPublicAddress(listOf(current) + saved)?.trimEnd('/')
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getLibrariesFlow(): Flow<List<Library>> {
        return _activeContextFlow.flatMapLatest { context ->
            if (context == null) return@flatMapLatest flowOf(emptyList())
            val (serverId, userId) = context
            audiobookshelfDao.getLibrariesFlow(serverId, userId.toString()).map { entities ->
                entities.map { it.toLibrary() }
            }
        }
    }

    override suspend fun refreshLibraries(): Result<List<Library>> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))

            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val response = apiService.get().getLibraries()

                if (response.isSuccessful && response.body() != null) {
                    val libraries = response.body()!!.libraries

                    val entities = libraries.mapIndexed { index, library ->
                        AudiobookshelfLibraryEntity(
                            id = library.id,
                            jellyfinServerId = currentServerId,
                            jellyfinUserId = currentUserId.toString(),
                            name = library.name,
                            mediaType = library.mediaType,
                            icon = library.icon,
                            displayOrder = library.displayOrder ?: index,
                            totalItems = library.stats?.totalItems ?: 0,
                            totalDuration = library.stats?.totalDuration,
                            lastUpdated = library.lastUpdate ?: System.currentTimeMillis(),
                            cachedAt = System.currentTimeMillis(),
                        )
                    }

                    audiobookshelfDao.deleteAllLibraries(currentServerId, currentUserId.toString())
                    audiobookshelfDao.insertLibraries(entities)

                    Result.success(libraries)
                } else {
                    Result.failure(Exception("Failed to fetch libraries: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh libraries")
                Result.failure(e)
            }
        }
    }

    override suspend fun getLibrary(libraryId: String): Result<Library> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val response = apiService.get().getLibrary(libraryId)

                if (response.isSuccessful && response.body()?.library != null) {
                    Result.success(response.body()!!.library!!)
                } else {
                    Result.failure(Exception("Failed to fetch library: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get library")
                Result.failure(e)
            }
        }
    }

    override suspend fun getLibraryStats(libraryId: String): Result<LibraryStats> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val response = apiService.get().getLibraryStats(libraryId)

                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(
                        Exception("Failed to fetch library stats: ${response.message()}"),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get library stats")
                Result.failure(e)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getLibraryItemsFlow(libraryId: String): Flow<List<LibraryItem>> {
        return _activeContextFlow.flatMapLatest { context ->
            if (context == null) return@flatMapLatest flowOf(emptyList())
            val (serverId, userId) = context
            audiobookshelfDao.getItemsFlow(serverId, userId.toString(), libraryId).map { entities ->
                entities.map { it.toLibraryItem() }
            }
        }
    }

    override suspend fun refreshLibraryItems(
        libraryId: String,
        limit: Int,
        page: Int,
        force: Boolean,
    ): Result<List<LibraryItem>> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))

            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                if (!force) {
                    val oldestCachedAt =
                        audiobookshelfDao.getOldestCachedAtForLibrary(
                            currentServerId,
                            currentUserId.toString(),
                            libraryId,
                        )
                    if (
                        oldestCachedAt != null &&
                            oldestCachedAt > sortingRulesChangedAt.value &&
                            System.currentTimeMillis() - oldestCachedAt < LIBRARY_ITEMS_TTL_MS
                    ) {
                        val cachedCount =
                            audiobookshelfDao.countItemsForLibrary(
                                currentServerId,
                                currentUserId.toString(),
                                libraryId,
                            )
                        val serverTotal =
                            apiService
                                .get()
                                .getLibraryItems(id = libraryId, limit = 1, page = 0)
                                .takeIf { it.isSuccessful }
                                ?.body()
                                ?.total
                        if (serverTotal != null && cachedCount == serverTotal) {
                            Timber.d("Library $libraryId cache is fresh, skipping refresh")
                            return@withContext Result.success(emptyList())
                        }
                        Timber.d(
                            "Library $libraryId cache holds $cachedCount of $serverTotal items, refreshing",
                        )
                    }
                }

                val refreshStartedAt = System.currentTimeMillis()
                val allItems = mutableListOf<LibraryItem>()
                var currentPage = 0
                var totalFetched = 0
                var total = Int.MAX_VALUE

                while (totalFetched < total) {
                    val response =
                        apiService
                            .get()
                            .getLibraryItems(
                                id = libraryId,
                                limit = limit,
                                page = currentPage,
                                include = "progress,numEpisodesIncomplete",
                                sort = "media.metadata.title",
                            )

                    if (response.isSuccessful && response.body() != null) {
                        val body = response.body()!!
                        total = body.total
                        val items = body.results

                        val entities = items.map { item ->
                            item.toEntity(currentServerId, currentUserId.toString())
                        }

                        audiobookshelfDao.insertItems(entities)
                        items.forEach { item ->
                            item.userMediaProgress?.let { progress -> cacheProgress(progress) }
                            if (item.media.episodes != null) {
                                cacheEpisodes(item, currentServerId, currentUserId.toString())
                            }
                        }

                        allItems.addAll(items)
                        totalFetched += items.size
                        currentPage++

                        Timber.d(
                            "Fetched items page $currentPage: ${items.size} items, total: $total",
                        )

                        if (items.isEmpty()) break
                    } else {
                        return@withContext Result.failure(
                            Exception("Failed to fetch items: ${response.message()}"),
                        )
                    }
                }

                audiobookshelfDao.deleteStaleItemsByLibrary(
                    currentServerId,
                    currentUserId.toString(),
                    libraryId,
                    refreshStartedAt,
                )

                Timber.d("Fetched all ${allItems.size} items for library $libraryId")
                Result.success(allItems)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh library items")
                Result.failure(e)
            }
        }
    }

    override suspend fun getCachedItemMetadata(itemId: String): Triple<String, String?, String?>? {
        return withContext(Dispatchers.IO) {
            val (serverId, userId) = activeContext ?: return@withContext null
            val entity =
                audiobookshelfDao.getItem(itemId, serverId, userId.toString())
                    ?: return@withContext null
            val localCover = localDownloadedCoverUrl(itemId, serverId, userId.toString())
            Triple(entity.title, entity.authorName, localCover ?: entity.coverUrl)
        }
    }

    override suspend fun getCachedItem(itemId: String): LibraryItem? {
        return withContext(Dispatchers.IO) {
            val (serverId, userId) = activeContext ?: return@withContext null
            try {
                cachedItemOrNull(itemId, serverId, userId.toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to read cached item $itemId")
                null
            }
        }
    }

    override suspend fun getDownloadedEpisodeTracks(itemId: String): Map<String, AudioTrack> {
        return withContext(Dispatchers.IO) {
            val (serverId, userId) = activeContext ?: return@withContext emptyMap()
            database
                .absDownloadDao()
                .getCompletedEpisodesForItem(itemId, serverId, userId.toString())
                .mapNotNull { download ->
                    val episodeId = download.episodeId ?: return@mapNotNull null
                    val track =
                        download.serializedSession
                            ?.let { serialized ->
                                try {
                                    json.decodeFromString<PlaybackSession>(serialized)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Timber.w(e, "Unreadable local session for episode $episodeId")
                                    null
                                }
                            }
                            ?.audioTracks
                            ?.firstOrNull() ?: return@mapNotNull null
                    episodeId to track
                }
                .toMap()
        }
    }

    override suspend fun getDownloadedTracks(
        itemId: String,
        episodeId: String?,
    ): List<AudioTrack> {
        return withContext(Dispatchers.IO) {
            val (serverId, userId) = activeContext ?: return@withContext emptyList()
            val dao = database.absDownloadDao()
            val download =
                (if (episodeId == null) {
                        dao.getDownloadForBook(itemId, serverId, userId.toString())
                    } else {
                        dao.getDownloadForEpisode(itemId, episodeId, serverId, userId.toString())
                    })
                    ?.takeIf { it.status == AbsDownloadStatus.COMPLETED }
                    ?: return@withContext emptyList()
            download.serializedSession
                ?.let { serialized ->
                    try {
                        json.decodeFromString<PlaybackSession>(serialized)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Unreadable local session for item $itemId")
                        null
                    }
                }
                ?.audioTracks
                .orEmpty()
        }
    }

    override suspend fun refreshCurrentAccount(): Result<AudiobookshelfAccount> {
        val context =
            activeContext ?: return Result.failure(Exception("No active Jellyfin session"))
        return absResult("Failed to load Audiobookshelf user") { it.authorize() }
            .map { response ->
                val account =
                    AudiobookshelfAccount(
                        absUserId = response.user.id,
                        userType = response.user.type,
                        serverVersion = response.serverSettings?.version,
                        permissions = response.user.permissions,
                        ereaders = response.ereaders,
                    )
                if (
                    activeContext == context && _currentConfig.value?.absUserId == account.absUserId
                ) {
                    _currentAccount.value = account
                    audiobookshelfDao.updateUserType(
                        serverId = context.first,
                        userId = context.second.toString(),
                        userType = account.userType,
                    )
                }
                account
            }
    }

    override suspend fun applyRemoteAccount(
        absUserId: String,
        username: String?,
        userType: String?,
        permissions: UserPermissions?,
    ) {
        val context = activeContext ?: return
        val config = _currentConfig.value?.takeIf { it.absUserId == absUserId }
        if (
            config != null &&
                username != null &&
                username != config.username &&
                _currentConfig.compareAndSet(config, config.copy(username = username))
        ) {
            audiobookshelfDao.updateUsername(
                serverId = context.first,
                userId = context.second.toString(),
                username = username,
            )
        }
        val current = _currentAccount.value?.takeIf { it.absUserId == absUserId } ?: return
        val updated =
            current.copy(
                userType = userType ?: current.userType,
                permissions = permissions ?: current.permissions,
            )
        if (updated == current || !_currentAccount.compareAndSet(current, updated)) return
        if (updated.userType != current.userType) {
            audiobookshelfDao.updateUserType(
                serverId = context.first,
                userId = context.second.toString(),
                userType = updated.userType,
            )
        }
    }

    override fun applyEreaders(ereaders: List<AbsEreader>) = _currentAccount.update { account ->
        account?.copy(
            ereaders =
                ereaders.filter {
                    it.isUsableBy(
                        userId = account.absUserId,
                        userType = account.userType,
                        isAdmin = account.isAdmin == true,
                    )
                },
        )
    }

    override suspend fun isCurrentUserAdmin(): Boolean {
        val account = _currentAccount.value ?: return false
        return account.isAdmin ?: (refreshCurrentAccount().getOrNull()?.isAdmin == true)
    }

    private suspend fun localDownloadedCoverUrl(
        itemId: String,
        serverId: String,
        userId: String,
    ): String? {
        val download =
            database.absDownloadDao().getDownloadForBook(itemId, serverId, userId)
                ?: database
                    .absDownloadDao()
                    .getFirstCompletedEpisodeForItem(itemId, serverId, userId)
        val dirPath = download?.localDirPath ?: return null
        val coverFile = File(dirPath, "cover.jpg")
        return if (coverFile.exists() && coverFile.length() > 0) {
            "file://${coverFile.absolutePath}"
        } else {
            null
        }
    }

    private suspend fun cachedItemOrNull(
        itemId: String,
        serverId: String,
        userId: String,
    ): LibraryItem? {
        val cached = audiobookshelfDao.getItem(itemId, serverId, userId)
        val cachedEpisodes =
            if (cached?.mediaType == "podcast") {
                audiobookshelfDao.getEpisodesForItem(itemId, serverId, userId).map {
                    it.toPodcastEpisode(json)
                }
            } else {
                emptyList()
            }
        var item =
            cached?.toLibraryItem(episodes = cachedEpisodes.ifEmpty { null })
                ?: downloadedItemOrNull(itemId, serverId, userId)
                ?: return null
        if (item.media.episodes == null && item.mediaType == "podcast") {
            val downloadedEpisodes =
                database.absDownloadDao().getCompletedEpisodesForItem(itemId, serverId, userId)
            if (downloadedEpisodes.isNotEmpty()) {
                val syntheticEpisodes = downloadedEpisodes.map { dl ->
                    PodcastEpisode(
                        id = dl.episodeId!!,
                        title = dl.title,
                        duration = dl.duration,
                        description = dl.episodeDescription,
                        publishedAt = dl.publishedAt,
                        addedAt = dl.createdAt,
                        updatedAt = dl.updatedAt,
                    )
                }
                item = item.copy(media = item.media.copy(episodes = syntheticEpisodes))
                Timber.d(
                    "cachedItemOrNull: synthesized ${syntheticEpisodes.size} episodes from downloads",
                )
            }
        }
        return item
    }

    private suspend fun downloadedItemOrNull(
        itemId: String,
        serverId: String,
        userId: String,
    ): LibraryItem? {
        val dao = database.absDownloadDao()
        val download =
            dao.getDownloadForBook(itemId, serverId, userId)?.takeIf {
                it.status == AbsDownloadStatus.COMPLETED
            } ?: dao.getFirstCompletedEpisodeForItem(itemId, serverId, userId) ?: return null
        val serialized = download.serializedSession ?: return null
        val session =
            runCatching { json.decodeFromString<PlaybackSession>(serialized) }
                .onFailure { Timber.w(it, "Failed to read the download of $itemId") }
                .getOrNull() ?: return null
        val isBook = download.episodeId == null
        return LibraryItem(
            id = itemId,
            libraryId = session.libraryId,
            mediaType = session.mediaType,
            media =
                Media(
                    metadata =
                        session.mediaMetadata
                            ?: MediaMetadata(
                                title = if (isBook) download.title else download.authorName,
                                authorName = if (isBook) download.authorName else null,
                            ),
                    chapters = session.chapters.takeIf { isBook },
                    duration = session.duration.takeIf { isBook },
                ),
        )
    }

    override suspend fun getItemDetails(itemId: String): Result<LibraryItem> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))

            suspend fun cachedResult(fallbackError: String): Result<LibraryItem> {
                val cached = cachedItemOrNull(itemId, currentServerId, currentUserId.toString())
                return if (cached != null) {
                    Timber.d(
                        "getItemDetails: returning cached item episodes=${cached.media.episodes?.size}",
                    )
                    Result.success(cached)
                } else {
                    Result.failure(Exception(fallbackError))
                }
            }

            try {
                if (!canReachServer()) {
                    return@withContext cachedResult("No network connection")
                }

                val response = apiService.get().getItem(itemId)

                if (response.isSuccessful && response.body() != null) {
                    val itemResponse = response.body()!!
                    val item =
                        LibraryItem(
                            id = itemResponse.id ?: itemId,
                            ino = itemResponse.ino,
                            libraryId = itemResponse.libraryId ?: "",
                            path = itemResponse.path,
                            isFile = itemResponse.isFile,
                            mediaType = itemResponse.mediaType ?: "book",
                            media = itemResponse.media!!,
                            numFiles = itemResponse.numFiles,
                            size = itemResponse.size,
                            addedAt = itemResponse.addedAt,
                            updatedAt = itemResponse.updatedAt,
                            userMediaProgress = itemResponse.userMediaProgress,
                            rssFeed = itemResponse.rssFeed,
                        )
                    upsertItemPreservingEpisodeCount(
                        item,
                        currentServerId,
                        currentUserId.toString(),
                    )
                    renameDownloads(item, currentServerId, currentUserId.toString())

                    itemResponse.userMediaProgress?.let { progress -> cacheProgress(progress) }

                    Result.success(item)
                } else {
                    Timber.w("getItemDetails: ABS returned ${response.message()} — trying DB cache")
                    cachedResult("Failed to fetch item: ${response.message()}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get item details — trying DB cache")
                cachedResult(e.message ?: "Failed to get item details")
            }
        }
    }

    override suspend fun searchLibrary(
        libraryId: String,
        query: String,
        limit: Int,
    ): Result<SearchResponse> {
        return absResult("Search failed") { api -> api.search(libraryId, query, limit = limit) }
    }

    override fun getSeriesPages(
        libraryId: String,
        limit: Int,
    ): Flow<List<AudiobookshelfSeries>> = flow {
        if (!canReachServer()) throw IOException("Audiobookshelf server is not reachable")

        var currentPage = 0
        var totalFetched = 0
        var total = Int.MAX_VALUE

        while (totalFetched < total) {
            val response =
                try {
                    apiService.get().getSeries(id = libraryId, limit = limit, page = currentPage)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to fetch series page for library $libraryId")
                    throw e
                }

            if (!response.isSuccessful || response.body() == null) {
                Timber.e("Failed to fetch series: ${response.message()}")
                throw IOException("Failed to fetch series: ${response.code()}")
            }

            val body = response.body()!!
            total = body.total
            if (body.results.isEmpty()) break
            totalFetched += body.results.size
            currentPage++

            Timber.d("Fetched series page $currentPage: ${body.results.size} items, total: $total")
            emit(body.results)
        }
    }
        .flowOn(Dispatchers.IO)

    override suspend fun getSeriesItems(
        libraryId: String,
        seriesId: String,
        limit: Int,
    ): Result<SeriesItemsResult> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val encodedFilter =
                    "series." +
                        java.net.URLEncoder.encode(
                            android.util.Base64.encodeToString(
                                seriesId.toByteArray(),
                                android.util.Base64.NO_WRAP,
                            ),
                            "UTF-8",
                        )

                val response =
                    apiService
                        .get()
                        .getLibraryItems(
                            id = libraryId,
                            limit = limit,
                            page = 0,
                            filter = encodedFilter,
                            sort = "media.metadata.series.sequence",
                            minified = 1,
                        )

                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    Result.success(SeriesItemsResult(items = body.results, totalBooks = body.total))
                } else {
                    Result.failure(Exception("Failed to fetch series items: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get series items for series: $seriesId")
                Result.failure(e)
            }
        }
    }

    override suspend fun getPersonalized(
        libraryId: String,
        shelves: List<String>?,
        limit: Int,
    ): Result<List<PersonalizedView>> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val response =
                    apiService
                        .get()
                        .getPersonalized(
                            id = libraryId,
                            limit = limit,
                            minified = 1,
                            include = "numEpisodesIncomplete",
                            shelves = shelves?.joinToString(","),
                        )

                if (response.isSuccessful && response.body() != null) {
                    val views = response.body()!!
                    if (shelves == null) {
                        _personalizedCache.value += (libraryId to views)
                    }
                    Result.success(views)
                } else {
                    Result.failure(Exception("Failed to fetch personalized: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get personalized")
                Result.failure(e)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getInProgressItemsFlow(): Flow<List<ItemWithProgress>> {
        return _activeContextFlow.flatMapLatest { context ->
            if (context == null) return@flatMapLatest flowOf(emptyList())
            val (serverId, userId) = context
            audiobookshelfDao.getInProgressFlow(serverId, userId.toString()).map { progressList ->
                progressList.mapNotNull { progress ->
                    val item =
                        audiobookshelfDao.getItem(
                            progress.libraryItemId,
                            serverId,
                            userId.toString(),
                        )
                    item?.let {
                        ItemWithProgress(
                            item = it.toLibraryItem(),
                            progress = progress.toMediaProgress(),
                        )
                    }
                }
            }
        }
    }

    private fun Bookmark.toEntity(
        serverId: String,
        userId: String,
        pendingSync: Boolean = false,
        deleted: Boolean = false,
        updatedAt: Long = 0L,
    ) =
        AudiobookshelfBookmarkEntity(
            jellyfinServerId = serverId,
            jellyfinUserId = userId,
            libraryItemId = libraryItemId,
            time = time.toLong(),
            serverTime = time,
            title = title,
            createdAt = createdAt,
            pendingSync = pendingSync,
            deleted = deleted,
            updatedAt = updatedAt,
        )

    private fun AudiobookshelfBookmarkEntity.toBookmark() =
        Bookmark(
            libraryItemId = libraryItemId,
            title = title,
            time = serverTime,
            createdAt = createdAt,
        )

    override fun getBookmarksForItemFlow(itemId: String): Flow<List<Bookmark>> {
        val (serverId, userId) = activeContext ?: return flowOf(emptyList())
        return audiobookshelfDao.getBookmarksForItemFlow(itemId, serverId, userId.toString()).map {
            entities ->
            entities.map { it.toBookmark() }
        }
    }

    override suspend fun cacheBookmarks(bookmarks: List<Bookmark>) {
        val (serverId, userId) = activeContext ?: return
        val signature =
            bookmarks
                .sortedWith(compareBy({ it.libraryItemId }, { it.time }))
                .joinToString("|") { "${it.libraryItemId}@${it.time}=${it.title}" }
                .hashCode()
        if (signature == cachedBookmarksSignature) return

        withContext(Dispatchers.IO) {
            runCatching {
                audiobookshelfDao.deleteSyncedBookmarks(serverId, userId.toString())
                if (bookmarks.isNotEmpty()) {
                    audiobookshelfDao.insertBookmarks(
                        bookmarks.map { it.toEntity(serverId, userId.toString()) },
                    )
                }
                cachedBookmarksSignature = signature
            }
                .onFailure {
                    cachedBookmarksSignature = null
                    Timber.w(it, "Failed to cache bookmarks")
                }
        }
    }

    override suspend fun refreshBookmarks(): Result<List<Bookmark>> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val bookmarks =
                    fetchBookmarkList()
                        ?: return@withContext Result.failure(
                            Exception("Failed to load bookmarks"),
                        )
                cacheBookmarks(bookmarks)
                Result.success(bookmarks)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh bookmarks")
                Result.failure(e)
            }
        }
    }

    override suspend fun createBookmark(
        itemId: String,
        timeSeconds: Long,
        title: String,
    ): Result<Unit> {
        val (serverId, userId) = activeContext ?: return Result.failure(Exception("No session"))
        return withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            audiobookshelfDao.insertBookmark(
                AudiobookshelfBookmarkEntity(
                    jellyfinServerId = serverId,
                    jellyfinUserId = userId.toString(),
                    libraryItemId = itemId,
                    time = timeSeconds,
                    serverTime = timeSeconds.toDouble(),
                    title = title,
                    createdAt = now,
                    pendingSync = true,
                    deleted = false,
                    updatedAt = now,
                ),
            )
            if (!canReachServer()) {
                absSyncScheduler.scheduleSync(serverId, userId)
                return@withContext Result.success(Unit)
            }
            try {
                val response =
                    apiService.get().createBookmark(itemId, BookmarkRequest(timeSeconds, title))
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    audiobookshelfDao.insertBookmark(body.toEntity(serverId, userId.toString()))
                } else {
                    absSyncScheduler.scheduleSync(serverId, userId)
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Bookmark create queued for later sync")
                absSyncScheduler.scheduleSync(serverId, userId)
                Result.success(Unit)
            }
        }
    }

    override suspend fun deleteBookmark(itemId: String, serverTime: Double): Result<Unit> {
        val (serverId, userId) = activeContext ?: return Result.failure(Exception("No session"))
        return withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val timeSeconds = serverTime.toLong()
            audiobookshelfDao.insertBookmark(
                AudiobookshelfBookmarkEntity(
                    jellyfinServerId = serverId,
                    jellyfinUserId = userId.toString(),
                    libraryItemId = itemId,
                    time = timeSeconds,
                    serverTime = serverTime,
                    title = "",
                    createdAt = now,
                    pendingSync = true,
                    deleted = true,
                    updatedAt = now,
                ),
            )
            if (!canReachServer()) {
                absSyncScheduler.scheduleSync(serverId, userId)
                return@withContext Result.success(Unit)
            }
            try {
                val response = apiService.get().deleteBookmark(itemId, serverTime)
                if (response.isSuccessful || response.code() == 404) {
                    audiobookshelfDao.deleteBookmarkRow(
                        itemId,
                        timeSeconds,
                        serverId,
                        userId.toString(),
                    )
                } else {
                    absSyncScheduler.scheduleSync(serverId, userId)
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Bookmark delete queued for later sync")
                absSyncScheduler.scheduleSync(serverId, userId)
                Result.success(Unit)
            }
        }
    }

    override suspend fun syncPendingBookmarks(): Int {
        val (serverId, userId) = activeContext ?: return 0
        if (!canReachServer()) return 0
        return withContext(Dispatchers.IO) {
            var synced = 0
            val pending = audiobookshelfDao.getPendingSyncBookmarks(serverId, userId.toString())
            for (entry in pending) {
                try {
                    if (entry.deleted) {
                        val response =
                            apiService.get().deleteBookmark(entry.libraryItemId, entry.serverTime)
                        if (response.isSuccessful || response.code() == 404) {
                            audiobookshelfDao.deleteBookmarkRow(
                                entry.libraryItemId,
                                entry.time,
                                serverId,
                                userId.toString(),
                            )
                            synced++
                        }
                    } else {
                        val response =
                            apiService
                                .get()
                                .createBookmark(
                                    entry.libraryItemId,
                                    BookmarkRequest(entry.time, entry.title),
                                )
                        val body = response.body()
                        if (response.isSuccessful && body != null) {
                            audiobookshelfDao.insertBookmark(
                                body.toEntity(serverId, userId.toString()),
                            )
                            synced++
                        }
                    }
                } catch (e: IOException) {
                    Timber.w(e, "Bookmark sync stopped: connectivity")
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Skipping bookmark sync entry")
                }
            }
            synced
        }
    }

    override suspend fun refreshProgress(): Result<List<MediaProgress>> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))

            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val progressList = fetchProgressList().orEmpty()
                progressList.forEach { cacheProgress(it) }

                try {
                    refreshMissingInProgressItems(
                        progressList,
                        currentServerId,
                        currentUserId.toString(),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to refresh in-progress item metadata")
                }

                Result.success(progressList)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh progress")
                Result.failure(e)
            }
        }
    }

    private suspend fun fetchProgressList(): List<MediaProgress>? {
        val response = apiService.get().getMyProgress()
        if (response.isSuccessful) return response.body()?.mediaProgress
        if (response.code() != HTTP_NOT_FOUND) return null
        val meResponse = apiService.get().getMe()
        return if (meResponse.isSuccessful) meResponse.body()?.mediaProgress.orEmpty() else null
    }

    private suspend fun fetchBookmarkList(): List<Bookmark>? {
        val response = apiService.get().getMyBookmarks()
        if (response.isSuccessful) return response.body()?.bookmarks
        if (response.code() != HTTP_NOT_FOUND) return null
        val meResponse = apiService.get().getMe()
        return if (meResponse.isSuccessful) meResponse.body()?.bookmarks.orEmpty() else null
    }

    private suspend fun refreshMissingInProgressItems(
        progressList: List<MediaProgress>,
        serverId: String,
        userId: String,
    ) {
        val inProgressIds =
            progressList.filterNot { it.isFinished }.map { it.libraryItemId }.distinct()
        if (inProgressIds.isEmpty()) return
        val existing = audiobookshelfDao.getExistingItemIds(serverId, userId, inProgressIds).toSet()
        val missing = inProgressIds.filterNot { it in existing }.toSet()
        if (missing.isEmpty() || missing == lastUnresolvedInProgressIds) return
        val response = apiService.get().getItemsInProgress()
        val items = response.body()?.libraryItems
        if (!response.isSuccessful || items == null) return
        items.forEach { item -> upsertItemPreservingEpisodeCount(item, serverId, userId) }
        lastUnresolvedInProgressIds = missing - items.map { it.id }.toSet()
    }

    override suspend fun setContinueListeningHidden(
        itemId: String,
        episodeId: String?,
        hidden: Boolean,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            val (serverId, userUuid) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val body = ContinueListeningVisibilityRequest(hideFromContinueListening = hidden)
                val response =
                    if (episodeId != null) {
                        apiService
                            .get()
                            .setEpisodeContinueListeningVisibility(itemId, episodeId, body)
                    } else {
                        apiService.get().setContinueListeningVisibility(itemId, body)
                    }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("Failed to update Continue Listening: ${response.code()}"),
                    )
                }
                audiobookshelfDao.setHideFromContinueListening(
                    itemId,
                    episodeId,
                    serverId,
                    userUuid.toString(),
                    hidden,
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to update Continue Listening for $itemId")
                Result.failure(e)
            }
        }

    override suspend fun setSeriesContinueListeningHidden(
        seriesId: String,
        hidden: Boolean,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (activeContext == null) {
                return@withContext Result.failure(Exception("No active session"))
            }
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response =
                    if (hidden) {
                        apiService.get().hideSeriesFromContinueListening(seriesId)
                    } else {
                        apiService.get().showSeriesInContinueListening(seriesId)
                    }
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(
                        Exception("Failed to update Continue Series: ${response.code()}"),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to update Continue Series for $seriesId")
                Result.failure(e)
            }
        }

    override suspend fun updateProgress(
        itemId: String,
        episodeId: String?,
        currentTime: Double,
        duration: Double,
        isFinished: Boolean,
        timeListened: Double,
    ): Result<MediaProgress> {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))

            try {
                val progress = if (duration > 0) currentTime / duration else 0.0
                val existing =
                    if (episodeId != null) {
                        audiobookshelfDao.getProgressForEpisode(
                            itemId,
                            episodeId,
                            currentServerId,
                            currentUserId.toString(),
                        )
                    } else {
                        audiobookshelfDao.getProgressForItem(
                            itemId,
                            currentServerId,
                            currentUserId.toString(),
                        )
                    }
                val previousFinished = existing?.isFinished == true

                val carriedListened =
                    if (existing?.pendingSync == true) existing.pendingTimeListened else 0.0
                val pendingTimeListened = carriedListened + timeListened.coerceAtLeast(0.0)
                val openLocalSession = existing?.takeIf { it.localSessionId != null }
                val localSessionId =
                    openLocalSession?.localSessionId
                        ?: if (pendingTimeListened > 0.0) UUID.randomUUID().toString() else null

                val now = System.currentTimeMillis()
                val localProgress =
                    AudiobookshelfProgressEntity(
                        id = "${itemId}_${episodeId ?: ""}",
                        jellyfinServerId = currentServerId,
                        jellyfinUserId = currentUserId.toString(),
                        libraryItemId = itemId,
                        episodeId = episodeId,
                        currentTime = currentTime,
                        duration = duration,
                        progress = progress,
                        isFinished = isFinished,
                        lastUpdate = now,
                        startedAt = existing?.startedAt ?: now,
                        finishedAt = if (isFinished) now else null,
                        pendingSync = true,
                        pendingTimeListened = pendingTimeListened,
                        localSessionId = localSessionId,
                        localSessionStart =
                            openLocalSession?.localSessionStart
                                ?: (currentTime - pendingTimeListened).coerceAtLeast(0.0),
                        localSessionListened = openLocalSession?.localSessionListened ?: 0.0,
                    )
                audiobookshelfDao.insertProgress(localProgress)
                pruneDuplicateProgress(
                    currentServerId,
                    currentUserId.toString(),
                    itemId,
                    episodeId,
                    localProgress.id,
                )

                if (episodeId != null && previousFinished != isFinished) {
                    adjustEpisodesIncomplete(
                        itemId,
                        currentServerId,
                        currentUserId.toString(),
                        if (isFinished) -1 else 1,
                    )
                }

                val request =
                    ProgressUpdateRequest(
                        currentTime = currentTime,
                        duration = duration,
                        progress = progress,
                        isFinished = isFinished,
                    )

                val synced =
                    if (timeListened <= 0.0 && canReachServer()) {
                        val response =
                            if (episodeId != null) {
                                apiService.get().updateEpisodeProgress(itemId, episodeId, request)
                            } else {
                                apiService.get().updateProgress(itemId, request)
                            }
                        response.isSuccessful
                    } else false
                val fullySynced = synced && pendingTimeListened <= 0.0

                if (fullySynced) {
                    audiobookshelfDao.insertProgress(localProgress.copy(pendingSync = false))
                } else if (timeListened <= 0.0) {
                    absSyncScheduler.scheduleSync(currentServerId, currentUserId)
                }

                Result.success(localProgress.copy(pendingSync = !fullySynced).toMediaProgress())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to update progress")
                Result.failure(e)
            }
        }
    }

    override suspend fun setEpisodesFinished(
        itemId: String,
        episodes: List<PodcastEpisode>,
        isFinished: Boolean,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            val (serverId, userUuid) =
                activeContext ?: return@withContext Result.failure(Exception("No active session"))
            val userId = userUuid.toString()

            try {
                val stored = episodes.mapNotNull { episode ->
                    storeEpisodeFinished(itemId, episode, isFinished, serverId, userId)
                }
                if (stored.isEmpty()) return@withContext Result.success(Unit)

                val isSent =
                    canReachServer() &&
                        apiService
                            .get()
                            .updateEpisodesProgress(stored.map { it.toEpisodeUpdate() })
                            .isSuccessful
                val sent = if (isSent) stored.filter { it.pendingTimeListened <= 0.0 } else listOf()
                sent.forEach { entry ->
                    audiobookshelfDao.markSyncedIfUnchanged(
                        entry.id,
                        serverId,
                        userId,
                        entry.lastUpdate,
                    )
                }
                if (sent.size < stored.size) absSyncScheduler.scheduleSync(serverId, userUuid)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to mark episodes of $itemId")
                absSyncScheduler.scheduleSync(serverId, userUuid)
                Result.failure(e)
            }
        }

    private suspend fun storeEpisodeFinished(
        itemId: String,
        episode: PodcastEpisode,
        isFinished: Boolean,
        serverId: String,
        userId: String,
    ): AudiobookshelfProgressEntity? {
        val existing = audiobookshelfDao.getProgressForEpisode(itemId, episode.id, serverId, userId)
        val wasFinished = existing?.isFinished == true
        if (wasFinished == isFinished) return null

        val now = System.currentTimeMillis()
        val duration = episode.duration ?: existing?.duration ?: 0.0
        val base =
            existing
                ?: AudiobookshelfProgressEntity(
                    id = "",
                    jellyfinServerId = serverId,
                    jellyfinUserId = userId,
                    libraryItemId = itemId,
                    episodeId = episode.id,
                    currentTime = 0.0,
                    duration = duration,
                    progress = 0.0,
                    isFinished = false,
                    lastUpdate = now,
                    startedAt = now,
                    finishedAt = null,
                    pendingSync = true,
                )
        val updated =
            base.copy(
                id = "${itemId}_${episode.id}",
                currentTime = if (isFinished) duration else 0.0,
                duration = duration,
                progress = if (isFinished) 1.0 else 0.0,
                isFinished = isFinished,
                lastUpdate = now,
                finishedAt = if (isFinished) now else null,
                pendingSync = true,
            )
        audiobookshelfDao.insertProgress(updated)
        pruneDuplicateProgress(serverId, userId, itemId, episode.id, updated.id)
        adjustEpisodesIncomplete(itemId, serverId, userId, if (isFinished) -1 else 1)
        return updated
    }

    private fun AudiobookshelfProgressEntity.toEpisodeUpdate(): EpisodeProgressUpdate =
        EpisodeProgressUpdate(
            libraryItemId = libraryItemId,
            episodeId = episodeId.orEmpty(),
            currentTime = currentTime,
            duration = duration,
            progress = progress,
            isFinished = isFinished,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getProgressForItemFlow(itemId: String): Flow<MediaProgress?> {
        return _activeContextFlow.flatMapLatest { context ->
            if (context == null) return@flatMapLatest flowOf(null)
            val (serverId, userId) = context
            audiobookshelfDao.getProgressForItemFlow(itemId, serverId, userId.toString()).map {
                it?.toMediaProgress()
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getEpisodeProgressMapFlow(itemId: String): Flow<Map<String, MediaProgress>> {
        return _activeContextFlow.flatMapLatest { context ->
            if (context == null) return@flatMapLatest flowOf(emptyMap())
            val (serverId, userId) = context
            audiobookshelfDao.getEpisodeProgressFlow(itemId, serverId, userId.toString()).map {
                progressList ->
                progressList
                    .mapNotNull { entity ->
                        entity.episodeId?.let { epId -> epId to entity.toMediaProgress() }
                    }
                    .toMap()
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getAllProgressFlow(): Flow<Map<String, MediaProgress>> {
        return _activeContextFlow.flatMapLatest { context ->
            if (context == null) return@flatMapLatest flowOf(emptyMap())
            val (serverId, userId) = context
            audiobookshelfDao.getAllProgressFlow(serverId, userId.toString()).map { progressList ->
                val bookProgress =
                    progressList
                        .filter { it.episodeId.isNullOrEmpty() }
                        .associate { it.libraryItemId to it.toMediaProgress() }
                val podcastProgress =
                    progressList
                        .filter { !it.episodeId.isNullOrEmpty() }
                        .groupBy { it.libraryItemId }
                        .mapValues { (_, episodes) ->
                            episodes.maxBy { it.lastUpdate }.toMediaProgress()
                        }
                podcastProgress + bookProgress
            }
        }
    }

    override fun getEpisodeProgressFlow(): Flow<Map<String, MediaProgress>> {
        return _activeContextFlow.flatMapLatest { context ->
            if (context == null) return@flatMapLatest flowOf(emptyMap())
            val (serverId, userId) = context
            audiobookshelfDao.getAllProgressFlow(serverId, userId.toString()).map { progressList ->
                progressList
                    .filter { !it.episodeId.isNullOrEmpty() }
                    .associate {
                        mediaProgressKey(it.libraryItemId, it.episodeId) to it.toMediaProgress()
                    }
            }
        }
    }

    override suspend fun startPlaybackSession(
        itemId: String,
        episodeId: String?,
    ): Result<PlaybackSession> {
        return withContext(Dispatchers.IO) {
            try {
                val (currentServerId, currentUserId) =
                    activeContext
                        ?: return@withContext Result.failure(Exception("No active session"))
                var downloadEntity =
                    if (episodeId != null) {
                        database
                            .absDownloadDao()
                            .getDownloadForEpisode(
                                itemId,
                                episodeId,
                                currentServerId,
                                currentUserId.toString(),
                            )
                    } else {
                        database
                            .absDownloadDao()
                            .getDownloadForBook(itemId, currentServerId, currentUserId.toString())
                    }
                Timber.d(
                    "startPlaybackSession: itemId=$itemId episodeId=$episodeId serverId=$currentServerId userId=$currentUserId downloadEntity=${downloadEntity?.id} status=${downloadEntity?.status} hasSession=${downloadEntity?.serializedSession != null}",
                )
                if (downloadEntity == null && !canReachServer()) {
                    downloadEntity =
                        database
                            .absDownloadDao()
                            .getFirstCompletedEpisodeForItem(
                                itemId,
                                currentServerId,
                                currentUserId.toString(),
                            )
                    if (downloadEntity != null) {
                        Timber.d(
                            "startPlaybackSession: offline episode fallback → using downloaded episodeId=${downloadEntity.episodeId}",
                        )
                    }
                }
                audiobookshelfDao.endLocalSession(
                    itemId,
                    downloadEntity?.episodeId ?: episodeId,
                    currentServerId,
                    currentUserId.toString(),
                )
                if (
                    downloadEntity?.status == AbsDownloadStatus.COMPLETED &&
                        downloadEntity.serializedSession != null
                ) {
                    Timber.d(
                        "startPlaybackSession: returning local session for $itemId / ${downloadEntity.episodeId}",
                    )
                    var session =
                        json.decodeFromString<PlaybackSession>(downloadEntity.serializedSession)
                    val savedEpisodeId = downloadEntity.episodeId
                    val progressEntity =
                        if (savedEpisodeId != null) {
                            audiobookshelfDao.getProgressForEpisode(
                                itemId,
                                savedEpisodeId,
                                currentServerId,
                                currentUserId.toString(),
                            )
                        } else {
                            audiobookshelfDao.getProgressForItem(
                                itemId,
                                currentServerId,
                                currentUserId.toString(),
                            )
                        }
                    if (progressEntity != null && progressEntity.currentTime > 0) {
                        val resumeTime =
                            if (progressEntity.isFinished) 0.0 else progressEntity.currentTime
                        Timber.d(
                            "startPlaybackSession: overriding stale currentTime=${session.currentTime} with saved progress ${progressEntity.currentTime} (finished=${progressEntity.isFinished}, resume=$resumeTime)",
                        )
                        session = session.copy(currentTime = resumeTime)
                    }
                    return@withContext Result.success(session)
                }

                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val request =
                    PlaybackSessionRequest(
                        deviceInfo = buildDeviceInfo(),
                        forceDirectPlay = true,
                        mediaPlayer = ABS_MEDIA_PLAYER,
                        supportedMimeTypes =
                            listOf(
                                "audio/mpeg",
                                "audio/mp4",
                                "audio/ogg",
                                "audio/flac",
                                "audio/wav",
                            ),
                    )

                openServerSessionId?.let { ownClosedSessionIds.add(it) }
                val response =
                    if (episodeId != null) {
                        apiService.get().startEpisodePlaybackSession(itemId, episodeId, request)
                    } else {
                        apiService.get().startPlaybackSession(itemId, request)
                    }

                if (response.isSuccessful && response.body() != null) {
                    val session = response.body()!!
                    openServerSessionId = session.id
                    Timber.d(
                        "Playback session received: id=${session.id}, mediaType=${session.mediaType}",
                    )
                    Timber.d(
                        "Session displayTitle=${session.displayTitle}, displayAuthor=${session.displayAuthor}",
                    )
                    Timber.d(
                        "Session audioTracks=${session.audioTracks?.size ?: 0}, chapters=${session.chapters?.size ?: 0}",
                    )
                    Timber.d("Session episodeId=${session.episodeId}, duration=${session.duration}")
                    Result.success(session)
                } else {
                    val errorBody = response.errorBody()?.string()
                    Timber.e(
                        "Failed to initMonitoring session: ${response.code()} - ${response.message()}, body=$errorBody",
                    )
                    Result.failure(
                        Exception("Failed to initMonitoring session: ${response.message()}"),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to initMonitoring playback session")
                Result.failure(e)
            }
        }
    }

    override fun wasClosedByThisDevice(sessionId: String): Boolean =
        sessionId in ownClosedSessionIds

    override suspend fun syncPlaybackSession(
        sessionId: String,
        timeListened: Double,
        currentTime: Double,
        duration: Double,
    ): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                if (sessionId.startsWith("local_")) {
                    return@withContext Result.success(Unit)
                }

                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val syncData =
                    MediaProgressSyncData(
                        currentTime = currentTime,
                        timeListened = timeListened,
                        duration = duration,
                    )

                val response = apiService.get().syncPlaybackSession(sessionId, syncData)

                when {
                    response.isSuccessful -> Result.success(Unit)
                    response.code() == 404 -> Result.failure(AbsSessionNotFoundException(sessionId))
                    else ->
                        Result.failure(Exception("Failed to sync session: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to sync playback session")
                Result.failure(e)
            }
        }
    }

    override suspend fun closePlaybackSession(
        sessionId: String,
        currentTime: Double,
        timeListened: Double,
        duration: Double,
    ): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                if (sessionId.startsWith("local_")) {
                    return@withContext Result.success(Unit)
                }

                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val syncData =
                    MediaProgressSyncData(
                        currentTime = currentTime,
                        timeListened = timeListened,
                        duration = duration,
                    )

                ownClosedSessionIds.add(sessionId)
                val response = apiService.get().closePlaybackSession(sessionId, syncData)

                when {
                    response.isSuccessful -> Result.success(Unit)
                    response.code() == 404 -> Result.failure(AbsSessionNotFoundException(sessionId))
                    else ->
                        Result.failure(Exception("Failed to close session: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to close playback session")
                Result.failure(e)
            }
        }
    }

    override suspend fun closeSyncedPlaybackSession(sessionId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                ownClosedSessionIds.add(sessionId)
                val response = apiService.get().closeSyncedPlaybackSession(sessionId)
                if (response.isSuccessful || response.code() == 404) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Failed to close session: ${response.code()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to close synced playback session")
                Result.failure(e)
            }
        }

    override suspend fun recordSyncedProgress(
        itemId: String,
        episodeId: String?,
        currentTime: Double,
        duration: Double,
    ) {
        withContext(Dispatchers.IO) {
            val (serverId, userUuid) = activeContext ?: return@withContext
            val userId = userUuid.toString()
            try {
                val existing =
                    if (episodeId != null) {
                        audiobookshelfDao.getProgressForEpisode(itemId, episodeId, serverId, userId)
                    } else {
                        audiobookshelfDao.getProgressForItem(itemId, serverId, userId)
                    }
                val now = System.currentTimeMillis()
                val rowId = "${itemId}_${episodeId ?: ""}"
                val base =
                    existing
                        ?: AudiobookshelfProgressEntity(
                            id = rowId,
                            jellyfinServerId = serverId,
                            jellyfinUserId = userId,
                            libraryItemId = itemId,
                            episodeId = episodeId,
                            currentTime = currentTime,
                            duration = duration,
                            progress = 0.0,
                            isFinished = false,
                            lastUpdate = now,
                            startedAt = now,
                            finishedAt = null,
                            pendingSync = false,
                        )
                val updated =
                    base.copy(
                        id = rowId,
                        currentTime = currentTime,
                        duration = duration,
                        progress = if (duration > 0) currentTime / duration else 0.0,
                        pendingSync = base.pendingSync && base.pendingTimeListened > 0.0,
                        hideFromContinueListening =
                            base.hideFromContinueListening && base.currentTime == currentTime,
                    )
                audiobookshelfDao.insertProgress(updated)
                pruneDuplicateProgress(serverId, userId, itemId, episodeId, rowId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to record synced progress for $itemId")
            }
        }
    }

    override suspend fun pullServerProgress(itemId: String, episodeId: String?): MediaProgress? =
        withContext(Dispatchers.IO) {
            if (!canReachServer()) return@withContext null
            try {
                val response =
                    if (episodeId != null) {
                        apiService.get().getEpisodeMediaProgress(itemId, episodeId)
                    } else {
                        apiService.get().getMediaProgress(itemId)
                    }
                val remote = response.body()?.takeIf { response.isSuccessful }
                if (remote != null && applyRemoteProgress(listOf(remote)) > 0) remote else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to pull server progress for $itemId")
                null
            }
        }

    override suspend fun applyRemoteEpisodeAdded(itemId: String) {
        withContext(Dispatchers.IO) {
            val (serverId, userUuid) = activeContext ?: return@withContext
            try {
                adjustEpisodesIncomplete(itemId, serverId, userUuid.toString(), 1)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to count new episode for $itemId")
            }
        }
    }

    override suspend fun applyEpisodesDeleted(itemId: String, episodeIds: Collection<String>) {
        withContext(Dispatchers.IO) {
            val (serverId, userUuid) = activeContext ?: return@withContext
            val userId = userUuid.toString()
            try {
                val unfinished = episodeIds.count { episodeId ->
                    audiobookshelfDao
                        .getProgressForEpisode(itemId, episodeId, serverId, userId)
                        ?.isFinished != true
                }
                if (unfinished > 0) adjustEpisodesIncomplete(itemId, serverId, userId, -unfinished)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to count the deleted episodes of $itemId")
            }
        }
    }

    override suspend fun getGenres(libraryIds: List<String>): Result<List<String>> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                if (libraryIds.isEmpty()) {
                    return@withContext Result.success(emptyList())
                }

                val deferredResponses = libraryIds.map { libraryId ->
                    async { apiService.get().getFilterData(libraryId) }
                }

                val responses = deferredResponses.awaitAll()

                val combinedGenres =
                    responses
                        .filter { it.isSuccessful && it.body() != null }
                        .flatMap { it.body()!!.genres }
                        .toSet()
                        .sorted()

                Timber.d(
                    "Fetched ${combinedGenres.size} combined genres across ${libraryIds.size} libraries",
                )
                Result.success(combinedGenres)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get combined genres")
                Result.failure(e)
            }
        }
    }

    override suspend fun getLibraryItemsByGenre(
        libraryId: String,
        genre: String,
    ): Result<List<LibraryItem>> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val encodedFilter =
                    "genres." +
                        java.net.URLEncoder.encode(
                            android.util.Base64.encodeToString(
                                genre.toByteArray(),
                                android.util.Base64.NO_WRAP,
                            ),
                            "UTF-8",
                        )

                val allItems = mutableListOf<LibraryItem>()
                var currentPage = 0
                var totalFetched = 0
                var total = Int.MAX_VALUE

                while (totalFetched < total) {
                    val response =
                        apiService
                            .get()
                            .getLibraryItems(
                                id = libraryId,
                                limit = 100,
                                page = currentPage,
                                filter = encodedFilter,
                                minified = 0,
                                include = "progress,numEpisodesIncomplete",
                            )

                    if (response.isSuccessful && response.body() != null) {
                        val body = response.body()!!
                        total = body.total
                        allItems.addAll(body.results)
                        totalFetched += body.results.size
                        currentPage++

                        if (body.results.isEmpty()) break
                    } else {
                        return@withContext Result.failure(
                            Exception("Failed to fetch items by genre: ${response.message()}"),
                        )
                    }
                }

                Timber.d("Fetched ${allItems.size} items for genre '$genre' in library $libraryId")
                Result.success(allItems)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get items by genre '$genre'")
                Result.failure(e)
            }
        }
    }

    override suspend fun getGenreItemsLimited(
        libraryId: String,
        genre: String,
        limit: Int,
    ): Result<List<LibraryItem>> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }

                val encodedFilter =
                    "genres." +
                        java.net.URLEncoder.encode(
                            android.util.Base64.encodeToString(
                                genre.toByteArray(),
                                android.util.Base64.NO_WRAP,
                            ),
                            "UTF-8",
                        )

                val response =
                    apiService
                        .get()
                        .getLibraryItems(
                            id = libraryId,
                            limit = limit,
                            page = 0,
                            filter = encodedFilter,
                            minified = 0,
                            include = "progress,numEpisodesIncomplete",
                        )

                if (response.isSuccessful && response.body() != null) {
                    val items = response.body()!!.results
                    Timber.d(
                        "Fetched ${items.size} items for genre '$genre' in library $libraryId (limit=$limit)",
                    )
                    Result.success(items)
                } else {
                    Result.failure(Exception("Failed to fetch genre items: ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get limited items for genre '$genre'")
                Result.failure(e)
            }
        }
    }

    override suspend fun syncPendingProgress(serverId: String, userId: UUID): Result<Int> {
        return withContext(Dispatchers.IO) {
            if (!canReachServer()) {
                return@withContext Result.failure(Exception("No network connection"))
            }

            try {
                val pendingProgress =
                    audiobookshelfDao.getPendingSyncProgress(
                        serverId,
                        userId.toString(),
                    )

                Timber.d(
                    "syncPendingProgress: found ${pendingProgress.size} pending records for serverId=$serverId userId=$userId",
                )

                if (pendingProgress.isEmpty()) return@withContext Result.success(0)

                pendingProgress.forEach { p ->
                    Timber.d(
                        "syncPendingProgress: pending → itemId=${p.libraryItemId} episodeId=${p.episodeId} currentTime=${p.currentTime} duration=${p.duration}",
                    )
                }

                val sessionIds = pendingProgress.associate { progress ->
                    progress.id to (progress.localSessionId ?: UUID.randomUUID().toString())
                }
                val sessions = pendingProgress.map { progress ->
                    val listened = progress.localSessionListened + progress.pendingTimeListened
                    val episodeTitle =
                        progress.episodeId?.let { episodeId ->
                            database
                                .absDownloadDao()
                                .getDownloadForEpisode(
                                    progress.libraryItemId,
                                    episodeId,
                                    serverId,
                                    userId.toString(),
                                )
                                ?.title
                        }
                    LocalSessionData(
                        id = sessionIds.getValue(progress.id),
                        libraryItemId = progress.libraryItemId,
                        episodeId = progress.episodeId,
                        displayTitle = episodeTitle,
                        startTime = progress.localSessionStart,
                        currentTime = progress.currentTime,
                        timeListening = listened,
                        duration = progress.duration,
                        progress = progress.progress,
                        startedAt = progress.lastUpdate - (listened * 1000).toLong(),
                        updatedAt = progress.lastUpdate,
                    )
                }

                val response =
                    apiService
                        .get()
                        .syncAllLocalSessions(
                            BatchLocalSessionRequest(
                                deviceInfo = buildDeviceInfo(),
                                sessions = sessions,
                            ),
                        )
                Timber.d("syncPendingProgress: batch response ${response.code()}")

                if (!response.isSuccessful) {
                    Timber.w(
                        "syncPendingProgress: FAILED ${response.code()} ${response.message()} body=${response.errorBody()?.string()}",
                    )
                    return@withContext Result.failure(Exception("Sync failed: ${response.code()}"))
                }

                val results = response.body()?.results.orEmpty()
                val successfulIds = results.filter { it.success }.map { it.id }.toSet()

                var syncedCount = 0
                pendingProgress.forEach { progress ->
                    val sessionId = sessionIds.getValue(progress.id)
                    if (sessionId in successfulIds) {
                        val cleared =
                            audiobookshelfDao.markSyncedIfUnchanged(
                                progress.id,
                                serverId,
                                userId.toString(),
                                progress.lastUpdate,
                            )
                        syncedCount++
                        Timber.d(
                            "syncPendingProgress: synced itemId=${progress.libraryItemId} episodeId=${progress.episodeId} listened=${progress.pendingTimeListened} stillPending=${cleared == 0}",
                        )
                    } else {
                        Timber.w(
                            "syncPendingProgress: not synced itemId=${progress.libraryItemId} episodeId=${progress.episodeId} error=${results.firstOrNull { it.id == sessionId }?.error}",
                        )
                    }
                }

                Result.success(syncedCount)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to sync pending progress")
                Result.failure(e)
            }
        }
    }

    override suspend fun applyRemoteProgress(progressList: List<MediaProgress>): Int {
        return withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) = activeContext ?: return@withContext 0
            val userId = currentUserId.toString()
            var applied = 0

            for (remote in progressList) {
                try {
                    val existing =
                        if (remote.episodeId != null) {
                            audiobookshelfDao.getProgressForEpisode(
                                remote.libraryItemId,
                                remote.episodeId,
                                currentServerId,
                                userId,
                            )
                        } else {
                            audiobookshelfDao.getProgressForItem(
                                remote.libraryItemId,
                                currentServerId,
                                userId,
                            )
                        }

                    if (
                        existing != null &&
                            (existing.pendingSync || existing.lastUpdate >= remote.lastUpdate)
                    ) {
                        continue
                    }

                    val rowId = "${remote.libraryItemId}_${remote.episodeId ?: ""}"
                    audiobookshelfDao.insertProgress(
                        AudiobookshelfProgressEntity(
                            id = rowId,
                            jellyfinServerId = currentServerId,
                            jellyfinUserId = userId,
                            libraryItemId = remote.libraryItemId,
                            episodeId = remote.episodeId,
                            currentTime = remote.currentTime,
                            duration = remote.duration,
                            progress = remote.progress,
                            isFinished = remote.isFinished,
                            lastUpdate = remote.lastUpdate,
                            startedAt = remote.startedAt,
                            finishedAt = remote.finishedAt,
                            pendingSync = false,
                            localSessionId = existing?.localSessionId,
                            localSessionStart = existing?.localSessionStart ?: 0.0,
                            localSessionListened = existing?.localSessionListened ?: 0.0,
                            hideFromContinueListening = remote.hideFromContinueListening == true,
                        ),
                    )
                    pruneDuplicateProgress(
                        currentServerId,
                        userId,
                        remote.libraryItemId,
                        remote.episodeId,
                        rowId,
                    )
                    applied++

                    if (
                        remote.episodeId != null &&
                            (existing?.isFinished == true) != remote.isFinished
                    ) {
                        adjustEpisodesIncomplete(
                            remote.libraryItemId,
                            currentServerId,
                            userId,
                            if (remote.isFinished) -1 else 1,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to apply remote progress for ${remote.libraryItemId}")
                }
            }
            applied
        }
    }

    override suspend fun applyRemoteItem(item: LibraryItem) {
        withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) = activeContext ?: return@withContext
            try {
                upsertItemPreservingEpisodeCount(item, currentServerId, currentUserId.toString())
                renameDownloads(item, currentServerId, currentUserId.toString())
                item.userMediaProgress?.let { cacheProgress(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to apply remote item ${item.id}")
            }
        }
    }

    override suspend fun removeRemoteItem(itemId: String) {
        withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) = activeContext ?: return@withContext
            try {
                audiobookshelfDao.deleteItem(itemId, currentServerId, currentUserId.toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to remove remote item $itemId")
            }
        }
    }

    override suspend fun applyChaptersToDownload(
        itemId: String,
        duration: Double,
        chapters: List<BookChapter>,
    ) {
        withContext(Dispatchers.IO) {
            val (currentServerId, currentUserId) = activeContext ?: return@withContext
            try {
                val dao = database.absDownloadDao()
                val download =
                    dao.getDownloadForBook(itemId, currentServerId, currentUserId.toString())
                val serialized = download?.serializedSession ?: return@withContext
                val session = json.decodeFromString<PlaybackSession>(serialized)
                val isSameAudio = abs(session.duration - duration) < SAME_AUDIO_SECONDS
                if (!isSameAudio || session.chapters.orEmpty() == chapters) return@withContext
                dao.replaceSession(
                    id = download.id,
                    previous = serialized,
                    session = json.encodeToString(session.copy(chapters = chapters)),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to update the chapters of the download of $itemId")
            }
        }
    }

    private suspend fun renameDownloads(item: LibraryItem, serverId: String, userId: String) {
        val title = item.media.metadata.title?.takeIf { it.isNotBlank() } ?: return
        val dao = database.absDownloadDao()
        if (item.mediaType.equals("podcast", ignoreCase = true)) {
            dao.updatePodcastTitle(item.id, title, serverId, userId)
        } else {
            dao.updateBookNames(item.id, title, item.media.metadata.authorName, serverId, userId)
        }
    }

    private suspend fun upsertItemPreservingEpisodeCount(
        item: LibraryItem,
        serverId: String,
        userId: String,
    ) {
        val entity = item.toEntity(serverId, userId)
        val preservedCount =
            entity.numEpisodesIncomplete
                ?: audiobookshelfDao.getNumEpisodesIncomplete(item.id, serverId, userId)
        audiobookshelfDao.insertItem(entity.copy(numEpisodesIncomplete = preservedCount))
        if (item.media.episodes != null) {
            cacheEpisodes(item, serverId, userId)
        }
    }

    private suspend fun adjustEpisodesIncomplete(
        itemId: String,
        serverId: String,
        userId: String,
        delta: Int,
    ) {
        audiobookshelfDao.adjustNumEpisodesIncomplete(itemId, serverId, userId, delta)
    }

    private suspend fun cacheProgress(progress: MediaProgress) {
        val (currentServerId, currentUserId) = activeContext ?: return
        val userId = currentUserId.toString()
        val rowId = "${progress.libraryItemId}_${progress.episodeId ?: ""}"

        val existing =
            if (progress.episodeId != null) {
                audiobookshelfDao.getProgressForEpisode(
                    progress.libraryItemId,
                    progress.episodeId,
                    currentServerId,
                    userId,
                )
            } else {
                audiobookshelfDao.getProgressForItem(
                    progress.libraryItemId,
                    currentServerId,
                    userId,
                )
            }
        if (existing?.pendingSync == true) return

        val entity =
            AudiobookshelfProgressEntity(
                id = rowId,
                jellyfinServerId = currentServerId,
                jellyfinUserId = userId,
                libraryItemId = progress.libraryItemId,
                episodeId = progress.episodeId,
                currentTime = progress.currentTime,
                duration = progress.duration,
                progress = progress.progress,
                isFinished = progress.isFinished,
                lastUpdate = progress.lastUpdate,
                startedAt = progress.startedAt,
                finishedAt = progress.finishedAt,
                pendingSync = false,
                localSessionId = existing?.localSessionId,
                localSessionStart = existing?.localSessionStart ?: 0.0,
                localSessionListened = existing?.localSessionListened ?: 0.0,
                hideFromContinueListening = progress.hideFromContinueListening == true,
            )

        audiobookshelfDao.insertProgress(entity)
        pruneDuplicateProgress(
            currentServerId,
            userId,
            progress.libraryItemId,
            progress.episodeId,
            rowId,
        )
    }

    private suspend fun pruneDuplicateProgress(
        serverId: String,
        userId: String,
        itemId: String,
        episodeId: String?,
        keepId: String,
    ) {
        if (episodeId != null) {
            audiobookshelfDao.deleteDuplicateEpisodeProgress(
                serverId,
                userId,
                itemId,
                episodeId,
                keepId,
            )
        } else {
            audiobookshelfDao.deleteDuplicateItemProgress(serverId, userId, itemId, keepId)
        }
    }

    private fun getDeviceId(): String {
        return "${Build.MANUFACTURER}_${Build.MODEL}_${Build.ID}".replace(" ", "_")
    }

    private fun buildDeviceInfo(): DeviceInfo =
        DeviceInfo(
            deviceId = getDeviceId(),
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            sdkVersion = Build.VERSION.SDK_INT,
            clientName = "AFinity",
            clientVersion = BuildConfig.VERSION_NAME,
        )

    private fun AudiobookshelfLibraryEntity.toLibrary(): Library {
        return Library(
            id = id,
            name = name,
            mediaType = mediaType,
            icon = icon,
            displayOrder = displayOrder,
        )
    }

    private fun LibraryItem.toEntity(serverId: String, userId: String): AudiobookshelfItemEntity {
        return AudiobookshelfItemEntity(
            id = id,
            jellyfinServerId = serverId,
            jellyfinUserId = userId,
            libraryId = libraryId,
            title = media.metadata.title ?: "Unknown",
            authorName = media.metadata.authorName,
            narratorName = media.metadata.narratorName,
            seriesName = media.metadata.seriesName,
            seriesSequence = media.metadata.series?.firstOrNull()?.sequence,
            mediaType = mediaType,
            duration = media.duration,
            coverUrl = media.coverPath,
            description = media.metadata.description,
            publishedYear = media.metadata.publishedYear,
            genres = media.metadata.genres?.let { json.encodeToString(it) },
            numTracks = media.numTracks,
            numChapters = media.numChapters,
            addedAt = addedAt,
            updatedAt = updatedAt,
            cachedAt = System.currentTimeMillis(),
            numEpisodesIncomplete = numEpisodesIncomplete,
            titleIgnorePrefix = media.metadata.titleIgnorePrefix,
            authorNameLF = media.metadata.authorNameLF,
            podcastAuthor = media.metadata.author,
            tags = media.tags?.let { json.encodeToString(it) },
            publisher = media.metadata.publisher,
            language = media.metadata.language,
            explicit = media.metadata.explicit,
            abridged = media.metadata.abridged,
            size = size,
            numEpisodes = media.numEpisodes,
        )
    }

    private suspend fun cacheEpisodes(item: LibraryItem, serverId: String, userId: String) {
        val episodes = item.media.episodes ?: return
        audiobookshelfDao.replaceEpisodesForItem(
            item.id,
            serverId,
            userId,
            episodes.map { it.toEntity(item.id, serverId, userId, json) },
        )
    }

    private fun AudiobookshelfItemEntity.toLibraryItem(
        episodes: List<PodcastEpisode>? = null,
    ): LibraryItem {
        val genres = genres?.let(::decodeStringList)
        val tags = tags?.let(::decodeStringList)

        return LibraryItem(
            id = id,
            libraryId = libraryId,
            mediaType = mediaType,
            media =
                com.makd.afinity.data.models.audiobookshelf.Media(
                    metadata =
                        com.makd.afinity.data.models.audiobookshelf.MediaMetadata(
                            title = title,
                            titleIgnorePrefix = titleIgnorePrefix,
                            authorName = authorName,
                            authorNameLF = authorNameLF,
                            author = podcastAuthor,
                            narratorName = narratorName,
                            seriesName = seriesName,
                            description = description,
                            publishedYear = publishedYear,
                            publisher = publisher,
                            language = language,
                            explicit = explicit,
                            abridged = abridged,
                            genres = genres,
                        ),
                    duration = duration,
                    coverPath = coverUrl,
                    tags = tags,
                    numTracks = numTracks,
                    numEpisodes = numEpisodes,
                    numChapters = numChapters,
                    episodes = episodes,
                ),
            addedAt = addedAt,
            updatedAt = updatedAt,
            size = size,
            numEpisodesIncomplete = numEpisodesIncomplete,
        )
    }

    private fun decodeStringList(raw: String): List<String>? =
        try {
            json.decodeFromString<List<String>>(raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    override suspend fun getListeningStats(): Result<ListeningStats> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response = apiService.get().getListeningStats()
                if (response.isSuccessful) {
                    Result.success(response.body() ?: ListeningStats())
                } else {
                    Result.failure(Exception("Failed to get listening stats: ${response.code()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error fetching listening stats")
                Result.failure(e)
            }
        }
    }

    override suspend fun getYearStats(year: Int): Result<AbsYearStats> =
        withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response = apiService.get().getYearStats(year)
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Result.success(withLongestAsLibraryItem(body))
                } else {
                    Result.failure(Exception("Failed to get year stats: ${response.code()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error fetching year stats")
                Result.failure(e)
            }
        }

    override suspend fun getCachedItems(itemIds: List<String>): List<LibraryItem> =
        withContext(Dispatchers.IO) {
            val (serverId, userId) = activeContext ?: return@withContext emptyList()
            if (itemIds.isEmpty()) return@withContext emptyList()
            try {
                audiobookshelfDao.getItemsByIds(serverId, userId.toString(), itemIds).map {
                    it.toLibraryItem()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to read cached items")
                emptyList()
            }
        }

    private suspend fun withLongestAsLibraryItem(stats: AbsYearStats): AbsYearStats {
        val longest = stats.longestAudiobookFinished ?: return stats
        val libraryItemId =
            try {
                fetchProgressList()?.firstOrNull { it.mediaItemId == longest.id }?.libraryItemId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Could not resolve the longest finished book")
                null
            }
        return if (libraryItemId != null) {
            stats.copy(longestAudiobookFinished = longest.copy(id = libraryItemId))
        } else {
            stats
        }
    }

    override suspend fun getListeningSessions(
        itemsPerPage: Int,
    ): Result<ListeningSessionsResponse> {
        return withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response = apiService.get().getListeningSessions(itemsPerPage = itemsPerPage)
                if (response.isSuccessful) {
                    Result.success(response.body() ?: ListeningSessionsResponse())
                } else {
                    Result.failure(
                        Exception("Failed to get listening sessions: ${response.code()}"),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error fetching listening sessions")
                Result.failure(e)
            }
        }
    }

    override suspend fun getItemListeningSessions(
        itemId: String,
        itemsPerPage: Int,
    ): Result<ListeningSessionsResponse> =
        withContext(Dispatchers.IO) {
            try {
                if (!canReachServer()) {
                    return@withContext Result.failure(Exception("No network connection"))
                }
                val response =
                    apiService.get().getItemListeningSessions(itemId, itemsPerPage = itemsPerPage)
                if (response.isSuccessful) {
                    Result.success(response.body() ?: ListeningSessionsResponse())
                } else {
                    Result.failure(Exception("Failed to get item sessions: ${response.code()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to get listening sessions for $itemId")
                Result.failure(e)
            }
        }

    override suspend fun getAuthor(authorId: String): Result<Author> =
        withContext(Dispatchers.IO) {
            cachedEnrichment("author_$authorId") {
                try {
                    if (!canReachServer()) {
                        return@cachedEnrichment Result.failure(Exception("No network connection"))
                    }
                    val response = apiService.get().getAuthor(authorId)
                    val body = response.body()
                    if (response.isSuccessful && body != null) {
                        Result.success(body)
                    } else {
                        Result.failure(Exception("Failed to get author: ${response.code()}"))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to get author $authorId")
                    Result.failure(e)
                }
            }
        }

    override suspend fun getFilteredLibraryItems(
        libraryId: String,
        filter: AbsItemFilter,
        limit: Int,
        collapseSeries: Boolean,
    ): Result<FilteredItemsResult> =
        withContext(Dispatchers.IO) {
            val cacheKey =
                "items_${libraryId}_${filter.group}_${filter.value}_${limit}_$collapseSeries"
            cachedEnrichment(cacheKey) {
                try {
                    if (!canReachServer()) {
                        return@cachedEnrichment Result.failure(Exception("No network connection"))
                    }
                    val response =
                        apiService
                            .get()
                            .getLibraryItems(
                                id = libraryId,
                                limit = limit,
                                page = 0,
                                filter = filter.encoded(),
                                minified = 1,
                                collapseseries = if (collapseSeries) 1 else null,
                            )
                    val body = response.body()
                    if (response.isSuccessful && body != null) {
                        Result.success(
                            FilteredItemsResult(
                                items = body.results,
                                total = body.total,
                            ),
                        )
                    } else {
                        Result.failure(Exception("Failed to get items: ${response.code()}"))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to get ${filter.group} items for ${filter.value}")
                    Result.failure(e)
                }
            }
        }

    override suspend fun getRandomUnfinishedItems(
        libraryIds: List<String>,
        limit: Int,
    ): Result<List<LibraryItem>> =
        withContext(Dispatchers.IO) {
            if (!canReachServer()) {
                return@withContext Result.failure(Exception("No network connection"))
            }
            val answers =
                libraryIds.map { id -> async { randomUnfinishedPage(id, limit) } }.awaitAll()
            val pages = answers.mapNotNull { it.getOrNull() }
            val waiting = pages.map { it.results.toMutableList() }
            val picked = mutableListOf<LibraryItem>()
            while (picked.size < limit) {
                val open = waiting.indices.filter { waiting[it].isNotEmpty() }
                if (open.isEmpty()) break
                var ticket = Random.nextInt(open.sumOf { pages[it].total.coerceAtLeast(1) })
                val index = open.first {
                    ticket -= pages[it].total.coerceAtLeast(1)
                    ticket < 0
                }
                picked += waiting[index].removeAt(0)
            }
            val error = answers.firstNotNullOfOrNull { it.exceptionOrNull() }
            if (picked.isEmpty() && error != null) Result.failure(error) else Result.success(picked)
        }

    private suspend fun randomUnfinishedPage(
        libraryId: String,
        limit: Int,
    ): Result<LibraryItemsResponse> =
        try {
            val response =
                apiService
                    .get()
                    .getLibraryItems(
                        id = libraryId,
                        limit = limit,
                        sort = "random",
                        filter = AbsItemFilter.NotFinished.encoded(),
                    )
            val body = response.body()
            if (response.isSuccessful && body != null) Result.success(body)
            else Result.failure(Exception("Failed to get random items: ${response.code()}"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to get random items from library $libraryId")
            Result.failure(e)
        }

    private fun AbsItemFilter.encoded(): String =
        group +
            "." +
            java.net.URLEncoder.encode(
                android.util.Base64.encodeToString(
                    value.toByteArray(),
                    android.util.Base64.NO_WRAP,
                ),
                "UTF-8",
            )

    private suspend fun <T : Any> cachedEnrichment(
        key: String,
        fetch: suspend () -> Result<T>,
    ): Result<T> {
        val (serverId, userId) =
            activeContext ?: return Result.failure(Exception("No active session"))
        val scopedKey = "${serverId}_${userId}_$key"
        val now = System.currentTimeMillis()
        enrichmentCache[scopedKey]?.let { entry ->
            if (now - entry.fetchedAt < ENRICHMENT_TTL_MS) {
                @Suppress("UNCHECKED_CAST")
                return Result.success(entry.value as T)
            }
        }
        return fetch().onSuccess { value ->
            if (enrichmentCache.size >= ENRICHMENT_CACHE_MAX_ENTRIES) {
                enrichmentCache.entries
                    .minByOrNull { it.value.fetchedAt }
                    ?.let { enrichmentCache.remove(it.key) }
            }
            enrichmentCache[scopedKey] = EnrichmentEntry(now, value)
        }
    }

    override suspend fun getAudibleRating(
        itemId: String,
        asin: String?,
        title: String,
        authorName: String?,
        allowNetwork: Boolean,
    ): Result<AudibleRating?> =
        withContext(Dispatchers.IO) {
            var cachedRating: AudibleRating? = null
            try {
                val context = currentActiveContext
                Timber.d(
                    "AudibleRating: initMonitoring itemId=$itemId asin=$asin title=$title context=$context",
                )
                val (serverId, userId) = context ?: return@withContext Result.success(null)

                val sevenDaysMs = 7 * 24 * 60 * 60 * 1000L
                val cached = audibleRatingDao.getRating(itemId, serverId, userId.toString())
                cachedRating = cached?.let {
                    AudibleRating(rating = it.rating, numRatings = it.numRatings, asin = it.asin)
                }
                if (
                    cached != null && (System.currentTimeMillis() - cached.fetchedAt) < sevenDaysMs
                ) {
                    Timber.d("AudibleRating: cache hit rating=${cached.rating}")
                    return@withContext Result.success(cachedRating)
                }
                if (!allowNetwork || !canReachServer()) {
                    return@withContext Result.success(cachedRating)
                }

                val resolvedAsin = asin ?: searchAsinFallback(title, authorName)
                Timber.d("AudibleRating: resolvedAsin=$resolvedAsin")
                resolvedAsin ?: return@withContext Result.success(cachedRating)

                val region =
                    Locale.getDefault().country.lowercase().let { if (it == "gb") "uk" else it }

                Timber.d("AudibleRating: fetching from Audnexus asin=$resolvedAsin region=$region")
                var response = audnexusApiService.getBook(resolvedAsin, region)

                if (!response.isSuccessful && region != "us") {
                    Timber.d(
                        "AudibleRating: Regional fetch failed (${response.code()}), falling back to region=us",
                    )
                    response = audnexusApiService.getBook(resolvedAsin, "us")
                }

                Timber.d(
                    "AudibleRating: Audnexus response code=${response.code()} body=${response.body()}",
                )
                if (!response.isSuccessful) return@withContext Result.success(cachedRating)

                val body = response.body() ?: return@withContext Result.success(cachedRating)
                val rating = body.rating?.toDoubleOrNull()?.takeIf { it > 0 }
                Timber.d("AudibleRating: rawRating=${body.rating} parsedRating=$rating")
                rating ?: return@withContext Result.success(cachedRating)

                audibleRatingDao.insertRating(
                    AudibleRatingEntity(
                        itemId = itemId,
                        jellyfinServerId = serverId,
                        jellyfinUserId = userId.toString(),
                        asin = resolvedAsin,
                        rating = rating,
                        numRatings = null,
                        fetchedAt = System.currentTimeMillis(),
                    ),
                )

                Timber.d("AudibleRating: success rating=$rating")
                Result.success(
                    AudibleRating(rating = rating, numRatings = null, asin = resolvedAsin),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to fetch Audible rating for $itemId")
                Result.success(cachedRating)
            }
        }

    private suspend fun searchAsinFallback(title: String, authorName: String?): String? {
        return try {
            val region =
                Locale.getDefault().country.lowercase().let { if (it == "gb") "uk" else it }
            val provider = if (region in AUDIBLE_PROVIDER_REGIONS) "audible.$region" else "audible"
            Timber.d(
                "AudibleRating: fallback search title=$title author=$authorName provider=$provider",
            )
            val response =
                apiService
                    .get()
                    .searchBooks(title = title, author = authorName, provider = provider)
            Timber.d(
                "AudibleRating: fallback response code=${response.code()} body=${response.body()}",
            )
            if (!response.isSuccessful) return null
            val asin = response.body()?.firstNotNullOfOrNull { it.asin?.takeIf(String::isNotBlank) }
            Timber.d("AudibleRating: fallback asin=$asin")
            asin
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "ABS cover search fallback failed for: $title")
            null
        }
    }

    private fun AudiobookshelfProgressEntity.toMediaProgress(): MediaProgress {
        return MediaProgress(
            id = id,
            libraryItemId = libraryItemId,
            episodeId = episodeId,
            duration = duration,
            progress = progress,
            currentTime = currentTime,
            isFinished = isFinished,
            lastUpdate = lastUpdate,
            startedAt = startedAt,
            finishedAt = finishedAt,
            hideFromContinueListening = hideFromContinueListening,
        )
    }
}
