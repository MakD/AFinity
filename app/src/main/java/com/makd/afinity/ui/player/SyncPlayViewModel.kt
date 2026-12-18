package com.makd.afinity.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.player.PlayerEvent
import com.makd.afinity.data.models.syncplay.SyncPlayMemberInfo
import com.makd.afinity.data.models.syncplay.SyncPlayState
import com.makd.afinity.data.repository.JellyfinRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.syncplay.SyncPlayRepository
import com.makd.afinity.data.syncplay.SyncPlayGroupEvent
import com.makd.afinity.data.syncplay.SyncPlayRawWebSocket
import com.makd.afinity.data.syncplay.SyncPlayTimeSyncEngine
import com.makd.afinity.data.websocket.JellyfinWebSocketManager
import com.makd.afinity.di.ApplicationScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.UUID
import org.jellyfin.sdk.model.api.GroupInfoDto
import org.jellyfin.sdk.model.api.GroupUpdate
import org.jellyfin.sdk.model.api.PlayQueueUpdate
import org.jellyfin.sdk.model.api.SendCommand
import org.jellyfin.sdk.model.api.SendCommandType
import org.jellyfin.sdk.model.api.SyncPlayGroupDoesNotExistUpdate
import org.jellyfin.sdk.model.api.SyncPlayGroupJoinedUpdate
import org.jellyfin.sdk.model.api.SyncPlayGroupLeftUpdate
import org.jellyfin.sdk.model.api.SyncPlayLibraryAccessDeniedUpdate
import org.jellyfin.sdk.model.api.SyncPlayNotInGroupUpdate
import org.jellyfin.sdk.model.api.SyncPlayPlayQueueUpdate
import org.jellyfin.sdk.model.api.SyncPlayStateUpdate
import org.jellyfin.sdk.model.api.SyncPlayUserJoinedUpdate
import org.jellyfin.sdk.model.api.SyncPlayUserLeftUpdate
import timber.log.Timber

fun interface SyncPlayInterceptor {
    fun handle(event: PlayerEvent): Boolean
}

interface SyncPlayPlayerActions {
    fun executePlay()

    fun executePause()

    fun executeSeek(positionMs: Long)

    val currentPositionMs: Long

    val currentIsPlaying: Boolean

    val currentItemId: UUID?
}

data class SyncPlayUiState(
    val availableGroups: List<GroupInfoDto> = emptyList(),
    val isLoadingGroups: Boolean = false,
    val showGroupSheet: Boolean = false,
    val error: String? = null,
    val isJoining: Boolean = false,
)

sealed class SyncPlayEffect {
    data object GroupJoined : SyncPlayEffect()

    data object GroupLeft : SyncPlayEffect()

    data class ShowError(val message: String) : SyncPlayEffect()

    data class LoadContent(
        val item: AfinityItem,
        val mediaSourceId: String,
        val startPositionMs: Long,
    ) : SyncPlayEffect()
}

