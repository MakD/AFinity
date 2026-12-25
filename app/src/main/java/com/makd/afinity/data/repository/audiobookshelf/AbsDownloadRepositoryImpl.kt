package com.makd.afinity.data.repository.audiobookshelf

import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.makd.afinity.data.database.dao.AbsDownloadDao
import com.makd.afinity.data.database.entities.AbsDownloadEntity
import com.makd.afinity.data.manager.DownloadRateTracker
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.manager.mapWithRates
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadInfo
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadStatus
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.storage.StorageLocationProvider
import com.makd.afinity.data.workers.AbsMediaDownloadWorker
import com.makd.afinity.util.SafePath
import com.makd.afinity.util.requireServerNetwork
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import timber.log.Timber

@Singleton
class AbsDownloadRepositoryImpl
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val absDownloadDao: AbsDownloadDao,
    private val preferencesRepository: PreferencesRepository,
    private val storageLocationProvider: StorageLocationProvider,
    private val downloadRateTracker: DownloadRateTracker,
    private val workManager: WorkManager,
) : AbsDownloadRepository {

    companion object {
        const val KEY_DOWNLOAD_ID = "abs_download_id"
        const val KEY_LIBRARY_ITEM_ID = "abs_library_item_id"
        const val KEY_EPISODE_ID = "abs_episode_id"
    }

    private fun absBaseDir(volumeId: String): File {
        val downloadsBase =
            storageLocationProvider.resolveBaseDir(volumeId)
                ?: storageLocationProvider.primaryBaseDir()
        val dir = File(downloadsBase.parentFile ?: downloadsBase, "Audiobookshelf")
        if (!dir.exists() && !dir.mkdirs()) {
            Timber.e("Failed to create ABS base download directory at ${dir.absolutePath}")
        }
        return dir
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getActiveDownloadsFlow(): Flow<List<AbsDownloadInfo>> =
        sessionManager.currentSession.flatMapLatest { session ->
            if (session == null) return@flatMapLatest flowOf(emptyList())
            absDownloadDao
                .getActiveDownloadsFlow(session.serverId, session.userId.toString())
                .mapWithRates(
                    isDownloading = { entities ->
                        entities.any { it.status == AbsDownloadStatus.DOWNLOADING }
                    },
                    transform = { entities -> entities.map { it.toAbsDownloadInfoWithRate() } },
                )
        }

    private fun AbsDownloadEntity.toAbsDownloadInfoWithRate(): AbsDownloadInfo {
        val info = toAbsDownloadInfo()
        if (status != AbsDownloadStatus.DOWNLOADING) return info
        val rate = downloadRateTracker.rateOf(id) ?: return info
        return info.copy(
            speedBps = rate.speedBps,
            secondsLeft = rate.secondsFor(totalBytes - bytesDownloaded),
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getCompletedDownloadsFlow(): Flow<List<AbsDownloadInfo>> =
        sessionManager.currentSession.flatMapLatest { session ->
            if (session == null) return@flatMapLatest flowOf(emptyList())
            absDownloadDao
                .getCompletedDownloadsFlow(session.serverId, session.userId.toString())
                .map { entities -> entities.map { it.toAbsDownloadInfo() } }
        }

    override suspend fun isItemDownloaded(libraryItemId: String, episodeId: String?): Boolean {
        val session = sessionManager.currentSession.value ?: return false
        val serverId = session.serverId
        val userId = session.userId.toString()
        return if (episodeId != null) {
            absDownloadDao.isEpisodeDownloaded(libraryItemId, episodeId, serverId, userId) > 0
        } else {
            absDownloadDao.isBookDownloaded(libraryItemId, serverId, userId) > 0
        }
    }

    override suspend fun getDownload(libraryItemId: String, episodeId: String?): AbsDownloadInfo? {
        val session = sessionManager.currentSession.value ?: return null
        val serverId = session.serverId
        val userId = session.userId.toString()
        val entity =
            if (episodeId != null) {
                absDownloadDao.getDownloadForEpisode(libraryItemId, episodeId, serverId, userId)
            } else {
                absDownloadDao.getDownloadForBook(libraryItemId, serverId, userId)
            }
        return entity?.toAbsDownloadInfo()
    }

    override suspend fun startDownload(
        libraryItemId: String,
        episodeId: String?,
        volumeId: String?,
        title: String,
        authorName: String?,
        coverUrl: String?,
    ): Result<UUID> {
        val session =
            sessionManager.currentSession.value
                ?: return Result.failure(Exception("No active session"))

        val serverId = session.serverId
        val userId = session.userId.toString()

        val existing =
            if (episodeId != null) {
                absDownloadDao.getDownloadForEpisode(libraryItemId, episodeId, serverId, userId)
            } else {
                absDownloadDao.getDownloadForBook(libraryItemId, serverId, userId)
            }
        if (
            existing != null &&
                existing.status in listOf(AbsDownloadStatus.QUEUED, AbsDownloadStatus.DOWNLOADING)
        ) {
            Timber.d("AbsDownload already active for $libraryItemId / $episodeId")
            return Result.success(existing.id)
        }

        val downloadId = UUID.randomUUID()
        val requestedVolumeId = volumeId ?: preferencesRepository.getDownloadStorageVolumeId()
        val resolvedVolumeId =
            if (storageLocationProvider.isVolumeAvailable(requestedVolumeId)) requestedVolumeId
            else StorageLocationProvider.PRIMARY_VOLUME_ID
        val localDirPath = buildLocalDirPath(resolvedVolumeId, serverId, libraryItemId, episodeId)

        val entity =
            AbsDownloadEntity(
                id = downloadId,
                libraryItemId = libraryItemId,
                episodeId = episodeId,
                jellyfinServerId = serverId,
                jellyfinUserId = userId,
                title = title,
                authorName = authorName,
                mediaType = if (episodeId != null) "podcast" else "book",
                coverUrl = coverUrl,
                duration = 0.0,
                status = AbsDownloadStatus.QUEUED,
                progress = 0f,
                bytesDownloaded = 0L,
                totalBytes = 0L,
                tracksTotal = 0,
                tracksDownloaded = 0,
                error = null,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                localDirPath = localDirPath,
                serializedSession = null,
                storageVolumeId = resolvedVolumeId,
            )
        if (existing != null && existing.status != AbsDownloadStatus.COMPLETED) {
            absDownloadDao.deleteById(existing.id)
        }
        absDownloadDao.upsert(entity)

        enqueueWorker(downloadId, libraryItemId, episodeId)

        Timber.d("AbsDownload enqueued: $downloadId for $libraryItemId / $episodeId")
        return Result.success(downloadId)
    }

    override suspend fun cancelDownload(downloadId: UUID): Result<Unit> {
        workManager.cancelUniqueWork("abs_download_$downloadId")
        absDownloadDao.updateStatus(
            id = downloadId,
            status = AbsDownloadStatus.CANCELLED,
            error = null,
            updatedAt = System.currentTimeMillis(),
        )
        return Result.success(Unit)
    }

    override suspend fun deleteDownload(downloadId: UUID): Result<Unit> {
        workManager.cancelUniqueWork("abs_download_$downloadId")
        val entity = absDownloadDao.getById(downloadId)
        if (entity?.localDirPath != null) {
            val dir = File(entity.localDirPath)
            if (!SafePath.isStrictlyInside(dir, absBaseDir(entity.storageVolumeId))) {
                Timber.w("AbsDownload: refusing to delete path outside download root: $dir")
            } else if (dir.exists()) {
                dir.deleteRecursively()
                Timber.d("AbsDownload: deleted local files at ${entity.localDirPath}")
            }
        }
        absDownloadDao.deleteById(downloadId)
        return Result.success(Unit)
    }

    override suspend fun getTotalStorageUsed(): Long {
        val session = sessionManager.currentSession.value ?: return 0L
        return absDownloadDao.getTotalBytesForServer(session.serverId, session.userId.toString())
    }

    override suspend fun getTotalStorageUsedAllServers(): Long =
        absDownloadDao.getTotalBytesAllServers()

    override suspend fun getStorageUsedPerVolume(): Map<String, Long> {
        val session = sessionManager.currentSession.value ?: return emptyMap()
        return absDownloadDao
            .getStorageUsedPerVolume(session.serverId, session.userId.toString())
            .associate { it.storageVolumeId to it.totalBytes }
    }

    override suspend fun getStorageUsedPerVolumeAllServers(): Map<String, Long> =
        absDownloadDao.getStorageUsedPerVolumeAllServers().associate {
            it.storageVolumeId to it.totalBytes
        }

    private fun buildLocalDirPath(
        volumeId: String,
        serverId: String,
        libraryItemId: String,
        episodeId: String?,
    ): String {
        val base = File(absBaseDir(volumeId), SafePath.segment(serverId))
        val item = SafePath.segment(libraryItemId)
        return if (episodeId != null) {
            File(base, "podcasts/$item/episodes/${SafePath.segment(episodeId)}").absolutePath
        } else {
            File(base, "books/$item").absolutePath
        }
    }

    private suspend fun enqueueWorker(downloadId: UUID, libraryItemId: String, episodeId: String?) {
        val wifiOnly = preferencesRepository.getDownloadOverWifiOnly()
        val constraints =
            Constraints.Builder()
                .requireServerNetwork(unmeteredOnly = wifiOnly)
                .setRequiresStorageNotLow(true)
                .build()

        val inputData =
            Data.Builder()
                .putString(KEY_DOWNLOAD_ID, downloadId.toString())
                .putString(KEY_LIBRARY_ITEM_ID, libraryItemId)
                .apply { if (episodeId != null) putString(KEY_EPISODE_ID, episodeId) }
                .build()

        val request =
            OneTimeWorkRequestBuilder<AbsMediaDownloadWorker>()
                .setConstraints(constraints)
                .setInputData(inputData)
                .addTag("abs_download_active")
                .addTag("abs_download_$downloadId")
                .build()

        workManager.enqueueUniqueWork("abs_download_$downloadId", ExistingWorkPolicy.KEEP, request)
    }
}

private fun localCoverUrl(localDirPath: String?): String? {
    if (localDirPath == null) return null
    val coverFile = File(localDirPath, "cover.jpg")
    return if (coverFile.exists() && coverFile.length() > 0) {
        "file://${coverFile.absolutePath}"
    } else {
        null
    }
}

fun AbsDownloadEntity.toAbsDownloadInfo(): AbsDownloadInfo =
    AbsDownloadInfo(
        id = id,
        libraryItemId = libraryItemId,
        episodeId = episodeId,
        title = title,
        authorName = authorName,
        mediaType = mediaType,
        coverUrl = localCoverUrl(localDirPath) ?: coverUrl,
        duration = duration,
        status = status,
        progress = progress,
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        tracksTotal = tracksTotal,
        tracksDownloaded = tracksDownloaded,
        error = error,
        createdAt = createdAt,
        updatedAt = updatedAt,
        localDirPath = localDirPath,
        episodeDescription = episodeDescription,
        publishedAt = publishedAt,
        authorDescription = authorDescription,
        authorImageUrl =
            authorImagePath
                ?.let(::File)
                ?.takeIf { it.exists() && it.length() > 0 }
                ?.let { "file://${it.absolutePath}" },
        authorTitleCount = authorTitleCount,
    )
