package com.makd.afinity.data.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.music.encodeLyricsJson
import com.makd.afinity.data.models.music.toAfinityLyricLines
import com.makd.afinity.data.repository.DatabaseRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.operations.LyricApi
import timber.log.Timber

@HiltWorker
class LyricsDownloadWorker
@AssistedInject
constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val sessionManager: SessionManager,
    private val databaseRepository: DatabaseRepository,
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_ITEM_ID = "item_id"
        const val KEY_ITEM_TYPE = "item_type"
    }

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            val itemIdString =
                inputData.getString(KEY_ITEM_ID)
                    ?: return@withContext Result.failure(workDataOf("error" to "Missing item ID"))

            val itemType = inputData.getString(KEY_ITEM_TYPE) ?: ""
            if (itemType != "Audio") {
                return@withContext Result.success(workDataOf())
            }

            val itemId =
                try {
                    UUID.fromString(itemIdString)
                } catch (e: IllegalArgumentException) {
                    return@withContext Result.failure(workDataOf("error" to "Invalid item ID"))
                }

            try {
                val download =
                    inputData
                        .getString(KEY_DOWNLOAD_ID)
                        ?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                        ?.let { databaseRepository.getDownload(it) }
                        ?: return@withContext Result.success(workDataOf())

                val apiClient =
                    sessionManager.getOrRestoreApiClient(download.serverId, download.userId)
                        ?: return@withContext Result.failure(workDataOf("error" to "No API client"))

                val response = LyricApi(apiClient).getLyrics(itemId = itemId)
                val lines = response.content.lyrics

                if (lines.isEmpty()) {
                    Timber.d("No lyrics found for track $itemId")
                    return@withContext Result.success(workDataOf())
                }

                val lyricsJson = encodeLyricsJson(lines.toAfinityLyricLines())

                databaseRepository.insertMusicLyrics(
                    trackId = itemId,
                    serverId = download.serverId,
                    userId = download.userId.toString(),
                    lyricsJson = lyricsJson,
                )

                Timber.i("Cached ${lines.size} lyric lines for track $itemId")
                Result.success(workDataOf())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to cache lyrics for track $itemId, not fatal")
                Result.success(workDataOf())
            }
        }
}