@HiltViewModel
class SyncPlayViewModel
@Inject
constructor(
    private val syncPlayRepository: SyncPlayRepository,
    private val webSocketManager: JellyfinWebSocketManager,
    private val timeSyncEngine: SyncPlayTimeSyncEngine,
    private val rawWebSocket: SyncPlayRawWebSocket,
    private val mediaRepository: MediaRepository,
    private val jellyfinRepository: JellyfinRepository,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {
    val syncPlayState: StateFlow<SyncPlayState> = syncPlayRepository.syncPlayState

    private val _uiState = MutableStateFlow(SyncPlayUiState())
    val uiState: StateFlow<SyncPlayUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SyncPlayEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<SyncPlayEffect> = _effects.asSharedFlow()

    private val _memberInfoMap = MutableStateFlow<Map<String, SyncPlayMemberInfo>>(emptyMap())
    val memberInfoMap: StateFlow<Map<String, SyncPlayMemberInfo>> = _memberInfoMap.asStateFlow()

    private var playerActions: SyncPlayPlayerActions? = null

    private var currentPlaylistItemId: UUID? = null

    private var scheduledCommandJob: Job? = null
    private var bufferingFlowJob: Job? = null

    init {
        viewModelScope.launch { collectSyncPlayCommands() }
        viewModelScope.launch { collectRawCommands() }
        viewModelScope.launch { collectGroupUpdates(webSocketManager.syncPlayGroupUpdates, "SDK") }
        viewModelScope.launch { collectGroupUpdates(rawWebSocket.groupUpdates, "raw WS") }
        viewModelScope.launch { collectMemberSessionChanges() }
    }

    fun setPlayerActions(actions: SyncPlayPlayerActions) {
        playerActions = actions
    }

    fun setBufferingFlow(flow: Flow<Boolean>) {
        bufferingFlowJob?.cancel()
        bufferingFlowJob = viewModelScope.launch {
            flow.collect { isBuffering -> onBufferingStateChanged(isBuffering) }
        }
    }

    fun handleLocalPlayerEvent(event: PlayerEvent): Boolean {
        if (!syncPlayRepository.syncPlayState.value.isInGroup) return false
        return when (event) {
            is PlayerEvent.Play -> {
                viewModelScope.launch { syncPlayRepository.unpause() }
                true
            }
            is PlayerEvent.Pause -> {
                viewModelScope.launch { syncPlayRepository.pause() }
                true
            }
            is PlayerEvent.Seek -> {
                viewModelScope.launch { syncPlayRepository.seek(event.positionMs * 10_000L) }
                true
            }
            is PlayerEvent.SeekRelative -> {
                val currentPos = playerActions?.currentPositionMs ?: 0L
                val newPos = (currentPos + event.deltaMs).coerceAtLeast(0L)
                viewModelScope.launch { syncPlayRepository.seek(newPos * 10_000L) }
                false
            }
            is PlayerEvent.OnSeekBarDragFinished -> {
                viewModelScope.launch { syncPlayRepository.seek(event.positionMs * 10_000L) }
                false
            }
            else -> false
        }
    }

    fun loadGroups() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingGroups = true, error = null) }
            val groups = syncPlayRepository.getGroups()
            _uiState.update { it.copy(availableGroups = groups, isLoadingGroups = false) }
        }
    }

    fun createGroup(name: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(error = null, isJoining = true) }
            rawWebSocket.start()
            syncPlayRepository.createGroup(name)
            val itemId = playerActions?.currentItemId ?: return@launch
            val positionMs = playerActions?.currentPositionMs ?: 0L
            syncPlayRepository.setNewQueue(
                itemIds = listOf(itemId),
                position = 0,
                startPositionTicks = positionMs * 10_000L,
            )
        }
    }

    fun joinGroup(groupId: UUID) {
        viewModelScope.launch {
            _uiState.update { it.copy(error = null, isJoining = true) }
            rawWebSocket.start()
            syncPlayRepository.joinGroup(groupId)
        }
    }

    fun leaveGroup() {
        viewModelScope.launch {
            rawWebSocket.stop()
            syncPlayRepository.leaveGroup()
            timeSyncEngine.stop()
            currentPlaylistItemId = null
            _effects.emit(SyncPlayEffect.GroupLeft)
        }
    }

    fun toggleGroupSheet() {
        val willOpen = !_uiState.value.showGroupSheet
        _uiState.update { it.copy(showGroupSheet = willOpen) }
        if (willOpen) {
            rawWebSocket.start()
            loadGroups()
        }
    }

    fun dismissGroupSheet() {
        _uiState.update { it.copy(showGroupSheet = false, isJoining = false) }
    }

    fun onAppBackground() {
        if (!syncPlayRepository.syncPlayState.value.isInGroup) return
        val playlistItemId = currentPlaylistItemId ?: return
        val positionMs = playerActions?.currentPositionMs ?: 0L
        viewModelScope.launch {
            syncPlayRepository.reportBuffering(
                positionTicks = positionMs * 10_000L,
                isPlaying = false,
                playlistItemId = playlistItemId,
            )
        }
    }

    fun onAppForeground() {
        if (!syncPlayRepository.syncPlayState.value.isInGroup) return
        viewModelScope.launch {
            timeSyncEngine.syncOnJoin()
            val playlistItemId = currentPlaylistItemId ?: return@launch
            val positionMs = playerActions?.currentPositionMs ?: 0L
            syncPlayRepository.reportReady(
                positionTicks = positionMs * 10_000L,
                isPlaying = playerActions?.currentIsPlaying ?: false,
                playlistItemId = playlistItemId,
            )
        }
    }

    private suspend fun collectSyncPlayCommands() {
        webSocketManager.syncPlayCommands.collect { command ->
            try {
                handleSyncPlayCommand(command)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error handling SyncPlay command (SDK path)")
            }
        }
    }

    private suspend fun collectRawCommands() {
        rawWebSocket.commands.collect { command ->
            try {
                handleSyncPlayCommand(command)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error handling SyncPlay command (raw WS path)")
            }
        }
    }

    private suspend fun collectGroupUpdates(updates: Flow<GroupUpdate>, path: String) {
        updates.collect { update ->
            try {
                handleGroupUpdate(update)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error handling SyncPlay group update ($path path)")
            }
        }
    }

    private suspend fun handlePlayQueueUpdate(update: PlayQueueUpdate) {
        val groupId = syncPlayRepository.syncPlayState.value.groupId ?: return

        syncPlayRepository.updateFromGroupEvent(
            SyncPlayGroupEvent.QueueChanged(groupId = groupId, update = update),
        )

        val playingItem = update.playlist.getOrNull(update.playingItemIndex) ?: return

        currentPlaylistItemId = playingItem.playlistItemId

        val startPositionMs = update.startPositionTicks / 10_000L

        val alreadyPlaying = playerActions?.currentItemId == playingItem.itemId
        if (alreadyPlaying) {
            playerActions?.executeSeek(startPositionMs)
            syncPlayRepository.reportReady(
                positionTicks = startPositionMs * 10_000L,
                isPlaying = playerActions?.currentIsPlaying ?: false,
                playlistItemId = playingItem.playlistItemId,
            )
            Timber.d(
                "SyncPlay: already playing ${playingItem.itemId}, synced to ${startPositionMs}ms",
            )
            return
        }

        try {
            val item =
                mediaRepository.getItemById(playingItem.itemId)
                    ?: run {
                        Timber.w("SyncPlay: could not load item ${playingItem.itemId}")
                        return
                    }
            val mediaSourceId =
                item.sources.firstOrNull()?.id
                    ?: run {
                        Timber.w("SyncPlay: item ${playingItem.itemId} has no sources")
                        return
                    }
            Timber.d("SyncPlay: loading ${item.name} at ${startPositionMs}ms")
            _effects.emit(SyncPlayEffect.LoadContent(item, mediaSourceId, startPositionMs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "SyncPlay: failed to load item ${playingItem.itemId}")
        }
    }

    private fun handleSyncPlayCommand(command: SendCommand) {
        currentPlaylistItemId = command.playlistItemId
        val rawDelayMs = timeSyncEngine.toScheduledDelayMs(command.`when`)
        val delayMs = rawDelayMs.coerceIn(0L, 3_000L)
        Timber.d(
            "SyncPlay command: ${command.command}, rawDelayMs=$rawDelayMs, clampedDelayMs=$delayMs, ticks=${command.positionTicks}, clockOffset=${timeSyncEngine.clockOffsetMs}ms",
        )
        if (rawDelayMs > 3_000L) {
            Timber.w(
                "SyncPlay: rawDelayMs=$rawDelayMs clamped to 3000ms — likely clock skew. Check time sync.",
            )
        }

        scheduledCommandJob?.cancel()
        scheduledCommandJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs.milliseconds)
            executeCommand(command)
        }
    }

    private fun executeCommand(command: SendCommand) {
        val actions = playerActions ?: return
        when (command.command) {
            SendCommandType.UNPAUSE -> actions.executePlay()
            SendCommandType.PAUSE -> actions.executePause()
            SendCommandType.SEEK -> {
                val positionMs = (command.positionTicks ?: 0L) / 10_000L
                actions.executeSeek(positionMs)
            }
            SendCommandType.STOP -> actions.executePause()
        }
    }

    private suspend fun handleGroupUpdate(update: GroupUpdate) {
        Timber.d("SyncPlay update: type=${update.type}, groupId=${update.groupId}")
        when (update) {
            is SyncPlayGroupJoinedUpdate -> {
                syncPlayRepository.updateFromGroupEvent(
                    SyncPlayGroupEvent.GroupStateRefreshed(update.data),
                )
                timeSyncEngine.syncOnJoin()
                _uiState.update { it.copy(isJoining = false) }
                _effects.emit(SyncPlayEffect.GroupJoined)
            }
            is SyncPlayStateUpdate ->
                syncPlayRepository.updateFromGroupEvent(
                    SyncPlayGroupEvent.StateChanged(update.groupId, update.data.state),
                )
            is SyncPlayUserJoinedUpdate ->
                syncPlayRepository.updateFromGroupEvent(
                    SyncPlayGroupEvent.UserJoined(update.groupId, update.data),
                )
            is SyncPlayUserLeftUpdate ->
                syncPlayRepository.updateFromGroupEvent(
                    SyncPlayGroupEvent.UserLeft(update.groupId, update.data),
                )
            is SyncPlayPlayQueueUpdate -> handlePlayQueueUpdate(update.data)
            is SyncPlayGroupLeftUpdate,
            is SyncPlayNotInGroupUpdate,
            is SyncPlayGroupDoesNotExistUpdate -> {
                if (syncPlayRepository.syncPlayState.value.isInGroup) {
                    syncPlayRepository.updateFromGroupEvent(
                        SyncPlayGroupEvent.GroupLeft(update.groupId),
                    )
                    timeSyncEngine.stop()
                    rawWebSocket.stop()
                    currentPlaylistItemId = null
                    _effects.emit(SyncPlayEffect.GroupLeft)
                }
            }
            is SyncPlayLibraryAccessDeniedUpdate -> {
                val message = "Access denied: ${update.type.serialName}"
                syncPlayRepository.updateFromGroupEvent(
                    SyncPlayGroupEvent.Error(update.type, message),
                )
                _uiState.update { it.copy(error = message, isJoining = false) }
                _effects.emit(SyncPlayEffect.ShowError(message))
            }
        }
    }

    private suspend fun onBufferingStateChanged(isBuffering: Boolean) {
        if (!syncPlayRepository.syncPlayState.value.isInGroup) return
        val playlistItemId = currentPlaylistItemId ?: return
        val positionMs = playerActions?.currentPositionMs ?: 0L
        if (isBuffering) {
            syncPlayRepository.reportBuffering(
                positionTicks = positionMs * 10_000L,
                isPlaying = false,
                playlistItemId = playlistItemId,
            )
        } else {
            syncPlayRepository.reportReady(
                positionTicks = positionMs * 10_000L,
                isPlaying = playerActions?.currentIsPlaying ?: false,
                playlistItemId = playlistItemId,
            )
        }
    }

    private suspend fun collectMemberSessionChanges() {
        syncPlayRepository.syncPlayState
            .map { it.members }
            .distinctUntilChanged()
            .collect { members ->
                if (members.isEmpty()) {
                    _memberInfoMap.value = emptyMap()
                    return@collect
                }

                jellyfinRepository.getActiveSessions().onSuccess { sessions ->
                    val imageBase = mediaRepository.getImageBase()

                    _memberInfoMap.value =
                        sessions
                            .filter { it.userName != null }
                            .groupBy { it.userName!! }
                            .mapValues { (_, userSessions) ->
                                val activeSession =
                                    userSessions.firstOrNull { session ->
                                        session.nowPlayingItem != null ||
                                            session.playState?.isPaused == false
                                    } ?: userSessions.first()

                                val imageUrl =
                                    activeSession.userPrimaryImageTag?.let { tag ->
                                        "$imageBase/Users/${activeSession.userId}/Images/Primary?tag=$tag"
                                    }

                                SyncPlayMemberInfo(
                                    username = activeSession.userName!!,
                                    deviceName = activeSession.deviceName,
                                    clientName = activeSession.client,
                                    appVersion = activeSession.applicationVersion,
                                    profileImageUrl = imageUrl,
                                )
                            }
                }
            }
    }

    override fun onCleared() {
        rawWebSocket.stop()
        timeSyncEngine.stop()
        if (syncPlayRepository.syncPlayState.value.isInGroup) {
            Timber.d("SyncPlay: player closed while in a group, leaving it")
            appScope.launch { syncPlayRepository.leaveGroup() }
        }
    }
}
