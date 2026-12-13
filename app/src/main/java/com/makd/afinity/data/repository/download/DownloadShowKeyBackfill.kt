package com.makd.afinity.data.repository.download

import com.makd.afinity.data.database.dao.ServerDatabaseDao
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.home.HomeCacheRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.di.ApplicationScope
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import timber.log.Timber

@Singleton
class DownloadShowKeyBackfill
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val serverDatabaseDao: ServerDatabaseDao,
    private val mediaRepository: MediaRepository,
    private val homeCache: HomeCacheRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {

    private val started = AtomicBoolean(false)

    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            combine(sessionManager.currentSession, sessionManager.isServerReachable) {
                    session,
                    reachable ->
                    session
                        ?.takeIf { reachable && it.serverId.isNotBlank() }
                        ?.let { it.serverId to it.userId }
                }
                .distinctUntilChanged()
                .collect { account -> account?.let { (serverId, userId) -> run(serverId, userId) } }
        }
    }

    private suspend fun run(serverId: String, userId: UUID) {
        val doneKey = "download_show_keys_${serverId}_$userId"
        try {
            if (homeCache.getRaw(doneKey, RECHECK_MS) != null) return
            val seriesIds =
                serverDatabaseDao.getEpisodeDownloadSeriesIds(serverId, userId).mapNotNull {
                    runCatching { UUID.fromString(it) }.getOrNull()
                }
            var rekeyed = 0
            for (id in seriesIds) {
                val key = mediaRepository.getShowKey(id) ?: return
                if (key != id) {
                    serverDatabaseDao.rekeyShow(id, key, serverId)
                    rekeyed++
                }
            }
            homeCache.putRaw(doneKey, System.currentTimeMillis().toString())
            if (rekeyed > 0) Timber.i("Grouped $rekeyed downloaded show copies under one show")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to group downloaded show copies")
        }
    }

    private companion object {
        const val RECHECK_MS = 24 * 60 * 60 * 1000L
    }
}
