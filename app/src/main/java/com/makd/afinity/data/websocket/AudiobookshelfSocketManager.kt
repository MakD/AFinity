package com.makd.afinity.data.websocket

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.AbsBatchMatchResult
import com.makd.afinity.data.models.audiobookshelf.AbsCoverQuery
import com.makd.afinity.data.models.audiobookshelf.AbsCoverSearchEvent
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownload
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloadEvent
import com.makd.afinity.data.models.audiobookshelf.AbsEreadersResponse
import com.makd.afinity.data.models.audiobookshelf.AbsLogLevels
import com.makd.afinity.data.models.audiobookshelf.AbsLogLine
import com.makd.afinity.data.models.audiobookshelf.AbsMediaShare
import com.makd.afinity.data.models.audiobookshelf.AbsRssFeed
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.audiobookshelf.BookChapter
import com.makd.afinity.data.models.audiobookshelf.Bookmark
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.MediaProgress
import com.makd.afinity.data.models.audiobookshelf.UserPermissions
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.player.audiobookshelf.AudiobookSource
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import com.makd.afinity.util.NetworkConnectivityMonitor
import dagger.Lazy
import io.socket.client.IO
import io.socket.client.Manager
import io.socket.client.Socket
import io.socket.emitter.Emitter
import io.socket.engineio.client.transports.WebSocket
import java.io.IOException
import java.net.URI
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.json.JSONObject
import timber.log.Timber

@Serializable
private data class AbsProgressEventPayload(
    @SerialName("sessionId") val sessionId: String? = null,
    @SerialName("data") val data: MediaProgress? = null,
)

@Serializable
private data class AbsEpisodeAddedPayload(
    @SerialName("libraryItemId") val libraryItemId: String? = null,
)

@Serializable
private data class AbsUserUpdatedPayload(
    @SerialName("id") val id: String? = null,
    @SerialName("username") val username: String? = null,
    @SerialName("type") val type: String? = null,
    @SerialName("permissions") val permissions: UserPermissions? = null,
    @SerialName("mediaProgress") val mediaProgress: List<MediaProgress> = emptyList(),
    @SerialName("bookmarks") val bookmarks: List<Bookmark> = emptyList(),
)

@Serializable
private data class AbsTaskProgressPayload(
    @SerialName("libraryItemId") val libraryItemId: String? = null,
    @SerialName("progress") val progress: Double? = null,
)

@Serializable
private data class AbsItemToolPayload(
    @SerialName("libraryItemId") val libraryItemId: String,
    @SerialName("ino") val ino: String? = null,
    @SerialName("progress") val progress: Double? = null,
    @SerialName("queued") val isQueued: Boolean = false,
)

@Serializable
private data class AbsCoverSearchPayload(
    @SerialName("requestId") val requestId: String? = null,
    @SerialName("provider") val provider: String? = null,
    @SerialName("covers") val covers: List<String?> = emptyList(),
)

@Serializable private data class AbsItemIdPayload(@SerialName("id") val id: String? = null)

private const val IDLE_TIMEOUT_MS = 5 * 60_000L
private const val RESTORE_SETTLE_MS = 1_000L
private const val COVER_SEARCH_CONNECT_MS = 5_000L
private const val COVER_SEARCH_LIMIT_MS = 20_000L
private const val LOG_LINE_BUFFER = 1_024
private const val EPISODE_DOWNLOAD_BUFFER = 4_096
private const val ITEM_TOOL_BUFFER = 256
private const val FULL_PERCENT = 100.0

sealed interface AbsSocketEvent {
    data object ProgressChanged : AbsSocketEvent

    data class ItemsChanged(private val itemIds: Set<String>?) : AbsSocketEvent {
        fun affects(itemId: String): Boolean = itemIds == null || itemId in itemIds
    }

    data class ItemRemoved(val itemId: String) : AbsSocketEvent

    data object SeriesChanged : AbsSocketEvent

    data object AuthorsChanged : AbsSocketEvent

    data class FeedChanged(val feed: AbsRssFeed, val isOpen: Boolean) : AbsSocketEvent

    data class ShareChanged(val share: AbsMediaShare, val isOpen: Boolean) : AbsSocketEvent
}

sealed interface AbsItemToolEvent {
    val itemId: String

