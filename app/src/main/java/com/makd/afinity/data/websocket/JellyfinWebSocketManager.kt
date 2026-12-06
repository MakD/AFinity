package com.makd.afinity.data.websocket

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.makd.afinity.data.manager.MediaChangeManager
import com.makd.afinity.data.manager.MediaRefreshBus
import com.makd.afinity.data.manager.RefreshTrigger
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.util.ItemIds
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.sockets.SocketApiState
import org.jellyfin.sdk.model.api.GeneralCommand
import org.jellyfin.sdk.model.api.GeneralCommandMessage
import org.jellyfin.sdk.model.api.GroupUpdate
import org.jellyfin.sdk.model.api.LibraryChangedMessage
import org.jellyfin.sdk.model.api.PlayMessage
import org.jellyfin.sdk.model.api.PlayRequest
import org.jellyfin.sdk.model.api.PlaystateMessage
import org.jellyfin.sdk.model.api.PlaystateRequest
import org.jellyfin.sdk.model.api.RestartRequiredMessage
import org.jellyfin.sdk.model.api.ScheduledTasksInfoMessage
import org.jellyfin.sdk.model.api.SendCommand
import org.jellyfin.sdk.model.api.SeriesTimerCancelledMessage
import org.jellyfin.sdk.model.api.SeriesTimerCreatedMessage
import org.jellyfin.sdk.model.api.ServerRestartingMessage
import org.jellyfin.sdk.model.api.ServerShuttingDownMessage
import org.jellyfin.sdk.model.api.SessionInfoDto
import org.jellyfin.sdk.model.api.SessionsMessage
import org.jellyfin.sdk.model.api.SyncPlayCommandMessage
import org.jellyfin.sdk.model.api.SyncPlayGroupUpdateMessage
import org.jellyfin.sdk.model.api.TaskInfo
import org.jellyfin.sdk.model.api.TaskState
import org.jellyfin.sdk.model.api.TimerCancelledMessage
import org.jellyfin.sdk.model.api.TimerCreatedMessage
import org.jellyfin.sdk.model.api.UserDataChangedMessage
import timber.log.Timber

