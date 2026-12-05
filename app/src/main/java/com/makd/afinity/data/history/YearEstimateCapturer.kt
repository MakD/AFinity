package com.makd.afinity.data.history

import android.content.Context
import androidx.core.content.edit
import com.makd.afinity.data.database.dao.PlayHistoryDao
import com.makd.afinity.data.database.entities.PlayedItemEntity
import com.makd.afinity.data.database.entities.YearEstimateEntity
import com.makd.afinity.data.manager.BackgroundWorkQueue
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.media.MediaRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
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
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber

@Singleton
class YearEstimateCapturer
@Inject
constructor(
    @param:ApplicationContext context: Context,
    private val sessionManager: SessionManager,
    private val playHistoryDao: PlayHistoryDao,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val backgroundWorkQueue: BackgroundWorkQueue,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = Mutex()
    private var scheduled: Job? = null

    fun requestSoon(delayMs: Long = START_DELAY_MS) {
        synchronized(this) {
            scheduled?.cancel()
            scheduled = scope.launch {
                delay(delayMs)
                captureIfDue()
            }
        }
    }

    suspend fun captureIfDue(force: Boolean = false) {
        if (!running.tryLock()) return
        try {
            val year = YearEstimateRules.seasonYear(LocalDate.now()) ?: return
            if (preferencesRepository.getOfflineMode()) return
            if (!preferencesRepository.getRememberPlayHistory()) return
            val session = sessionManager.currentSession.value ?: return
            val key = "${session.serverId}_${session.userId}_$year"
            val lastCapture = prefs.getLong(key, 0L)
            if (!force && System.currentTimeMillis() - lastCapture < MIN_INTERVAL_MS) return
            val captured =
                backgroundWorkQueue.run("year-estimate") {
                    capture(session.serverId, session.userId, year)
                }
            if (captured) prefs.edit { putLong(key, System.currentTimeMillis()) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Year estimate: capture failed")
        } finally {
            running.unlock()
        }
    }

    private suspend fun capture(serverId: String, userId: UUID, year: Int): Boolean {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val estimate = mutableListOf<YearEstimateEntity>()
        val items = mutableListOf<PlayedItemEntity>()
        var startIndex = 0
        var pagesRead = 0
        pages@ while (pagesRead < MAX_PAGES) {
            pagesRead++
            if (!isCurrent(serverId, userId)) return false
            val batch =
                mediaRepository
                    .getRecentlyPlayedPageResult(
                        ITEM_TYPES,
                        FieldSets.PLAY_HISTORY,
                        startIndex,
                        PAGE_SIZE,
                    )
                    .getOrElse {
                        return false
                    }
            for (item in batch) {
                val lastPlayed = item.userData?.lastPlayedDate
                when (YearEstimateRules.decide(lastPlayed, year)) {
                    YearEstimateRules.Decision.STOP -> break@pages
                    YearEstimateRules.Decision.SKIP -> Unit
                    YearEstimateRules.Decision.KEEP ->
                        lastPlayed?.let {
                            estimate +=
                                YearEstimateEntity(
                                    serverId = serverId,
                                    userId = userId,
                                    year = year,
                                    itemId = item.id,
                                    itemType = item.type.serialName,
                                    lastPlayedAt = YearEstimateRules.epochMillis(it, zone),
                                    playCount = item.userData?.playCount ?: 0,
                                    runtimeTicks = item.runTimeTicks ?: 0L,
                                    capturedAt = now,
                                )
                            items += item.toPlayedItem(serverId, item.id, now)
                        }
                }
            }
            if (batch.size < PAGE_SIZE) break
            startIndex += PAGE_SIZE
        }
        if (!isCurrent(serverId, userId)) return false
        playHistoryDao.upsertEstimate(estimate)
        playHistoryDao.upsertItems(items)
        Timber.d("Year estimate: captured ${estimate.size} items for $year")
        return true
    }

    private fun isCurrent(serverId: String, userId: UUID): Boolean {
        val session = sessionManager.currentSession.value ?: return false
        return session.serverId == serverId && session.userId == userId
    }

    private companion object {
        const val PREFS_NAME = "year_estimate"
        const val START_DELAY_MS = 60_000L
        const val MIN_INTERVAL_MS = 24 * 60 * 60 * 1000L
        const val PAGE_SIZE = 200
        const val MAX_PAGES = 50
        val ITEM_TYPES = listOf(BaseItemKind.AUDIO, BaseItemKind.EPISODE, BaseItemKind.MOVIE)
    }
}
