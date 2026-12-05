package com.makd.afinity.data.history

import com.makd.afinity.data.database.dao.PlayHistoryDao
import com.makd.afinity.data.database.entities.PlayedItemEntity
import com.makd.afinity.data.manager.BackgroundWorkQueue
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.media.MediaRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import timber.log.Timber

@Singleton
class PlayedItemResolver
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val playHistoryDao: PlayHistoryDao,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val backgroundWorkQueue: BackgroundWorkQueue,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = Mutex()
    private var scheduled: Job? = null

    fun requestSoon(delayMs: Long = RESOLVE_DELAY_MS) {
        synchronized(this) {
            scheduled?.cancel()
            scheduled = scope.launch {
                delay(delayMs)
                resolve()
            }
        }
    }

    suspend fun resolve() {
        if (!running.tryLock()) return
        try {
            if (preferencesRepository.getOfflineMode()) return
            val session = sessionManager.currentSession.value ?: return
            backgroundWorkQueue.run("play-history-items") {
                resolveFor(session.serverId, session.userId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Play history: item lookup failed")
        } finally {
            running.unlock()
        }
    }

    private suspend fun resolveFor(serverId: String, userId: UUID) {
        repeat(MAX_BATCHES) {
            if (!isCurrent(serverId, userId)) return
            val ids = playHistoryDao.unresolvedItemIds(serverId, userId, BATCH_SIZE)
            if (ids.isEmpty()) return
            val found =
                mediaRepository.getItemsByIdsResult(ids, FieldSets.PLAY_HISTORY).getOrElse {
                    return
                }
            val now = System.currentTimeMillis()
            val rows = found.map { it.toPlayedItem(serverId, it.id, now) }.toMutableList()
            val foundIds = found.mapTo(HashSet()) { it.id }
            for (id in ids) {
                if (id in foundIds) continue
                if (!isCurrent(serverId, userId)) return
                val single =
                    mediaRepository.getItemResult(id, FieldSets.PLAY_HISTORY).getOrElse {
                        return
                    }
                rows += single?.toPlayedItem(serverId, id, now) ?: missingItem(serverId, id, now)
            }
            playHistoryDao.upsertItems(rows)
        }
    }

    private fun isCurrent(serverId: String, userId: UUID): Boolean {
        val session = sessionManager.currentSession.value ?: return false
        return session.serverId == serverId && session.userId == userId
    }

    private fun missingItem(serverId: String, itemId: UUID, now: Long) =
        PlayedItemEntity(
            serverId = serverId,
            itemId = itemId,
            state = PlayedItemEntity.STATE_MISSING,
            type = null,
            name = null,
            seriesId = null,
            seriesName = null,
            seasonNumber = null,
            episodeNumber = null,
            albumId = null,
            albumName = null,
            albumArtist = null,
            artistIds = emptyList(),
            artistNames = emptyList(),
            genres = emptyList(),
            runtimeTicks = 0L,
            productionYear = null,
            primaryImageTag = null,
            fetchedAt = now,
        )

    companion object {
        private const val RESOLVE_DELAY_MS = 30_000L
        private const val BATCH_SIZE = 100
        private const val MAX_BATCHES = 20
    }
}