@Singleton
class JellyfinWebSocketManager
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val mediaChangeManager: MediaChangeManager,
    private val mediaRefreshBus: MediaRefreshBus,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private var reconnectJob: Job? = null
    private var libraryTaskWasRunning = false
    private var hasConnectedBefore = false
    private var lastSessionKey: String? = null
    private var resyncedForThisConnection = false
    private var pendingResync: Job? = null
    private val libraryScanWatch = MutableStateFlow(false)
    private val socketDispatcher = Dispatchers.IO.limitedParallelism(1)

    private companion object {
        val RESYNC_SETTLE = 1.seconds
        const val SUBSCRIPTION_RETRY_DELAY_MS = 3_000L
        const val SUBSCRIPTION_IMMEDIATE_RETRIES = 3
        const val LIBRARY_SCAN_TASK_KEY = "RefreshLibrary"
    }

    private val _connectionState = MutableStateFlow(WebSocketState.DISCONNECTED)
    val connectionState: StateFlow<WebSocketState> = _connectionState.asStateFlow()

    private val _liveSessions = MutableSharedFlow<List<SessionInfoDto>>(replay = 0)
    val liveSessions: SharedFlow<List<SessionInfoDto>> = _liveSessions.asSharedFlow()

    private val _liveTasks = MutableSharedFlow<List<TaskInfo>>(replay = 0)
    val liveTasks = _liveTasks.asSharedFlow()

    private val _restartRequired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val restartRequired: SharedFlow<Unit> = _restartRequired.asSharedFlow()

    private val _syncPlayCommands = MutableSharedFlow<SendCommand>(extraBufferCapacity = 16)
    val syncPlayCommands: SharedFlow<SendCommand> = _syncPlayCommands.asSharedFlow()

    private val _remotePlaystateCommands =
        MutableSharedFlow<PlaystateRequest>(extraBufferCapacity = 16)
    val remotePlaystateCommands: SharedFlow<PlaystateRequest> =
        _remotePlaystateCommands.asSharedFlow()

    private val _remoteGeneralCommands = MutableSharedFlow<GeneralCommand>(extraBufferCapacity = 16)
    val remoteGeneralCommands: SharedFlow<GeneralCommand> = _remoteGeneralCommands.asSharedFlow()

    private val _remotePlayCommands = MutableSharedFlow<PlayRequest>(extraBufferCapacity = 16)
    val remotePlayCommands: SharedFlow<PlayRequest> = _remotePlayCommands.asSharedFlow()

    private val _syncPlayGroupUpdates = MutableSharedFlow<GroupUpdate>(extraBufferCapacity = 16)
    val syncPlayGroupUpdates: SharedFlow<GroupUpdate> = _syncPlayGroupUpdates.asSharedFlow()

    private val _liveTvTimerEvents = MutableSharedFlow<UUID?>(extraBufferCapacity = 64)
    val liveTvTimerEvents: SharedFlow<UUID?> = _liveTvTimerEvents.asSharedFlow()

    private val restartEpoch = MutableStateFlow(0)

    init {
        scope.launch {
            ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(sessionManager.currentSession, restartEpoch) { session, epoch ->
                        session to epoch
                    }
                    .distinctUntilChanged { (oldSession, oldEpoch), (newSession, newEpoch) ->
                        oldEpoch == newEpoch &&
                            oldSession?.userId == newSession?.userId &&
                            oldSession?.serverId == newSession?.serverId &&
                            oldSession?.serverUrl == newSession?.serverUrl
                    }
                    .collectLatest { (session, _) ->
                        reconnectJob?.cancel()
                        reconnectJob = null
                        val sessionKey = session?.let { "${it.serverId}|${it.userId}" }
                        if (sessionKey != lastSessionKey) {
                            lastSessionKey = sessionKey
                            hasConnectedBefore = false
                        }
                        resyncedForThisConnection = false
                        if (session == null) {
                            _connectionState.value = WebSocketState.DISCONNECTED
                            return@collectLatest
                        }
                        runSocket()
                    }
            }
            _connectionState.value = WebSocketState.DISCONNECTED
        }
    }

    private suspend fun runSocket() {
        val currentApiClient = sessionManager.getCurrentApiClient() ?: return
        try {
            withContext(socketDispatcher) {
                launch { monitorSocketState(currentApiClient) }
                launch { subscribeToLibraryChanges(currentApiClient) }
                launch { subscribeToUserDataChanges(currentApiClient) }
                launch {
                    val sessionDemand =
                        combine(
                            sessionManager.currentSession.map { it?.isAdmin == true },
                            _liveSessions.subscriptionCount,
                        ) { isAdmin, listeners ->
                            isAdmin && listeners > 0
                        }
                    whileDemanded(sessionDemand) { subscribeToSessionChanges(currentApiClient) }
                }
                launch { subscribeToPlayCommands(currentApiClient) }
                launch { subscribeToGeneralCommands(currentApiClient) }
                launch { subscribeToServerMessages(currentApiClient) }
                launch {
                    val taskDemand =
                        combine(_liveTasks.subscriptionCount, libraryScanWatch) { listeners, watch
                            ->
                            listeners > 0 || watch
                        }
                    whileDemanded(taskDemand) { subscribeToTaskChanges(currentApiClient) }
                }
                launch { subscribeToSyncPlayCommands(currentApiClient) }
                launch { subscribeToSyncPlayGroupUpdates(currentApiClient) }
                launch { subscribeToLiveTvTimers(currentApiClient) }
            }
        } finally {
            pendingResync?.cancel()
            pendingResync = null
            resyncedForThisConnection = false
            _connectionState.value = WebSocketState.DISCONNECTED
        }
    }

    private suspend fun whileDemanded(demand: Flow<Boolean>, subscription: suspend () -> Unit) {
        demand.distinctUntilChanged().collectLatest { wanted -> if (wanted) subscription() }
    }

    private fun scheduleResync() {
        pendingResync?.cancel()
        pendingResync = scope.launch {
            delay(RESYNC_SETTLE)
            if (_connectionState.value != WebSocketState.CONNECTED) return@launch
            if (!resyncedForThisConnection) {
                resyncedForThisConnection = true
                scope.launch { mediaChangeManager.resyncUserData() }
                if (hasConnectedBefore) {
                    Timber.d("WebSocket reconnected - resyncing user data and content")
                    mediaRefreshBus.emit(RefreshTrigger.USER_DATA_CHANGED)
                    mediaRefreshBus.emit(RefreshTrigger.CONTENT_RESYNC)
                }
            }
            hasConnectedBefore = true
        }
    }

    private suspend fun monitorSocketState(apiClient: ApiClient) {
        try {
            _connectionState.value = WebSocketState.CONNECTING

            var previousState: WebSocketState? = null

            apiClient.webSocket.state.collect { socketState ->
                val newState =
                    when (socketState) {
                        is SocketApiState.Connected -> WebSocketState.CONNECTED
                        is SocketApiState.Connecting -> WebSocketState.CONNECTING
                        is SocketApiState.Disconnected -> WebSocketState.DISCONNECTED
                    }

                if (
                    previousState == WebSocketState.CONNECTED &&
                        newState != WebSocketState.CONNECTED
                ) {
                    pendingResync?.cancel()
                    pendingResync = null
                    resyncedForThisConnection = false
                }

                val becameConnected =
                    newState == WebSocketState.CONNECTED &&
                        previousState != WebSocketState.CONNECTED
                previousState = newState
                _connectionState.value = newState

                if (becameConnected) scheduleResync()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to monitor WebSocket state")
            _connectionState.value = WebSocketState.ERROR
        }
    }

    private suspend fun <T : Any> collectWithRetry(
        name: String,
        subscribe: () -> Flow<T>,
        handler: suspend (T) -> Unit,
    ) {
        var consecutiveFailures = 0
        while (true) {
            try {
                subscribe().collect {
                    consecutiveFailures = 0
                    handler(it)
                }
                consecutiveFailures++
                Timber.w("$name subscription ended without error - resubscribing")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                consecutiveFailures++
                Timber.e(e, "$name subscription failed ($consecutiveFailures) - resubscribing")
            }
            if (consecutiveFailures > SUBSCRIPTION_IMMEDIATE_RETRIES) {
                delay(SUBSCRIPTION_RETRY_DELAY_MS.milliseconds)
            }
        }
    }

    private suspend fun subscribeToLibraryChanges(apiClient: ApiClient) {
        collectWithRetry(
            "Library changes",
            { apiClient.webSocket.subscribe(LibraryChangedMessage::class) },
        ) { message ->
            handleLibraryChanged(message)
        }
    }

    private suspend fun subscribeToUserDataChanges(apiClient: ApiClient) {
        collectWithRetry(
            "User data changes",
            { apiClient.webSocket.subscribe(UserDataChangedMessage::class) },
        ) { message ->
            handleUserDataChanged(message)
        }
    }

    private suspend fun subscribeToSessionChanges(apiClient: ApiClient) {
        collectWithRetry(
            "Sessions",
            { apiClient.webSocket.subscribe(SessionsMessage::class) },
        ) { message ->
            handleSessionsUpdate(message)
        }
    }

    private suspend fun subscribeToPlayCommands(apiClient: ApiClient) {
        coroutineScope {
            launch {
                collectWithRetry(
                    "Play commands",
                    { apiClient.webSocket.subscribe(PlayMessage::class) },
                ) { message ->
                    handlePlayCommand(message)
                }
            }

            launch {
                collectWithRetry(
                    "Playstate commands",
                    { apiClient.webSocket.subscribe(PlaystateMessage::class) },
                ) { message ->
                    handlePlaystateCommand(message)
                }
            }
        }
    }

    private suspend fun subscribeToServerMessages(apiClient: ApiClient) {
        coroutineScope {
            launch {
                collectWithRetry(
                    "Server restarting",
                    { apiClient.webSocket.subscribe(ServerRestartingMessage::class) },
                ) {
                    handleServerRestarting()
                }
            }

            launch {
                collectWithRetry(
                    "Server shutdown",
                    { apiClient.webSocket.subscribe(ServerShuttingDownMessage::class) },
                ) {
                    handleServerShutdown()
                }
            }

            launch {
                collectWithRetry(
                    "Restart required",
                    { apiClient.webSocket.subscribe(RestartRequiredMessage::class) },
                ) {
                    _restartRequired.tryEmit(Unit)
                }
            }
        }
    }

    private fun handleLibraryChanged(message: LibraryChangedMessage) {
        libraryScanWatch.value = true
        val update = message.data
        Timber.d(
            "Library changed - added=${update?.itemsAdded?.size ?: 0}, updated=${update?.itemsUpdated?.size ?: 0}, removed=${update?.itemsRemoved?.size ?: 0}",
        )
        val removed = update?.itemsRemoved.orEmpty()
        val added = update?.itemsAdded.orEmpty()
        val hasStructuralChange = added.isNotEmpty() || removed.isNotEmpty()
        if (hasStructuralChange) {
            if (removed.isNotEmpty()) mediaChangeManager.notifyItemsRemoved(removed)
            if (added.isNotEmpty()) mediaChangeManager.notifyItemsAdded(added)
            mediaRefreshBus.emit(RefreshTrigger.LIBRARY_CHANGED)
            mediaChangeManager.notifyLibraryContentChanged(
                "library changed websocket event",
                removalOnly = added.isEmpty(),
            )
            return
        }

        val updated = update?.itemsUpdated.orEmpty()
        if (updated.isNotEmpty()) {
            mediaChangeManager.notifyLibraryMetadataChanged("library items updated websocket event")

            val ids = updated.mapNotNull { raw ->
                ItemIds.canonical(raw)?.let { canonical ->
                    try {
                        UUID.fromString(canonical)
                    } catch (_: IllegalArgumentException) {
                        null
                    }
                }
            }
            scope.launch { mediaChangeManager.publishContentChanges(ids) }
        }
    }

    private suspend fun subscribeToTaskChanges(apiClient: ApiClient) {
        collectWithRetry(
            "Tasks",
            { apiClient.webSocket.subscribe(ScheduledTasksInfoMessage::class) },
        ) { message ->
            message.data?.let { tasks ->
                _liveTasks.emit(tasks)
                handleScheduledTasksChanged(tasks)
            }
        }
    }

    private fun handleScheduledTasksChanged(tasks: List<TaskInfo>) {
        val isRunning = tasks.any { task ->
            task.key == LIBRARY_SCAN_TASK_KEY && task.state != TaskState.IDLE
        }

        if (isRunning && !libraryTaskWasRunning) {
            Timber.d("Library scan running")
        } else if (!isRunning && libraryTaskWasRunning) {
            Timber.d("Library scan finished - refreshing library sections")
            mediaRefreshBus.emit(RefreshTrigger.LIBRARY_CHANGED)
            mediaChangeManager.notifyLibraryContentChanged("library scan completed")
        }
        libraryTaskWasRunning = isRunning
        if (!isRunning) libraryScanWatch.value = false
    }

    private suspend fun handleUserDataChanged(message: UserDataChangedMessage) {
        val userDataList = message.data?.userDataList ?: return
        if (userDataList.isNotEmpty()) {
            Timber.d("Batch processing ${userDataList.size} user data changes")
            mediaChangeManager.applyUserDataChangesBatch(userDataList)
        }
    }

    private suspend fun handleSessionsUpdate(message: SessionsMessage) {
        Timber.d("WebSocket: Sessions updated !")
        message.data?.let { sessions -> _liveSessions.emit(sessions) }
    }

    private suspend fun handlePlayCommand(message: PlayMessage) {
        val request = message.data
        if (request == null) {
            Timber.w("Remote play command received but data is null")
            return
        }
        Timber.d("Remote play command: ${request.playCommand}, ${request.itemIds?.size} item(s)")
        _remotePlayCommands.emit(request)
    }

    private suspend fun handlePlaystateCommand(message: PlaystateMessage) {
        val request = message.data
        if (request == null) {
            Timber.w("Remote playstate command received but data is null")
            return
        }
        Timber.d("Remote playstate command: ${request.command}")
        _remotePlaystateCommands.emit(request)
    }

    private suspend fun subscribeToGeneralCommands(apiClient: ApiClient) {
        collectWithRetry(
            "General commands",
            { apiClient.webSocket.subscribe(GeneralCommandMessage::class) },
        ) { message ->
            val command = message.data
            if (command == null) {
                Timber.w("Remote general command received but data is null")
            } else {
                Timber.d("Remote general command: ${command.name}")
                _remoteGeneralCommands.emit(command)
            }
        }
    }

    private fun handleServerRestarting() {
        Timber.w("Server is restarting")
        _connectionState.value = WebSocketState.SERVER_RESTARTING
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(20.seconds)
            Timber.d("Server restart grace elapsed — restarting socket")
            restartEpoch.update { it + 1 }
        }
    }

    private fun handleServerShutdown() {
        Timber.w("Server is shutting down")
        _connectionState.value = WebSocketState.SERVER_SHUTDOWN
    }

    private suspend fun subscribeToSyncPlayCommands(apiClient: ApiClient) {
        collectWithRetry(
            "SyncPlay commands",
            { apiClient.webSocket.subscribe(SyncPlayCommandMessage::class) },
        ) { message ->
            if (message.data == null) {
                Timber.w(
                    "SyncPlay: SyncPlayCommandMessage received but data is null — SDK deserialization failed",
                )
            } else {
                Timber.d(
                    "SyncPlay: command received — type=${message.data!!.command}, ticks=${message.data!!.positionTicks}",
                )
                _syncPlayCommands.emit(message.data!!)
            }
        }
    }

    private suspend fun subscribeToLiveTvTimers(apiClient: ApiClient) {
        coroutineScope {
            launch {
                collectWithRetry(
                    "Timer created",
                    { apiClient.webSocket.subscribe(TimerCreatedMessage::class) },
                ) { message ->
                    _liveTvTimerEvents.emit(message.data?.programId)
                }
            }
            launch {
                collectWithRetry(
                    "Timer cancelled",
                    { apiClient.webSocket.subscribe(TimerCancelledMessage::class) },
                ) { message ->
                    _liveTvTimerEvents.emit(message.data?.programId)
                }
            }
            launch {
                collectWithRetry(
                    "Series timer created",
                    { apiClient.webSocket.subscribe(SeriesTimerCreatedMessage::class) },
                ) { message ->
                    _liveTvTimerEvents.emit(message.data?.programId)
                }
            }
            launch {
                collectWithRetry(
                    "Series timer cancelled",
                    { apiClient.webSocket.subscribe(SeriesTimerCancelledMessage::class) },
                ) { message ->
                    _liveTvTimerEvents.emit(message.data?.programId)
                }
            }
        }
    }

    private suspend fun subscribeToSyncPlayGroupUpdates(apiClient: ApiClient) {
        collectWithRetry(
            "SyncPlay group updates",
            { apiClient.webSocket.subscribe(SyncPlayGroupUpdateMessage::class) },
        ) { message ->
            _syncPlayGroupUpdates.emit(message.data)
        }
    }
}
