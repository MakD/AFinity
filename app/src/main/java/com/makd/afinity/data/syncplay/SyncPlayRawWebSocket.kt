package com.makd.afinity.data.syncplay

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.di.ApplicationScope
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.jellyfin.sdk.api.client.util.ApiSerializer
import org.jellyfin.sdk.model.api.ForceKeepAliveMessage
import org.jellyfin.sdk.model.api.GroupUpdate
import org.jellyfin.sdk.model.api.InboundKeepAliveMessage
import org.jellyfin.sdk.model.api.SendCommand
import org.jellyfin.sdk.model.api.SyncPlayCommandMessage
import org.jellyfin.sdk.model.api.SyncPlayGroupUpdateMessage
import timber.log.Timber

@Singleton
class SyncPlayRawWebSocket
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val okHttpClient: OkHttpClient,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _groupUpdates = MutableSharedFlow<GroupUpdate>(extraBufferCapacity = 16)
    val groupUpdates: SharedFlow<GroupUpdate> = _groupUpdates.asSharedFlow()

    private val _commands = MutableSharedFlow<SendCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<SendCommand> = _commands.asSharedFlow()

    private val wsClient = okHttpClient.newBuilder().pingInterval(30, TimeUnit.SECONDS).build()

    private val lock = Any()
    @Volatile private var activeSocket: WebSocket? = null
    @Volatile private var started = false
    private var reconnectJob: Job? = null
    private var reconnectAttempt = 0
    private var keepAliveJob: Job? = null

    private val frames = Channel<String>(Channel.UNLIMITED)

    init {
        scope.launch { for (text in frames) parseMessage(text) }
    }

    fun start() {
        synchronized(lock) {
            if (started) return
            val apiClient = sessionManager.getCurrentApiClient() ?: return
            val baseUrl = apiClient.baseUrl ?: return
            val token = apiClient.accessToken ?: return
            started = true
            reconnectAttempt = 0
            connect(baseUrl, token)
        }
    }

    fun stop() {
        synchronized(lock) {
            started = false
            reconnectJob?.cancel()
            reconnectJob = null
            keepAliveJob?.cancel()
            keepAliveJob = null
            activeSocket?.close(1000, "SyncPlay session ended")
            activeSocket = null
        }
    }

    private fun startKeepAlive(webSocket: WebSocket, text: String) {
        val lostTimeoutSeconds =
            runCatching {
                    (ApiSerializer.decodeSocketMessage(text) as? ForceKeepAliveMessage)?.data
                }
                .onFailure {
                    Timber.w(it, "SyncPlay: unreadable ForceKeepAlive, using the default timeout")
                }
                .getOrNull() ?: DEFAULT_LOST_TIMEOUT_S
        val intervalSeconds = (lostTimeoutSeconds / 2).coerceAtLeast(1)
        val keepAlive = ApiSerializer.encodeSocketMessage(InboundKeepAliveMessage())
        synchronized(lock) {
            if (webSocket !== activeSocket) return
            keepAliveJob?.cancel()
            keepAliveJob = scope.launch {
                while (webSocket === activeSocket && webSocket.send(keepAlive)) {
                    delay(intervalSeconds.seconds)
                }
            }
        }
    }

    private fun scheduleReconnect() {
        val delaySeconds =
            (RECONNECT_BASE_DELAY_S shl reconnectAttempt.coerceAtMost(RECONNECT_MAX_SHIFT))
                .coerceAtMost(RECONNECT_MAX_DELAY_S)
        reconnectAttempt++
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delaySeconds.seconds)
            synchronized(lock) {
                if (!started || activeSocket != null) return@launch
                val apiClient = sessionManager.getCurrentApiClient() ?: return@launch
                val baseUrl = apiClient.baseUrl ?: return@launch
                val token = apiClient.accessToken ?: return@launch
                connect(baseUrl, token)
            }
        }
    }

    private fun connect(baseUrl: String, token: String) {
        val wsUrl =
            baseUrl.trimEnd('/').replace("https://", "wss://").replace("http://", "ws://") +
                "/socket"
        Timber.d("SyncPlay: opening dedicated WebSocket")
        val request =
            Request.Builder()
                .url(wsUrl)
                .header("Authorization", "MediaBrowser Token=\"$token\"")
                .build()
        activeSocket = wsClient.newWebSocket(request, Listener())
    }

    private inner class Listener : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            synchronized(lock) {
                if (webSocket !== activeSocket) {
                    webSocket.close(1000, "Superseded")
                    return
                }
                reconnectAttempt = 0
            }
            Timber.d("SyncPlay: dedicated WebSocket connected")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (webSocket !== activeSocket) return
            if (text.contains("\"ForceKeepAlive\"")) {
                startKeepAlive(webSocket, text)
                return
            }
            if (!text.contains("SyncPlay")) return
            frames.trySend(text)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Timber.e(t, "SyncPlay: WebSocket failure")
            synchronized(lock) {
                if (webSocket !== activeSocket) return
                activeSocket = null
                keepAliveJob?.cancel()
                keepAliveJob = null
                if (started) scheduleReconnect()
            }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Timber.d("SyncPlay: dedicated WebSocket closed ($code: $reason)")
            synchronized(lock) {
                if (webSocket !== activeSocket) return
                activeSocket = null
                keepAliveJob?.cancel()
                keepAliveJob = null
                if (started) scheduleReconnect()
            }
        }
    }

    private companion object {
        const val RECONNECT_BASE_DELAY_S = 3
        const val RECONNECT_MAX_SHIFT = 5
        const val RECONNECT_MAX_DELAY_S = 60
        const val DEFAULT_LOST_TIMEOUT_S = 60
    }

    private suspend fun parseMessage(text: String) {
        if (!text.contains("SyncPlay")) return
        try {
            when (val message = ApiSerializer.decodeSocketMessage(text)) {
                is SyncPlayCommandMessage -> {
                    val command = message.data ?: return
                    Timber.d(
                        "SyncPlay raw command: ${command.command}, ticks=${command.positionTicks}",
                    )
                    _commands.emit(command)
                }
                is SyncPlayGroupUpdateMessage -> {
                    val update = message.data
                    Timber.d("SyncPlay raw: ${update.type} for group ${update.groupId}")
                    _groupUpdates.emit(update)
                }
                else -> {}
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "SyncPlay: failed to parse raw frame")
        }
    }
}
