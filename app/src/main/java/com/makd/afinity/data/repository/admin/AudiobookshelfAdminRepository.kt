package com.makd.afinity.data.repository.admin

import android.content.Context
import android.net.Uri
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.makd.afinity.data.models.admin.ServerFolder
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_BOOK
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.AbsApiKey
import com.makd.afinity.data.models.audiobookshelf.AbsAuthorChangeResponse
import com.makd.afinity.data.models.audiobookshelf.AbsBackup
import com.makd.afinity.data.models.audiobookshelf.AbsBackupFileException
import com.makd.afinity.data.models.audiobookshelf.AbsBackupJob
import com.makd.afinity.data.models.audiobookshelf.AbsBackupSetup
import com.makd.afinity.data.models.audiobookshelf.AbsBackupsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsBatchMatchRequest
import com.makd.afinity.data.models.audiobookshelf.AbsCachePart
import com.makd.afinity.data.models.audiobookshelf.AbsChangePasswordRequest
import com.makd.afinity.data.models.audiobookshelf.AbsChapterBook
import com.makd.afinity.data.models.audiobookshelf.AbsChapterPayload
import com.makd.afinity.data.models.audiobookshelf.AbsChapterRules
import com.makd.afinity.data.models.audiobookshelf.AbsChapterSaveResult
import com.makd.afinity.data.models.audiobookshelf.AbsChapterSearchResult
import com.makd.afinity.data.models.audiobookshelf.AbsChaptersRequest
import com.makd.afinity.data.models.audiobookshelf.AbsCoverQuery
import com.makd.afinity.data.models.audiobookshelf.AbsCoverSearchEvent
import com.makd.afinity.data.models.audiobookshelf.AbsCreateUserRequest
import com.makd.afinity.data.models.audiobookshelf.AbsCreatedLibrary
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteEpisodesRequest
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteResult
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteSessionsRequest
import com.makd.afinity.data.models.audiobookshelf.AbsEditableItem
import com.makd.afinity.data.models.audiobookshelf.AbsEmailSettings
import com.makd.afinity.data.models.audiobookshelf.AbsEncodeOptions
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownload
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloadEvent
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloads
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeReference
import com.makd.afinity.data.models.audiobookshelf.AbsEreader
import com.makd.afinity.data.models.audiobookshelf.AbsEreaderAccess
import com.makd.afinity.data.models.audiobookshelf.AbsEreaderNameTakenException
import com.makd.afinity.data.models.audiobookshelf.AbsEreadersRequest
import com.makd.afinity.data.models.audiobookshelf.AbsFeedEpisode
import com.makd.afinity.data.models.audiobookshelf.AbsFeedTarget
import com.makd.afinity.data.models.audiobookshelf.AbsFileTag
import com.makd.afinity.data.models.audiobookshelf.AbsGeneralSettings
import com.makd.afinity.data.models.audiobookshelf.AbsImageFile
import com.makd.afinity.data.models.audiobookshelf.AbsItemAudio
import com.makd.afinity.data.models.audiobookshelf.AbsItemFile
import com.makd.afinity.data.models.audiobookshelf.AbsItemFiles
import com.makd.afinity.data.models.audiobookshelf.AbsItemFilesInUseException
import com.makd.afinity.data.models.audiobookshelf.AbsItemIdsRequest
import com.makd.afinity.data.models.audiobookshelf.AbsItemScanResult
import com.makd.afinity.data.models.audiobookshelf.AbsItemShare
import com.makd.afinity.data.models.audiobookshelf.AbsLibraryFormOptions
import com.makd.afinity.data.models.audiobookshelf.AbsLibraryOrderEntry
import com.makd.afinity.data.models.audiobookshelf.AbsLogLevels
import com.makd.afinity.data.models.audiobookshelf.AbsLogLine
import com.makd.afinity.data.models.audiobookshelf.AbsMailServer
import com.makd.afinity.data.models.audiobookshelf.AbsMatchQuery
import com.makd.afinity.data.models.audiobookshelf.AbsMatchResult
import com.makd.afinity.data.models.audiobookshelf.AbsMatchRules
import com.makd.afinity.data.models.audiobookshelf.AbsMediaShare
import com.makd.afinity.data.models.audiobookshelf.AbsMetadataProvider
import com.makd.afinity.data.models.audiobookshelf.AbsNarrator
import com.makd.afinity.data.models.audiobookshelf.AbsNewApiKey
import com.makd.afinity.data.models.audiobookshelf.AbsNewMediaShare
import com.makd.afinity.data.models.audiobookshelf.AbsNewMetadataProvider
import com.makd.afinity.data.models.audiobookshelf.AbsNewPodcast
import com.makd.afinity.data.models.audiobookshelf.AbsNewRssFeed
import com.makd.afinity.data.models.audiobookshelf.AbsNewUser
import com.makd.afinity.data.models.audiobookshelf.AbsNotification
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationDraft
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationLimits
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationSettings
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsOnlySignInMethodException
import com.makd.afinity.data.models.audiobookshelf.AbsPathTakenException
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastFeedPodcast
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastFeedRequest
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastListEntry
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastListException
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastResult
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastTitle
import com.makd.afinity.data.models.audiobookshelf.AbsRenameGenreRequest
import com.makd.afinity.data.models.audiobookshelf.AbsRenameTagRequest
import com.makd.afinity.data.models.audiobookshelf.AbsRequestException
import com.makd.afinity.data.models.audiobookshelf.AbsRssFeed
import com.makd.afinity.data.models.audiobookshelf.AbsSearchProvider
import com.makd.afinity.data.models.audiobookshelf.AbsSendEbookRequest
import com.makd.afinity.data.models.audiobookshelf.AbsSeriesDetails
import com.makd.afinity.data.models.audiobookshelf.AbsServerLog
import com.makd.afinity.data.models.audiobookshelf.AbsServerTotals
import com.makd.afinity.data.models.audiobookshelf.AbsServerYear
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsSessionQuery
import com.makd.afinity.data.models.audiobookshelf.AbsSessionSort
import com.makd.afinity.data.models.audiobookshelf.AbsSessionsPage
import com.makd.afinity.data.models.audiobookshelf.AbsSignInSettings
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.audiobookshelf.AbsTermChange
import com.makd.afinity.data.models.audiobookshelf.AbsTermChangeResponse
import com.makd.afinity.data.models.audiobookshelf.AbsTermKind
import com.makd.afinity.data.models.audiobookshelf.AbsTestResult
import com.makd.afinity.data.models.audiobookshelf.AbsTooManyEpisodesException
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.models.audiobookshelf.AbsUpdatedResponse
import com.makd.afinity.data.models.audiobookshelf.AbsUploadFile
import com.makd.afinity.data.models.audiobookshelf.AbsUploadItem
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.models.audiobookshelf.AbsUserAccess
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.models.audiobookshelf.BookChapter
import com.makd.afinity.data.models.audiobookshelf.FilterDataResponse
import com.makd.afinity.data.models.audiobookshelf.Folder
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.LibraryStats
import com.makd.afinity.data.models.audiobookshelf.ListeningStats
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import com.makd.afinity.data.models.audiobookshelf.coverFileExtension
import com.makd.afinity.data.models.audiobookshelf.hasEbooks
import com.makd.afinity.data.models.audiobookshelf.isNameTaken
import com.makd.afinity.data.models.audiobookshelf.isPodcastList
import com.makd.afinity.data.models.audiobookshelf.isTooLargeToSend
import com.makd.afinity.data.models.audiobookshelf.toChapterBook
import com.makd.afinity.data.models.audiobookshelf.toDownloadRequest
import com.makd.afinity.data.models.audiobookshelf.toDownloads
import com.makd.afinity.data.models.audiobookshelf.toEditableItem
import com.makd.afinity.data.models.audiobookshelf.toFeedEpisode
import com.makd.afinity.data.models.audiobookshelf.toFileTags
import com.makd.afinity.data.models.audiobookshelf.toItemFiles
import com.makd.afinity.data.models.audiobookshelf.toMatchResults
import com.makd.afinity.data.models.audiobookshelf.toPodcastResults
import com.makd.afinity.data.models.audiobookshelf.toRequest
import com.makd.afinity.data.models.audiobookshelf.toResult
import com.makd.afinity.data.models.audiobookshelf.toScanResult
import com.makd.afinity.data.models.audiobookshelf.toSetup
import com.makd.afinity.data.models.audiobookshelf.withEreader
import com.makd.afinity.data.network.AudiobookshelfApiService
import com.makd.afinity.data.paging.AbsSessionsPagingSource
import com.makd.afinity.data.repository.AudiobookshelfAccount
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsGenreRowsStore
import com.makd.afinity.data.websocket.AbsAdminEvent
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.data.websocket.WebSocketState
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.di.AudiobookshelfTransfer
import com.makd.afinity.util.NetworkConnectivityMonitor
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.Cookie
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import timber.log.Timber

