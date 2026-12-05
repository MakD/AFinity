package com.makd.afinity.data.history.sync

import com.makd.afinity.data.database.dao.PlayHistoryDao
import com.makd.afinity.data.database.entities.PlayHistoryEntity
import com.makd.afinity.data.history.PlayHistoryDevice
import com.makd.afinity.data.manager.BackgroundWorkQueue
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.PreferencesRepository
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.operations.DisplayPreferenceApi
import org.jellyfin.sdk.model.api.DisplayPreferencesDto
import org.jellyfin.sdk.model.api.ScrollDirection
import org.jellyfin.sdk.model.api.SortOrder
import timber.log.Timber

@Singleton
class PlayHistorySync
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val playHistoryDao: PlayHistoryDao,
    private val preferencesRepository: PreferencesRepository,
    private val device: PlayHistoryDevice,
    private val backgroundWorkQueue: BackgroundWorkQueue,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    @Volatile private var lastUploadAt = 0L
    private val lastDownloadAt = ConcurrentHashMap<String, Long>()

    fun requestDownload(year: Int) {
        val session = sessionManager.currentSession.value ?: return
        val key = "${session.serverId}:${session.userId}:$year"
        val now = System.currentTimeMillis()
        val previous = lastDownloadAt[key]
        if (previous != null && now - previous < DOWNLOAD_INTERVAL_MS) return
        lastDownloadAt[key] = now
        scope.launch { download(year) }
    }

    fun requestUpload() {
        val now = System.currentTimeMillis()
        if (now - lastUploadAt < UPLOAD_INTERVAL_MS) return
        lastUploadAt = now
        scope.launch { upload() }
    }

    suspend fun upload() {
        if (!enabled()) return
        val session = sessionManager.currentSession.value ?: return
        val api = sessionManager.getBackgroundApiClient() ?: return
        runSafely("upload") {
            lock.withLock {
                backgroundWorkQueue.run("play-history-upload") {
                    uploadFor(api, session.serverId, session.userId)
                }
            }
        }
    }

    suspend fun download(year: Int) {
        if (!enabled()) return
        val session = sessionManager.currentSession.value ?: return
        val api = sessionManager.getBackgroundApiClient() ?: return
        runSafely("download") {
            lock.withLock {
                backgroundWorkQueue.run("play-history-download") {
                    downloadFor(api, session.serverId, session.userId, year)
                }
            }
        }
    }

    suspend fun clearRemote() {
        if (preferencesRepository.getOfflineMode()) return
        val session = sessionManager.currentSession.value ?: return
        val api = sessionManager.getCurrentApiClient() ?: return
        runSafely("clear") {
            lock.withLock {
                val index = readIndex(api, session.userId)
                for (entry in index) {
                    for (month in
                        PlayHistoryCodec.monthsBetween(entry.firstMonth, entry.lastMonth)) {
                        write(
                            api,
                            session.userId,
                            PlayHistoryCodec.preferencesId(month, entry.deviceKey),
                            emptyMap(),
                        )
                    }
                }
                write(api, session.userId, PlayHistoryCodec.INDEX_ID, emptyMap())
            }
        }
    }

    private suspend fun uploadFor(api: ApiClient, serverId: String, userId: UUID) {
        val zone = ZoneId.systemDefault()
        val pending = playHistoryDao.unsyncedClosed(device.key, serverId, userId)
        val months = pending.map { PlayHistoryCodec.monthOf(it.startedAt, zone) }.distinct()
        for (month in months) {
            val (from, to) = PlayHistoryCodec.monthRange(month, zone)
            val rows = playHistoryDao.closedBetween(device.key, serverId, userId, from, to)
            val prefs =
                mapOf(
                    PlayHistoryCodec.KEY_VERSION to PlayHistoryCodec.VERSION,
                    PlayHistoryCodec.KEY_PLAYS to
                        PlayHistoryCodec.encode(rows.map { it.toRecord() }),
                )
            write(api, userId, PlayHistoryCodec.preferencesId(month, device.key), prefs)
            rows.map { it.id }.chunked(SQL_BATCH).forEach { playHistoryDao.markSynced(it) }
        }
        updateIndex(api, serverId, userId, zone)
    }

    private suspend fun updateIndex(api: ApiClient, serverId: String, userId: UUID, zone: ZoneId) {
        val first = playHistoryDao.firstStartedAt(device.key, serverId, userId) ?: return
        val last = playHistoryDao.lastStartedAt(device.key, serverId, userId) ?: return
        val mine =
            PlayHistoryCodec.IndexEntry(
                deviceKey = device.key,
                deviceName = device.name,
                firstMonth = PlayHistoryCodec.monthOf(first, zone),
                lastMonth = PlayHistoryCodec.monthOf(last, zone),
            )
        val current = readIndex(api, userId)
        val existing = current.firstOrNull { it.deviceKey == device.key }
        val merged =
            if (existing == null) {
                mine
            } else {
                mine.copy(
                    firstMonth = minOf(existing.firstMonth, mine.firstMonth),
                    lastMonth = maxOf(existing.lastMonth, mine.lastMonth),
                )
            }
        if (merged == existing) return
        val entries = current.filter { it.deviceKey != device.key } + merged
        write(
            api,
            userId,
            PlayHistoryCodec.INDEX_ID,
            entries.associate { it.deviceKey to PlayHistoryCodec.encodeIndexEntry(it) },
        )
    }

    private suspend fun downloadFor(api: ApiClient, serverId: String, userId: UUID, year: Int) {
        val zone = ZoneId.systemDefault()
        val yearStart = YearMonth.of(year, 1).toString()
        val yearEnd = YearMonth.of(year, 12).toString()
        for (entry in readIndex(api, userId)) {
            val first = maxOf(entry.firstMonth, yearStart)
            val last = minOf(entry.lastMonth, yearEnd)
            val fetched = coroutineScope {
                PlayHistoryCodec.monthsBetween(first, last)
                    .map { month ->
                        async {
                            month to
                                read(
                                    api,
                                    userId,
                                    PlayHistoryCodec.preferencesId(month, entry.deviceKey),
                                )
                        }
                    }
                    .awaitAll()
            }
            for ((month, prefs) in fetched) {
                val records = PlayHistoryCodec.decode(prefs[PlayHistoryCodec.KEY_PLAYS])
                val (from, to) = PlayHistoryCodec.monthRange(month, zone)
                playHistoryDao.deleteSyncedBetween(entry.deviceKey, serverId, userId, from, to)
                if (records.isNotEmpty()) {
                    playHistoryDao.insertAll(
                        records.mapNotNull { it.toEntity(serverId, userId, entry.deviceKey) },
                    )
                }
            }
        }
    }

    private suspend fun readIndex(api: ApiClient, userId: UUID): List<PlayHistoryCodec.IndexEntry> =
        PlayHistoryCodec.decodeIndex(read(api, userId, PlayHistoryCodec.INDEX_ID))

    private suspend fun read(api: ApiClient, userId: UUID, id: String): Map<String, String?> =
        DisplayPreferenceApi(api)
            .getDisplayPreferences(
                displayPreferencesId = id,
                userId = userId,
                client = PlayHistoryCodec.CLIENT,
            )
            .content
            .customPrefs
            .filterKeys { it !in PlayHistoryCodec.SERVER_KEYS }

    private suspend fun write(
        api: ApiClient,
        userId: UUID,
        id: String,
        prefs: Map<String, String?>,
    ) {
        DisplayPreferenceApi(api)
            .updateDisplayPreferences(
                displayPreferencesId = id,
                userId = userId,
                client = PlayHistoryCodec.CLIENT,
                data =
                    DisplayPreferencesDto(
                        id = id,
                        rememberIndexing = false,
                        primaryImageHeight = 0,
                        primaryImageWidth = 0,
                        customPrefs = prefs,
                        scrollDirection = ScrollDirection.HORIZONTAL,
                        showBackdrop = false,
                        rememberSorting = false,
                        sortOrder = SortOrder.ASCENDING,
                        showSidebar = false,
                        client = PlayHistoryCodec.CLIENT,
                    ),
            )
    }

    private suspend fun enabled(): Boolean =
        preferencesRepository.getRememberPlayHistory() &&
            preferencesRepository.getSyncPlayHistory() &&
            !preferencesRepository.getOfflineMode()

    private suspend fun runSafely(label: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Play history sync: $label failed")
        }
    }

    private fun PlayHistoryEntity.toRecord() =
        PlayHistoryCodec.Record(
            itemId = itemId.toString(),
            startedAt = startedAt,
            playedMs = playedMs,
            runtimeTicks = runtimeTicks,
            naturalEnd = naturalEnd,
            isLive = isLive,
            transcoded = playMethod.equals(TRANSCODE, ignoreCase = true),
        )

    private fun PlayHistoryCodec.Record.toEntity(
        serverId: String,
        userId: UUID,
        deviceKey: String,
    ): PlayHistoryEntity? {
        val id =
            try {
                UUID.fromString(itemId)
            } catch (e: IllegalArgumentException) {
                return null
            }
        return PlayHistoryEntity(
            serverId = serverId,
            userId = userId,
            itemId = id,
            sessionKey = "$itemId:sync:$startedAt",
            deviceId = deviceKey,
            startedAt = startedAt,
            endedAt = startedAt + playedMs,
            playedMs = playedMs,
            endPositionTicks = 0L,
            runtimeTicks = runtimeTicks,
            naturalEnd = naturalEnd,
            isLive = isLive,
            playMethod = if (transcoded) TRANSCODE else null,
            synced = true,
        )
    }

    private companion object {
        const val UPLOAD_INTERVAL_MS = 15 * 60 * 1000L
        const val DOWNLOAD_INTERVAL_MS = 6 * 60 * 60 * 1000L
        const val SQL_BATCH = 500
        const val TRANSCODE = "Transcode"
    }
}
