package com.makd.afinity.data.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.makd.afinity.R
import com.makd.afinity.data.database.entities.AfinitySourceDto
import com.makd.afinity.data.database.entities.DownloadDto
import com.makd.afinity.data.image.ImageRef
import com.makd.afinity.data.manager.DownloadNotificationManager
import com.makd.afinity.data.manager.DownloadRateTracker
import com.makd.afinity.data.manager.DownloadSemaphoreManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.download.DownloadStatus
import com.makd.afinity.data.models.extensions.toAfinityEpisode
import com.makd.afinity.data.models.extensions.toAfinityMovie
import com.makd.afinity.data.models.extensions.toAfinityMusicVideo
import com.makd.afinity.data.models.extensions.toAfinitySeason
import com.makd.afinity.data.models.extensions.toAfinityShow
import com.makd.afinity.data.models.extensions.toAfinityTrack
import com.makd.afinity.data.models.extensions.toAfinityVideo
import com.makd.afinity.data.models.media.AfinityChapter
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMediaStream
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityPersonImage
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinitySource
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.toAfinityMediaStream
import com.makd.afinity.data.models.media.toVersionChapters
import com.makd.afinity.data.models.player.MusicQuality
import com.makd.afinity.data.models.player.VideoQuality
import com.makd.afinity.data.models.wikidata.WikidataSubjectType
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.download.DownloadTranscodePlan
import com.makd.afinity.data.repository.download.DownloadTranscodePlanner
import com.makd.afinity.data.repository.download.JellyfinDownloadRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.metadata.ItemMetadataFetcher
import com.makd.afinity.data.repository.segments.SegmentsRepository
import com.makd.afinity.data.repository.wikidata.WikidataAwardsRepository
import com.makd.afinity.di.DownloadClient
import com.makd.afinity.ui.components.formatTimeLeftSeconds
import com.makd.afinity.util.LocalNetworkPermission
import com.makd.afinity.util.Mp4FragmentProbe
import com.makd.afinity.util.SafePath
import com.makd.afinity.util.formatFileSize
import com.makd.afinity.util.parseDashlessUuid
import com.makd.afinity.util.redactUrl
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.operations.LibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import timber.log.Timber