private const val STOP_TIMEOUT_MS = 5_000L
private const val SERVER_MESSAGE_MAX_CHARS = 300
private const val LISTENING_WINDOW_MS = 90_000L
private const val SESSIONS_PAGE_SIZE = 50
private const val ISSUES_FILTER = "issues"
private const val TITLE_SORT = "media.metadata.title"
private const val NO_LIMIT = 0
private const val SORTING_IGNORE_PREFIX = "sortingIgnorePrefix"
private const val MAX_UNCHANGED_CHECKS = 6
private const val REFRESH_TOKEN_COOKIE = "refresh_token"
private const val COVER_URL_KEY = "url"
private const val COVER_PART = "cover"
private const val DUPLICATE_EREADER_MESSAGE = "Duplicate \"name\""
private val AUTHOR_ASIN = Regex("[A-Z0-9]{10}")
private val LAST_MINUTE_OF_DAY = LocalTime.of(23, 59)
private const val BACKUP_FILE_EXTENSION = ".audiobookshelf"
private const val MAX_FAILED_BACKUP_CHECKS = 6
private val BACKUP_CHECK_INTERVAL = 5.seconds
private val CREATE_CONFIRM_TIME = 10.minutes
private val UPLOAD_CONFIRM_TIME = 30.seconds
private val RESTORE_CONFIRM_TIME = 5.minutes
private val TERM_CONFIRM_TIME = 2.minutes
private val TERM_CHECK_INTERVAL = 5.seconds
private val DISCONNECTED_POLL_INTERVAL = 10.seconds
private val SESSION_POLL_INTERVAL = 10.seconds
private val CONTENT_SETTLE_TIME = 2.seconds
private val REMOVAL_CHECK_INTERVAL = 5.seconds
private val GENERIC_SERVER_MESSAGES =
    setOf(
        "Bad Request",
        "Unauthorized",
        "Forbidden",
        "Not Found",
        "Conflict",
        "Internal Server Error",
    )

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@Singleton
class AudiobookshelfAdminRepository
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val apiService: Lazy<AudiobookshelfApiService>,
    @param:AudiobookshelfTransfer private val transferService: Lazy<AudiobookshelfApiService>,
    private val socketManager: AudiobookshelfSocketManager,
    private val preferencesRepository: PreferencesRepository,
    private val networkConnectivityMonitor: NetworkConnectivityMonitor,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val genreRowsStore: AbsGenreRowsStore,
    @param:ApplicationScope private val scope: CoroutineScope,
) : AbsAdminRepository {

    @Volatile private var tasksOwner: String? = null
    @Volatile private var sessionsOwner: String? = null
    @Volatile private var usersOwner: String? = null
    @Volatile private var librariesOwner: String? = null

    private val refreshRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val adminUserId: Flow<String?> =
        audiobookshelfRepository.currentAccount
            .map { account -> account?.takeIf { it.isAdmin == true }?.absUserId }
            .distinctUntilChanged()

    override val tasks: StateFlow<Result<List<AbsTask>>?> =
        adminUserId
            .flatMapLatest { userId -> if (userId == null) flowOf(null) else observeTasks(userId) }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    override val itemFilesTask: Flow<AbsTask?> =
        tasks
            .map { result -> result?.getOrNull()?.firstOrNull { it.usesItemFiles } }
            .distinctUntilChangedBy { it?.id }

    override val openSessions: StateFlow<Result<List<AbsSession>>?> =
        adminUserId
            .flatMapLatest { userId ->
                if (userId == null) flowOf(null) else observeOpenSessions(userId)
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    override val users: StateFlow<Result<List<AbsUser>>?> =
        adminUserId
            .flatMapLatest { userId -> if (userId == null) flowOf(null) else observeUsers(userId) }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    override val libraries: StateFlow<Result<List<Library>>?> =
        adminUserId
            .flatMapLatest { userId ->
                if (userId == null) flowOf(null) else observeLibraries(userId)
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _removingLibraryIds = MutableStateFlow<Set<String>>(emptySet())
    override val removingLibraryIds: StateFlow<Set<String>> = _removingLibraryIds.asStateFlow()

    override val contentChanges: Flow<Unit> =
        merge(
                socketManager.events.filter { it is AbsSocketEvent.ItemsChanged }.map {},
                socketManager.adminEvents.filter { it == AbsAdminEvent.LibrariesChanged }.map {},
            )
            .debounce(CONTENT_SETTLE_TIME)

    private val _backupJob = MutableStateFlow<AbsBackupJob?>(null)
    override val backupJob: StateFlow<AbsBackupJob?> = _backupJob.asStateFlow()

    private val _termChange = MutableStateFlow<AbsTermChange?>(null)
    override val termChange: StateFlow<AbsTermChange?> = _termChange.asStateFlow()

    override val metadataProviderChanges: Flow<Unit> =
        socketManager.adminEvents.filter { it == AbsAdminEvent.MetadataProvidersChanged }.map {}

    override val feedChanges: Flow<Unit> =
        socketManager.events.filter { it is AbsSocketEvent.FeedChanged }.map {}

    @OptIn(FlowPreview::class)
    override val authorChanges: Flow<Unit> =
        socketManager.events
            .filter { it == AbsSocketEvent.AuthorsChanged }
            .map {}
            .debounce(CONTENT_SETTLE_TIME)

    private val notificationEdits = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val notificationChanges: Flow<Unit> =
        merge(
            socketManager.adminEvents.filter { it == AbsAdminEvent.NotificationsChanged }.map {},
            notificationEdits,
        )

    private val emailEdits = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val emailChanges: Flow<Unit> =
        merge(
            socketManager.adminEvents.filter { it == AbsAdminEvent.EreadersChanged }.map {},
            emailEdits,
        )

    override val failedEpisodeDownloads: Flow<AbsEpisodeDownload> =
        socketManager.episodeDownloads
            .filterIsInstance<AbsEpisodeDownloadEvent.Finished>()
            .map { it.download }
            .filter { it.hasFailed }

    override val serverResyncs: Flow<Unit> = channelFlow {
        launch { socketManager.keepConnected() }
        socketManager.adminEvents.filter { it == AbsAdminEvent.Resync }.collect { send(Unit) }
    }

    override val isLive: Flow<Boolean> =
        socketManager.connectionState.map { it == WebSocketState.CONNECTED }.distinctUntilChanged()

    override val serverLogLines: Flow<AbsLogLine> = channelFlow {
        launch(start = CoroutineStart.UNDISPATCHED) {
            socketManager.logLines.collect { send(it) }
        }
        launch { socketManager.keepConnected() }
        socketManager.followLog()
    }

    override fun refresh() {
        refreshRequests.tryEmit(Unit)
    }

    override fun cancelScan(libraryId: String): Boolean = socketManager.cancelScan(libraryId)

    override suspend fun getServerTotals(): Result<AbsServerTotals> = request {
        it.getLibraries()
    }
        .mapCatching { response ->
            coroutineScope {
                val libraries =
                    response.libraries
                        .map { library ->
                            async {
                                val stats = request { it.getLibraryStats(library.id) }.getOrThrow()
                                library.mediaType to stats
                            }
                        }
                        .awaitAll()
                AbsServerTotals(
                    books = libraries.itemCount(ABS_MEDIA_TYPE_BOOK),
                    podcasts = libraries.itemCount(ABS_MEDIA_TYPE_PODCAST),
                    durationSeconds = libraries.sumOf { (_, stats) -> stats.totalDuration ?: 0.0 },
                    sizeBytes = libraries.sumOf { (_, stats) -> stats.totalSize ?: 0L },
                )
            }
        }
        .onFailure { if (it is CancellationException) throw it }

    private fun List<Pair<String, LibraryStats>>.itemCount(mediaType: String): Int =
        filter { (type, _) ->
            type == mediaType
        }
        .sumOf { (_, stats) -> stats.totalItems ?: 0 }

    override fun getSessionsPaging(query: AbsSessionQuery): Flow<PagingData<AbsSession>> =
        Pager(
                config =
                    PagingConfig(
                        pageSize = SESSIONS_PAGE_SIZE,
                        enablePlaceholders = false,
                        initialLoadSize = SESSIONS_PAGE_SIZE,
                    ),
            ) {
                AbsSessionsPagingSource { page ->
                    request { api ->
                        api.getSessions(
                            page = page,
                            itemsPerPage = SESSIONS_PAGE_SIZE,
                            sort = query.sort.key,
                            descending = if (query.descending) 1 else null,
                            userId = query.userId,
                        )
                    }
                }
            }
            .flow

    override suspend fun getUser(userId: String): Result<AbsUser> = request { it.getUser(userId) }

    override suspend fun getUserListeningStats(userId: String): Result<ListeningStats> = request {
        it.getUserListeningStats(userId)
    }

    override suspend fun getLatestSession(userId: String): Result<AbsSessionsPage> = request {
        it.getSessions(
            page = 0,
            itemsPerPage = 1,
            sort = AbsSessionSort.LAST_UPDATE.key,
            descending = 1,
            userId = userId,
        )
    }

    override suspend fun getLibraries(): Result<List<Library>> = request {
        it.getLibraries()
    }
        .map { it.libraries }

    override suspend fun scanLibrary(libraryId: String): Result<Unit> = request {
        it.scanLibrary(libraryId)
    }

    override suspend fun getMatchRules(library: Library): Result<AbsMatchRules> = coroutineScope {
        val providers = async { request { it.getSearchProviders() } }
        request { it.authorize() }
            .map { response ->
                val providerKey = library.provider.orEmpty()
                AbsMatchRules(
                    providerName =
                        providers
                            .await()
                            .getOrNull()
                            ?.providers
                            ?.books
                            ?.firstOrNull { it.value == providerKey }
                            ?.text ?: providerKey,
                    replacesDetails = response.serverSettings?.scannerPreferMatchedMetadata == true,
                    skipsAsin = library.settings?.skipMatchingMediaWithAsin == true,
                    skipsIsbn = library.settings?.skipMatchingMediaWithIsbn == true,
                )
            }
    }

    override suspend fun matchLibrary(libraryId: String): Result<Unit> = request {
        it.matchLibrary(libraryId)
    }

    override suspend fun reorderLibraries(libraryIds: List<String>): Result<Unit> =
        scope
            .async {
                val used =
                    libraries.value
                        ?.getOrNull()
                        .orEmpty()
                        .filter { it.id in libraryIds }
                        .mapNotNull { it.displayOrder }
                        .distinct()
                        .sorted()
                val positions =
                    if (used.size == libraryIds.size) used else List(libraryIds.size) { it + 1 }
                val order =
                    libraryIds.zip(positions) { id, position -> AbsLibraryOrderEntry(id, position) }
                request { it.setLibraryOrder(order) }.map {}.onSuccess { onLibrariesEdited() }
            }
            .await()

    override suspend fun getGeneralSettings(): Result<AbsGeneralSettings> = coroutineScope {
        val providers = async { request { it.getSearchProviders() } }
        request { it.authorize() }
            .mapCatching { response ->
                AbsGeneralSettings(
                    settings = checkNotNull(response.serverSettings),
                    coverProviders = providers.await().getOrThrow().providers.bookCovers,
                )
            }
            .onFailure { if (it is CancellationException) throw it }
    }

    override suspend fun updateGeneralSettings(
        changes: JsonObject,
        sortingPrefixes: List<String>?,
    ): Result<Unit> =
        scope
            .async {
                val saved =
                    if (changes.isEmpty()) {
                        Result.success(Unit)
                    } else {
                        request { it.updateServerSettings(changes) }
                    }
                val result =
                    if (sortingPrefixes == null || saved.isFailure) saved
                    else saveSortingPrefixes(sortingPrefixes)
                if (sortingPrefixes != null || SORTING_IGNORE_PREFIX in changes) {
                    audiobookshelfRepository.onSortingRulesChanged()
                }
                result
            }
            .await()

    private suspend fun saveSortingPrefixes(prefixes: List<String>): Result<Unit> {
        val request = buildJsonObject {
            putJsonArray("sortingPrefixes") { prefixes.forEach { add(it) } }
        }
        val result = request { it.updateSortingPrefixes(request) }
        if (result.exceptionOrNull() !is InterruptedIOException) return result
        val current = request { it.authorize() }.getOrNull()?.serverSettings?.sortingPrefixes
        return if (current?.toSet() == prefixes.toSet()) Result.success(Unit) else result
    }

    override suspend fun getServerLog(): Result<AbsServerLog> = coroutineScope {
        val account = async { request { it.authorize() } }
        request { it.getLoggerData() }
            .mapCatching { response ->
                val settings = checkNotNull(account.await().getOrThrow().serverSettings)
                AbsServerLog(
                    lines = response.currentDailyLogs,
                    level = settings.logLevel ?: AbsLogLevels.INFO,
                )
            }
            .onFailure { if (it is CancellationException) throw it }
    }

    override suspend fun setLogLevel(level: Int): Result<Unit> = request {
        it.updateServerSettings(buildJsonObject { put("logLevel", level) })
    }

    override suspend fun clearCache(part: AbsCachePart): Result<Unit> =
        scope
            .async<Result<Unit>> {
                checkItemFilesUnused().onFailure {
                    return@async Result.failure(it)
                }
                val answer =
                    request(transferService) {
                        when (part) {
                            AbsCachePart.ALL -> it.purgeCache()
                            AbsCachePart.ITEM_FILES -> it.purgeItemsCache()
                        }
                    }
                val lostAnswer = answer.exceptionOrNull()?.takeIf { it.isLostAnswer() }
                if (lostAnswer == null) answer
                else Result.failure(AbsUnconfirmedException(lostAnswer))
            }
            .await()

    private suspend fun checkItemFilesUnused(): Result<Unit> = request {
        it.getTasks()
    }
        .mapCatching { response ->
            if (response.tasks.any { it.usesItemFiles }) throw AbsItemFilesInUseException()
        }

    override suspend fun getApiKeys(): Result<List<AbsApiKey>> = request {
        it.getApiKeys()
    }
        .map { it.apiKeys }

    override suspend fun createApiKey(key: AbsNewApiKey): Result<AbsApiKey> {
        val knownIds =
            getApiKeys()
                .getOrElse {
                    return Result.failure(it)
                }
                .map { it.id }
                .toSet()
        val body = buildJsonObject {
            put("name", key.name)
            put("userId", key.userId)
            put("isActive", key.isActive)
            key.lastDay?.let { put("expiresIn", secondsUntilEndOf(it)) }
        }
        val answer = request { it.createApiKey(body) }.map { it.apiKey }
        val lostAnswer = answer.exceptionOrNull()?.takeIf { it.isLostAnswer() } ?: return answer
        val wasCreated =
            getApiKeys().getOrNull().orEmpty().any { it.id !in knownIds && it.name == key.name }
        return if (wasCreated) Result.failure(AbsUnconfirmedException(lostAnswer)) else answer
    }

    override suspend fun updateApiKey(
        keyId: String,
        userId: String?,
        isActive: Boolean?,
    ): Result<Unit> = request {
        it.updateApiKey(
            keyId,
            buildJsonObject {
                userId?.let { id -> put("userId", id) }
                isActive?.let { isOn -> put("isActive", isOn) }
            },
        )
    }

    override suspend fun deleteApiKey(keyId: String): Result<Unit> = request {
        it.deleteApiKey(keyId)
    }

    private fun secondsUntilEndOf(day: LocalDate): Long =
        ChronoUnit.SECONDS.between(
                Instant.now(),
                day.atTime(LAST_MINUTE_OF_DAY).atZone(ZoneId.systemDefault()).toInstant(),
            )
            .coerceAtLeast(1L)

    override suspend fun getMetadataProviders(): Result<List<AbsMetadataProvider>> = request {
        it.getMetadataProviders()
    }
        .map { it.providers }

    override suspend fun addMetadataProvider(provider: AbsNewMetadataProvider): Result<Unit> {
        val knownIds =
            getMetadataProviders()
                .getOrElse {
                    return Result.failure(it)
                }
                .map { it.id }
                .toSet()
        val body = buildJsonObject {
            put("name", provider.name)
            put("url", provider.address)
            put("mediaType", ABS_MEDIA_TYPE_BOOK)
            provider.authorization?.let { put("authHeaderValue", it) }
        }
        val answer = request { it.addMetadataProvider(body) }
        val lostAnswer = answer.exceptionOrNull()?.takeIf { it.isLostAnswer() } ?: return answer
        val current =
            getMetadataProviders().getOrElse {
                return Result.failure(AbsUnconfirmedException(lostAnswer))
            }
        val wasAdded = current.any {
            it.id !in knownIds && it.name == provider.name && it.address == provider.address
        }
        return if (wasAdded) Result.success(Unit) else answer
    }

    override suspend fun removeMetadataProvider(providerId: String): Result<Unit> {
        val answer = request { it.removeMetadataProvider(providerId) }
        val error = answer.exceptionOrNull() ?: return answer
        val isGone =
            when {
                error.isLostAnswer() ->
                    getMetadataProviders()
                        .getOrElse {
                            return Result.failure(AbsUnconfirmedException(error))
                        }
                        .none { it.id == providerId }
                else -> (error as? AbsRequestException)?.status == HttpURLConnection.HTTP_NOT_FOUND
            }
        return if (isGone) Result.success(Unit) else answer
    }

    override suspend fun getFeeds(): Result<List<AbsRssFeed>> = request {
        it.getFeeds()
    }
        .map { it.feeds }

    override suspend fun getSeriesFeed(libraryId: String, seriesId: String): Result<AbsRssFeed?> =
        request {
            it.getSeriesFeed(libraryId, seriesId)
        }
        .map { it.rssFeed }

    override suspend fun openFeed(
        target: AbsFeedTarget,
        feed: AbsNewRssFeed,
    ): Result<AbsRssFeed> {
        val body = buildJsonObject {
            put("serverAddress", feed.serverAddress)
            put("slug", feed.slug)
            putJsonObject("metadataDetails") {
                put("preventIndexing", feed.isHidden)
                put("ownerName", feed.ownerName)
                put("ownerEmail", feed.ownerEmail)
            }
        }
        val answer = request { it.openFeed(target.kind.path, target.id, body) }.map { it.feed }
        val lostAnswer = answer.exceptionOrNull()?.takeIf { it.isLostAnswer() } ?: return answer
        val opened =
            getFeeds().getOrNull().orEmpty().firstOrNull {
                it.entityId == target.id && it.slug == feed.slug
            }
        return if (opened != null) Result.success(opened)
        else Result.failure(AbsUnconfirmedException(lostAnswer))
    }

    override suspend fun closeFeed(feedId: String): Result<Unit> {
        val answer = request { it.closeFeed(feedId) }
        val error = answer.exceptionOrNull() ?: return answer
        val isGone =
            when {
                error.isLostAnswer() ->
                    getFeeds()
                        .getOrElse {
                            return Result.failure(AbsUnconfirmedException(error))
                        }
                        .none { it.id == feedId }
                else -> (error as? AbsRequestException)?.status == HttpURLConnection.HTTP_NOT_FOUND
            }
        return if (isGone) Result.success(Unit) else answer
    }

    override suspend fun getNotifications(): Result<AbsNotificationsResponse> = request {
        it.getNotifications()
    }

    override suspend fun changeNotificationLimits(
        change: (AbsNotificationLimits) -> AbsNotificationLimits,
    ): Result<Unit> {
        val current =
            getNotifications()
                .getOrElse {
                    return Result.failure(it)
                }
                .settings
                .toLimits()
        val wanted = change(current)
        val body = buildJsonObject {
            put("appriseApiUrl", wanted.appriseAddress.ifBlank { null })
            put("maxFailedAttempts", wanted.maxFailedTries)
            put("maxNotificationQueue", wanted.maxQueue)
        }
        return request { it.updateNotificationSettings(body) }
            .confirmedByNotifications { it.toLimits() == wanted }
    }

    override suspend fun createNotification(notification: AbsNotificationDraft): Result<Unit> {
        val knownIds =
            getNotifications()
                .getOrElse {
                    return Result.failure(it)
                }
                .settings
                .notifications
                .map { it.id }
                .toSet()
        val body = buildJsonObject { putChanges(from = null, to = notification) }
        return request { it.createNotification(body) }
            .confirmedByNotifications { settings ->
                settings.notifications.any { it.id !in knownIds && it.toDraft() == notification }
            }
    }

    override suspend fun updateNotification(
        notificationId: String,
        from: AbsNotificationDraft,
        to: AbsNotificationDraft,
    ): Result<Unit> {
        val body = buildJsonObject {
            put("id", notificationId)
            putChanges(from, to)
        }
        return request { it.updateNotification(notificationId, body) }
            .confirmedByNotifications { settings ->
                settings.notifications.firstOrNull { it.id == notificationId }?.toDraft() == to
            }
    }

    override suspend fun deleteNotification(notificationId: String): Result<Unit> {
        val answer = request { it.deleteNotification(notificationId) }
        val isGone =
            (answer.exceptionOrNull() as? AbsRequestException)?.status ==
                HttpURLConnection.HTTP_NOT_FOUND
        return (if (isGone) Result.success(Unit) else answer).confirmedByNotifications { settings ->
            settings.notifications.none { it.id == notificationId }
        }
    }

    override suspend fun testNotification(notificationId: String): Result<AbsTestResult> {
        val answer = request { it.testNotification(notificationId) }
        val error = answer.exceptionOrNull() ?: return Result.success(AbsTestResult.SENT)
        return when {
            error.isLostAnswer() -> Result.failure(AbsUnconfirmedException(error))
            (error as? AbsRequestException)?.status == HttpURLConnection.HTTP_INTERNAL_ERROR ->
                Result.success(AbsTestResult.REFUSED)
            else -> Result.failure(error)
        }
    }

    override suspend fun fireTestEvent(
        notificationId: String,
        shouldFail: Boolean,
    ): Result<AbsTestResult> {
        val before =
            findNotification(notificationId).getOrElse {
                return Result.failure(it)
            }
        val answer = request { it.fireTestEvent(if (shouldFail) 1 else 0) }
        answer.exceptionOrNull()?.let { error ->
            return Result.failure(
                if (error.isLostAnswer()) AbsUnconfirmedException(error) else error,
            )
        }
        val after =
            findNotification(notificationId).getOrElse {
                return Result.failure(AbsUnconfirmedException(it))
            }
        notificationEdits.tryEmit(Unit)
        return Result.success(
            when {
                after?.lastFiredAt == before?.lastFiredAt -> AbsTestResult.WAITING
                after?.lastAttemptFailed == true -> AbsTestResult.REFUSED
                else -> AbsTestResult.SENT
            },
        )
    }

    private suspend fun findNotification(notificationId: String): Result<AbsNotification?> =
        getNotifications().map { response ->
            response.settings.notifications.firstOrNull { it.id == notificationId }
        }

    private suspend fun Result<Unit>.confirmedByNotifications(
        isDone: (AbsNotificationSettings) -> Boolean,
    ): Result<Unit> {
        val lostAnswer = exceptionOrNull()?.takeIf { it.isLostAnswer() }
        val result =
            if (lostAnswer == null) {
                this
            } else {
                val current =
                    getNotifications().getOrElse {
                        return Result.failure(AbsUnconfirmedException(lostAnswer))
                    }
                if (isDone(current.settings)) Result.success(Unit) else this
            }
        if (result.isSuccess) notificationEdits.tryEmit(Unit)
        return result
    }

    private fun JsonObjectBuilder.putChanges(
        from: AbsNotificationDraft?,
        to: AbsNotificationDraft,
    ) {
        if (from?.eventName != to.eventName) put("eventName", to.eventName)
        if (from?.addresses != to.addresses) {
            putJsonArray("urls") { to.addresses.forEach { add(it) } }
        }
        if (from?.title != to.title) put("titleTemplate", to.title)
        if (from?.body != to.body) put("bodyTemplate", to.body)
        if (from?.isEnabled != to.isEnabled) put("enabled", to.isEnabled)
    }

    override suspend fun getEmailSettings(): Result<AbsEmailSettings> = request {
        it.getEmailSettings()
    }
        .map { it.settings }

    override suspend fun updateMailServer(from: AbsMailServer, to: AbsMailServer): Result<Unit> {
        val body = buildJsonObject { putChanges(from, to) }
        val answer = request { it.updateEmailSettings(body) }
        val lostAnswer = answer.exceptionOrNull()?.takeIf { it.isLostAnswer() }
        val result =
            if (lostAnswer == null) {
                answer
            } else {
                val current =
                    getEmailSettings()
                        .getOrElse {
                            return Result.failure(AbsUnconfirmedException(lostAnswer))
                        }
                        .mailServer
                if (current == to) Result.success(Unit) else answer
            }
        if (result.isSuccess) emailEdits.tryEmit(Unit)
        return result
    }

    private fun JsonObjectBuilder.putChanges(from: AbsMailServer, to: AbsMailServer) {
        if (from.host != to.host) put("host", to.host.ifBlank { null })
        if (from.port != to.port) put("port", to.port)
        if (from.isSecure != to.isSecure) put("secure", to.isSecure)
        if (from.refusesUntrusted != to.refusesUntrusted) {
            put("rejectUnauthorized", to.refusesUntrusted)
        }
        if (from.username != to.username) put("user", to.username.ifBlank { null })
        if (from.password != to.password) put("pass", to.password.ifEmpty { null })
        if (from.fromAddress != to.fromAddress) {
            put("fromAddress", to.fromAddress.ifBlank { null })
        }
        if (from.testAddress != to.testAddress) {
            put("testAddress", to.testAddress.ifBlank { null })
        }
    }

    override suspend fun sendTestEmail(): Result<Unit> =
        request(transferService) { it.sendTestEmail() }.orUnconfirmed()

    override suspend fun sendEbook(itemId: String, ereaderName: String): Result<Unit> =
        request(transferService) { it.sendEbook(AbsSendEbookRequest(itemId, ereaderName)) }
            .orUnconfirmed()

    private fun Result<Unit>.orUnconfirmed(): Result<Unit> =
        exceptionOrNull()
            ?.takeIf { it.isLostAnswer() }
            ?.let { Result.failure(AbsUnconfirmedException(it)) } ?: this

    override suspend fun getSignInSettings(): Result<AbsSignInSettings> = request {
        it.getSignInSettings()
    }

    override suspend fun updateSignInSettings(
        allowsPassword: Boolean?,
        message: String?,
    ): Result<Unit> {
        val latest =
            getSignInSettings().getOrElse {
                return Result.failure(it)
            }
        val methods = allowsPassword?.let(latest::methodsWith)
        if (methods?.isEmpty() == true) return Result.failure(AbsOnlySignInMethodException())
        val body = buildJsonObject {
            if (methods != null) {
                putJsonArray("authActiveAuthMethods") { methods.forEach { add(it) } }
            }
            if (message != null) {
                put("authLoginCustomMessage", latest.customMessageWith(message))
            }
        }
        val answer = request { it.updateSignInSettings(body) }
        val lostAnswer = answer.exceptionOrNull()?.takeIf { it.isLostAnswer() } ?: return answer
        val current = getSignInSettings().getOrNull()
        val isSaved =
            current != null &&
                (allowsPassword == null || current.allowsPassword == allowsPassword) &&
                (message == null || current.message == message)
        return if (isSaved) Result.success(Unit)
        else Result.failure(AbsUnconfirmedException(lostAnswer))
    }

    override suspend fun saveEreader(replacedName: String?, ereader: AbsEreader): Result<Unit> {
        val latest =
            getEmailSettings()
                .getOrElse {
                    return Result.failure(it)
                }
                .ereaders
        if (latest.isNameTaken(ereader.name, ownName = replacedName)) {
            return Result.failure(AbsEreaderNameTakenException())
        }
        return updateEreaders(latest.withEreader(replacedName, ereader))
    }

    override suspend fun removeEreader(name: String): Result<Unit> {
        val latest =
            getEmailSettings()
                .getOrElse {
                    return Result.failure(it)
                }
                .ereaders
        return updateEreaders(latest.filterNot { it.name == name })
    }

    private suspend fun updateEreaders(wanted: List<AbsEreader>): Result<Unit> = request {
        it.updateEreaders(AbsEreadersRequest(wanted))
    }
        .map { it.ereaders }
        .confirmedEreaders(wanted) { getEmailSettings().map { it.ereaders } }
        .onSuccess { ereaders ->
            audiobookshelfRepository.applyEreaders(ereaders)
            emailEdits.tryEmit(Unit)
        }
        .map {}

    override suspend fun saveOwnEreader(
        replacedName: String?,
        name: String,
        email: String,
    ): Result<Unit> {
        val account =
            audiobookshelfRepository.refreshCurrentAccount().getOrElse {
                return Result.failure(it)
            }
        if (account.ereaders.isNameTaken(name, ownName = replacedName)) {
            return Result.failure(AbsEreaderNameTakenException())
        }
        val ereader =
            AbsEreader(
                name = name,
                email = email,
                accessKey = AbsEreaderAccess.SELECTED.key,
                userIds = listOf(account.absUserId),
            )
        return updateOwnEreaders(account) { it.withEreader(replacedName, ereader) }
    }

    override suspend fun removeOwnEreader(name: String): Result<Unit> {
        val account =
            audiobookshelfRepository.refreshCurrentAccount().getOrElse {
                return Result.failure(it)
            }
        return updateOwnEreaders(account) { own -> own.filterNot { it.name == name } }
    }

    private suspend fun updateOwnEreaders(
        account: AudiobookshelfAccount,
        change: (List<AbsEreader>) -> List<AbsEreader>,
    ): Result<Unit> {
        val wanted = change(account.ownEreaders)
        val answer = request { it.updateOwnEreaders(AbsEreadersRequest(wanted)) }
        val isDuplicate =
            (answer.exceptionOrNull() as? AbsRequestException)
                ?.serverMessage
                ?.contains(DUPLICATE_EREADER_MESSAGE) == true
        if (isDuplicate) return Result.failure(AbsEreaderNameTakenException())
        return answer
            .map { it.ereaders }
            .confirmedEreaders(
                wanted = wanted,
                part = { ereaders -> ereaders.filter { it.belongsOnlyTo(account.absUserId) } },
            ) {
                audiobookshelfRepository.refreshCurrentAccount().map { it.ereaders }
            }
            .onSuccess(audiobookshelfRepository::applyEreaders)
            .map {}
    }

    private suspend fun Result<List<AbsEreader>>.confirmedEreaders(
        wanted: List<AbsEreader>,
        part: (List<AbsEreader>) -> List<AbsEreader> = { it },
        reload: suspend () -> Result<List<AbsEreader>>,
    ): Result<List<AbsEreader>> {
        val lostAnswer = exceptionOrNull()?.takeIf { it.isLostAnswer() } ?: return this
        val current =
            reload().getOrElse {
                return Result.failure(AbsUnconfirmedException(lostAnswer))
            }
        return if (part(current) == wanted) Result.success(current) else this
    }

    override suspend fun getBackupSetup(): Result<AbsBackupSetup> = coroutineScope {
        val account = async { request { it.authorize() } }
        request { it.getBackups() }
            .mapCatching { response ->
                response.toSetup(checkNotNull(account.await().getOrThrow().serverSettings))
            }
            .onFailure { if (it is CancellationException) throw it }
    }

    override suspend fun updateBackupSettings(changes: JsonObject): Result<Unit> = request {
        it.updateServerSettings(changes)
    }

    override suspend fun setBackupFolder(path: String): Result<Unit> = request {
        it.setBackupFolder(buildJsonObject { put("path", path) })
    }

    override suspend fun createBackup(): Result<Unit> =
        runBackupJob(AbsBackupJob.Creating) {
            changeBackups(confirmWithin = CREATE_CONFIRM_TIME) { it.createBackup() }
        }

    override suspend fun uploadBackup(source: Uri): Result<Unit> {
        val resolver = context.contentResolver
        val file = withContext(Dispatchers.IO) { resolver.describe(source) }
        if (file == null || !file.name.endsWith(BACKUP_FILE_EXTENSION)) {
            return Result.failure(AbsBackupFileException())
        }
        return runBackupJob(AbsBackupJob.Uploading(file.name)) {
            val body =
                PickedFileBody(resolver, source, file.size) { percent ->
                    _backupJob.value = AbsBackupJob.Uploading(file.name, percent)
                }
            changeBackups(confirmWithin = UPLOAD_CONFIRM_TIME) {
                it.uploadBackup(MultipartBody.Part.createFormData("file", file.name, body))
            }
        }
    }

    override suspend fun downloadBackup(backup: AbsBackup, target: Uri): Result<Unit> {
        val resolver = context.contentResolver
        return runBackupJob(AbsBackupJob.Downloading(backup.fileName)) {
            var isSaved = false
            try {
                request(transferService) { it.downloadBackup(backup.id) }
                    .mapCatching { body ->
                        withContext(Dispatchers.IO) {
                            body.saveTo(resolver, target, backup.sizeBytes) { percent ->
                                _backupJob.value =
                                    AbsBackupJob.Downloading(backup.fileName, percent)
                            }
                        }
                        isSaved = true
                    }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.w(error, "Failed to download an Audiobookshelf backup")
                    }
            } finally {
                if (!isSaved) {
                    withContext(NonCancellable + Dispatchers.IO) { resolver.deleteQuietly(target) }
                }
            }
        }
    }

    override suspend fun restoreBackup(backupId: String): Result<Unit> =
        runBackupJob(AbsBackupJob.Restoring) {
            checkItemFilesUnused().onFailure {
                return@runBackupJob Result.failure(it)
            }
            coroutineScope {
                val connection = launch { socketManager.keepConnected() }
                val announced =
                    async(start = CoroutineStart.UNDISPATCHED) {
                        socketManager.adminEvents.first { it == AbsAdminEvent.BackupRestored }
                    }
                val answer = request(transferService) { it.restoreBackup(backupId) }
                val lostAnswer = answer.exceptionOrNull()?.takeIf { it.isLostAnswer() }
                val result =
                    when {
                        lostAnswer == null -> answer
                        withTimeoutOrNull(RESTORE_CONFIRM_TIME) { announced.await() } != null ->
                            Result.success(Unit)
                        else -> Result.failure(AbsUnconfirmedException(lostAnswer))
                    }
                announced.cancel()
                connection.cancel()
                result.onSuccess { socketManager.reloadAfterRestore() }
            }
        }

    override suspend fun deleteBackup(backupId: String): Result<Unit> = request {
        it.deleteBackup(backupId)
    }
        .mapCatching { response ->
            if (response.backups.any { it.id == backupId }) {
                throw AbsRequestException(HttpURLConnection.HTTP_INTERNAL_ERROR, null)
            }
        }

    private suspend fun runBackupJob(
        job: AbsBackupJob,
        block: suspend () -> Result<Unit>,
    ): Result<Unit> {
        if (!_backupJob.compareAndSet(null, job)) {
            return Result.failure(IllegalStateException("Another backup job is running"))
        }
        return scope
            .async {
                try {
                    block()
                } finally {
                    _backupJob.value = null
                }
            }
            .await()
    }

    private suspend fun changeBackups(
        confirmWithin: Duration,
        call: suspend (AudiobookshelfApiService) -> Response<AbsBackupsResponse>,
    ): Result<Unit> {
        val before =
            getBackupStamps().getOrElse {
                return Result.failure(it)
            }
        val answer = request(transferService, call).map {}
        val lostAnswer = answer.exceptionOrNull()?.takeIf { it.isLostAnswer() } ?: return answer
        var failedChecks = 0
        val hasChanged =
            withTimeoutOrNull(confirmWithin) {
                while (failedChecks < MAX_FAILED_BACKUP_CHECKS) {
                    delay(BACKUP_CHECK_INTERVAL)
                    val current = getBackupStamps().getOrNull()
                    if (current == null) {
                        failedChecks++
                    } else {
                        failedChecks = 0
                        if ((current - before).isNotEmpty()) return@withTimeoutOrNull true
                    }
                }
                false
            } == true
        return if (hasChanged) Result.success(Unit)
        else Result.failure(AbsUnconfirmedException(lostAnswer))
    }

    private suspend fun getBackupStamps(): Result<Set<Pair<String, Long?>>> = request {
        it.getBackups()
    }
        .map { response -> response.backups.map { it.id to it.createdAt }.toSet() }

    private fun Throwable.isLostAnswer(): Boolean =
        when (this) {
            is AbsRequestException ->
                status == HttpURLConnection.HTTP_BAD_GATEWAY ||
                    status == HttpURLConnection.HTTP_GATEWAY_TIMEOUT
            is ConnectException,
            is NoRouteToHostException -> false
            is InterruptedIOException,
            is SocketException -> true
            else -> cause is EOFException
        }

    override suspend fun getLibraryFormOptions(): Result<AbsLibraryFormOptions> = coroutineScope {
        val account = async { request { it.authorize() } }
        request { it.getSearchProviders() }
            .mapCatching { response ->
                val settings = account.await().getOrThrow().serverSettings
                AbsLibraryFormOptions(
                    providers = response.providers,
                    isWatcherDisabled = settings?.scannerDisableWatcher == true,
                    timeZone = settings?.timeZone,
                )
            }
            .onFailure { if (it is CancellationException) throw it }
    }

    override suspend fun createLibrary(
        library: JsonObject,
        scanSchedule: String?,
    ): Result<AbsCreatedLibrary> =
        scope
            .async {
                request { it.createLibrary(library) }
                    .map { created ->
                        val scheduled =
                            scanSchedule == null ||
                                request {
                                    it.updateLibrary(created.id, scheduleChange(scanSchedule))
                                }
                                    .isSuccess
                        AbsCreatedLibrary(libraryId = created.id, isScheduleMissing = !scheduled)
                    }
                    .onSuccess { onLibrariesEdited() }
            }
            .await()

    private fun scheduleChange(expression: String): JsonObject = buildJsonObject {
        putJsonObject("settings") { put("autoScanCronExpression", expression) }
    }

    override suspend fun updateLibrary(libraryId: String, changes: JsonObject): Result<Library> =
        scope
            .async {
                request { it.updateLibrary(libraryId, changes) }.onSuccess { onLibrariesEdited() }
            }
            .await()

    override suspend fun addLibraryFolder(libraryId: String, path: String): Result<Unit> =
        scope
            .async {
                getFolders(libraryId)
                    .mapCatching { folders ->
                        val change = foldersChange(folders, newPath = path)
                        request { it.updateLibrary(libraryId, change) }.map {}.getOrThrow()
                    }
                    .onSuccess { onLibrariesEdited() }
            }
            .await()

    override suspend fun removeLibraryFolder(libraryId: String, folderId: String): Result<Unit> =
        scope
            .async {
                getFolders(libraryId)
                    .mapCatching { folders ->
                        val kept = folders.filter { it.id != folderId }
                        check(kept.isNotEmpty()) { "A library needs at least one folder" }
                        if (kept.size < folders.size) {
                            request { it.updateLibrary(libraryId, foldersChange(kept)) }
                                .map {}
                                .orFinishedLater { countFolderItemsLeft(libraryId, folderId) }
                                .getOrThrow()
                        }
                    }
                    .onSuccess { onLibrariesEdited() }
            }
            .await()

    private suspend fun getFolders(libraryId: String): Result<List<Folder>> =
        getLibraries().mapCatching { libraries ->
            libraries.firstOrNull { it.id == libraryId }?.folders
                ?: throw AbsRequestException(HttpURLConnection.HTTP_NOT_FOUND, null)
        }

    private fun foldersChange(kept: List<Folder>, newPath: String? = null): JsonObject =
        buildJsonObject {
            putJsonArray("folders") {
                kept.forEach { folder ->
                    addJsonObject {
                        put("id", folder.id)
                        put("fullPath", folder.fullPath)
                    }
                }
                newPath?.let { path -> addJsonObject { put("fullPath", path) } }
            }
        }

    private suspend fun countFolderItemsLeft(libraryId: String, folderId: String): Int? {
        val folders = getFolders(libraryId).getOrNull() ?: return null
        return if (folders.none { it.id == folderId }) 0 else countItemsLeft(libraryId)
    }

    override suspend fun getServerFolders(path: String?): Result<List<ServerFolder>> = request {
        it.getServerDirectories(path)
    }
        .map { response ->
            response.directories.map { directory ->
                ServerFolder(
                    name = directory.dirname.ifBlank { directory.path },
                    path = directory.path,
                )
            }
        }

    override suspend fun validateSchedule(expression: String): Result<Unit> = request {
        it.validateCron(buildJsonObject { put("expression", expression) })
    }

    override suspend fun deleteLibrary(libraryId: String): Result<Unit> =
        scope
            .async {
                _removingLibraryIds.update { it + libraryId }
                try {
                    request { it.deleteLibrary(libraryId) }
                        .orFinishedLater { countItemsLeft(libraryId) }
                        .onSuccess { onLibrariesEdited() }
                } finally {
                    _removingLibraryIds.update { it - libraryId }
                }
            }
            .await()

    override suspend fun getIssueCount(libraryId: String): Result<Int> = request {
        it.getLibraryItems(id = libraryId, limit = 1, filter = ISSUES_FILTER)
    }
        .map { it.total }

    override suspend fun getItemsWithIssues(libraryId: String): Result<List<LibraryItem>> =
        request {
            it.getLibraryItems(
                id = libraryId,
                limit = NO_LIMIT,
                sort = TITLE_SORT,
                filter = ISSUES_FILTER,
            )
        }
        .map { it.results }

    override suspend fun deleteItemsWithIssues(libraryId: String): Result<Unit> =
        scope
            .async {
                request { it.deleteItemsWithIssues(libraryId) }
                    .orFinishedLater { getIssueCount(libraryId).getOrNull() }
            }
            .await()

    private suspend fun countItemsLeft(libraryId: String): Int? = request {
        it.getLibraryItems(id = libraryId, limit = 1)
    }
        .fold(
            onSuccess = { it.total + 1 },
            onFailure = { error ->
                0.takeIf {
                    (error as? AbsRequestException)?.status == HttpURLConnection.HTTP_NOT_FOUND
                }
            },
        )

    private suspend fun Result<Unit>.orFinishedLater(countLeft: suspend () -> Int?): Result<Unit> {
        if (exceptionOrNull() !is InterruptedIOException) return this
        var lastCount: Int? = null
        var unchangedChecks = 0
        while (unchangedChecks < MAX_UNCHANGED_CHECKS) {
            delay(REMOVAL_CHECK_INTERVAL)
            val count = countLeft()
            if (count == 0) return Result.success(Unit)
            if (count == lastCount) unchangedChecks++ else unchangedChecks = 0
            lastCount = count
        }
        return this
    }

    private suspend fun onLibrariesEdited() {
        refresh()
        audiobookshelfRepository.refreshLibraries()
    }

    override suspend fun getTags(): Result<List<String>> = getTerms(AbsTermKind.TAG)

    override suspend fun getTerms(kind: AbsTermKind): Result<List<String>> =
        when (kind) {
            AbsTermKind.TAG -> request { it.getTags() }.map { it.tags }
            AbsTermKind.GENRE -> request { it.getGenres() }.map { it.genres }
        }

    override suspend fun changeTerm(change: AbsTermChange): Result<Int?> {
        if (!_termChange.compareAndSet(null, change)) {
            return Result.failure(IllegalStateException("Another change is running"))
        }
        return scope
            .async<Result<Int?>> {
                try {
                    val answer = request(transferService) { it.sendTermChange(change) }
                    val lostAnswer = answer.exceptionOrNull()?.takeIf { it.isLostAnswer() }
                    val result: Result<Int?> =
                        when {
                            lostAnswer == null -> answer.map { it.numItemsUpdated }
                            isTermGone(change) -> Result.success(null)
                            else -> Result.failure(AbsUnconfirmedException(lostAnswer))
                        }
                    if (
                        change.kind == AbsTermKind.GENRE && (lostAnswer != null || result.isSuccess)
                    ) {
                        genreRowsStore.clear()
                    }
                    result
                } finally {
                    _termChange.value = null
                }
            }
            .await()
    }

    private suspend fun AudiobookshelfApiService.sendTermChange(
        change: AbsTermChange,
    ): Response<AbsTermChangeResponse> {
        val newName = change.newName
        return when (change.kind) {
            AbsTermKind.TAG ->
                if (newName == null) deleteTag(change.name.toPathName())
                else renameTag(AbsRenameTagRequest(tag = change.name, newTag = newName))
            AbsTermKind.GENRE ->
                if (newName == null) deleteGenre(change.name.toPathName())
                else renameGenre(AbsRenameGenreRequest(genre = change.name, newGenre = newName))
        }
    }

    private fun String.toPathName(): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(toByteArray())

    private suspend fun isTermGone(change: AbsTermChange): Boolean =
        withTimeoutOrNull(TERM_CONFIRM_TIME) {
            while (getTerms(change.kind).getOrNull()?.contains(change.name) != false) {
                delay(TERM_CHECK_INTERVAL)
            }
            true
        } == true

    override suspend fun getEditableItem(itemId: String): Result<AbsEditableItem> = request {
        it.getItem(itemId, include = null)
    }
        .mapCatching { it.toEditableItem() ?: throw IOException("The item has no details") }

    override suspend fun getKnownNames(libraryId: String): Result<FilterDataResponse> = request {
        it.getFilterData(libraryId)
    }

    override suspend fun updateItem(itemId: String, changes: JsonObject): Result<Unit> =
        scope
            .async {
                val service = if (COVER_URL_KEY in changes) transferService else apiService
                request(service) { it.updateItemMedia(itemId, changes) }
                    .onSuccess {
                        val metadata = changes["metadata"] as? JsonObject
                        socketManager.announceItemEdited(
                            itemId = itemId,
                            changedSeries = metadata?.containsKey("series") == true,
                        )
                    }
            }
            .await()

    override suspend fun getBookProviders(): Result<List<AbsSearchProvider>> = request {
        it.getSearchProviders()
    }
        .map { it.providers.books }

    override suspend fun findMatches(query: AbsMatchQuery): Result<List<AbsMatchResult>> =
        request(transferService) {
                if (query.isPodcast) {
                    it.findPodcastMatches(query.title)
                } else {
                    it.findBookMatches(
                        provider = query.provider,
                        title = query.title,
                        author = query.author.ifEmpty { null },
                        itemId = query.itemId.ifEmpty { null },
                    )
                }
            }
            .map { it.toMatchResults(query.isPodcast) }

    override suspend fun getCoverProviders(isPodcast: Boolean): Result<List<AbsSearchProvider>> =
        request {
            it.getSearchProviders()
        }
        .map { if (isPodcast) it.providers.podcasts else it.providers.bookCovers }

    override fun searchCovers(query: AbsCoverQuery): Flow<AbsCoverSearchEvent> =
        socketManager.searchCovers(query)

    override suspend fun setCoverFromAddress(itemId: String, address: String): Result<Unit> =
        changeItem(itemId, transferService) {
            it.downloadItemCover(itemId, buildJsonObject { put(COVER_URL_KEY, address) })
        }

    override suspend fun setCoverFromFile(itemId: String, file: AbsImageFile): Result<Unit> =
        changeItem(itemId) {
            it.setItemCoverFile(itemId, buildJsonObject { put(COVER_PART, file.path) })
        }

    override suspend fun uploadCover(itemId: String, image: PickedImage): Result<Unit> {
        val extension =
            coverFileExtension(image.mimeType)
                ?: return Result.failure(IOException("Audiobookshelf does not accept this image"))
        val part =
            MultipartBody.Part.createFormData(
                COVER_PART,
                "$COVER_PART.$extension",
                image.bytes.toRequestBody(image.mimeType.toMediaType()),
            )
        return changeItem(itemId, transferService) { it.uploadItemCover(itemId, part) }
    }

    override suspend fun removeCover(itemId: String): Result<Unit> =
        changeItem(itemId) { it.removeItemCover(itemId) }

    private suspend fun changeItem(
        itemId: String,
        service: Lazy<AudiobookshelfApiService> = apiService,
        call: suspend (AudiobookshelfApiService) -> Response<Unit>,
    ): Result<Unit> =
        scope
            .async {
                request(service, call).onSuccess {
                    socketManager.announceItemEdited(itemId = itemId, changedSeries = false)
                }
            }
            .await()

    override suspend fun scanItem(itemId: String): Result<AbsItemScanResult> =
        scope
            .async {
                request(transferService) { it.scanItem(itemId) }
                    .map { it.toScanResult() }
                    .onSuccess { result ->
                        if (result == AbsItemScanResult.UPDATED) {
                            socketManager.announceItemEdited(itemId = itemId, changedSeries = true)
                        }
                    }
            }
            .await()

    override suspend fun getItemFiles(itemId: String): Result<AbsItemFiles> = request {
        it.getItem(itemId, include = null)
    }
        .mapCatching { response ->
            val library =
                if (response.hasEbooks()) findLibrary(response.libraryId.orEmpty()) else null
            response.toItemFiles(
                isAudiobooksOnly = library?.settings?.audiobooksOnly == true,
            ) ?: throw IOException("The item has no details")
        }
        .onFailure { if (it is CancellationException) throw it }

    override suspend fun deleteItemFile(
        item: AbsEditableItem,
        file: AbsItemFile,
    ): Result<AbsDeleteResult> =
        scope
            .async {
                request(transferService) { it.deleteItemFile(item.id, file.ino) }
                    .onSuccess {
                        socketManager.announceItemEdited(itemId = item.id, changedSeries = false)
                    }
                    .map { checkDeleted(item.libraryId, file.path) }
            }
            .await()

    override suspend fun setMainEbook(
        itemId: String,
        file: AbsItemFile,
        isMain: Boolean,
    ): Result<Unit> {
        val current =
            request { it.getItem(itemId, include = null) }
                .getOrElse {
                    return Result.failure(it)
                }
                .libraryFiles
                .orEmpty()
                .firstOrNull { it.ino == file.ino }
                ?: return Result.failure(IOException("The file is gone"))
        if ((current.isSupplementary != true) == isMain) return Result.success(Unit)
        return changeItem(itemId) { it.toggleMainEbook(itemId, file.ino) }
    }

    override suspend fun getChapterBook(itemId: String): Result<AbsChapterBook> = request {
        it.getItem(itemId, include = null)
    }
        .mapCatching { it.toChapterBook() ?: throw IOException("The item has no details") }

    override suspend fun findChapters(
        asin: String,
        region: String,
    ): Result<AbsChapterSearchResult> =
        request(transferService) { it.findChapters(asin, region.lowercase(Locale.ROOT)) }
            .map { it.toResult() }

    override suspend fun saveChapters(
        book: AbsChapterBook,
        chapters: List<AbsChapterPayload>,
        overwrite: Boolean,
    ): Result<AbsChapterSaveResult> =
        scope.async { replaceChapters(book, chapters, overwrite) }.await()

    private suspend fun replaceChapters(
        book: AbsChapterBook,
        chapters: List<AbsChapterPayload>,
        overwrite: Boolean,
    ): Result<AbsChapterSaveResult> {
        val itemId = book.item.id
        if (!overwrite) {
            val current =
                getChapterBook(itemId).getOrElse {
                    return Result.failure(it)
                }
            if (!AbsChapterRules.isSame(current.chapters, book.chapters)) {
                return Result.success(AbsChapterSaveResult.CHANGED_MEANWHILE)
            }
        }
        val wanted = AbsChapterRules.chaptersOf(chapters)
        return request { it.updateItemChapters(itemId, AbsChaptersRequest(chapters)) }
            .map { answer ->
                if (answer.updated) AbsChapterSaveResult.SAVED else AbsChapterSaveResult.UNCHANGED
            }
            .confirmedByChapters(itemId, wanted)
            .onSuccess {
                socketManager.applyChapters(itemId, book.duration, wanted)
                socketManager.announceItemEdited(itemId = itemId, changedSeries = false)
            }
    }

    private suspend fun Result<AbsChapterSaveResult>.confirmedByChapters(
        itemId: String,
        wanted: List<BookChapter>,
    ): Result<AbsChapterSaveResult> {
        val lostAnswer = exceptionOrNull()?.takeIf { it.isLostAnswer() } ?: return this
        val current = getChapterBook(itemId).getOrNull()?.chapters
        return if (current != null && AbsChapterRules.isSame(current, wanted)) {
            Result.success(AbsChapterSaveResult.SAVED)
        } else {
            Result.failure(AbsUnconfirmedException(lostAnswer))
        }
    }

    override fun observeEpisodeDownloads(
        libraryId: String,
    ): Flow<Result<AbsEpisodeDownloads>> = channelFlow {
        launch { socketManager.keepConnected() }

        var known: AbsEpisodeDownloads? = null
        val events: SharedFlow<AbsEpisodeDownloadEvent?> = socketManager.episodeDownloads
        merge(
                events.onSubscription { emit(null) },
                socketManager.adminEvents.filter { it == AbsAdminEvent.Resync }.map { null },
                refreshRequests.map { null },
                resyncWhileDisconnected().filter { known?.isEmpty == false }.map { null },
            )
            .collect { event ->
                val current = known
                if (event == null) {
                    request { it.getEpisodeDownloads(libraryId) }
                        .map { it.toDownloads() }
                        .onSuccess {
                            known = it
                            send(Result.success(it))
                        }
                        .onFailure { if (current == null) send(Result.failure(it)) }
                } else if (current != null) {
                    val updated = current.after(event, libraryId)
                    if (updated != current) {
                        known = updated
                        send(Result.success(updated))
                    }
                }
            }
    }

    override suspend fun getPodcastFeed(address: String): Result<List<AbsFeedEpisode>> =
        request(transferService) { it.getPodcastFeed(AbsPodcastFeedRequest(address)) }
            .map { response -> response.podcast.episodes.mapNotNull { it.toFeedEpisode() } }

    override suspend fun downloadEpisodes(
        itemId: String,
        episodes: List<AbsFeedEpisode>,
    ): Result<Unit> {
        val payload = episodes.toDownloadRequest()
        if (withContext(Dispatchers.Default) { payload.isTooLargeToSend() }) {
            return Result.failure(AbsTooManyEpisodesException())
        }
        return scope
            .async {
                request(transferService) { it.downloadEpisodes(itemId, payload) }
                    .onSuccess { refresh() }
            }
            .await()
    }

    override suspend fun checkNewEpisodes(
        itemId: String,
        newSince: Long?,
        limit: Int,
    ): Result<Int> =
        scope
            .async {
                if (newSince != null) {
                    updateItem(itemId, buildJsonObject { put("lastEpisodeCheck", newSince) })
                        .onFailure {
                            return@async Result.failure(it)
                        }
                }
                request(transferService) { it.checkNewEpisodes(itemId, limit) }
                    .map { it.episodes.size }
                    .onSuccess {
                        socketManager.announceItemEdited(itemId = itemId, changedSeries = false)
                        refresh()
                    }
            }
            .await()

    override suspend fun clearEpisodeQueue(itemId: String): Result<Unit> = request {
        it.clearEpisodeQueue(itemId)
    }
        .onSuccess { socketManager.announceEpisodeQueueCleared(itemId) }

    override suspend fun findEpisodes(
        itemId: String,
        title: String,
    ): Result<List<AbsFeedEpisode>> =
        request(transferService) { it.searchEpisode(itemId, title) }
            .map { response -> response.episodes.mapNotNull { it.episode?.toFeedEpisode() } }

    override suspend fun matchEpisodes(itemId: String): Result<Int> =
        scope
            .async {
                request(transferService) { it.matchEpisodes(itemId) }
                    .map { it.updated }
                    .onSuccess {
                        socketManager.announceItemEdited(itemId = itemId, changedSeries = false)
                    }
            }
            .await()

    override suspend fun updateEpisode(
        itemId: String,
        episodeId: String,
        changes: JsonObject,
    ): Result<Unit> = changeItem(itemId) { it.updateEpisode(itemId, episodeId, changes) }

    override suspend fun deleteEpisodes(
        item: LibraryItem,
        episodes: List<PodcastEpisode>,
        withFiles: Boolean,
    ): Result<AbsDeleteResult> =
        scope
            .async {
                val hard = if (withFiles) 1 else null
                request(transferService) { api ->
                        val single = episodes.singleOrNull()
                        if (single != null) {
                            api.deleteEpisode(item.id, single.id, hard)
                        } else {
                            val references = episodes.map { AbsEpisodeReference(item.id, it.id) }
                            api.deleteEpisodes(AbsDeleteEpisodesRequest(references), hard)
                        }
                    }
                    .recoverCatching { error ->
                        val status = (error as? AbsRequestException)?.status
                        if (status == HttpURLConnection.HTTP_NOT_FOUND) Unit else throw error
                    }
                    .orUnconfirmed()
                    .onSuccess {
                        audiobookshelfRepository.applyEpisodesDeleted(
                            item.id,
                            episodes.map { it.id },
                        )
                        socketManager.announceItemEdited(itemId = item.id, changedSeries = false)
                    }
                    .map {
                        val paths = episodes.mapNotNull { it.audioFile?.metadata?.path }
                        if (withFiles) checkDeleted(item.libraryId, paths)
                        else AbsDeleteResult.DELETED
                    }
            }
            .await()

    override suspend fun deleteItem(
        item: LibraryItem,
        withFiles: Boolean,
    ): Result<AbsDeleteResult> =
        scope
            .async {
                request(transferService) { it.deleteItem(item.id, if (withFiles) 1 else null) }
                    .recoverCatching { error ->
                        val isAlreadyGone =
                            (error as? AbsRequestException)?.status ==
                                HttpURLConnection.HTTP_NOT_FOUND
                        when {
                            isAlreadyGone -> Unit
                            error.isLostAnswer() -> throw AbsUnconfirmedException(error)
                            else -> throw error
                        }
                    }
                    .onSuccess { socketManager.announceItemRemoved(item.id) }
                    .map {
                        if (withFiles) checkDeleted(item.libraryId, item.path)
                        else AbsDeleteResult.DELETED
                    }
            }
            .await()

    private suspend fun checkDeleted(libraryId: String, path: String?): AbsDeleteResult =
        checkDeleted(libraryId, listOfNotNull(path))

    private suspend fun checkDeleted(libraryId: String, paths: List<String>): AbsDeleteResult {
        if (audiobookshelfRepository.currentAccount.value?.permissions?.upload != true) {
            return AbsDeleteResult.DELETED
        }
        val folders = findLibrary(libraryId)?.folders.orEmpty().map { it.fullPath }
        val isAnyLeft = coroutineScope {
            paths.map { path -> async { isLeftOnDisk(folders, path) } }.awaitAll()
        }
            .any { it }
        return if (isAnyLeft) AbsDeleteResult.LEFT_ON_DISK else AbsDeleteResult.DELETED
    }

    private suspend fun isLeftOnDisk(folders: List<String>, path: String): Boolean {
        val folder =
            folders.filter { path.startsWith(it.trimEnd('/') + "/") }.maxByOrNull { it.length }
                ?: return false
        val request = buildJsonObject {
            put("directory", path.removePrefix(folder).trimStart('/'))
            put("folderPath", folder)
        }
        val answer = request { it.checkPathExists(request) }.getOrNull() ?: return false
        return answer.exists && answer.libraryItemTitle == null
    }

    private suspend fun findLibrary(libraryId: String): Library? =
        getLibraries().getOrNull()?.firstOrNull { it.id == libraryId }

    override suspend fun getLibrary(libraryId: String): Result<Library> =
        getLibraries().mapCatching { libraries ->
            libraries.firstOrNull { it.id == libraryId } ?: throw IOException("The library is gone")
        }

    override suspend fun findPodcasts(
        term: String,
        country: String,
    ): Result<List<AbsPodcastResult>> =
        request(transferService) { it.findPodcasts(term, country) }.map { it.toPodcastResults() }

    override suspend fun getPodcastTitles(libraryId: String): Result<List<AbsPodcastTitle>> =
        request {
            it.getPodcastTitles(libraryId)
        }
        .map { it.podcasts }

    override suspend fun readPodcastFeed(address: String): Result<AbsPodcastFeedPodcast> =
        request(transferService) { it.getPodcastFeed(AbsPodcastFeedRequest(address)) }
            .map { it.podcast }

    override suspend fun addPodcast(
        podcast: AbsNewPodcast,
        folder: Folder,
        libraryId: String,
    ): Result<String> =
        scope
            .async {
                request(transferService) { it.createPodcast(podcast.toRequest(folder, libraryId)) }
                    .mapCatching { it.id ?: throw IOException("The server sent no podcast") }
                    .onSuccess { itemId ->
                        socketManager.announceItemEdited(itemId = itemId, changedSeries = false)
                    }
                    .recoverCatching { error ->
                        throw if (error.isLostAnswer()) AbsUnconfirmedException(error) else error
                    }
            }
            .await()

    override suspend fun readPodcastList(source: Uri): Result<List<AbsPodcastListEntry>> {
        val text =
            withContext(Dispatchers.IO) { context.contentResolver.readSmallText(source) }
                ?.takeIf { it.isPodcastList() } ?: return Result.failure(AbsPodcastListException())
        return request(transferService) {
                it.parsePodcastList(buildJsonObject { put("opmlText", text) })
            }
            .map { response -> response.feeds.filter { !it.feedUrl.isNullOrBlank() } }
    }

    override suspend fun importPodcastList(
        feedUrls: List<String>,
        libraryId: String,
        folderId: String,
        downloadsEpisodes: Boolean,
    ): Result<Unit> {
        val body = buildJsonObject {
            putJsonArray("feeds") { feedUrls.forEach { add(it) } }
            put("libraryId", libraryId)
            put("folderId", folderId)
            put("autoDownloadEpisodes", downloadsEpisodes)
        }
        return scope
            .async { request { it.importPodcastList(body) }.onSuccess { refresh() } }
            .await()
    }

    override suspend fun exportPodcastList(libraryId: String, target: Uri): Result<Unit> {
        val resolver = context.contentResolver
        return scope
            .async {
                request(transferService) { it.exportPodcastList(libraryId) }
                    .mapCatching { body ->
                        withContext(Dispatchers.IO) { body.saveTo(resolver, target, null) {} }
                    }
                    .onFailure {
                        withContext(Dispatchers.IO) { resolver.deleteQuietly(target) }
                    }
            }
            .await()
    }

    override suspend fun getAuthors(libraryId: String): Result<List<Author>> = request {
        it.getAuthors(libraryId)
    }
        .map { it.authors }

    override suspend fun updateAuthor(
        authorId: String,
        changes: JsonObject,
    ): Result<AbsAuthorChangeResponse> =
        scope
            .async {
                request(transferService) { it.updateAuthor(authorId, changes) }
                    .onSuccess {
                        if ("name" in changes) socketManager.announceLibraryEdited()
                        else socketManager.announceAuthorEdited()
                    }
            }
            .await()

    override suspend fun deleteAuthor(authorId: String): Result<Unit> =
        scope
            .async {
                request(transferService) { it.deleteAuthor(authorId) }
                    .orUnconfirmed()
                    .onSuccess { socketManager.announceLibraryEdited() }
            }
            .await()

    override suspend fun matchAuthor(
        authorId: String,
        asin: String,
        name: String,
        region: String,
    ): Result<AbsAuthorChangeResponse> {
        val code = asin.uppercase()
        val body = buildJsonObject {
            if (AUTHOR_ASIN.matches(code)) put("asin", code) else put("q", name)
            put("region", region)
        }
        return changeAuthor { it.matchAuthor(authorId, body) }
    }

    override suspend fun setAuthorPicture(authorId: String, address: String): Result<Unit> =
        changeAuthor {
            it.setAuthorImage(authorId, buildJsonObject { put(COVER_URL_KEY, address) })
        }

    override suspend fun removeAuthorPicture(authorId: String): Result<Unit> = changeAuthor {
        it.removeAuthorImage(authorId)
    }

    private suspend fun <T : Any> changeAuthor(
        call: suspend (AudiobookshelfApiService) -> Response<T>,
    ): Result<T> =
        scope
            .async {
                request(transferService, call).onSuccess { socketManager.announceAuthorEdited() }
            }
            .await()

    override suspend fun getNarrators(libraryId: String): Result<List<AbsNarrator>> = request {
        it.getNarrators(libraryId)
    }
        .map { it.narrators }

    override suspend fun renameNarrator(
        libraryId: String,
        narrator: AbsNarrator,
        name: String,
    ): Result<Int> = changeNarrator {
        it.renameNarrator(libraryId, narrator.id, buildJsonObject { put("name", name) })
    }

    override suspend fun removeNarrator(libraryId: String, narrator: AbsNarrator): Result<Int> =
        changeNarrator {
            it.removeNarrator(libraryId, narrator.id)
        }

    private suspend fun changeNarrator(
        call: suspend (AudiobookshelfApiService) -> Response<AbsUpdatedResponse>,
    ): Result<Int> =
        scope
            .async {
                request(transferService, call)
                    .map { it.updated }
                    .onSuccess { socketManager.announceLibraryEdited() }
                    .recoverCatching { error ->
                        throw if (error.isLostAnswer()) AbsUnconfirmedException(error) else error
                    }
            }
            .await()

    override suspend fun getSeriesDetails(seriesId: String): Result<AbsSeriesDetails> = request {
        it.getSeriesDetails(seriesId)
    }

    override suspend fun updateSeries(seriesId: String, changes: JsonObject): Result<Unit> =
        scope
            .async {
                request { it.updateSeries(seriesId, changes) }
                    .map {}
                    .onSuccess { socketManager.announceSeriesEdited() }
            }
            .await()

    override suspend fun getEditableItems(
        itemIds: List<String>,
    ): Result<List<AbsEditableItem>> =
        request(transferService) { it.getItems(AbsItemIdsRequest(itemIds)) }
            .map { response -> response.items.mapNotNull { it.toEditableItem() } }

    override suspend fun updateItems(updates: JsonArray, changesSeries: Boolean): Result<Int> =
        scope
            .async {
                request(transferService) { it.updateItems(updates) }
                    .map { it.updates }
                    .onSuccess {
                        val ids = updates.mapNotNull { update ->
                            (update.jsonObject["id"] as? JsonPrimitive)?.contentOrNull
                        }
                        socketManager.announceItemsEdited(ids.toSet(), changesSeries)
                    }
                    .recoverCatching { error ->
                        throw if (error.isLostAnswer()) AbsUnconfirmedException(error) else error
                    }
            }
            .await()

    override suspend fun matchItems(request: AbsBatchMatchRequest): Result<Unit> = request {
        it.matchItems(request)
    }

    override suspend fun scanItems(itemIds: List<String>): Result<Unit> = request {
        it.scanItems(AbsItemIdsRequest(itemIds))
    }

    override suspend fun writeTags(itemIds: List<String>): Result<Unit> =
        request(transferService) { it.embedItemsMetadata(AbsItemIdsRequest(itemIds)) }
            .onSuccess { refresh() }

    override suspend fun deleteItems(
        libraryId: String,
        itemIds: List<String>,
        withFiles: Boolean,
    ): Result<AbsDeleteResult> =
        scope
            .async {
                val paths =
                    if (withFiles) getEditableItems(itemIds).getOrNull().orEmpty().map { it.path }
                    else emptyList()
                request(transferService) {
                        it.deleteItems(AbsItemIdsRequest(itemIds), if (withFiles) 1 else null)
                    }
                    .recoverCatching { error ->
                        val status = (error as? AbsRequestException)?.status
                        if (status == HttpURLConnection.HTTP_NOT_FOUND) Unit else throw error
                    }
                    .orUnconfirmed()
                    .onSuccess { socketManager.announceItemsRemoved(itemIds.toSet()) }
                    .map {
                        if (withFiles) checkDeleted(libraryId, paths) else AbsDeleteResult.DELETED
                    }
            }
            .await()

    override suspend fun getItemAudio(itemId: String): Result<AbsItemAudio> = request {
        it.getItem(itemId, include = null)
    }
        .mapCatching { response ->
            AbsItemAudio(
                itemId = itemId,
                libraryId = response.libraryId.orEmpty(),
                title = response.media?.metadata?.title.orEmpty(),
                files = response.media?.audioFiles.orEmpty(),
                chapterCount = response.media?.chapters.orEmpty().size,
            )
        }

    override suspend fun updateTracks(itemId: String, request: JsonObject): Result<Unit> =
        changeItem(itemId) { it.updateItemTracks(itemId, request) }

    override suspend fun getFileTags(itemId: String): Result<List<AbsFileTag>> = request {
        it.getItemFileTags(itemId)
    }
        .map { it.toFileTags() }

    override suspend fun writeItemTags(itemId: String, keepsCopy: Boolean): Result<Unit> = request {
        it.embedItemMetadata(itemId, if (keepsCopy) 1 else null)
    }
        .onSuccess { refresh() }

    override suspend fun areTagsQueued(itemId: String): Result<Boolean> = request {
        it.getQueuedTasks()
    }
        .map { response -> response.queued.embeds.any { it.libraryItemId == itemId } }

    override suspend fun makeM4b(itemId: String, options: AbsEncodeOptions): Result<Unit> =
        request {
            it.startM4bEncode(
                itemId = itemId,
                codec = options.codec,
                bitrate = options.bitrate,
                channels = options.channels,
            )
        }
        .onSuccess { refresh() }

    override suspend fun cancelM4b(itemId: String): Result<Unit> = request {
        it.cancelM4bEncode(itemId)
    }
        .onSuccess { refresh() }

    override suspend fun getItemShare(itemId: String): Result<AbsItemShare> = request {
        it.getItem(itemId, include = "share")
    }
        .mapCatching { response ->
            AbsItemShare(
                mediaId = response.media?.id ?: throw IOException("The item has no details"),
                share = response.mediaItemShare,
            )
        }

    override suspend fun createShare(share: AbsNewMediaShare): Result<AbsMediaShare> =
        scope.async { request { it.createMediaShare(share.toRequest()) } }.await()

    override suspend fun closeShare(shareId: String): Result<Unit> =
        scope
            .async {
                request { it.deleteMediaShare(shareId) }
                    .recoverCatching { error ->
                        val status = (error as? AbsRequestException)?.status
                        val isGone =
                            status == HttpURLConnection.HTTP_NO_CONTENT ||
                                status == HttpURLConnection.HTTP_NOT_FOUND
                        if (isGone) Unit else throw error
                    }
            }
            .await()

    override suspend fun describeUploadFiles(files: List<Uri>): List<AbsUploadFile> =
        withContext(Dispatchers.IO) { context.contentResolver.describeFiles(files) }

    override suspend fun describeUploadFolder(folder: Uri): List<AbsUploadFile> =
        withContext(Dispatchers.IO) { context.contentResolver.describeFolder(folder) }

    override suspend fun checkUploadPath(folder: Folder, directory: String): Result<Unit> {
        val body = buildJsonObject {
            put("directory", directory)
            put("folderPath", folder.fullPath)
        }
        return request { it.checkPathExists(body) }
            .mapCatching { answer ->
                if (answer.exists) throw AbsPathTakenException(answer.libraryItemTitle)
            }
    }

    override suspend fun uploadItem(
        item: AbsUploadItem,
        library: Library,
        folder: Folder,
        onProgress: (sentBytes: Long) -> Unit,
    ): Result<Unit> {
        val resolver = context.contentResolver
        val form =
            MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("title", item.title.trim())
                .addFormDataPart("author", item.author.trim())
                .addFormDataPart("series", item.series.trim())
                .addFormDataPart("library", library.id)
                .addFormDataPart("folder", folder.id)
        item.files.forEachIndexed { index, file ->
            val body = PickedFileBody(resolver, Uri.parse(file.address), file.sizeBytes) {}
            form.addFormDataPart(index.toString(), file.name, body)
        }
        return request(transferService) { it.uploadItem(CountedBody(form.build(), onProgress)) }
            .orUnconfirmed()
    }

    override suspend fun getServerYear(year: Int): Result<AbsServerYear> =
        request(transferService) { it.getServerYear(year) }

    override suspend fun createUser(user: AbsNewUser): Result<AbsUser> = request {
        it.createUser(
            AbsCreateUserRequest(
                username = user.name,
                password = user.password,
                email = user.email.takeIf { email -> email.isNotBlank() },
                type = user.type.key,
                isActive = true,
                permissions = user.type.defaultPermissions,
            ),
        )
    }
        .map { it.user }
        .onSuccess { refresh() }

    override suspend fun renameUser(userId: String, name: String): Result<AbsUser> =
        updateUser(userId, buildJsonObject { put("username", name) })

    override suspend fun setUserEmail(userId: String, email: String): Result<AbsUser> =
        updateUser(userId, buildJsonObject { put("email", email) })

    override suspend fun setUserPassword(
        userId: String,
        newPassword: String,
        currentPassword: String?,
    ): Result<Unit> =
        if (isOwnAccount(userId)) {
            changeOwnPassword(userId, currentPassword.orEmpty(), newPassword)
        } else {
            updateUser(userId, buildJsonObject { put("password", newPassword) }).map {}
        }

    override suspend fun setUserActive(userId: String, isActive: Boolean): Result<AbsUser> =
        updateUser(userId, buildJsonObject { put("isActive", isActive) })

    override suspend fun setUserAccess(userId: String, access: AbsUserAccess): Result<AbsUser> =
        updateUser(
            userId,
            buildJsonObject {
                put("type", access.type.key)
                put("permissions", Json.encodeToJsonElement(access.permissions))
                putJsonArray("librariesAccessible") { access.libraryIds.forEach { add(it) } }
                putJsonArray("itemTagsSelected") { access.tags.forEach { add(it) } }
            },
        )

    override suspend fun unlinkUserOpenId(userId: String): Result<Unit> = request {
        it.unlinkUserOpenId(userId)
    }
        .onSuccess { refresh() }

    override suspend fun deleteUser(userId: String): Result<Unit> = request {
        it.deleteUser(userId)
    }
        .onSuccess { refresh() }

    private suspend fun updateUser(userId: String, changes: JsonObject): Result<AbsUser> =
        scope
            .async {
                var rotatedToken: String? = null
                request { api ->
                    api.updateUser(userId, changes, ownRefreshToken(userId)).also {
                        rotatedToken = it.refreshTokenCookie()
                    }
                }
                    .map { it.user }
                    .onSuccess { user ->
                        if (isOwnAccount(userId)) {
                            storeOwnTokens(accessToken = null, refreshToken = rotatedToken)
                            audiobookshelfRepository.applyRemoteAccount(
                                absUserId = user.id,
                                username = user.username,
                                userType = user.type,
                                permissions = user.permissions,
                            )
                        }
                        refresh()
                    }
            }
            .await()

    private suspend fun changeOwnPassword(
        userId: String,
        currentPassword: String,
        newPassword: String,
    ): Result<Unit> =
        scope
            .async {
                request {
                    it.changeOwnPassword(
                        AbsChangePasswordRequest(currentPassword, newPassword),
                        ownRefreshToken(userId),
                    )
                }
                    .map { body ->
                        val tokens = runCatching {
                            Json.parseToJsonElement(body.string()).jsonObject["user"]?.jsonObject
                        }
                            .getOrNull()
                        if (tokens != null && isOwnAccount(userId)) {
                            storeOwnTokens(
                                accessToken = tokens["accessToken"]?.jsonPrimitive?.contentOrNull,
                                refreshToken = tokens["refreshToken"]?.jsonPrimitive?.contentOrNull,
                            )
                        }
                    }
            }
            .await()

    private fun isOwnAccount(userId: String): Boolean =
        audiobookshelfRepository.currentAccount.value?.absUserId == userId

    private fun ownRefreshToken(userId: String): String? =
        if (isOwnAccount(userId)) {
            securePreferencesRepository.getCachedAudiobookshelfRefreshToken()
        } else {
            null
        }

    private fun storeOwnTokens(accessToken: String?, refreshToken: String?) {
        if (refreshToken == null) return
        val access =
            accessToken ?: securePreferencesRepository.getCachedAudiobookshelfToken() ?: return
        securePreferencesRepository.updateCachedAudiobookshelfTokens(access, refreshToken)
    }

    private fun Response<*>.refreshTokenCookie(): String? =
        Cookie.parseAll(raw().request.url, headers())
            .firstOrNull { it.name == REFRESH_TOKEN_COOKIE }
            ?.value

    override suspend fun closeSession(sessionId: String): Result<Unit> = request {
        it.closeOpenSession(sessionId)
    }
        .recoverCatching { error ->
            val isAlreadyClosed =
                (error as? AbsRequestException)?.status == HttpURLConnection.HTTP_NOT_FOUND
            if (!isAlreadyClosed) throw error
        }
        .onSuccess { refresh() }

    override suspend fun deleteSessions(sessionIds: Collection<String>): Result<Unit> = request {
        it.deleteSessions(AbsDeleteSessionsRequest(sessionIds.toList()))
    }

    private fun observeOpenSessions(userId: String): Flow<Result<List<AbsSession>>?> = channelFlow {
        if (sessionsOwner != userId) {
            sessionsOwner = userId
            send(null)
        }
        launch { socketManager.keepConnected() }

        var hasData = false
        merge(
                socketManager.adminEvents
                    .filter {
                        it == AbsAdminEvent.Resync || it == AbsAdminEvent.SessionsChanged
                    }
                    .map {},
                refreshRequests,
                flow {
                    while (true) {
                        emit(Unit)
                        delay(SESSION_POLL_INTERVAL)
                    }
                },
            )
            .conflate()
            .collect {
                fetchOpenSessions()
                    .onSuccess {
                        hasData = true
                        send(Result.success(it))
                    }
                    .onFailure { if (!hasData) send(Result.failure(it)) }
            }
    }

    private suspend fun fetchOpenSessions(): Result<List<AbsSession>> {
        var serverTime = System.currentTimeMillis()
        return request { api ->
            api.getOpenSessions().also { response ->
                response.headers().getDate("Date")?.let { serverTime = it.time }
            }
        }
            .map { response ->
                (response.sessions + response.shareSessions).map { session ->
                    val lastReport = session.updatedAt ?: 0L
                    session.copy(isListening = serverTime - lastReport < LISTENING_WINDOW_MS)
                }
            }
    }

    private fun observeUsers(userId: String): Flow<Result<List<AbsUser>>?> = channelFlow {
        if (usersOwner != userId) {
            usersOwner = userId
            send(null)
        }
        launch { socketManager.keepConnected() }

        var hasData = false
        merge(
                socketManager.adminEvents
                    .onSubscription { emit(AbsAdminEvent.Resync) }
                    .filter { it == AbsAdminEvent.Resync || it == AbsAdminEvent.UsersChanged },
                refreshRequests.map { AbsAdminEvent.Resync },
                resyncWhileDisconnected(),
            )
            .conflate()
            .collect {
                fetchUsers(userId)
                    .onSuccess {
                        hasData = true
                        send(Result.success(it))
                    }
                    .onFailure { if (!hasData) send(Result.failure(it)) }
            }
    }

    private fun observeLibraries(userId: String): Flow<Result<List<Library>>?> = channelFlow {
        if (librariesOwner != userId) {
            librariesOwner = userId
            send(null)
        }
        launch { socketManager.keepConnected() }

        var hasData = false
        merge(
                socketManager.adminEvents
                    .onSubscription { emit(AbsAdminEvent.Resync) }
                    .filter {
                        it == AbsAdminEvent.Resync ||
                            it == AbsAdminEvent.LibrariesChanged ||
                            it == AbsAdminEvent.MetadataProvidersChanged
                    },
                refreshRequests.map { AbsAdminEvent.Resync },
                resyncWhileDisconnected(),
            )
            .conflate()
            .collect {
                getLibraries()
                    .onSuccess { loaded ->
                        hasData = true
                        send(Result.success(loaded.sortedBy { it.displayOrder }))
                    }
                    .onFailure { if (!hasData) send(Result.failure(it)) }
            }
    }

    private suspend fun fetchUsers(ownUserId: String): Result<List<AbsUser>> = coroutineScope {
        val online = async { request { it.getOnlineUsers() } }
        request { it.getUsers() }
            .map { response ->
                val onlineIds =
                    online.await().getOrNull()?.usersOnline.orEmpty().mapNotNull { it.id }.toSet()
                response.users.map { user ->
                    user.copy(isOnline = user.id == ownUserId || user.id in onlineIds)
                }
            }
    }

    private fun observeTasks(userId: String): Flow<Result<List<AbsTask>>?> = channelFlow {
        if (tasksOwner != userId) {
            tasksOwner = userId
            send(null)
        }
        launch { socketManager.keepConnected() }

        var known = emptyList<AbsTask>()
        var hasData = false
        merge(
                socketManager.adminEvents.onSubscription { emit(AbsAdminEvent.Resync) },
                refreshRequests.map { AbsAdminEvent.Resync },
                resyncWhileDisconnected(),
            )
            .collect { event ->
                when (event) {
                    AbsAdminEvent.Resync ->
                        request { it.getTasks() }
                            .onSuccess { response ->
                                hasData = true
                                known = known.resyncedWith(response.tasks)
                                send(Result.success(known))
                            }
                            .onFailure { if (!hasData) send(Result.failure(it)) }
                    AbsAdminEvent.SessionsChanged,
                    AbsAdminEvent.UsersChanged,
                    AbsAdminEvent.LibrariesChanged,
                    AbsAdminEvent.MetadataProvidersChanged,
                    AbsAdminEvent.NotificationsChanged,
                    AbsAdminEvent.EreadersChanged,
                    AbsAdminEvent.BackupRestored -> Unit
                    is AbsAdminEvent.TaskChanged -> {
                        known = known.withTask(event.task)
                        send(Result.success(known))
                    }
                    is AbsAdminEvent.TaskProgress -> {
                        known = known.withProgress(event.libraryItemId, event.percent)
                        send(Result.success(known))
                    }
                }
            }
    }

    private fun resyncWhileDisconnected(): Flow<AbsAdminEvent> = flow {
        while (true) {
            delay(DISCONNECTED_POLL_INTERVAL)
            if (socketManager.connectionState.value != WebSocketState.CONNECTED) {
                socketManager.ensureConnected()
                emit(AbsAdminEvent.Resync)
            }
        }
    }

    private fun List<AbsTask>.resyncedWith(running: List<AbsTask>): List<AbsTask> {
        val finished = filter { old ->
            old.isFinished && running.none { it.id == old.id || old.isReplacedBy(it) }
        }
        return finished +
            running.map { task -> task.copy(progress = find { it.id == task.id }?.progress) }
    }

    private fun List<AbsTask>.withTask(task: AbsTask): List<AbsTask> =
        if (any { it.id == task.id }) {
            map { if (it.id == task.id) task.copy(progress = it.progress) else it }
        } else {
            filterNot { it.isReplacedBy(task) } + task
        }

    private fun List<AbsTask>.withProgress(libraryItemId: String, percent: Double): List<AbsTask> =
        map {
            if (!it.isFinished && it.data?.libraryItemId == libraryItemId) {
                it.copy(progress = percent.roundToInt().coerceIn(0, 100))
            } else {
                it
            }
        }

    private suspend fun <T : Any> request(
        service: Lazy<AudiobookshelfApiService> = apiService,
        call: suspend (AudiobookshelfApiService) -> Response<T>,
    ): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                if (
                    preferencesRepository.getOfflineMode() ||
                        !networkConnectivityMonitor.isCurrentlyConnected()
                ) {
                    return@withContext Result.failure(IOException("No network connection"))
                }
                val response = call(service.get())
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Result.success(body)
                } else {
                    Result.failure(
                        AbsRequestException(
                            status = response.code(),
                            serverMessage = serverMessage(response.errorBody()?.string()),
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Audiobookshelf admin request failed")
                Result.failure(e)
            }
        }

    private fun serverMessage(body: String?): String? {
        val text = body?.trim().orEmpty()
        val message =
            when {
                text.startsWith("<") -> null
                text.startsWith("{") ->
                    runCatching { Json.parseToJsonElement(text) as? JsonObject }
                        .getOrNull()
                        ?.let { it["error"] ?: it["message"] }
                        ?.let { (it as? JsonPrimitive)?.contentOrNull }
                else -> text
            }
        return message
            ?.takeIf { it.isNotBlank() && it !in GENERIC_SERVER_MESSAGES }
            ?.take(SERVER_MESSAGE_MAX_CHARS)
    }
}
