package com.makd.afinity.data.history

import android.os.SystemClock
import com.makd.afinity.data.database.dao.PlayHistoryDao
import com.makd.afinity.data.database.entities.PlayHistoryEntity
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.PreferencesRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import timber.log.Timber

@Singleton
class PlayHistoryRecorder
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val playHistoryDao: PlayHistoryDao,
    private val preferencesRepository: PreferencesRepository,
    private val playedItemResolver: PlayedItemResolver,
    device: PlayHistoryDevice,
) {
    private val deviceId = device.key
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val events = Channel<Event>(Channel.UNLIMITED)
    private val open = HashMap<String, OpenPlay>()
    private var staleClosed = false

    init {
        scope.launch { for (event in events) handle(event) }
    }

    fun onStart(itemId: UUID, sessionId: String, liveStreamId: String?, playMethod: String) {
        send(Event.Start(itemId, sessionId, liveStreamId != null, playMethod, now(), wallNow()))
    }

    fun onProgress(
        itemId: UUID,
        sessionId: String,
        positionTicks: Long,
        isPaused: Boolean,
        liveStreamId: String?,
        playMethod: String,
    ) {
        send(
            Event.Progress(
                itemId,
                sessionId,
                positionTicks,
                isPaused,
                liveStreamId != null,
                playMethod,
                now(),
                wallNow(),
            ),
        )
    }

    fun onStop(
        itemId: UUID,
        sessionId: String,
        positionTicks: Long,
        runtimeTicks: Long,
        isEnded: Boolean,
    ) {
        send(Event.Stop(itemId, sessionId, positionTicks, runtimeTicks, isEnded, now(), wallNow()))
    }

    fun onStopWithoutSession(
        itemId: UUID,
        positionTicks: Long,
        runtimeTicks: Long,
        isEnded: Boolean,
    ) {
        send(Event.StopAny(itemId, positionTicks, runtimeTicks, isEnded, now(), wallNow()))
    }

    suspend fun clear(serverId: String, userId: UUID) {
        val done = CompletableDeferred<Unit>()
        send(Event.Clear(serverId, userId, done))
        done.await()
    }

    private fun send(event: Event) {
        events.trySend(event)
    }

    private suspend fun handle(event: Event) {
        try {
            if (!staleClosed) {
                playHistoryDao.closeStale(deviceId)
                staleClosed = true
            }
            when (event) {
                is Event.Start -> start(event)
                is Event.Progress -> progress(event)
                is Event.Stop -> stop(event)
                is Event.StopAny -> stopAny(event)
                is Event.Clear -> clearAccount(event)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Play history: failed to record an event")
            if (event is Event.Clear) event.done.complete(Unit)
        }
    }

    private suspend fun start(event: Event.Start) {
        val key = sessionKey(event.itemId, event.sessionId)
        open.values
            .filter { it.itemId == event.itemId && it.key != key }
            .forEach { closePlay(it, event.elapsedMs, event.wallMs, it.positionTicks, 0L, false) }
        if (open.containsKey(key)) return
        if (!preferencesRepository.getRememberPlayHistory()) return
        openPlay(
            key,
            event.itemId,
            event.isLive,
            event.playMethod,
            event.elapsedMs,
            event.wallMs,
            0L,
        )
    }

    private suspend fun progress(event: Event.Progress) {
        val key = sessionKey(event.itemId, event.sessionId)
        val play =
            open[key]
                ?: run {
                    if (!preferencesRepository.getRememberPlayHistory()) return
                    openPlay(
                        key,
                        event.itemId,
                        event.isLive,
                        event.playMethod,
                        event.elapsedMs,
                        event.wallMs,
                        event.positionTicks,
                    )
                }
                ?: return
        play.clock.tick(event.elapsedMs, event.isPaused)
        play.positionTicks = event.positionTicks
        play.playMethod = event.playMethod
        val pauseChanged = play.clock.paused != play.writtenPaused
        if (pauseChanged || event.elapsedMs - play.writtenAtMs >= WRITE_INTERVAL_MS) {
            playHistoryDao.updateProgress(
                play.rowId,
                play.clock.playedMs,
                play.positionTicks,
                play.playMethod,
            )
            play.writtenAtMs = event.elapsedMs
            play.writtenPaused = play.clock.paused
        }
    }

    private suspend fun stop(event: Event.Stop) {
        val play = open[sessionKey(event.itemId, event.sessionId)] ?: return
        closePlay(
            play,
            event.elapsedMs,
            event.wallMs,
            event.positionTicks,
            event.runtimeTicks,
            event.isEnded,
        )
    }

    private suspend fun stopAny(event: Event.StopAny) {
        val play =
            open.values.filter { it.itemId == event.itemId }.maxByOrNull { it.startedAt } ?: return
        closePlay(
            play,
            event.elapsedMs,
            event.wallMs,
            event.positionTicks,
            event.runtimeTicks,
            event.isEnded,
        )
    }

    private suspend fun clearAccount(event: Event.Clear) {
        open.values.removeAll { it.serverId == event.serverId && it.userId == event.userId }
        playHistoryDao.deleteForAccount(event.serverId, event.userId)
        playHistoryDao.deleteEstimateForAccount(event.serverId, event.userId)
        playHistoryDao.deleteOrphanedItems(event.serverId)
        event.done.complete(Unit)
    }

    private suspend fun openPlay(
        key: String,
        itemId: UUID,
        isLive: Boolean,
        playMethod: String,
        elapsedMs: Long,
        wallMs: Long,
        positionTicks: Long,
    ): OpenPlay? {
        val session = sessionManager.currentSession.value ?: return null
        val rowId =
            playHistoryDao.insert(
                PlayHistoryEntity(
                    serverId = session.serverId,
                    userId = session.userId,
                    itemId = itemId,
                    sessionKey = "$key:$wallMs",
                    deviceId = deviceId,
                    startedAt = wallMs,
                    endedAt = null,
                    playedMs = 0L,
                    endPositionTicks = positionTicks,
                    runtimeTicks = 0L,
                    naturalEnd = false,
                    isLive = isLive,
                    playMethod = playMethod,
                    synced = false,
                ),
            )
        if (rowId == -1L) return null
        val play =
            OpenPlay(
                key = key,
                rowId = rowId,
                itemId = itemId,
                serverId = session.serverId,
                userId = session.userId,
                startedAt = wallMs,
                clock = PlaySessionClock(elapsedMs),
                positionTicks = positionTicks,
                playMethod = playMethod,
                writtenAtMs = elapsedMs,
                writtenPaused = false,
            )
        open[key] = play
        return play
    }

    private suspend fun closePlay(
        play: OpenPlay,
        elapsedMs: Long,
        wallMs: Long,
        positionTicks: Long,
        runtimeTicks: Long,
        naturalEnd: Boolean,
    ) {
        play.clock.tick(elapsedMs, true)
        playHistoryDao.close(
            id = play.rowId,
            playedMs = play.clock.playedMs,
            endPositionTicks = positionTicks,
            runtimeTicks = runtimeTicks,
            naturalEnd = naturalEnd,
            endedAt = wallMs,
        )
        open.remove(play.key)
        playedItemResolver.requestSoon()
    }

    private fun sessionKey(itemId: UUID, sessionId: String) = "$itemId:$sessionId"

    private fun now() = SystemClock.elapsedRealtime()

    private fun wallNow() = System.currentTimeMillis()

    private class OpenPlay(
        val key: String,
        val rowId: Long,
        val itemId: UUID,
        val serverId: String,
        val userId: UUID,
        val startedAt: Long,
        val clock: PlaySessionClock,
        var positionTicks: Long,
        var playMethod: String,
        var writtenAtMs: Long,
        var writtenPaused: Boolean,
    )

    private sealed interface Event {
        data class Start(
            val itemId: UUID,
            val sessionId: String,
            val isLive: Boolean,
            val playMethod: String,
            val elapsedMs: Long,
            val wallMs: Long,
        ) : Event

        data class Progress(
            val itemId: UUID,
            val sessionId: String,
            val positionTicks: Long,
            val isPaused: Boolean,
            val isLive: Boolean,
            val playMethod: String,
            val elapsedMs: Long,
            val wallMs: Long,
        ) : Event

        data class Stop(
            val itemId: UUID,
            val sessionId: String,
            val positionTicks: Long,
            val runtimeTicks: Long,
            val isEnded: Boolean,
            val elapsedMs: Long,
            val wallMs: Long,
        ) : Event

        data class StopAny(
            val itemId: UUID,
            val positionTicks: Long,
            val runtimeTicks: Long,
            val isEnded: Boolean,
            val elapsedMs: Long,
            val wallMs: Long,
        ) : Event

        data class Clear(
            val serverId: String,
            val userId: UUID,
            val done: CompletableDeferred<Unit>,
        ) : Event
    }

    private companion object {
        const val WRITE_INTERVAL_MS = 20_000L
    }
}