    data class TrackProgress(
        override val itemId: String,
        val ino: String,
        val percent: Double,
    ) : AbsItemToolEvent

    data class TagsQueued(override val itemId: String, val isQueued: Boolean) : AbsItemToolEvent
}

sealed interface AbsAdminEvent {
    data object Resync : AbsAdminEvent

    data object SessionsChanged : AbsAdminEvent

    data object UsersChanged : AbsAdminEvent

    data object LibrariesChanged : AbsAdminEvent

    data object MetadataProvidersChanged : AbsAdminEvent

    data object NotificationsChanged : AbsAdminEvent

    data object EreadersChanged : AbsAdminEvent

    data object BackupRestored : AbsAdminEvent

    data class TaskChanged(val task: AbsTask) : AbsAdminEvent

    data class TaskProgress(val libraryItemId: String, val percent: Double) : AbsAdminEvent
}

@Singleton
class AudiobookshelfSocketManager
@Inject
constructor(
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val playbackManager: AudiobookshelfPlaybackManager,
    private val audiobookshelfPlayer: Lazy<AudiobookshelfPlayer>,
    private val networkMonitor: NetworkConnectivityMonitor,
    private val preferencesRepository: PreferencesRepository,
    @ApplicationScope private val scope: CoroutineScope,
) : DefaultLifecycleObserver {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private var socket: Socket? = null
    private var isForeground = false
    private var idleJob: Job? = null
    private var restoreJob: Job? = null
    @Volatile private var offlineMode: Boolean? = null
    @Volatile private var rejectedToken: String? = null
    private val holdCount = AtomicInteger()
    private val logFollowers = AtomicInteger()

    private val _connectionState = MutableStateFlow(WebSocketState.DISCONNECTED)
    val connectionState: StateFlow<WebSocketState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<AbsSocketEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<AbsSocketEvent> = _events.asSharedFlow()

    private val _adminEvents = MutableSharedFlow<AbsAdminEvent>(extraBufferCapacity = 64)
    val adminEvents: SharedFlow<AbsAdminEvent> = _adminEvents.asSharedFlow()

    private val _episodeDownloads =
        MutableSharedFlow<AbsEpisodeDownloadEvent>(
            extraBufferCapacity = EPISODE_DOWNLOAD_BUFFER,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val episodeDownloads: SharedFlow<AbsEpisodeDownloadEvent> = _episodeDownloads.asSharedFlow()

    private val _itemToolEvents =
        MutableSharedFlow<AbsItemToolEvent>(
            extraBufferCapacity = ITEM_TOOL_BUFFER,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val itemToolEvents: SharedFlow<AbsItemToolEvent> = _itemToolEvents.asSharedFlow()

    private val _batchMatchResults = MutableSharedFlow<AbsBatchMatchResult>(extraBufferCapacity = 4)
    val batchMatchResults: SharedFlow<AbsBatchMatchResult> = _batchMatchResults.asSharedFlow()

    private val _logLines =
        MutableSharedFlow<AbsLogLine>(
            extraBufferCapacity = LOG_LINE_BUFFER,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val logLines: SharedFlow<AbsLogLine> = _logLines.asSharedFlow()

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)

        securePreferencesRepository.onAbsTokenRefreshed = { newToken ->
            val current = socket
            if (current != null && current.connected()) {
                Timber.d("AbsSocket: re-authenticating with refreshed token")
                current.emit("auth", newToken)
            } else if (current == null && rejectedToken != null) {
                Timber.d("AbsSocket: reconnecting with refreshed token")
                scope.launch { ensureConnected() }
            }
        }

        scope.launch {
            preferencesRepository.getOfflineModeFlow().distinctUntilChanged().collect { offline ->
                offlineMode = offline
                if (offline) {
                    disconnect()
                } else if (isForeground && socket == null) {
                    maybeConnect()
                }
            }
        }

        scope.launch {
            combine(
                    audiobookshelfRepository.isAuthenticated,
                    audiobookshelfRepository.currentConfig,
                ) { authenticated, config ->
                    if (authenticated) config?.serverUrl else null
                }
                .distinctUntilChanged()
                .collect { serverUrl ->
                    disconnect()
                    if (serverUrl != null && isForeground) {
                        connect(serverUrl)
                    }
                }
        }

        scope.launch {
            playbackManager.playbackState
                .map { it.sessionId != null && it.isPlaying && it.source == AudiobookSource.ABS }
                .distinctUntilChanged()
                .collect { playing ->
                    if (playing) {
                        idleJob?.cancel()
                        if (isForeground && socket == null) {
                            maybeConnect()
                        }
                    } else if (socket != null) {
                        restartIdleTimer()
                    }
                }
        }

        scope.launch {
            networkMonitor.isNetworkAvailable.collect { available ->
                if (available && isForeground && socket == null) {
                    rejectedToken = null
                    maybeConnect()
                }
            }
        }

        scope.launch {
            audiobookshelfRepository.reconnected.collect {
                rejectedToken = null
                ensureConnected()
            }
        }
    }

    suspend fun keepConnected() {
        holdCount.incrementAndGet()
        idleJob?.cancel()
        try {
            ensureConnected()
            awaitCancellation()
        } finally {
            if (holdCount.decrementAndGet() == 0 && socket != null) restartIdleTimer()
        }
    }

    suspend fun followLog() {
        logFollowers.incrementAndGet()
        try {
            if (_connectionState.value == WebSocketState.CONNECTED) startLogListener(socket)
            awaitCancellation()
        } finally {
            if (logFollowers.decrementAndGet() == 0) socket?.emit("remove_log_listener")
        }
    }

    private fun startLogListener(target: Socket?) {
        target?.emit("set_log_listener", AbsLogLevels.TRACE)
    }

    fun ensureConnected() {
        if (isForeground && socket == null) maybeConnect()
    }

    fun announceItemEdited(itemId: String, changedSeries: Boolean) {
        _events.tryEmit(AbsSocketEvent.ItemsChanged(setOf(itemId)))
        if (changedSeries) _events.tryEmit(AbsSocketEvent.SeriesChanged)
    }

    fun announceItemsEdited(itemIds: Set<String>, changedSeries: Boolean) {
        _events.tryEmit(AbsSocketEvent.ItemsChanged(itemIds))
        if (changedSeries) _events.tryEmit(AbsSocketEvent.SeriesChanged)
    }

    fun announceLibraryEdited() {
        _events.tryEmit(AbsSocketEvent.ItemsChanged(itemIds = null))
        _events.tryEmit(AbsSocketEvent.AuthorsChanged)
    }

    fun announceAuthorEdited() {
        _events.tryEmit(AbsSocketEvent.AuthorsChanged)
    }

    fun announceSeriesEdited() {
        _events.tryEmit(AbsSocketEvent.SeriesChanged)
    }

    fun announceEpisodeQueueCleared(itemId: String) {
        _episodeDownloads.tryEmit(AbsEpisodeDownloadEvent.Cleared(itemId))
    }

    suspend fun applyChapters(itemId: String, duration: Double, chapters: List<BookChapter>) {
        playbackManager.updateChapters(itemId, duration, chapters)
        audiobookshelfRepository.applyChaptersToDownload(itemId, duration, chapters)
    }

    private suspend fun applyItem(item: LibraryItem) {
        audiobookshelfRepository.applyRemoteItem(item)
        if (item.mediaType.equals(ABS_MEDIA_TYPE_PODCAST, ignoreCase = true)) return
        val chapters = item.media.chapters ?: return
        val duration = item.media.duration ?: return
        applyChapters(item.id, duration, chapters)
    }

    suspend fun announceItemRemoved(itemId: String) {
        audiobookshelfRepository.removeRemoteItem(itemId)
        _events.tryEmit(AbsSocketEvent.ItemRemoved(itemId))
        _events.tryEmit(AbsSocketEvent.ItemsChanged(setOf(itemId)))
    }

    suspend fun announceItemsRemoved(itemIds: Set<String>) {
        itemIds.forEach { itemId ->
            audiobookshelfRepository.removeRemoteItem(itemId)
            _events.emit(AbsSocketEvent.ItemRemoved(itemId))
        }
        _events.emit(AbsSocketEvent.ItemsChanged(itemIds))
    }

    fun cancelScan(libraryId: String): Boolean {
        val current = socket
        if (current == null || _connectionState.value != WebSocketState.CONNECTED) return false
        current.emit("cancel_scan", libraryId)
        return true
    }

    fun searchCovers(query: AbsCoverQuery): Flow<AbsCoverSearchEvent> = callbackFlow {
        ensureConnected()
        withTimeoutOrNull(COVER_SEARCH_CONNECT_MS.milliseconds) {
            _connectionState.first { it == WebSocketState.CONNECTED }
        }
        val current = socket
        if (current == null || _connectionState.value != WebSocketState.CONNECTED) {
            throw IOException("Not connected to the Audiobookshelf server")
        }

        val requestId = UUID.randomUUID().toString()
        val isFinished = AtomicBoolean(false)
        val listeners = mutableMapOf<String, Emitter.Listener>()

        fun listen(event: String, onPayload: (AbsCoverSearchPayload) -> Unit) {
            val listener = Emitter.Listener { args ->
                val payload = parseCoverSearch(args.firstOrNull(), event)
                if (payload?.requestId == requestId) onPayload(payload)
            }
            listeners[event] = listener
            current.on(event, listener)
        }

        listen("cover_search_result") {
            trySend(
                AbsCoverSearchEvent.Found(it.provider.orEmpty(), it.covers.filterNotNull()),
            )
        }
        listen("cover_search_provider_error") {
            trySend(AbsCoverSearchEvent.ProviderFailed(it.provider.orEmpty()))
        }
        listen("cover_search_complete") {
            isFinished.set(true)
            close()
        }
        listen("cover_search_error") {
            isFinished.set(true)
            close(IOException("The server stopped the cover search"))
        }

        val connectionWatch = launch {
            _connectionState.first { it != WebSocketState.CONNECTED }
            isFinished.set(true)
            close(IOException("Connection lost during the cover search"))
        }
        val timeLimit = launch {
            delay(COVER_SEARCH_LIMIT_MS.milliseconds)
            close(IOException("The cover search took too long"))
        }

        current.emit(
            "search_covers",
            JSONObject()
                .put("requestId", requestId)
                .put("title", query.title)
                .put("author", query.author)
                .put("provider", query.provider)
                .put("podcast", query.isPodcast),
        )

        awaitClose {
            connectionWatch.cancel()
            timeLimit.cancel()
            listeners.forEach { (event, listener) -> current.off(event, listener) }
            if (!isFinished.get()) current.emit("cancel_cover_search", requestId)
        }
    }
        .buffer(Channel.UNLIMITED)

    private fun parseCoverSearch(payload: Any?, source: String): AbsCoverSearchPayload? {
        val raw = payload?.toString() ?: return null
        return try {
            json.decodeFromString<AbsCoverSearchPayload>(raw)
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse $source (${e::class.simpleName})")
            null
        }
    }

    private fun restartIdleTimer() {
        idleJob?.cancel()
        if (holdCount.get() > 0) return
        idleJob = scope.launch {
            delay(IDLE_TIMEOUT_MS.milliseconds)
            val state = playbackManager.playbackState.value
            val playing =
                state.sessionId != null && state.isPlaying && state.source == AudiobookSource.ABS
            if (!playing && holdCount.get() == 0) {
                Timber.d("AbsSocket: idle timeout without playback — disconnecting")
                disconnect()
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        isForeground = true
        rejectedToken = null
        maybeConnect()
    }

    override fun onStop(owner: LifecycleOwner) {
        isForeground = false
        disconnect()
    }

    private fun maybeConnect() {
        if (!audiobookshelfRepository.isAuthenticated.value) return
        val serverUrl = audiobookshelfRepository.currentConfig.value?.serverUrl ?: return
        connect(serverUrl)
    }

    @Synchronized
    private fun connect(serverUrl: String) {
        if (socket != null || offlineMode != false) return
        val token = securePreferencesRepository.getCachedAudiobookshelfToken()
        if (token == null) {
            Timber.w("AbsSocket: no token available, skipping connect")
            return
        }
        if (token == rejectedToken) return
        rejectedToken = null

        Timber.d("AbsSocket: connecting to $serverUrl")
        _connectionState.value = WebSocketState.CONNECTING

        try {
            val options =
                IO.Options().apply {
                    transports = arrayOf(WebSocket.NAME)
                    reconnection = true
                    reconnectionDelay = 1_000
                    reconnectionDelayMax = 30_000
                    reconnectionAttempts = 5
                }

            val newSocket = IO.socket(URI.create(serverUrl), options)
            socket = newSocket
            var sentToken: String = token

            newSocket.on(Socket.EVENT_CONNECT) {
                Timber.d("AbsSocket: connected, sending auth")
                sentToken = securePreferencesRepository.getCachedAudiobookshelfToken() ?: sentToken
                newSocket.emit("auth", sentToken)
            }
            newSocket.on("init") {
                Timber.d("AbsSocket: authenticated (init received)")
                _connectionState.value = WebSocketState.CONNECTED
                if (logFollowers.get() > 0) startLogListener(newSocket)
                _adminEvents.tryEmit(AbsAdminEvent.Resync)
                restartIdleTimer()
            }
            newSocket.on("auth_failed") {
                Timber.w("AbsSocket: auth_failed")
                rejectedToken = sentToken
                disconnect()
                if (securePreferencesRepository.getCachedAudiobookshelfToken() == sentToken) {
                    scope.launch { audiobookshelfRepository.refreshCurrentAccount() }
                } else {
                    ensureConnected()
                }
            }
            newSocket.on(Socket.EVENT_DISCONNECT) { args ->
                Timber.d("AbsSocket: disconnected (${args.joinToString()})")
                _connectionState.value = WebSocketState.DISCONNECTED
            }
            newSocket.on(Socket.EVENT_CONNECT_ERROR) { args ->
                Timber.w("AbsSocket: connect error (${args.joinToString()})")
                _connectionState.value = WebSocketState.ERROR
            }
            newSocket.io().on(Manager.EVENT_RECONNECT_FAILED) {
                Timber.w("AbsSocket: reconnection attempts exhausted")
                teardown(WebSocketState.ERROR)
            }

            newSocket.on("user_item_progress_updated") { args ->
                handleProgressEvent(args.firstOrNull())
            }
            newSocket.on("user_updated") { args -> handleUserUpdated(args.firstOrNull()) }
            newSocket.on("user_session_closed") { args ->
                (args.firstOrNull() as? String)?.let(::handleSessionClosed)
            }

            newSocket.on("item_added") { args ->
                handleItemUpsert(args.firstOrNull(), "item_added")
            }
            newSocket.on("item_updated") { args ->
                handleItemUpsert(args.firstOrNull(), "item_updated")
            }
            newSocket.on("item_removed") { args -> handleItemRemoved(args.firstOrNull()) }
            newSocket.on("items_added") { args ->
                handleItemsUpsert(args.firstOrNull(), "items_added")
            }
            newSocket.on("items_updated") { args ->
                handleItemsUpsert(args.firstOrNull(), "items_updated")
            }
            newSocket.on("episode_added") { args -> handleEpisodeAdded(args.firstOrNull()) }
            newSocket.on("episode_download_queued") { args ->
                handleEpisodeDownload(args.firstOrNull(), AbsEpisodeDownloadEvent::Queued)
            }
            newSocket.on("episode_download_started") { args ->
                handleEpisodeDownload(args.firstOrNull(), AbsEpisodeDownloadEvent::Started)
            }
            newSocket.on("episode_download_finished") { args ->
                handleEpisodeDownload(args.firstOrNull(), AbsEpisodeDownloadEvent::Finished)
            }
            newSocket.on("episode_download_queue_cleared") { args ->
                (args.firstOrNull() as? String)?.let { itemId ->
                    _episodeDownloads.tryEmit(AbsEpisodeDownloadEvent.Cleared(itemId))
                }
            }

            listOf("task_started", "task_finished").forEach { event ->
                newSocket.on(event) { args -> handleTaskChanged(args.firstOrNull(), event) }
            }
            newSocket.on("task_progress") { args -> handleTaskProgress(args.firstOrNull()) }
            newSocket.on("user_stream_update") {
                _adminEvents.tryEmit(AbsAdminEvent.SessionsChanged)
            }
            listOf("user_added", "user_removed", "user_online", "user_offline").forEach { event ->
                newSocket.on(event) { _adminEvents.tryEmit(AbsAdminEvent.UsersChanged) }
            }

            listOf("library_added", "library_updated", "library_removed").forEach { event ->
                newSocket.on(event) { handleLibrariesChanged(event) }
            }

            listOf("custom_metadata_provider_added", "custom_metadata_provider_removed").forEach {
                newSocket.on(it) { _adminEvents.tryEmit(AbsAdminEvent.MetadataProvidersChanged) }
            }

            newSocket.on("notifications_updated") {
                _adminEvents.tryEmit(AbsAdminEvent.NotificationsChanged)
            }

            newSocket.on("ereader-devices-updated") { args ->
                handleEreadersChanged(args.firstOrNull())
            }

            newSocket.on("rss_feed_open") { args ->
                handleFeedChanged(args.firstOrNull(), isOpen = true)
            }
            newSocket.on("rss_feed_closed") { args ->
                handleFeedChanged(args.firstOrNull(), isOpen = false)
            }

            newSocket.on("share_open") { args ->
                handleShareChanged(args.firstOrNull(), isOpen = true)
            }
            newSocket.on("share_closed") { args ->
                handleShareChanged(args.firstOrNull(), isOpen = false)
            }

            newSocket.on("track_started") { args ->
                handleItemTool(args.firstOrNull()) { it.toTrackProgress(0.0) }
            }
            newSocket.on("track_progress") { args ->
                handleItemTool(args.firstOrNull()) { it.toTrackProgress(it.progress ?: 0.0) }
            }
            newSocket.on("track_finished") { args ->
                handleItemTool(args.firstOrNull()) { it.toTrackProgress(FULL_PERCENT) }
            }
            newSocket.on("metadata_embed_queue_update") { args ->
                handleItemTool(args.firstOrNull()) {
                    AbsItemToolEvent.TagsQueued(it.libraryItemId, it.isQueued)
                }
            }
            newSocket.on("batch_quickmatch_complete") { args ->
                handleBatchMatch(args.firstOrNull())
            }

            newSocket.on("log") { args -> handleLogLine(args.firstOrNull()) }

            newSocket.on("backup_applied") {
                Timber.d("AbsSocket: a backup was restored on the server")
                _adminEvents.tryEmit(AbsAdminEvent.BackupRestored)
                reloadAfterRestore()
            }

            listOf("series_added", "series_updated", "series_removed").forEach { event ->
                newSocket.on(event) {
                    Timber.d("AbsSocket: event=$event")
                    _events.tryEmit(AbsSocketEvent.SeriesChanged)
                }
            }

            listOf("author_added", "author_updated", "author_removed").forEach { event ->
                newSocket.on(event) { _events.tryEmit(AbsSocketEvent.AuthorsChanged) }
            }

            newSocket.connect()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "AbsSocket: failed to create socket")
            socket = null
            _connectionState.value = WebSocketState.ERROR
        }
    }

    private fun handleLogLine(payload: Any?) {
        if (_logLines.subscriptionCount.value == 0) return
        val raw = payload?.toString() ?: return
        try {
            _logLines.tryEmit(json.decodeFromString<AbsLogLine>(raw))
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse log (${e::class.simpleName})")
        }
    }

    private fun handleEreadersChanged(payload: Any?) {
        _adminEvents.tryEmit(AbsAdminEvent.EreadersChanged)
        val raw = payload?.toString() ?: return
        try {
            val change = json.decodeFromString<AbsEreadersResponse>(raw)
            audiobookshelfRepository.applyEreaders(change.ereaders)
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse e-readers (${e::class.simpleName})")
        }
    }

    private fun handleFeedChanged(payload: Any?, isOpen: Boolean) {
        val raw = payload?.toString() ?: return
        try {
            val feed = json.decodeFromString<AbsRssFeed>(raw)
            _events.tryEmit(AbsSocketEvent.FeedChanged(feed, isOpen))
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse an RSS feed (${e::class.simpleName})")
        }
    }

    private fun handleShareChanged(payload: Any?, isOpen: Boolean) {
        val raw = payload?.toString() ?: return
        try {
            val share = json.decodeFromString<AbsMediaShare>(raw)
            _events.tryEmit(AbsSocketEvent.ShareChanged(share, isOpen))
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse a share link (${e::class.simpleName})")
        }
    }

    private fun handleItemTool(
        payload: Any?,
        toEvent: (AbsItemToolPayload) -> AbsItemToolEvent?,
    ) {
        if (_itemToolEvents.subscriptionCount.value == 0) return
        val raw = payload?.toString() ?: return
        try {
            toEvent(json.decodeFromString<AbsItemToolPayload>(raw))?.let(_itemToolEvents::tryEmit)
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse an audio tool event (${e::class.simpleName})")
        }
    }

    private fun AbsItemToolPayload.toTrackProgress(percent: Double): AbsItemToolEvent? = ino?.let {
        AbsItemToolEvent.TrackProgress(libraryItemId, it, percent)
    }

    private fun handleBatchMatch(payload: Any?) {
        val raw = payload?.toString() ?: return
        try {
            _batchMatchResults.tryEmit(json.decodeFromString<AbsBatchMatchResult>(raw))
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse a match result (${e::class.simpleName})")
        }
    }

    private fun handleEpisodeDownload(
        payload: Any?,
        toEvent: (AbsEpisodeDownload) -> AbsEpisodeDownloadEvent,
    ) {
        if (_episodeDownloads.subscriptionCount.value == 0) return
        val raw = payload?.toString() ?: return
        try {
            _episodeDownloads.tryEmit(toEvent(json.decodeFromString<AbsEpisodeDownload>(raw)))
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse an episode download (${e::class.simpleName})")
        }
    }

    private fun handleTaskChanged(payload: Any?, source: String) {
        if (_adminEvents.subscriptionCount.value == 0) return
        val raw = payload?.toString() ?: return
        try {
            _adminEvents.tryEmit(AbsAdminEvent.TaskChanged(json.decodeFromString<AbsTask>(raw)))
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse $source (${e::class.simpleName})")
        }
    }

    private fun handleTaskProgress(payload: Any?) {
        if (_adminEvents.subscriptionCount.value == 0) return
        val raw = payload?.toString() ?: return
        try {
            val event = json.decodeFromString<AbsTaskProgressPayload>(raw)
            val itemId = event.libraryItemId ?: return
            val percent = event.progress ?: return
            _adminEvents.tryEmit(AbsAdminEvent.TaskProgress(itemId, percent))
        } catch (e: Exception) {
            Timber.e("AbsSocket: failed to parse task_progress (${e::class.simpleName})")
        }
    }

    private fun handleSessionClosed(sessionId: String) {
        if (audiobookshelfRepository.wasClosedByThisDevice(sessionId)) return
        scope.launch(Dispatchers.Main) {
            val loaded = playbackManager.playbackState.value
            if (loaded.source != AudiobookSource.ABS || loaded.sessionId != sessionId) {
                return@launch
            }
            Timber.d("AbsSocket: session closed on the server, stopping playback")
            audiobookshelfPlayer.get().closeSession()
        }
    }

    private fun handleProgressEvent(payload: Any?) {
        val raw = payload?.toString() ?: return
        scope.launch {
            try {
                val event = json.decodeFromString<AbsProgressEventPayload>(raw)
                val progress = event.data ?: return@launch
                mergeRemoteProgress(
                    listOf(progress),
                    source = "user_item_progress_updated",
                    sessionId = event.sessionId,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(
                    "AbsSocket: failed to parse user_item_progress_updated (${e::class.simpleName})",
                )
            }
        }
    }

    private fun handleUserUpdated(payload: Any?) {
        val raw = payload?.toString() ?: return
        scope.launch {
            try {
                val payload = json.decodeFromString<AbsUserUpdatedPayload>(raw)
                val userId = payload.id
                if (
                    userId == null ||
                        userId != audiobookshelfRepository.currentConfig.value?.absUserId
                ) {
                    Timber.d("AbsSocket: user_updated is for another user")
                    _adminEvents.tryEmit(AbsAdminEvent.UsersChanged)
                    return@launch
                }
                audiobookshelfRepository.applyRemoteAccount(
                    absUserId = userId,
                    username = payload.username,
                    userType = payload.type,
                    permissions = payload.permissions,
                )
                if (payload.mediaProgress.isNotEmpty()) {
                    mergeRemoteProgress(payload.mediaProgress, source = "user_updated")
                }
                audiobookshelfRepository.cacheBookmarks(payload.bookmarks)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e("AbsSocket: failed to parse user_updated (${e::class.simpleName})")
            }
        }
    }

    private suspend fun mergeRemoteProgress(
        progressList: List<MediaProgress>,
        source: String,
        sessionId: String? = null,
    ) {
        val loaded = playbackManager.playbackState.value
        val (forLoaded, others) =
            progressList.partition {
                loaded.sessionId != null &&
                    it.libraryItemId == loaded.itemId &&
                    it.episodeId == loaded.episodeId
            }
        var applied =
            if (others.isNotEmpty()) audiobookshelfRepository.applyRemoteProgress(others) else 0

        val remote = forLoaded.firstOrNull()
        val fromOtherSession =
            remote != null &&
                sessionId != null &&
                sessionId != loaded.sessionId &&
                loaded.source == AudiobookSource.ABS &&
                !loaded.isPlaying
        if (remote != null && fromOtherSession) {
            if (audiobookshelfRepository.applyRemoteProgress(listOf(remote)) > 0) {
                applied++
                val moved = audiobookshelfPlayer.get().followRemoteProgress(remote)
                Timber.d("AbsSocket: paused player followed progress from another device=$moved")
            }
        }

        if (applied > 0) {
            Timber.d("AbsSocket: $source applied $applied/${progressList.size} progress entries")
            _events.tryEmit(AbsSocketEvent.ProgressChanged)
        }
    }

    private fun handleItemUpsert(payload: Any?, source: String) {
        val raw = payload?.toString() ?: return
        scope.launch {
            try {
                val item = json.decodeFromString<LibraryItem>(raw)
                applyItem(item)
                Timber.d("AbsSocket: $source applied for ${item.id}")
                _events.tryEmit(AbsSocketEvent.ItemsChanged(setOf(item.id)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "AbsSocket: failed to parse $source")
            }
        }
    }

    private fun handleItemsUpsert(payload: Any?, source: String) {
        val raw = payload?.toString() ?: return
        scope.launch {
            try {
                val items = json.decodeFromString<List<LibraryItem>>(raw)
                if (items.isEmpty()) return@launch
                items.forEach { applyItem(it) }
                Timber.d("AbsSocket: $source applied for ${items.size} items")
                _events.tryEmit(AbsSocketEvent.ItemsChanged(items.map { it.id }.toSet()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "AbsSocket: failed to parse $source")
            }
        }
    }

    private fun handleEpisodeAdded(payload: Any?) {
        val raw = payload?.toString() ?: return
        scope.launch {
            try {
                val itemId =
                    json.decodeFromString<AbsEpisodeAddedPayload>(raw).libraryItemId
                        ?: return@launch
                audiobookshelfRepository.applyRemoteEpisodeAdded(itemId)
                Timber.d("AbsSocket: episode_added applied for $itemId")
                _events.tryEmit(AbsSocketEvent.ItemsChanged(setOf(itemId)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "AbsSocket: failed to parse episode_added")
            }
        }
    }

    private fun handleLibrariesChanged(event: String) {
        _adminEvents.tryEmit(AbsAdminEvent.LibrariesChanged)
        scope.launch {
            Timber.d("AbsSocket: event=$event")
            audiobookshelfRepository.refreshLibraries().onFailure {
                Timber.w(it, "AbsSocket: library refresh after $event failed")
            }
        }
    }

    @Synchronized
    fun reloadAfterRestore() {
        restoreJob?.cancel()
        restoreJob = scope.launch {
            delay(RESTORE_SETTLE_MS.milliseconds)
            audiobookshelfRepository.reloadAfterRestore()
            _events.tryEmit(AbsSocketEvent.ItemsChanged(itemIds = null))
            _events.tryEmit(AbsSocketEvent.SeriesChanged)
            _events.tryEmit(AbsSocketEvent.ProgressChanged)
            _adminEvents.tryEmit(AbsAdminEvent.Resync)
        }
    }

    private fun handleItemRemoved(payload: Any?) {
        val raw = payload?.toString() ?: return
        scope.launch {
            try {
                val itemId = json.decodeFromString<AbsItemIdPayload>(raw).id ?: return@launch
                announceItemRemoved(itemId)
                Timber.d("AbsSocket: item_removed applied for $itemId")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "AbsSocket: failed to parse item_removed")
            }
        }
    }

    fun disconnect() = teardown(WebSocketState.DISCONNECTED)

    @Synchronized
    private fun teardown(newState: WebSocketState) {
        idleJob?.cancel()
        socket?.let {
            Timber.d("AbsSocket: tearing down socket")
            it.off()
            it.io().off(Manager.EVENT_RECONNECT_FAILED)
            it.disconnect()
        }
        socket = null
        _connectionState.value = newState
    }
}
