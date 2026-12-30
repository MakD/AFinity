package com.makd.afinity.player.audiobookshelf

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import com.makd.afinity.data.repository.AbsSessionNotFoundException
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsProgressSyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

@Singleton
class AudiobookshelfProgressSyncer
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val playbackManager: AudiobookshelfPlaybackManager,
    private val absSyncScheduler: AbsProgressSyncScheduler,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null
    private var currentPlaylistEpisodeId: String? = null
    private var lastEpisodeTime: Double? = null

    private val episodeMutex = Mutex()
    private val pendingTransitions = AtomicInteger(0)

    private val listenLock = Any()
    private var playingSinceMs: Long? = null
    private var pendingListenedMs: Long = 0L
    private var accountedSessionId: String? = null

    private class SentPosition(val itemId: String, val episodeId: String?, val time: Double)

    @Volatile private var lastSent: SentPosition? = null

    companion object {
        private const val WIFI_SYNC_INTERVAL_MS = 15_000L
        private const val CELLULAR_SYNC_INTERVAL_MS = 60_000L
        private const val FINISHED_RATIO = 0.99
        private const val SAME_POSITION_SECONDS = 0.25
        private const val UNSENT_LISTENING_SECONDS = 1.0
    }

    fun onSessionLoaded(episodeId: String?) {
        currentPlaylistEpisodeId = episodeId
        lastEpisodeTime = null
        lastSent = null
    }

    fun lastSentPosition(itemId: String, episodeId: String?): Double? =
        lastSent?.takeIf { it.itemId == itemId && it.episodeId == episodeId }?.time

    fun startSyncing() {
        stopSyncing()

        val state = playbackManager.playbackState.value
        synchronized(listenLock) {
            if (state.sessionId != accountedSessionId) {
                pendingListenedMs = 0L
                accountedSessionId = state.sessionId
            }
            playingSinceMs = SystemClock.elapsedRealtime()
        }
        if (currentPlaylistEpisodeId == null) currentPlaylistEpisodeId = state.episodeId

        syncJob = scope.launch {
            while (true) {
                val interval = getSyncInterval()
                delay(interval.milliseconds)

                syncProgress()
            }
        }

        Timber.d("Progress syncer started")
    }

    fun stopSyncing() {
        synchronized(listenLock) {
            accrueListenedLocked()
            playingSinceMs = null
        }
        if (syncJob != null) {
            syncJob?.cancel()
            syncJob = null
            Timber.d("Progress syncer stopped")
        }
    }

    fun takeListenedSeconds(): Double =
        synchronized(listenLock) {
            accrueListenedLocked()
            val seconds = pendingListenedMs / 1000.0
            pendingListenedMs = 0L
            seconds
        }

    private fun returnListenedSeconds(seconds: Double) {
        synchronized(listenLock) { pendingListenedMs += (seconds * 1000).toLong() }
    }

    private fun accrueListenedLocked() {
        val since = playingSinceMs ?: return
        val now = SystemClock.elapsedRealtime()
        pendingListenedMs += now - since
        playingSinceMs = now
    }

    suspend fun syncNow() {
        syncProgress()
    }

    fun onPlaylistEpisodeChanged(
        previousEpisodeId: String,
        previousTime: Double,
        previousDuration: Double,
        newEpisodeId: String,
    ) {
        pendingTransitions.incrementAndGet()
        scope.launch {
            try {
                episodeMutex.withLock {
                    switchPlaylistEpisode(
                        previousEpisodeId,
                        previousTime,
                        previousDuration,
                        newEpisodeId,
                    )
                }
            } finally {
                pendingTransitions.decrementAndGet()
            }
        }
    }

    private suspend fun syncProgress() {
        episodeMutex.withLock {
            val state = playbackManager.playbackState.value
            val sessionId = state.sessionId ?: return

            if (state.isPodcastPlaylist) {
                syncPlaylistProgress(state, sessionId)
            } else {
                syncStandardProgress(state, sessionId)
            }
        }
    }

    private suspend fun syncStandardProgress(
        state: AudiobookshelfPlaybackState,
        sessionId: String,
    ) {
        val currentTime = state.currentTime
        val itemId = state.itemId ?: return

        if (sessionId.startsWith("local_")) {
            val (serverId, userId) = audiobookshelfRepository.currentActiveContext ?: return
            val listened = takeListenedSeconds()
            Timber.d(
                "ProgressSync[audiobook]: saving offline progress itemId=$itemId episodeId=${state.episodeId} currentTime=$currentTime duration=${state.duration} listened=$listened",
            )
            audiobookshelfRepository
                .updateProgress(
                    itemId = itemId,
                    episodeId = state.episodeId,
                    currentTime = currentTime,
                    duration = state.duration,
                    isFinished =
                        state.duration > 0 && currentTime / state.duration >= FINISHED_RATIO,
                    timeListened = listened,
                )
                .onFailure { returnListenedSeconds(listened) }
            absSyncScheduler.scheduleSync(serverId, userId)
            Timber.d("ProgressSync[audiobook]: offline progress saved and sync scheduled")
            return
        }

        syncServerSession(sessionId, itemId, state.episodeId, currentTime, state.duration)
    }

    private suspend fun syncPlaylistProgress(
        state: AudiobookshelfPlaybackState,
        sessionId: String,
    ) {
        val currentChapter = state.currentChapter ?: return
        val chapterIndex = state.chapters.indexOf(currentChapter)
        val episodeId = state.playlistEpisodeIds.getOrNull(chapterIndex) ?: return

        val episodeCurrentTime = (state.currentTime - currentChapter.start).coerceAtLeast(0.0)
        val episodeDuration = (currentChapter.end - currentChapter.start).coerceAtLeast(0.0)

        if (episodeId != currentPlaylistEpisodeId) {
            if (pendingTransitions.get() > 0) return
            val previousEpisodeId = currentPlaylistEpisodeId
            val previousDuration =
                previousEpisodeId
                    ?.let { state.playlistEpisodeIds.indexOf(it) }
                    ?.let { state.chapters.getOrNull(it) }
                    ?.let { (it.end - it.start).coerceAtLeast(0.0) } ?: 0.0
            Timber.w("Playlist episode change missed by the player, recovering at last position")
            switchPlaylistEpisode(
                previousEpisodeId,
                lastEpisodeTime ?: 0.0,
                previousDuration,
                episodeId,
            )
            return
        }

        lastEpisodeTime = episodeCurrentTime
        val itemId = state.itemId ?: return

        if (sessionId.startsWith("local_")) {
            val (serverId, userId) = audiobookshelfRepository.currentActiveContext ?: return
            val listened = takeListenedSeconds()
            Timber.d(
                "ProgressSync[podcast]: saving offline progress itemId=$itemId episodeId=$episodeId currentTime=$episodeCurrentTime duration=$episodeDuration listened=$listened",
            )
            audiobookshelfRepository
                .updateProgress(
                    itemId = itemId,
                    episodeId = episodeId,
                    currentTime = episodeCurrentTime,
                    duration = episodeDuration,
                    isFinished =
                        episodeDuration > 0 &&
                            episodeCurrentTime / episodeDuration >= FINISHED_RATIO,
                    timeListened = listened,
                )
                .onFailure { returnListenedSeconds(listened) }
            absSyncScheduler.scheduleSync(serverId, userId)
            Timber.d("ProgressSync[podcast]: offline progress saved and sync scheduled")
            return
        }

        syncServerSession(sessionId, itemId, episodeId, episodeCurrentTime, episodeDuration)
    }

    private suspend fun syncServerSession(
        sessionId: String,
        itemId: String,
        episodeId: String?,
        currentTime: Double,
        duration: Double,
    ) {
        val listened = takeListenedSeconds()
        var settled = false
        try {
            var result =
                audiobookshelfRepository.syncPlaybackSession(
                    sessionId = sessionId,
                    timeListened = listened,
                    currentTime = currentTime,
                    duration = duration,
                )

            if (result.exceptionOrNull() is AbsSessionNotFoundException) {
                Timber.w("Session $sessionId is gone on the server, opening a new one")
                val reopenedId = reopenSession(itemId, episodeId)
                if (reopenedId != null && reopenedId.startsWith("local_")) {
                    settled = true
                    savePendingProgress(itemId, episodeId, currentTime, duration, listened)
                    return
                }
                if (reopenedId != null) {
                    result =
                        audiobookshelfRepository.syncPlaybackSession(
                            sessionId = reopenedId,
                            timeListened = listened,
                            currentTime = currentTime,
                            duration = duration,
                        )
                }
            }
            settled = true

            result.fold(
                onSuccess = {
                    markSent(itemId, episodeId, currentTime)
                    audiobookshelfRepository.recordSyncedProgress(
                        itemId,
                        episodeId,
                        currentTime,
                        duration,
                    )
                    Timber.d(
                        "Progress synced: item=$itemId episode=$episodeId ${currentTime}s / ${duration}s",
                    )
                },
                onFailure = { error ->
                    returnListenedSeconds(listened)
                    savePendingProgress(itemId, episodeId, currentTime, duration, 0.0)
                    Timber.w(error, "Failed to sync progress, saved locally and will retry")
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Exception syncing progress")
        } finally {
            if (!settled) returnListenedSeconds(listened)
        }
    }

    suspend fun closeServerSession(
        sessionId: String,
        itemId: String,
        episodeId: String?,
        currentTime: Double,
        duration: Double,
        listened: Double,
    ) {
        val sent = lastSentPosition(itemId, episodeId)
        if (
            sent != null &&
                abs(sent - currentTime) < SAME_POSITION_SECONDS &&
                listened < UNSENT_LISTENING_SECONDS
        ) {
            audiobookshelfRepository.closeSyncedPlaybackSession(sessionId).onFailure {
                Timber.w(it, "Failed to close session $sessionId, nothing left to save")
            }
            return
        }

        val result =
            audiobookshelfRepository.closePlaybackSession(
                sessionId = sessionId,
                currentTime = currentTime,
                timeListened = listened,
                duration = duration,
            )
        result.fold(
            onSuccess = {
                markSent(itemId, episodeId, currentTime)
                audiobookshelfRepository.recordSyncedProgress(
                    itemId,
                    episodeId,
                    currentTime,
                    duration,
                )
                Timber.d("Session closed on server: $sessionId")
            },
            onFailure = { error ->
                savePendingProgress(itemId, episodeId, currentTime, duration, listened)
                Timber.w(error, "Failed to close session $sessionId, saved locally")
            },
        )
    }

    private suspend fun reopenSession(itemId: String, episodeId: String?): String? {
        val session =
            audiobookshelfRepository
                .startPlaybackSession(itemId, episodeId)
                .onFailure { Timber.e(it, "Failed to reopen session for $itemId/$episodeId") }
                .getOrNull() ?: return null
        synchronized(listenLock) { accountedSessionId = session.id }
        playbackManager.updateSessionInfo(session.id, episodeId)
        Timber.d("Reopened session ${session.id} for $itemId/$episodeId")
        return session.id
    }

    private suspend fun savePendingProgress(
        itemId: String,
        episodeId: String?,
        currentTime: Double,
        duration: Double,
        listened: Double,
    ) {
        val reachedEnd = duration > 0 && currentTime / duration >= FINISHED_RATIO
        audiobookshelfRepository.updateProgress(
            itemId = itemId,
            episodeId = episodeId,
            currentTime = currentTime,
            duration = duration,
            isFinished = reachedEnd || wasFinished(itemId, episodeId),
            timeListened = listened,
        )
        audiobookshelfRepository.currentActiveContext?.let { (serverId, userId) ->
            absSyncScheduler.scheduleSync(serverId, userId)
        }
    }

    private suspend fun wasFinished(itemId: String, episodeId: String?): Boolean =
        if (episodeId != null) {
            audiobookshelfRepository
                .getEpisodeProgressMapFlow(itemId)
                .first()[episodeId]
                ?.isFinished == true
        } else {
            audiobookshelfRepository.getProgressForItemFlow(itemId).first()?.isFinished == true
        }

    private fun markSent(itemId: String, episodeId: String?, time: Double) {
        lastSent = SentPosition(itemId, episodeId, time)
    }

    private suspend fun switchPlaylistEpisode(
        previousEpisodeId: String?,
        previousTime: Double,
        previousDuration: Double,
        newEpisodeId: String,
    ) {
        if (currentPlaylistEpisodeId == newEpisodeId) return
        val state = playbackManager.playbackState.value
        val itemId = state.itemId ?: return

        Timber.d(
            "Playlist episode change: $previousEpisodeId -> $newEpisodeId at ${previousTime}s / ${previousDuration}s",
        )

        val sessionId = state.sessionId
        if (
            previousEpisodeId != null &&
                previousEpisodeId == currentPlaylistEpisodeId &&
                sessionId != null
        ) {
            closeEpisodeSession(
                sessionId,
                itemId,
                previousEpisodeId,
                previousTime,
                previousDuration,
            )
        }

        currentPlaylistEpisodeId = newEpisodeId
        lastEpisodeTime = null

        val startedSessionId =
            try {
                audiobookshelfRepository
                    .startPlaybackSession(itemId, newEpisodeId)
                    .onFailure { Timber.e(it, "Failed to start session for episode $newEpisodeId") }
                    .getOrNull()
                    ?.id
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Exception starting session for episode $newEpisodeId")
                null
            }
        val newSessionId = startedSessionId ?: "local_${itemId}_$newEpisodeId"

        synchronized(listenLock) { accountedSessionId = newSessionId }
        playbackManager.updateSessionInfo(newSessionId, newEpisodeId)
        Timber.d("Now tracking episode $newEpisodeId with session $newSessionId")
    }

    private suspend fun closeEpisodeSession(
        sessionId: String,
        itemId: String,
        episodeId: String,
        currentTime: Double,
        duration: Double,
    ) {
        val listened = takeListenedSeconds()
        try {
            if (sessionId.startsWith("local_")) {
                val (serverId, userId) = audiobookshelfRepository.currentActiveContext ?: return
                audiobookshelfRepository.updateProgress(
                    itemId = itemId,
                    episodeId = episodeId,
                    currentTime = currentTime,
                    duration = duration,
                    isFinished = duration > 0 && currentTime / duration >= FINISHED_RATIO,
                    timeListened = listened,
                )
                absSyncScheduler.scheduleSync(serverId, userId)
            } else {
                closeServerSession(sessionId, itemId, episodeId, currentTime, duration, listened)
            }
            Timber.d("Closed episode $episodeId at ${currentTime}s / ${duration}s")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to close session for episode $episodeId")
        }
    }

    private fun getSyncInterval(): Long {
        return if (isOnWifi()) {
            WIFI_SYNC_INTERVAL_MS
        } else {
            CELLULAR_SYNC_INTERVAL_MS
        }
    }

    private fun isOnWifi(): Boolean {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }
}
