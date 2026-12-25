package com.makd.afinity.data.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.makd.afinity.R
import com.makd.afinity.data.database.dao.AbsDownloadDao
import com.makd.afinity.data.database.dao.AudiobookshelfDao
import com.makd.afinity.data.database.entities.AudiobookshelfItemEntity
import com.makd.afinity.data.image.ImageRef
import com.makd.afinity.data.manager.DownloadNotificationManager
import com.makd.afinity.data.manager.DownloadRateTracker
import com.makd.afinity.data.manager.DownloadSemaphoreManager
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadStatus
import com.makd.afinity.data.models.audiobookshelf.AudioFile
import com.makd.afinity.data.models.audiobookshelf.AudioTrack
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.models.audiobookshelf.PlaybackSession
import com.makd.afinity.data.models.audiobookshelf.imageUrl
import com.makd.afinity.data.network.AudiobookshelfApiService
import com.makd.afinity.data.repository.AbsItemFilter
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsDownloadRepositoryImpl
import com.makd.afinity.data.repository.audiobookshelf.toEntity
import com.makd.afinity.di.DownloadClient
import com.makd.afinity.ui.components.formatTimeLeftSeconds
import com.makd.afinity.util.formatFileSize
import dagger.Lazy
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

@HiltWorker
class AbsMediaDownloadWorker
@AssistedInject
constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val absDownloadDao: AbsDownloadDao,
    private val audiobookshelfDao: AudiobookshelfDao,
    private val apiService: Lazy<AudiobookshelfApiService>,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val preferencesRepository: PreferencesRepository,
    private val downloadSemaphoreManager: DownloadSemaphoreManager,
    private val downloadNotificationManager: DownloadNotificationManager,
    private val downloadRateTracker: DownloadRateTracker,
    @param:DownloadClient private val okHttpClient: OkHttpClient,
    private val audiobookshelfRepository: AudiobookshelfRepository,
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val BUFFER_SIZE = 256 * 1024
        const val PROGRESS_UPDATE_INTERVAL_MS = 2_000L
        const val NOTIFICATION_REFRESH_MS = 10_000L
        private const val NOTIFICATION_CHANNEL_ID = "abs_downloads"
        private const val AUTHOR_IMAGE_WIDTH = 400
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            val downloadIdStr =
                inputData.getString(AbsDownloadRepositoryImpl.KEY_DOWNLOAD_ID)
                    ?: return@withContext Result.failure(
                        workDataOf("error" to "Missing download ID"),
                    )
            val downloadId = runCatching {
                UUID.fromString(downloadIdStr)
            }
                .getOrElse {
                    return@withContext Result.failure(workDataOf("error" to "Invalid download ID"))
                }

            val libraryItemId =
                inputData.getString(AbsDownloadRepositoryImpl.KEY_LIBRARY_ITEM_ID)
                    ?: return@withContext Result.failure(
                        workDataOf("error" to "Missing libraryItemId"),
                    )
            val episodeId = inputData.getString(AbsDownloadRepositoryImpl.KEY_EPISODE_ID)

            val entity =
                absDownloadDao.getById(downloadId)
                    ?: return@withContext Result.failure(
                        workDataOf("error" to "Download record not found"),
                    )

            Timber.d(
                "AbsDownload: entity loaded — serverId=${entity.jellyfinServerId} userId=${entity.jellyfinUserId} libraryItemId=${entity.libraryItemId} episodeId=${entity.episodeId}",
            )

            try {
                setForeground(
                    createForegroundInfo(
                        downloadId,
                        entity.title.ifEmpty {
                            appContext.getString(R.string.notif_untitled_audiobook)
                        },
                        entity.authorName,
                        null,
                        0f,
                        appContext.getString(R.string.download_status_queued),
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "AbsDownload: could not set foreground")
            }

            downloadNotificationManager.postActiveSummary()

            val maxDownloads = preferencesRepository.getMaxDownloads()
            downloadSemaphoreManager.updatePermits(maxDownloads)
            downloadSemaphoreManager.semaphore.withPermit {
                absDownloadDao.updateProgress(
                    id = downloadId,
                    status = AbsDownloadStatus.DOWNLOADING,
                    progress = 0f,
                    bytesDownloaded = 0L,
                    totalBytes = 0L,
                    tracksDownloaded = 0,
                    serializedSession = null,
                    updatedAt = System.currentTimeMillis(),
                )

                val token = securePreferencesRepository.getCachedAudiobookshelfToken()
                val baseUrl =
                    securePreferencesRepository.getCachedAudiobookshelfServerUrl()?.trimEnd('/')
                        ?: run {
                            markFailed(downloadId, "No ABS server URL available")
                            return@withContext Result.failure(
                                workDataOf("error" to "No ABS server URL"),
                            )
                        }

                val itemResult = runCatching {
                    val response =
                        apiService.get().getItem(libraryItemId, expanded = 1, include = null)
                    if (!response.isSuccessful || response.body() == null) {
                        throw Exception(
                            "Item API returned ${response.code()}: ${response.message()}",
                        )
                    }
                    response.body()!!
                }

                val item = itemResult.getOrElse { e ->
                    Timber.e(e, "AbsDownload: failed to fetch item metadata")
                    markFailed(downloadId, e.message ?: "Item fetch failed")
                    return@withContext Result.failure(workDataOf("error" to e.message))
                }

                if (item.media != null) {
                    runCatching {
                        audiobookshelfDao.insertItem(
                            AudiobookshelfItemEntity(
                                id = item.id ?: libraryItemId,
                                jellyfinServerId = entity.jellyfinServerId,
                                jellyfinUserId = entity.jellyfinUserId,
                                libraryId = item.libraryId ?: "",
                                title = item.media.metadata.title ?: "",
                                authorName = item.media.metadata.authorName,
                                narratorName = item.media.metadata.narratorName,
                                seriesName = item.media.metadata.seriesName,
                                seriesSequence = null,
                                mediaType =
                                    item.mediaType ?: if (episodeId != null) "podcast" else "book",
                                duration = item.media.duration,
                                coverUrl = item.media.coverPath,
                                description = item.media.metadata.description,
                                publishedYear = item.media.metadata.publishedYear,
                                genres =
                                    item.media.metadata.genres?.let { json.encodeToString(it) },
                                numTracks = item.media.numTracks,
                                numChapters = item.media.numChapters,
                                addedAt = item.addedAt,
                                updatedAt = item.updatedAt,
                                cachedAt = System.currentTimeMillis(),
                                titleIgnorePrefix = item.media.metadata.titleIgnorePrefix,
                                authorNameLF = item.media.metadata.authorNameLF,
                                podcastAuthor = item.media.metadata.author,
                                tags = item.media.tags?.let { json.encodeToString(it) },
                                publisher = item.media.metadata.publisher,
                                language = item.media.metadata.language,
                                explicit = item.media.metadata.explicit,
                                abridged = item.media.metadata.abridged,
                                size = item.size,
                                numEpisodes = item.media.numEpisodes,
                            ),
                        )
                        item.media.episodes?.let { episodes ->
                            audiobookshelfDao.replaceEpisodesForItem(
                                item.id ?: libraryItemId,
                                entity.jellyfinServerId,
                                entity.jellyfinUserId,
                                episodes.map {
                                    it.toEntity(
                                        item.id ?: libraryItemId,
                                        entity.jellyfinServerId,
                                        entity.jellyfinUserId,
                                        json,
                                    )
                                },
                            )
                        }
                        Timber.d(
                            "AbsDownload: cached item $libraryItemId for offline browsing (${item.media.episodes?.size ?: 0} episodes)",
                        )
                    }
                        .onFailure {
                            Timber.w(it, "AbsDownload: failed to cache item $libraryItemId")
                        }
                }

                val audioFilesToDownload: List<AudioFile>
                val episodeDuration: Double
                val displayTitle: String
                val displayAuthor: String?

                if (episodeId != null) {
                    val episode = item.media?.episodes?.find { it.id == episodeId }
                    if (episode == null) {
                        Timber.e(
                            "AbsDownload: episode $episodeId not found. Episodes in response: ${item.media?.episodes?.map { it.id }}",
                        )
                        markFailed(downloadId, "Episode $episodeId not found in item response")
                        return@withContext Result.failure(
                            workDataOf("error" to "Episode not found"),
                        )
                    }
                    val audioFile = episode.audioFile
                    if (audioFile == null) {
                        Timber.e(
                            "AbsDownload: episode $episodeId has no audioFile. audioTrack=${episode.audioTrack?.contentUrl}",
                        )
                        markFailed(
                            downloadId,
                            "Episode $episodeId has no audio file (ino unavailable)",
                        )
                        return@withContext Result.failure(workDataOf("error" to "No audio file"))
                    }
                    Timber.d(
                        "AbsDownload: episode audioFile ino=${audioFile.ino}, filename=${audioFile.metadata.filename}",
                    )
                    audioFilesToDownload = listOf(audioFile)
                    episodeDuration = episode.duration ?: audioFile.duration ?: 0.0
                    displayTitle = episode.title
                    displayAuthor = item.media.metadata.title
                    if (episode.description != null || episode.publishedAt != null) {
                        absDownloadDao.upsert(
                            entity.copy(
                                episodeDescription = episode.description,
                                publishedAt = episode.publishedAt,
                            ),
                        )
                    }
                } else {
                    val files =
                        item.media
                            ?.audioFiles
                            ?.filter { it.invalid != true && it.exclude != true }
                            ?.sortedBy { it.index ?: Int.MAX_VALUE } ?: emptyList()
                    if (files.isEmpty()) {
                        markFailed(downloadId, "No audio files in item")
                        return@withContext Result.failure(workDataOf("error" to "No audio files"))
                    }
                    audioFilesToDownload = files
                    episodeDuration = item.media?.duration ?: files.sumOf { it.duration ?: 0.0 }
                    displayTitle = item.media?.metadata?.title ?: entity.title
                    displayAuthor = item.media?.metadata?.authorName
                }

                val totalBytesExpected = audioFilesToDownload.sumOf { it.metadata.size ?: 0L }

                val localDirPath =
                    entity.localDirPath
                        ?: run {
                            markFailed(downloadId, "No local dir path set")
                            return@withContext Result.failure(workDataOf("error" to "No local dir"))
                        }

                appContext.getExternalFilesDir(null)

                val localDir = File(localDirPath)

                if (!localDir.exists() && !localDir.mkdirs()) {
                    val errorMsg = "Failed to create local directory: $localDirPath"
                    Timber.e(errorMsg)
                    markFailed(downloadId, errorMsg)
                    return@withContext Result.failure(workDataOf("error" to errorMsg))
                }

                absDownloadDao.upsert(
                    absDownloadDao
                        .getById(downloadId)!!
                        .copy(
                            title = displayTitle,
                            authorName = displayAuthor,
                            duration = episodeDuration,
                            tracksTotal = audioFilesToDownload.size,
                            coverUrl =
                                ImageRef.join(
                                    ImageRef.audiobookshelfBase(
                                        entity.jellyfinServerId,
                                        entity.jellyfinUserId,
                                    ),
                                    "api/items/$libraryItemId/cover",
                                ),
                            updatedAt = System.currentTimeMillis(),
                        ),
                )

                val localCoverPath = downloadCover(libraryItemId, baseUrl, token, localDir)
                if (localCoverPath != null) {
                    absDownloadDao.getById(downloadId)?.let { current ->
                        absDownloadDao.upsert(
                            current.copy(
                                coverUrl = localCoverPath,
                                updatedAt = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
                val notificationIcon = decodeCover(localCoverPath)

                downloadNotificationManager.notify(
                    downloadId.hashCode(),
                    createForegroundInfo(
                            downloadId,
                            displayTitle,
                            displayAuthor,
                            notificationIcon,
                            0f,
                            "Starting...",
                        )
                        .notification,
                )

                var downloadedBytesAllTracks = 0L
                val localTrackPaths = mutableListOf<String>()

                var lastNotifiedPercent = -1
                var lastNotifiedAt = 0L
                var isRateStarted = false
                for ((index, audioFile) in audioFilesToDownload.withIndex()) {
                    if (isStopped) {
                        markFailed(downloadId, "Cancelled")
                        return@withContext Result.failure(workDataOf("error" to "Cancelled"))
                    }

                    val ext = audioFileExtension(audioFile)
                    val outputFile = File(localDir, "track_$index.$ext.download")
                    val finalFile = File(localDir, "track_$index.$ext")

                    if (finalFile.exists() && finalFile.length() > 0) {
                        Timber.d("AbsDownload: track $index already downloaded, skipping")
                        localTrackPaths.add(finalFile.absolutePath)
                        downloadedBytesAllTracks += finalFile.length()
                        absDownloadDao.updateProgress(
                            id = downloadId,
                            status = AbsDownloadStatus.DOWNLOADING,
                            progress = (index + 1).toFloat() / audioFilesToDownload.size,
                            bytesDownloaded = downloadedBytesAllTracks,
                            totalBytes = totalBytesExpected,
                            tracksDownloaded = index + 1,
                            serializedSession = null,
                            updatedAt = System.currentTimeMillis(),
                        )
                        continue
                    }

                    val downloadUrl =
                        "$baseUrl/api/items/$libraryItemId/file/${audioFile.ino}/download"
                    val resumeFrom = if (outputFile.exists()) outputFile.length() else 0L
                    val requestBuilder =
                        Request.Builder().url(downloadUrl).apply {
                            if (token != null) header("Authorization", "Bearer $token")
                            if (resumeFrom > 0) header("Range", "bytes=$resumeFrom-")
                        }
                    val request = requestBuilder.build()

                    var trackBytesDownloaded = resumeFrom
                    var trackTotalBytes = 0L
                    downloadedBytesAllTracks += resumeFrom

                    val downloadSuccess = runCatching {
                        okHttpClient.newCall(request).execute().use { response ->
                            if (!response.isSuccessful && response.code != 416) {
                                throw Exception("HTTP ${response.code}: ${response.message}")
                            }
                            if (response.code == 416) return@runCatching

                            val serverIgnoredRange = resumeFrom > 0 && response.code == 200
                            if (serverIgnoredRange) {
                                Timber.w(
                                    "Server ignored Range header, restarting track from byte 0",
                                )
                                trackBytesDownloaded = 0L
                                downloadedBytesAllTracks -= resumeFrom
                            }
                            val effectiveResume = if (serverIgnoredRange) 0L else resumeFrom

                            val contentLength = response.body.contentLength()
                            trackTotalBytes =
                                if (contentLength != -1L) {
                                    effectiveResume + contentLength
                                } else {
                                    audioFile.metadata.size ?: -1L
                                }

                            if (!isRateStarted) {
                                isRateStarted = true
                                downloadRateTracker.start(downloadId, downloadedBytesAllTracks)
                            }

                            var lastDbUpdate = 0L

                            response.body.byteStream().use { input ->
                                FileOutputStream(outputFile, effectiveResume > 0).use { output ->
                                    val buffer = ByteArray(BUFFER_SIZE)
                                    var bytes: Int
                                    while (input.read(buffer).also { bytes = it } != -1) {
                                        if (isStopped) throw Exception("Cancelled")
                                        output.write(buffer, 0, bytes)
                                        trackBytesDownloaded += bytes
                                        downloadedBytesAllTracks += bytes

                                        val now = System.currentTimeMillis()
                                        if (now - lastDbUpdate > PROGRESS_UPDATE_INTERVAL_MS) {
                                            lastDbUpdate = now
                                            downloadRateTracker.record(
                                                downloadId,
                                                downloadedBytesAllTracks,
                                            )
                                            val trackFraction =
                                                if (trackTotalBytes > 0L) {
                                                    (trackBytesDownloaded.toFloat() /
                                                            trackTotalBytes)
                                                        .coerceAtMost(1f)
                                                } else {
                                                    0f
                                                }
                                            val overallProgress =
                                                (index.toFloat() + trackFraction) /
                                                    audioFilesToDownload.size
                                            absDownloadDao.updateProgress(
                                                id = downloadId,
                                                status = AbsDownloadStatus.DOWNLOADING,
                                                progress = overallProgress,
                                                bytesDownloaded = downloadedBytesAllTracks,
                                                totalBytes = totalBytesExpected,
                                                tracksDownloaded = index,
                                                serializedSession = null,
                                                updatedAt = now,
                                            )
                                            val percent = (overallProgress * 100).toInt()
                                            val notifyDue =
                                                percent != lastNotifiedPercent ||
                                                    now - lastNotifiedAt >= NOTIFICATION_REFRESH_MS
                                            if (notifyDue) {
                                                lastNotifiedPercent = percent
                                                lastNotifiedAt = now
                                                downloadNotificationManager.notify(
                                                    downloadId.hashCode(),
                                                    createForegroundInfo(
                                                            downloadId,
                                                            displayTitle,
                                                            displayAuthor,
                                                            notificationIcon,
                                                            overallProgress,
                                                            progressContentText(
                                                                downloadId,
                                                                index,
                                                                audioFilesToDownload.size,
                                                                downloadedBytesAllTracks,
                                                                totalBytesExpected,
                                                            ),
                                                        )
                                                        .notification,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    downloadSuccess.exceptionOrNull()?.let {
                        if (it is CancellationException) throw it
                    }
                    if (downloadSuccess.isFailure) {
                        val err = downloadSuccess.exceptionOrNull()?.message ?: "Download failed"
                        if (err == "Cancelled") {
                            markFailed(downloadId, "Cancelled")
                            return@withContext Result.failure(workDataOf("error" to "Cancelled"))
                        }
                        markFailed(downloadId, "Track $index failed: $err")
                        return@withContext Result.failure(workDataOf("error" to err))
                    }

                    if (outputFile.exists() && !outputFile.renameTo(finalFile)) {
                        markFailed(downloadId, "Failed to move track $index into place")
                        return@withContext Result.failure(
                            workDataOf("error" to "Failed to move track $index into place"),
                        )
                    }
                    localTrackPaths.add(finalFile.absolutePath)

                    downloadRateTracker.record(downloadId, downloadedBytesAllTracks)
                    absDownloadDao.updateProgress(
                        id = downloadId,
                        status = AbsDownloadStatus.DOWNLOADING,
                        progress = (index + 1).toFloat() / audioFilesToDownload.size,
                        bytesDownloaded = downloadedBytesAllTracks,
                        totalBytes = totalBytesExpected,
                        tracksDownloaded = index + 1,
                        serializedSession = null,
                        updatedAt = System.currentTimeMillis(),
                    )

                    Timber.d("AbsDownload: track $index downloaded to ${finalFile.absolutePath}")
                }

                var cumulativeStart = 0.0
                val audioTracks = audioFilesToDownload.mapIndexed { index, audioFile ->
                    val ext = audioFileExtension(audioFile)
                    val localPath = File(localDir, "track_$index.$ext").absolutePath
                    val startOffset = cumulativeStart
                    cumulativeStart += audioFile.duration ?: 0.0
                    AudioTrack(
                        index = index + 1,
                        startOffset = startOffset,
                        duration = audioFile.duration ?: 0.0,
                        title = audioFile.metadata.filename,
                        contentUrl = "file://$localPath",
                        mimeType = audioFile.mimeType,
                        codec = audioFile.codec,
                        metadata = audioFile.metadata,
                        bitRate = audioFile.bitRate,
                        channels = audioFile.channels,
                        channelLayout = audioFile.channelLayout,
                        format = audioFile.format,
                        timeBase = audioFile.timeBase,
                    )
                }

                val now = System.currentTimeMillis()
                val localSession =
                    PlaybackSession(
                        id = "local_${libraryItemId}_${episodeId ?: ""}",
                        userId = "",
                        libraryId = item.libraryId ?: "",
                        libraryItemId = libraryItemId,
                        episodeId = episodeId,
                        mediaType = item.mediaType ?: if (episodeId != null) "podcast" else "book",
                        mediaMetadata = item.media?.metadata,
                        chapters =
                            if (episodeId != null) {
                                item.media?.episodes?.find { it.id == episodeId }?.chapters
                            } else {
                                item.media?.chapters
                            },
                        displayTitle = displayTitle,
                        displayAuthor = displayAuthor,
                        coverPath = localCoverPath,
                        duration = episodeDuration,
                        playMethod = 0,
                        startTime = 0.0,
                        currentTime = 0.0,
                        startedAt = now,
                        updatedAt = now,
                        audioTracks = audioTracks,
                    )

                val serializedSession = json.encodeToString(localSession)

                if (episodeId == null) {
                    item.media?.metadata?.authors?.firstOrNull()?.let { author ->
                        saveAuthor(
                            downloadId,
                            item.libraryId ?: "",
                            author,
                            baseUrl,
                            token,
                            localDir,
                        )
                    }
                }

                absDownloadDao.updateProgress(
                    id = downloadId,
                    status = AbsDownloadStatus.COMPLETED,
                    progress = 1f,
                    bytesDownloaded = downloadedBytesAllTracks,
                    totalBytes = totalBytesExpected.takeIf { it > 0L } ?: downloadedBytesAllTracks,
                    tracksDownloaded = audioFilesToDownload.size,
                    serializedSession = serializedSession,
                    updatedAt = System.currentTimeMillis(),
                )

                downloadNotificationManager.postCompleted(
                    "done_$downloadId".hashCode(),
                    displayTitle,
                    displayAuthor,
                    notificationIcon,
                    downloadedBytesAllTracks,
                )
                downloadNotificationManager.cleanupActiveSummary(downloadId.hashCode())

                Timber.d(
                    "AbsDownload: completed $libraryItemId / $episodeId — ${audioFilesToDownload.size} tracks",
                )
                Result.success()
            }
        }

    private fun downloadCover(
        libraryItemId: String,
        baseUrl: String,
        token: String?,
        localDir: File,
    ): String? =
        downloadImage(
            "$baseUrl/api/items/$libraryItemId/cover?format=jpeg",
            token,
            File(localDir, "cover.jpg"),
        )

    private fun downloadImage(url: String, token: String?, target: File): String? {
        if (target.exists() && target.length() > 0) {
            return "file://${target.absolutePath}"
        }
        return try {
            val request =
                Request.Builder()
                    .url(url)
                    .apply { if (token != null) header("Authorization", "Bearer $token") }
                    .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    response.body.byteStream().use { input ->
                        FileOutputStream(target).use { output -> input.copyTo(output) }
                    }
                    "file://${target.absolutePath}"
                } else {
                    Timber.w("Image download failed for ${target.name}: ${response.code}")
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to download ${target.name}")
            null
        }
    }

    private suspend fun saveAuthor(
        downloadId: UUID,
        libraryId: String,
        author: Author,
        baseUrl: String,
        token: String?,
        localDir: File,
    ) {
        try {
            val details = audiobookshelfRepository.getAuthor(author.id).getOrNull() ?: author
            val titleCount =
                audiobookshelfRepository
                    .getFilteredLibraryItems(
                        libraryId,
                        AbsItemFilter.ByAuthor(author.id),
                        limit = 1,
                    )
                    .getOrNull()
                    ?.total
            val imageFile = File(localDir, "author.jpg")
            val imagePath =
                details.imageUrl(baseUrl, AUTHOR_IMAGE_WIDTH)?.let { url ->
                    downloadImage(url, token, imageFile)?.let { imageFile.absolutePath }
                }
            absDownloadDao.updateAuthor(downloadId, details.description, imagePath, titleCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "AbsDownload: failed to save author ${author.id}")
        }
    }

    private fun audioFileExtension(audioFile: AudioFile): String {
        val metaExt = audioFile.metadata.ext?.trimStart('.')
        if (!metaExt.isNullOrBlank()) return metaExt

        val filename = audioFile.metadata.filename
        if (filename.contains('.')) return filename.substringAfterLast('.')

        val subtype = audioFile.mimeType?.substringAfter("/")?.substringBefore(";") ?: return "mp3"
        return when (subtype) {
            "mpeg" -> "mp3"
            "mp4",
            "x-m4a" -> "m4a"
            else -> subtype
        }
    }

    private suspend fun markFailed(downloadId: UUID, reason: String) {
        Timber.e("AbsDownload failed ($downloadId): $reason")
        if (reason != "Cancelled" && !isStopped) {
            absDownloadDao.updateStatus(
                id = downloadId,
                status = AbsDownloadStatus.FAILED,
                error = reason,
                updatedAt = System.currentTimeMillis(),
            )
        }
        if (reason != "Cancelled" && !isStopped) {
            val entity = absDownloadDao.getById(downloadId)
            downloadNotificationManager.postFailed(
                "done_$downloadId".hashCode(),
                entity?.title?.takeIf { it.isNotBlank() } ?: "Audiobook",
                entity?.authorName,
                reason,
            )
        }
        downloadNotificationManager.cleanupActiveSummary(downloadId.hashCode())
    }

    private fun createForegroundInfo(
        downloadId: UUID,
        title: String,
        subText: String?,
        largeIcon: Bitmap?,
        progress: Float,
        contentText: String?,
    ): ForegroundInfo {
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (notificationManager.getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    appContext.getString(R.string.notif_channel_audiobook_downloads),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
        val notification =
            NotificationCompat.Builder(appContext, NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_download)
                .setContentTitle(title)
                .apply {
                    if (!subText.isNullOrBlank()) setSubText(subText)
                    if (largeIcon != null) setLargeIcon(largeIcon)
                    if (contentText != null) setContentText(contentText)
                }
                .setProgress(1000, (progress * 1000).toInt(), progress <= 0f)
                .setOngoing(true)
                .setSilent(true)
                .setGroup(DownloadNotificationManager.GROUP_ACTIVE)
                .setContentIntent(downloadNotificationManager.downloadsContentIntent())
                .addAction(
                    R.drawable.ic_cancel,
                    appContext.getString(R.string.action_cancel),
                    downloadNotificationManager.absCancelActionIntent(downloadId),
                )
                .build()
        return ForegroundInfo(
            downloadId.hashCode(),
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }

    private fun progressContentText(
        downloadId: UUID,
        trackIndex: Int,
        tracksTotal: Int,
        downloadedBytes: Long,
        totalBytes: Long,
    ): String = buildList {
        val secondsLeft =
            downloadRateTracker.rateOf(downloadId)?.secondsFor(totalBytes - downloadedBytes)
        if (secondsLeft != null) {
            add(formatTimeLeftSeconds(appContext, secondsLeft))
        } else if (tracksTotal > 1) {
            add(
                appContext.getString(
                    R.string.notif_track_progress_fmt,
                    trackIndex + 1,
                    tracksTotal,
                ),
            )
        }
        if (totalBytes > 0) {
            add("${(downloadedBytes * 100 / totalBytes).coerceAtMost(100)}%")
            add(
                appContext.getString(
                    R.string.notif_download_progress_fmt,
                    formatFileSize(appContext, downloadedBytes),
                    formatFileSize(appContext, totalBytes),
                ),
            )
        } else {
            add(formatFileSize(appContext, downloadedBytes))
        }
    }
        .joinToString(" • ")

    private fun decodeCover(coverPath: String?): Bitmap? {
        val path = coverPath?.removePrefix("file://") ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options =
                BitmapFactory.Options().apply {
                    inSampleSize = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / 256)
                }
            BitmapFactory.decodeFile(path, options)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to decode cover for notification")
            null
        }
    }
}