@HiltWorker
class MediaDownloadWorker
@AssistedInject
constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val sessionManager: SessionManager,
    private val databaseRepository: DatabaseRepository,
    private val downloadRepository: JellyfinDownloadRepository,
    private val segmentsRepository: SegmentsRepository,
    private val preferencesRepository: PreferencesRepository,
    private val downloadSemaphoreManager: DownloadSemaphoreManager,
    private val transcodePlanner: DownloadTranscodePlanner,
    private val downloadNotificationManager: DownloadNotificationManager,
    private val downloadRateTracker: DownloadRateTracker,
    @param:DownloadClient private val okHttpClient: OkHttpClient,
    private val localNetworkPermission: LocalNetworkPermission,
    private val itemMetadataFetcher: ItemMetadataFetcher,
    private val wikidataAwardsRepository: WikidataAwardsRepository,
    private val mediaRepository: MediaRepository,
) : CoroutineWorker(appContext, workerParams) {

    private var allowPause = true
    private var convertingText: String? = null

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_ITEM_ID = "item_id"
        const val KEY_SOURCE_ID = "source_id"
        const val KEY_ITEM_NAME = "item_name"
        const val KEY_ITEM_TYPE = "item_type"
        const val KEY_FILE_PATH = "file_path"
        const val PROGRESS_KEY = "progress"
        const val BUFFER_SIZE = 256 * 1024
        const val PROGRESS_UPDATE_INTERVAL_MS = 2_000L
        const val NOTIFICATION_REFRESH_MS = 10_000L
        const val MAX_PERMISSION_RETRY_ATTEMPTS = 5
        const val ESTIMATED_PROGRESS_CAP = 0.99f
        const val TRANSCODE_END_TOLERANCE_MS = 30_000L
    }

    private suspend fun markPermissionFailure(downloadId: UUID) {
        try {
            val download = databaseRepository.getDownload(downloadId) ?: return
            databaseRepository.insertDownload(
                download.copy(
                    status = DownloadStatus.FAILED,
                    error = applicationContext.getString(R.string.local_network_permission_needed),
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to mark download failed after permission denial")
        }
    }

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            val downloadIdString =
                inputData.getString(KEY_DOWNLOAD_ID)
                    ?: return@withContext Result.failure(
                        workDataOf("error" to "Missing download ID"),
                    )

            val downloadId =
                try {
                    UUID.fromString(downloadIdString)
                } catch (e: IllegalArgumentException) {
                    return@withContext Result.failure(workDataOf("error" to "Invalid download ID"))
                }

            val downloadServerUrl =
                databaseRepository.getDownload(downloadId)?.serverId?.let { serverId ->
                    databaseRepository.getServer(serverId)?.address
                }

            if (downloadServerUrl != null && localNetworkPermission.blocks(downloadServerUrl)) {
                if (runAttemptCount >= MAX_PERMISSION_RETRY_ATTEMPTS) {
                    Timber.w(
                        "Download failed: local network permission still missing after $runAttemptCount attempts",
                    )
                    markPermissionFailure(downloadId)
                    return@withContext Result.failure(
                        workDataOf("error" to "Local network permission not granted"),
                    )
                }
                Timber.w("Download deferred: local network permission not granted")
                return@withContext Result.retry()
            }

            val itemIdString =
                inputData.getString(KEY_ITEM_ID)
                    ?: return@withContext Result.failure(workDataOf("error" to "Missing item ID"))

            val itemId =
                try {
                    UUID.fromString(itemIdString)
                } catch (e: IllegalArgumentException) {
                    return@withContext Result.failure(workDataOf("error" to "Invalid item ID"))
                }

            val sourceId =
                inputData.getString(KEY_SOURCE_ID)
                    ?: return@withContext Result.failure(workDataOf("error" to "Missing source ID"))

            val itemName = inputData.getString(KEY_ITEM_NAME) ?: "Unknown"
            val itemType = inputData.getString(KEY_ITEM_TYPE) ?: "Unknown"

            ensureNotificationChannel()

            val downloadRecord = databaseRepository.getDownload(downloadId)
            val notifTitle = notificationTitle(downloadRecord, itemName)
            val notifSubText = notificationSubText(downloadRecord)

            try {
                setForeground(createQueuedForegroundInfo(downloadId, notifTitle, notifSubText))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to promote to foreground service")
            }

            downloadNotificationManager.postActiveSummary()

            val maxDownloads = preferencesRepository.getMaxDownloads()
            downloadSemaphoreManager.updatePermits(maxDownloads)
            val transcodeMutex = downloadSemaphoreManager.transcodeMutex
            var holdsTranscodeLock = false
            try {
                if (needsVideoConversion(downloadRecord, itemType)) {
                    transcodeMutex.lock()
                    holdsTranscodeLock = true
                }
                downloadSemaphoreManager.semaphore.withPermit {
                    try {
                        setForeground(
                            createForegroundInfo(
                                downloadId,
                                notifTitle,
                                notifSubText,
                                null,
                                null,
                                0,
                                0,
                            ),
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to update foreground service to active")
                    }

                    try {
                        Timber.d("Starting media download for item: $itemName ($itemType)")

                        val download: DownloadDto =
                            databaseRepository.getDownload(downloadId)
                                ?: return@withContext Result.failure(
                                    workDataOf("error" to "Download not found"),
                                )

                        val apiClient =
                            sessionManager.getOrRestoreApiClient(download.serverId, download.userId)
                                ?: throw Exception(
                                    "Could not restore session for server ${download.serverId}",
                                )

                        databaseRepository.insertDownload(
                            download.copy(
                                status = DownloadStatus.DOWNLOADING,
                                updatedAt = System.currentTimeMillis(),
                                transcodedContainer = null,
                            ),
                        )

                        val userId = download.userId

                        val baseUrl = apiClient.baseUrl ?: ""

                        val notificationIcon = loadNotificationIcon(download, apiClient)

                        val libraryApi = LibraryApi(apiClient)
                        val baseItemDto =
                            try {
                                libraryApi
                                    .getItems(
                                        userId = userId,
                                        ids = listOf(itemId),
                                        fields =
                                            listOf(
                                                ItemFields.MEDIA_SOURCES,
                                                ItemFields.MEDIA_STREAMS,
                                                ItemFields.OVERVIEW,
                                                ItemFields.GENRES,
                                                ItemFields.PEOPLE,
                                                ItemFields.TAGLINES,
                                                ItemFields.CHAPTERS,
                                                ItemFields.TRICKPLAY,
                                                ItemFields.PROVIDER_IDS,
                                                ItemFields.EXTERNAL_URLS,
                                            ),
                                        enableImages = true,
                                        enableUserData = true,
                                        enableTotalRecordCount = false,
                                    )
                                    .content
                                    .items
                                    .firstOrNull()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to fetch item details")
                                null
                            } ?: throw Exception("Item not found")

                        val isAudio = baseItemDto.type == BaseItemKind.AUDIO
                        val audioMediaSource =
                            if (isAudio) {
                                (if (sourceId.isEmpty()) baseItemDto.mediaSources?.firstOrNull()
                                else
                                    baseItemDto.mediaSources?.firstOrNull { it.id == sourceId }
                                        ?: baseItemDto.mediaSources?.firstOrNull())
                                    ?: throw Exception("No media source for audio item")
                            } else null

                        val item =
                            if (!isAudio) {
                                when (baseItemDto.type) {
                                    BaseItemKind.MOVIE -> baseItemDto.toAfinityMovie(baseUrl)
                                    BaseItemKind.EPISODE ->
                                        baseItemDto.toAfinityEpisode(baseUrl)
                                            ?: throw Exception("Failed to convert episode")
                                    BaseItemKind.VIDEO -> baseItemDto.toAfinityVideo(baseUrl)
                                    BaseItemKind.MUSIC_VIDEO ->
                                        baseItemDto.toAfinityMusicVideo(baseUrl)
                                    else ->
                                        throw Exception(
                                            "Unsupported item type: ${baseItemDto.type}",
                                        )
                                }
                            } else null

                        val source =
                            if (!isAudio) {
                                item!!.sources.find { it.id == sourceId }
                                    ?: throw Exception("Source not found")
                            } else null
                        val runtimeTicks =
                            source?.runtimeTicks?.takeIf { it > 0L } ?: download.runtimeTicks

                        val bigPicture = loadBitmap(backdropUrl(item), apiClient, 512)

                        val itemDir = downloadRepository.getItemDownloadDirectory(download)
                        val mediaDir = File(itemDir, "media")

                        if (!mediaDir.exists() && !mediaDir.mkdirs()) {
                            Timber.e(
                                "Failed to create download directory at ${mediaDir.absolutePath}",
                            )
                            throw Exception(
                                "Failed to create download directory. Check storage permissions.",
                            )
                        }

                        var transcodePlan: DownloadTranscodePlan? = null
                        var transcodedContainer: String? = null

                        val finalFile: File =
                            try {
                                if (isAudio) {
                                    transcodePlan =
                                        transcodePlanner.planAudio(
                                            apiClient,
                                            download,
                                            audioMediaSource!!,
                                        )
                                } else if (holdsTranscodeLock) {
                                    transcodePlan = transcodePlanner.planVideo(apiClient, download)
                                    if (transcodePlan == null) {
                                        transcodeMutex.unlock()
                                        holdsTranscodeLock = false
                                    }
                                }
                                val plan = transcodePlan
                                if (plan != null) allowPause = false

                                val extension =
                                    plan?.container
                                        ?: if (isAudio) {
                                            audioMediaSource!!.container?.lowercase() ?: "mp3"
                                        } else {
                                            source!!.container?.lowercase() ?: "mkv"
                                        }

                                val fileStem = SafePath.segment(sourceId)
                                val safeExtension = extension.replace(File.separatorChar, '_')
                                val outputFile = File(mediaDir, "$fileStem.$safeExtension.download")
                                var completedFile = File(mediaDir, "$fileStem.$safeExtension")

                                if (plan != null && outputFile.exists()) {
                                    outputFile.delete()
                                }

                                // Each sourceId is actually an itemId corresponding to the specific
                                // version
                                // that was requested in the download dialog
                                // Unfortunately, because the SDK expects a UUID, but
                                // UUID.fromString
                                // doesn't handle strings without dashes, we have
                                // to do some special handling here to get a UUID to pass to
                                // getDownloadUrl
                                val sourceUuid =
                                    try {
                                        parseDashlessUuid(sourceId)
                                    } catch (e: IllegalArgumentException) {
                                        throw Exception("Invalid source ID")
                                    }

                                val downloadUrl =
                                    plan?.url
                                        ?: apiClient.libraryApi.getDownloadUrl(itemId = sourceUuid)

                                val existingFileSize =
                                    if (outputFile.exists()) outputFile.length() else 0L

                                Timber.d("Downloading from: ${redactUrl(downloadUrl)}")
                                Timber.d("Saving to: ${outputFile.absolutePath}")
                                Timber.d("Resuming from byte: $existingFileSize")

                                val requestBuilder =
                                    Request.Builder()
                                        .url(downloadUrl)
                                        .header(
                                            "Authorization",
                                            "MediaBrowser Token=\"${apiClient.accessToken ?: ""}\"",
                                        )

                                if (existingFileSize > 0) {
                                    requestBuilder.header("Range", "bytes=$existingFileSize-")
                                }

                                val request = requestBuilder.build()

                                okHttpClient.newCall(request).execute().use { response ->
                                    if (!response.isSuccessful && response.code != 416) {
                                        throw Exception(
                                            "Download failed: ${response.code} ${response.message}",
                                        )
                                    }
                                    if (response.code == 416) {
                                        Timber.w(
                                            "File already fully downloaded (416). Skipping body copy.",
                                        )
                                        return@use
                                    }

                                    val serverIgnoredRange =
                                        existingFileSize > 0 && response.code == 200
                                    if (serverIgnoredRange) {
                                        Timber.w(
                                            "Server ignored Range header, restarting from byte 0",
                                        )
                                    }
                                    val resumeOffset =
                                        if (serverIgnoredRange) 0L else existingFileSize

                                    val remainingBytes = response.body.contentLength()
                                    val estimatedTotal =
                                        plan?.estimatedBytes?.takeIf {
                                            remainingBytes == -1L && it > 0L
                                        }
                                    val totalBytes =
                                        if (remainingBytes != -1L) resumeOffset + remainingBytes
                                        else estimatedTotal ?: -1L

                                    if (plan != null && remainingBytes == -1L) {
                                        val actualExtension =
                                            extensionForContentType(response.header("Content-Type"))
                                                ?: extension
                                        transcodedContainer = actualExtension
                                        completedFile =
                                            File(
                                                mediaDir,
                                                "$fileStem.${actualExtension.replace(File.separatorChar, '_')}",
                                            )
                                        databaseRepository.getDownload(downloadId)?.let { current ->
                                            databaseRepository.insertDownload(
                                                current.copy(
                                                    transcodedContainer = actualExtension,
                                                    transcodeSessionId = plan.playSessionId,
                                                    updatedAt = System.currentTimeMillis(),
                                                ),
                                            )
                                        }
                                        convertingText =
                                            convertingNotificationText(
                                                download.transcodeBitrate,
                                                isAudio,
                                            )
                                        downloadNotificationManager.notify(
                                            downloadId.hashCode(),
                                            createForegroundInfo(
                                                    downloadId,
                                                    notifTitle,
                                                    notifSubText,
                                                    notificationIcon,
                                                    bigPicture,
                                                    0,
                                                    0,
                                                )
                                                .notification,
                                        )
                                    }

                                    val downloadedBytes = AtomicLong(resumeOffset)
                                    downloadRateTracker.start(downloadId, resumeOffset)
                                    var stoppedByUser = false

                                    response.body.byteStream().use { input ->
                                        FileOutputStream(outputFile, !serverIgnoredRange).use {
                                            output ->
                                            coroutineScope {
                                                var lastNotifiedPercent = -1
                                                var lastNotifiedAt = 0L
                                                val progressJob =
                                                    if (totalBytes > 0) {
                                                        launch {
                                                            while (isActive) {
                                                                delay(
                                                                    PROGRESS_UPDATE_INTERVAL_MS
                                                                        .milliseconds,
                                                                )
                                                                val bytes = downloadedBytes.get()
                                                                downloadRateTracker.record(
                                                                    downloadId,
                                                                    bytes,
                                                                )
                                                                val shownTotal =
                                                                    if (estimatedTotal != null) {
                                                                        maxOf(totalBytes, bytes)
                                                                    } else totalBytes
                                                                val rawProgress =
                                                                    bytes.toFloat() /
                                                                        shownTotal.toFloat()
                                                                val progress =
                                                                    if (estimatedTotal != null) {
                                                                        rawProgress.coerceAtMost(
                                                                            ESTIMATED_PROGRESS_CAP,
                                                                        )
                                                                    } else rawProgress
                                                                updateProgress(
                                                                    downloadId,
                                                                    progress,
                                                                    bytes,
                                                                    shownTotal,
                                                                )
                                                                setProgressAsync(
                                                                    workDataOf(
                                                                        PROGRESS_KEY to progress,
                                                                        "downloadedBytes" to bytes,
                                                                        "totalBytes" to shownTotal,
                                                                    ),
                                                                )
                                                                val percent =
                                                                    (progress * 100).toInt()
                                                                val now = System.currentTimeMillis()
                                                                if (
                                                                    percent ==
                                                                        lastNotifiedPercent &&
                                                                        now - lastNotifiedAt <
                                                                            NOTIFICATION_REFRESH_MS
                                                                ) {
                                                                    continue
                                                                }
                                                                lastNotifiedPercent = percent
                                                                lastNotifiedAt = now
                                                                downloadNotificationManager.notify(
                                                                    downloadId.hashCode(),
                                                                    createForegroundInfo(
                                                                            downloadId,
                                                                            notifTitle,
                                                                            notifSubText,
                                                                            notificationIcon,
                                                                            bigPicture,
                                                                            bytes,
                                                                            shownTotal,
                                                                        )
                                                                        .notification,
                                                                )
                                                            }
                                                        }
                                                    } else null

                                                val buffer = ByteArray(BUFFER_SIZE)
                                                var bytes: Int

                                                while (
                                                    input.read(buffer).also { bytes = it } != -1
                                                ) {
                                                    if (isStopped) {
                                                        Timber.d("Download paused/stopped by user")
                                                        stoppedByUser = true
                                                        break
                                                    }

                                                    output.write(buffer, 0, bytes)
                                                    downloadedBytes.addAndGet(bytes.toLong())
                                                }

                                                progressJob?.cancelAndJoin()
                                                downloadRateTracker.record(
                                                    downloadId,
                                                    downloadedBytes.get(),
                                                )
                                            }
                                        }
                                    }

                                    if (stoppedByUser) {
                                        if (plan != null) outputFile.delete()
                                        return@withContext Result.failure(
                                            workDataOf("error" to "Paused"),
                                        )
                                    }
                                }

                                if (outputFile.exists() && !outputFile.renameTo(completedFile)) {
                                    throw Exception("Failed to move completed download into place")
                                }
                                if (!isAudio) {
                                    verifyTranscodedVideo(
                                        completedFile,
                                        transcodedContainer,
                                        runtimeTicks,
                                    )
                                }
                                completedFile
                            } finally {
                                if (holdsTranscodeLock) {
                                    transcodeMutex.unlock()
                                    holdsTranscodeLock = false
                                }
                                transcodePlan?.let {
                                    transcodePlanner.stopEncoding(apiClient, it.playSessionId)
                                }
                            }
                        Timber.d("Download completed: ${finalFile.absolutePath}")

                        val updatedDownload =
                            download.copy(
                                status = DownloadStatus.COMPLETED,
                                progress = 1.0f,
                                bytesDownloaded = finalFile.length(),
                                totalBytes = finalFile.length(),
                                filePath = finalFile.absolutePath,
                                updatedAt = System.currentTimeMillis(),
                                runtimeTicks = runtimeTicks,
                                transcodedContainer = transcodedContainer,
                                transcodeSessionId = transcodePlan?.playSessionId,
                            )
                        databaseRepository.insertDownload(updatedDownload)

                        ensureItemInDatabase(
                            apiClient,
                            download.serverId,
                            baseItemDto,
                            sourceId,
                            userId,
                            download.storageVolumeId,
                        )
                        if (isAudio) {
                            databaseRepository.updateMusicTrackLocalFilePath(
                                itemId,
                                download.serverId,
                                userId.toString(),
                                Uri.fromFile(finalFile).toString(),
                            )
                        } else {
                            if (itemType.uppercase() == "MOVIE") {
                                downloadPersonImages(apiClient, download.serverId, itemId, userId)
                                (item as? AfinityMovie)?.let {
                                    cacheItemMetadata(it, download.serverId, userId)
                                }
                            } else if (itemType.uppercase() == "EPISODE") {
                                downloadEpisodePersonImages(
                                    apiClient,
                                    download.serverId,
                                    itemId,
                                    userId,
                                )
                            } else if (
                                baseItemDto.type == BaseItemKind.VIDEO ||
                                    baseItemDto.type == BaseItemKind.MUSIC_VIDEO
                            ) {
                                downloadVideoPersonImages(
                                    apiClient,
                                    download.serverId,
                                    itemId,
                                    userId,
                                )
                            }
                            downloadSegments(itemId, sourceId)
                        }
                        val sourceName =
                            if (isAudio) audioMediaSource!!.name ?: itemName else source!!.name
                        val completedPlan = transcodePlan
                        val transcoded = completedPlan != null && transcodedContainer != null
                        val sourceStreams =
                            when {
                                isAudio && transcoded -> emptyList()
                                isAudio ->
                                    audioMediaSource!!.mediaStreams.orEmpty().map {
                                        it.toAfinityMediaStream(baseUrl)
                                    }
                                transcoded ->
                                    transcodePlanner.transcodedStreams(
                                        source!!.mediaStreams,
                                        completedPlan,
                                        download.transcodeMaxWidth,
                                    )

                                else -> source!!.mediaStreams
                            }
                        val localContainer =
                            when {
                                transcoded -> transcodedContainer
                                isAudio -> audioMediaSource!!.container
                                else -> source!!.container
                            }
                        val localBitrate =
                            when {
                                transcoded -> averageBitrate(finalFile.length(), runtimeTicks)
                                isAudio -> audioMediaSource!!.bitrate?.toLong()
                                else -> source!!.bitrate
                            }
                        createLocalSource(
                            itemId,
                            sourceId,
                            sourceName,
                            finalFile,
                            sourceStreams,
                            localBitrate,
                            localContainer,
                        )

                        downloadNotificationManager.postCompleted(
                            "done_$downloadId".hashCode(),
                            notifTitle,
                            notifSubText,
                            notificationIcon,
                            finalFile.length(),
                        )

                        Timber.i("Media download completed successfully for: $itemName")

                        return@withContext Result.success(
                            workDataOf(
                                KEY_DOWNLOAD_ID to downloadIdString,
                                KEY_ITEM_ID to itemIdString,
                                KEY_SOURCE_ID to sourceId,
                                KEY_FILE_PATH to finalFile.absolutePath,
                            ),
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "Media download failed")
                        try {
                            if (!isStopped) {
                                val download = databaseRepository.getDownload(downloadId)
                                if (download != null) {
                                    databaseRepository.insertDownload(
                                        download.copy(
                                            status = DownloadStatus.FAILED,
                                            error = e.message ?: "Unknown error",
                                            updatedAt = System.currentTimeMillis(),
                                        ),
                                    )
                                }
                            }
                        } catch (dbEx: Exception) {
                            Timber.e(dbEx, "Failed to update download status to FAILED")
                        }
                        if (!isStopped) {
                            downloadNotificationManager.postFailed(
                                "done_$downloadId".hashCode(),
                                notifTitle,
                                notifSubText,
                                e.message,
                            )
                        }
                        return@withContext Result.failure(
                            workDataOf("error" to (e.message ?: "Unknown error")),
                        )
                    }
                }
            } finally {
                if (holdsTranscodeLock) transcodeMutex.unlock()
                downloadNotificationManager.cancelProgress(downloadId)
            }
        }

    private suspend fun needsVideoConversion(download: DownloadDto?, itemType: String): Boolean {
        if (download?.transcodeBitrate == null || itemType == "Audio") {
            return false
        }
        return try {
            val apiClient =
                sessionManager.getOrRestoreApiClient(download.serverId, download.userId)
                    ?: return true
            transcodePlanner.planVideo(apiClient, download) != null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Could not check whether the download needs converting")
            true
        }
    }

    private fun extensionForContentType(contentType: String?): String? =
        when (contentType?.substringBefore(';')?.trim()?.lowercase()) {
            "video/mp4" -> "mp4"
            "video/mp2t" -> "ts"
            "video/x-matroska" -> "mkv"
            "video/webm" -> "webm"
            "audio/ogg",
            "application/ogg" -> "ogg"

            "audio/mpeg" -> "mp3"
            "audio/aac" -> "aac"
            "audio/mp4",
            "audio/x-m4a" -> "m4a"

            "audio/flac",
            "audio/x-flac" -> "flac"

            "audio/wav",
            "audio/x-wav" -> "wav"

            else -> null
        }

    private fun averageBitrate(bytes: Long, runtimeTicks: Long?): Long? {
        val seconds = (runtimeTicks ?: 0L) / 10_000_000L
        if (bytes <= 0L || seconds <= 0L) return null
        return bytes * 8L / seconds
    }

    private fun verifyTranscodedVideo(file: File, container: String?, runtimeTicks: Long?) {
        if (container != "mp4") return
        val expectedMs = (runtimeTicks ?: 0L) / 10_000L
        if (expectedMs <= 0L) return
        val reachedMs = Mp4FragmentProbe.lastFragmentTimeMs(file) ?: return
        val tolerance = maxOf(TRANSCODE_END_TOLERANCE_MS, expectedMs / 20L)
        if (reachedMs < expectedMs - tolerance) {
            file.delete()
            throw Exception(
                "The server stopped converting early (${reachedMs / 1000L}s of ${expectedMs / 1000L}s)",
            )
        }
    }

    private suspend fun updateProgress(
        downloadId: UUID,
        progress: Float,
        downloadedBytes: Long,
        totalBytes: Long,
    ) {
        try {
            databaseRepository.updateDownloadProgress(
                downloadId,
                progress,
                downloadedBytes,
                totalBytes,
                System.currentTimeMillis(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to update download progress")
        }
    }

    private suspend fun downloadedVersionChapters(
        libraryApi: LibraryApi,
        baseItemDto: BaseItemDto,
        sourceId: String,
        userId: UUID,
    ): List<AfinityChapter>? {
        if (baseItemDto.mediaSources.orEmpty().size < 2) return null
        val versionId = sourceId.toUUIDOrNull()?.takeIf { it != baseItemDto.id } ?: return null
        return try {
            libraryApi.getItem(itemId = versionId, userId = userId).content.toVersionChapters()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to load chapters of version $versionId")
            emptyList()
        }
    }

    private suspend fun ensureItemInDatabase(
        apiClient: ApiClient,
        serverId: String,
        baseItemDto: BaseItemDto,
        sourceId: String,
        userId: UUID,
        volumeId: String,
    ) {
        try {
            Timber.d("Ensuring item ${baseItemDto.id} is saved to database")
            val baseUrl = apiClient.baseUrl ?: ""
            val libraryApi = LibraryApi(apiClient)
            val versionChapters =
                downloadedVersionChapters(libraryApi, baseItemDto, sourceId, userId)

            when (baseItemDto.type) {
                BaseItemKind.MOVIE -> {
                    val movie = baseItemDto.toAfinityMovie(baseUrl)
                    databaseRepository.insertMovie(
                        movie.copy(chapters = versionChapters ?: movie.chapters),
                        serverId,
                    )
                }

                BaseItemKind.EPISODE -> {
                    val serverEpisode = baseItemDto.toAfinityEpisode(baseUrl) ?: return
                    val seriesId =
                        mediaRepository.getShowKey(serverEpisode.seriesId) ?: serverEpisode.seriesId
                    val episode =
                        serverEpisode.copy(
                            seriesId = seriesId,
                            chapters = versionChapters ?: serverEpisode.chapters,
                        )
                    val seasonId = episode.seasonId

                    coroutineScope {
                        val seriesDeferred =
                            seriesId
                                .takeIf { databaseRepository.getShow(it, userId) == null }
                                ?.let { id ->
                                    async {
                                        try {
                                            libraryApi
                                                .getItems(
                                                    userId = userId,
                                                    ids = listOf(id),
                                                    fields =
                                                        listOf(
                                                            ItemFields.OVERVIEW,
                                                            ItemFields.GENRES,
                                                            ItemFields.PEOPLE,
                                                            ItemFields.PROVIDER_IDS,
                                                            ItemFields.EXTERNAL_URLS,
                                                            ItemFields.TAGLINES,
                                                        ),
                                                    enableImages = true,
                                                    enableUserData = true,
                                                    enableTotalRecordCount = false,
                                                )
                                                .content
                                                .items
                                                .firstOrNull()
                                        } catch (_: Exception) {
                                            null
                                        }
                                    }
                                }

                        val seasonDeferred =
                            if (databaseRepository.getSeason(seasonId, userId) == null) {
                                async {
                                    try {
                                        libraryApi
                                            .getItems(
                                                userId = userId,
                                                ids = listOf(seasonId),
                                                fields = listOf(ItemFields.OVERVIEW),
                                                enableImages = true,
                                                enableUserData = true,
                                                enableTotalRecordCount = false,
                                            )
                                            .content
                                            .items
                                            .firstOrNull()
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                            } else null

                        seriesDeferred?.await()?.toAfinityShow(baseUrl)?.let { show ->
                            databaseRepository.insertShow(show, serverId)
                            downloadShowImages(apiClient, serverId, seriesId, userId, volumeId)
                            downloadShowPersonImages(
                                apiClient,
                                serverId,
                                seriesId,
                                userId,
                                volumeId,
                            )
                            cacheItemMetadata(show, serverId, userId)
                        }

                        seasonDeferred?.await()?.toAfinitySeason(baseUrl)?.let { serverSeason ->
                            val season = serverSeason.copy(seriesId = seriesId)
                            databaseRepository.insertSeason(season, serverId)
                            downloadSeasonImages(apiClient, serverId, seasonId, userId, volumeId)
                        }
                    }

                    databaseRepository.insertEpisode(episode, serverId)
                }

                BaseItemKind.AUDIO -> {
                    val track = baseItemDto.toAfinityTrack(baseUrl)
                    databaseRepository.insertMusicTrack(track, serverId, userId.toString())
                }

                BaseItemKind.VIDEO -> {
                    val video = baseItemDto.toAfinityVideo(baseUrl)
                    databaseRepository.insertVideo(
                        video.copy(chapters = versionChapters ?: video.chapters),
                        serverId,
                    )
                }

                BaseItemKind.MUSIC_VIDEO -> {
                    val musicVideo = baseItemDto.toAfinityMusicVideo(baseUrl)
                    databaseRepository.insertMusicVideo(
                        musicVideo.copy(chapters = versionChapters ?: musicVideo.chapters),
                        serverId,
                    )
                }

                else -> Timber.w("Unsupported item type: ${baseItemDto.type}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to ensure item is in database")
        }
    }

    private suspend fun downloadShowImages(
        apiClient: ApiClient,
        serverId: String,
        showId: UUID,
        userId: UUID,
        volumeId: String,
    ) {
        try {
            val show = databaseRepository.getShow(showId, userId) ?: return
            val showDir = downloadRepository.getShowDirectory(serverId, showId, volumeId)
            val imagesDir = File(showDir, "images")
            if (!imagesDir.exists() && !imagesDir.mkdirs()) {
                Timber.w("Failed to create show images directory for show $showId")
                return
            }
            val images = show.images
            val downloadedImages = mutableMapOf<String, Uri?>()

            suspend fun saveImage(uri: Uri?, key: String) {
                if (uri == null) return
                val localPath = downloadImage(apiClient, uri.toString(), imagesDir, key)
                if (localPath != null) downloadedImages[key] = localPath
            }

            saveImage(images.primary, "primary")
            saveImage(images.backdrop, "backdrop")
            saveImage(images.logo, "logo")

            val updatedImages =
                AfinityImages(
                    primary = downloadedImages["primary"] ?: images.primary,
                    backdrop = downloadedImages["backdrop"] ?: images.backdrop,
                    thumb = downloadedImages["thumb"] ?: images.thumb,
                    logo = downloadedImages["logo"] ?: images.logo,
                    primaryImageBlurHash = images.primaryImageBlurHash,
                    backdropImageBlurHash = images.backdropImageBlurHash,
                    thumbImageBlurHash = images.thumbImageBlurHash,
                    logoImageBlurHash = images.logoImageBlurHash,
                )
            databaseRepository.insertShow(show.copy(images = updatedImages), serverId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to download show images")
        }
    }

    private suspend fun downloadSeasonImages(
        apiClient: ApiClient,
        serverId: String,
        seasonId: UUID,
        userId: UUID,
        volumeId: String,
    ) {
        try {
            val season = databaseRepository.getSeason(seasonId, userId) ?: return
            val seasonDir =
                downloadRepository.getSeasonDirectory(
                    serverId,
                    season.seriesId,
                    season.indexNumber,
                    volumeId,
                )
            val imagesDir = File(seasonDir, "images")
            if (!imagesDir.exists() && !imagesDir.mkdirs()) {
                Timber.w("Failed to create season images directory for season $seasonId")
                return
            }
            val images = season.images
            val downloadedImages = mutableMapOf<String, Uri?>()

            suspend fun saveImage(uri: Uri?, key: String) {
                if (uri == null) return
                val localPath = downloadImage(apiClient, uri.toString(), imagesDir, key)
                if (localPath != null) downloadedImages[key] = localPath
            }

            saveImage(images.primary, "primary")
            saveImage(images.backdrop, "backdrop")

            val updatedImages =
                AfinityImages(
                    primary = downloadedImages["primary"] ?: images.primary,
                    backdrop = downloadedImages["backdrop"] ?: images.backdrop,
                    thumb = downloadedImages["thumb"] ?: images.thumb,
                    logo = downloadedImages["logo"] ?: images.logo,
                    primaryImageBlurHash = images.primaryImageBlurHash,
                    backdropImageBlurHash = images.backdropImageBlurHash,
                    thumbImageBlurHash = images.thumbImageBlurHash,
                    logoImageBlurHash = images.logoImageBlurHash,
                )
            databaseRepository.insertSeason(season.copy(images = updatedImages), serverId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to download season images")
        }
    }

    private suspend fun cacheItemMetadata(item: AfinityItem, serverId: String, userId: UUID) {
        val subjectType =
            when (item) {
                is AfinityMovie -> WikidataSubjectType.MOVIE
                is AfinityShow -> WikidataSubjectType.TV
                else -> return
            }
        try {
            val region = itemMetadataFetcher.watchRegion()
            val cached = itemMetadataFetcher.cached(item.id, serverId, userId)
            if (cached == null || !itemMetadataFetcher.isFresh(cached, region)) {
                itemMetadataFetcher.fetchAndStore(item, serverId, userId, region)
            }
            if (
                preferencesRepository.getShowAwards() &&
                    preferencesRepository.getWikidataEnabled(serverId, userId.toString())
            ) {
                wikidataAwardsRepository.getAwards(subjectType, item.providerIds?.get("Tmdb"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to cache metadata for ${item.id}")
        }
    }

    private suspend fun downloadPersonImages(
        apiClient: ApiClient,
        serverId: String,
        itemId: UUID,
        userId: UUID,
    ) {
        try {
            val movie = databaseRepository.getMovie(itemId, userId) ?: return
            if (movie.people.isEmpty()) return
            val peopleImagesDir =
                File(downloadRepository.getItemDownloadDirectory(itemId), "people")
            val updatedPeople = localizePeopleImages(apiClient, movie.people, peopleImagesDir)
            databaseRepository.insertMovie(movie.copy(people = updatedPeople), serverId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to download person images")
        }
    }

    private suspend fun downloadEpisodePersonImages(
        apiClient: ApiClient,
        serverId: String,
        itemId: UUID,
        userId: UUID,
    ) {
        try {
            val episode = databaseRepository.getEpisode(itemId, userId) ?: return
            if (episode.people.isEmpty()) return
            val peopleImagesDir =
                File(downloadRepository.getItemDownloadDirectory(itemId), "people")
            val updatedPeople = localizePeopleImages(apiClient, episode.people, peopleImagesDir)
            databaseRepository.insertEpisode(episode.copy(people = updatedPeople), serverId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to download episode person images")
        }
    }

    private suspend fun downloadVideoPersonImages(
        apiClient: ApiClient,
        serverId: String,
        itemId: UUID,
        userId: UUID,
    ) {
        try {
            val peopleImagesDir =
                File(downloadRepository.getItemDownloadDirectory(itemId), "people")
            val video = databaseRepository.getVideo(itemId, userId)
            if (video != null) {
                if (video.people.isEmpty()) return
                val updatedPeople = localizePeopleImages(apiClient, video.people, peopleImagesDir)
                databaseRepository.insertVideo(video.copy(people = updatedPeople), serverId)
                return
            }
            val musicVideo = databaseRepository.getMusicVideo(itemId, userId) ?: return
            if (musicVideo.people.isEmpty()) return
            val updatedPeople = localizePeopleImages(apiClient, musicVideo.people, peopleImagesDir)
            databaseRepository.insertMusicVideo(musicVideo.copy(people = updatedPeople), serverId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to download video person images")
        }
    }

    private suspend fun downloadShowPersonImages(
        apiClient: ApiClient,
        serverId: String,
        showId: UUID,
        userId: UUID,
        volumeId: String,
    ) {
        try {
            val show = databaseRepository.getShow(showId, userId) ?: return
            if (show.people.isEmpty()) return
            val peopleImagesDir =
                File(downloadRepository.getShowDirectory(serverId, showId, volumeId), "people")
            val updatedPeople = localizePeopleImages(apiClient, show.people, peopleImagesDir)
            databaseRepository.insertShow(show.copy(people = updatedPeople), serverId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to download show person images")
        }
    }

    private fun localizePeopleImages(
        apiClient: ApiClient,
        people: List<AfinityPerson>,
        peopleImagesDir: File,
    ): List<AfinityPerson> {
        if (!peopleImagesDir.exists() && !peopleImagesDir.mkdirs()) {
            Timber.w("Failed to create people images directory ${peopleImagesDir.absolutePath}")
            return people
        }
        return people.map { person ->
            person.image.uri?.let { uri ->
                val localPath =
                    downloadImage(apiClient, uri.toString(), peopleImagesDir, person.id.toString())
                if (localPath != null) {
                    person.copy(
                        image =
                            AfinityPersonImage(uri = localPath, blurHash = person.image.blurHash),
                    )
                } else person
            } ?: person
        }
    }

    private fun downloadImage(
        apiClient: ApiClient,
        imageUrl: String,
        outputDir: File,
        baseName: String,
    ): Uri? {
        var resultUri: Uri? = null
        try {
            val request =
                Request.Builder()
                    .url(ImageRef.withAddress(imageUrl, apiClient.baseUrl))
                    .header("X-Emby-Token", apiClient.accessToken ?: "")
                    .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val contentType = response.header("Content-Type") ?: "image/jpeg"
                    val extension =
                        when {
                            contentType.contains("png") -> "png"
                            contentType.contains("webp") -> "webp"
                            contentType.contains("gif") -> "gif"
                            else -> "jpg"
                        }
                    val outputFile = File(outputDir, "$baseName.$extension")

                    response.body.byteStream().use { input ->
                        FileOutputStream(outputFile).use { output -> input.copyTo(output) }
                    }

                    if (outputFile.exists() && outputFile.length() > 0) {
                        resultUri = Uri.fromFile(outputFile)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w("Failed to download image $baseName: ${e.message}")
        }
        return resultUri
    }

    private suspend fun downloadSegments(itemId: UUID, sourceId: String) {
        try {
            segmentsRepository.getSegments(itemId, sourceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to download segments")
        }
    }

    private suspend fun createLocalSource(
        itemId: UUID,
        sourceId: String,
        sourceName: String,
        file: File,
        originalStreams: List<AfinityMediaStream>,
        bitrate: Long?,
        container: String?,
    ) {
        try {
            val localSourceId = "${sourceId}_local"
            val localSource =
                AfinitySourceDto(
                    id = localSourceId,
                    itemId = itemId,
                    name = "$sourceName (Downloaded)",
                    type = AfinitySourceType.LOCAL,
                    path = file.absolutePath,
                    downloadId = null,
                )
            databaseRepository.insertSource(
                AfinitySource(
                    id = localSource.id,
                    name = localSource.name,
                    type = localSource.type,
                    path = localSource.path,
                    size = file.length(),
                    mediaStreams = emptyList(),
                    downloadId = null,
                    bitrate = bitrate,
                    container = container,
                ),
                itemId,
            )
            originalStreams.forEach { stream ->
                if (!stream.isExternal) {
                    try {
                        databaseRepository.insertMediaStream(
                            stream = stream.copy(path = file.absolutePath),
                            sourceId = localSourceId,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w("Failed to copy stream ${stream.type} to local source")
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to create LOCAL source entry")
        }
    }

    private fun ensureNotificationChannel() {
        val channelId = "download_channel"
        val channel =
            NotificationChannel(
                    channelId,
                    applicationContext.getString(R.string.notif_channel_downloads),
                    NotificationManager.IMPORTANCE_LOW,
                )
                .apply {
                    description =
                        applicationContext.getString(R.string.notif_channel_downloads_desc)
                }
        (applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    private fun createQueuedForegroundInfo(
        downloadId: UUID,
        title: String,
        subText: String?,
    ): ForegroundInfo {
        val channelId = "download_channel"
        val context: Context = applicationContext
        val notification =
            NotificationCompat.Builder(context, channelId)
                .setContentTitle(title)
                .setContentText(context.getString(R.string.download_status_queued))
                .apply { if (!subText.isNullOrBlank()) setSubText(subText) }
                .setSmallIcon(R.drawable.ic_download)
                .setOngoing(true)
                .setGroup(DownloadNotificationManager.GROUP_ACTIVE)
                .setContentIntent(downloadNotificationManager.downloadsContentIntent())
                .apply {
                    if (allowPause) {
                        addAction(
                            R.drawable.ic_player_pause_filled,
                            context.getString(R.string.notif_action_pause),
                            downloadNotificationManager.pauseActionIntent(downloadId),
                        )
                    }
                }
                .addAction(
                    R.drawable.ic_cancel,
                    context.getString(R.string.action_cancel),
                    downloadNotificationManager.cancelActionIntent(downloadId),
                )
                .setProgress(0, 0, true)
                .build()
        return ForegroundInfo(
            downloadId.hashCode(),
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }

    private fun createForegroundInfo(
        downloadId: UUID,
        title: String,
        subText: String?,
        largeIcon: Bitmap?,
        bigPicture: Bitmap?,
        downloadedBytes: Long,
        totalBytes: Long,
    ): ForegroundInfo {
        val context: Context = applicationContext
        val channelId = "download_channel"

        val converting = convertingText
        val timeLeft =
            downloadRateTracker.rateOf(downloadId)?.secondsFor(totalBytes - downloadedBytes)?.let {
                formatTimeLeftSeconds(context, it)
            }
        val progressText =
            when {
                totalBytes > 0 && converting != null -> {
                    val percent = (downloadedBytes * 100 / totalBytes).coerceAtMost(99)
                    val lead = timeLeft?.let { "~$it" } ?: converting
                    "$lead • $percent% • " +
                        context.getString(
                            R.string.notif_download_progress_fmt,
                            formatFileSize(context, downloadedBytes),
                            "~" + formatFileSize(context, totalBytes),
                        )
                }

                totalBytes > 0 ->
                    timeLeft?.let { "$it • " }.orEmpty() +
                        "${downloadedBytes * 100 / totalBytes}% • " +
                        context.getString(
                            R.string.notif_download_progress_fmt,
                            formatFileSize(context, downloadedBytes),
                            formatFileSize(context, totalBytes),
                        )

                else -> converting ?: context.getString(R.string.notif_download_starting)
            }

        val notification =
            NotificationCompat.Builder(context, channelId)
                .setContentTitle(title)
                .setContentText(progressText)
                .apply {
                    if (!subText.isNullOrBlank()) setSubText(subText)
                    if (largeIcon != null) setLargeIcon(largeIcon)
                    if (bigPicture != null) {
                        setStyle(
                            NotificationCompat.BigPictureStyle()
                                .bigPicture(bigPicture)
                                .bigLargeIcon(null as Bitmap?),
                        )
                    }
                }
                .setSmallIcon(R.drawable.ic_download)
                .setOngoing(true)
                .setGroup(DownloadNotificationManager.GROUP_ACTIVE)
                .setContentIntent(downloadNotificationManager.downloadsContentIntent())
                .apply {
                    if (allowPause) {
                        addAction(
                            R.drawable.ic_player_pause_filled,
                            context.getString(R.string.notif_action_pause),
                            downloadNotificationManager.pauseActionIntent(downloadId),
                        )
                    }
                }
                .addAction(
                    R.drawable.ic_cancel,
                    context.getString(R.string.action_cancel),
                    downloadNotificationManager.cancelActionIntent(downloadId),
                )
                .setProgress(
                    if (totalBytes > 0) 1000 else 0,
                    if (totalBytes > 0) (downloadedBytes * 1000 / totalBytes).toInt() else 0,
                    totalBytes <= 0,
                )
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .build()

        return ForegroundInfo(
            downloadId.hashCode(),
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }

    private fun convertingNotificationText(bitrate: Int?, isAudio: Boolean): String? {
        bitrate ?: return null
        val context: Context = applicationContext
        val height = if (isAudio) null else VideoQuality.fromBitrate(bitrate).maxHeight
        val shownBitrate = if (isAudio) MusicQuality.fromBitrate(bitrate).maxBitrate else bitrate
        val quality =
            when {
                height != null -> context.getString(R.string.player_quality_resolution_fmt, height)
                shownBitrate < 1_000_000 ->
                    context.getString(R.string.player_quality_kbps_fmt, shownBitrate / 1000)

                else -> {
                    val mbps = shownBitrate / 1_000_000.0
                    val text =
                        if (mbps % 1.0 == 0.0) mbps.toInt().toString()
                        else String.format(Locale.getDefault(), "%.1f", mbps)
                    context.getString(R.string.player_quality_mbps_fmt, text)
                }
            }
        return context.getString(R.string.download_converting_fmt, quality)
    }

    private fun notificationTitle(download: DownloadDto?, fallback: String): String =
        if (download?.itemType == "Episode" && !download.seriesName.isNullOrBlank()) {
            download.seriesName
        } else {
            download?.itemName ?: fallback
        }

    private fun notificationSubText(download: DownloadDto?): String? {
        download ?: return null
        return when (download.itemType) {
            "Episode" -> {
                val seasonEpisode =
                    listOfNotNull(
                            download.seasonNumber?.let { String.format(Locale.ROOT, "S%02d", it) },
                            download.episodeNumber?.let { String.format(Locale.ROOT, "E%02d", it) },
                        )
                        .joinToString("")
                listOf(seasonEpisode, download.itemName)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
            }
            "Audio" -> download.seriesName
            else -> download.releaseYear
        }?.takeIf { it.isNotBlank() }
    }

    private fun loadNotificationIcon(download: DownloadDto, apiClient: ApiClient): Bitmap? {
        val url =
            if (download.itemType == "Episode") {
                download.seriesImageUrl ?: download.imageUrl
            } else {
                download.imageUrl
            }
        return loadBitmap(url, apiClient, 256)
    }

    private fun backdropUrl(item: AfinityItem?): String? =
        when (item) {
            is AfinityMovie -> item.images.backdrop
            is AfinityEpisode -> item.images.showBackdrop ?: item.images.backdrop
            is AfinityVideo -> item.images.backdrop
            is AfinityMusicVideo -> item.images.backdrop
            else -> null
        }?.toString()

    private fun loadBitmap(
        url: String?,
        apiClient: ApiClient,
        targetMinDimension: Int,
    ): Bitmap? {
        url ?: return null
        return try {
            val request =
                Request.Builder()
                    .url(ImageRef.withAddress(url, apiClient.baseUrl))
                    .header("X-Emby-Token", apiClient.accessToken ?: "")
                    .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body.bytes()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                val options =
                    BitmapFactory.Options().apply {
                        inSampleSize =
                            maxOf(
                                1,
                                minOf(bounds.outWidth, bounds.outHeight) / targetMinDimension,
                            )
                    }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to load notification image")
            null
        }
    }
}
