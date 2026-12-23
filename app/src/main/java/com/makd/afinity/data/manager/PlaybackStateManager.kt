package com.makd.afinity.data.manager

import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.playback.PlaybackCompletion
import com.makd.afinity.data.repository.playback.PlaybackRepository
import com.makd.afinity.data.sync.UserDataSyncScheduler
import com.makd.afinity.di.ApplicationScope
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import timber.log.Timber

@Singleton
class PlaybackStateManager
@Inject
constructor(
    private val mediaRepository: MediaRepository,
    private val appDataRepository: AppDataRepository,
    private val playbackRepository: PlaybackRepository,
    private val syncScheduler: UserDataSyncScheduler,
    private val mediaChangeManager: MediaChangeManager,
    private val mediaRefreshBus: MediaRefreshBus,
    @ApplicationScope private val scope: CoroutineScope,
) {

    private val _playbackEvents = MutableSharedFlow<PlaybackEvent>(replay = 1)
    val playbackEvents = _playbackEvents.asSharedFlow()

    @Volatile private var currentItemId: UUID? = null
    @Volatile private var currentSessionId: String? = null
    @Volatile private var lastKnownPosition: Long = 0L
    @Volatile private var lastKnownMediaSourceId: String? = null
    @Volatile private var lastKnownLiveStreamId: String? = null

    fun trackCurrentItem(itemId: UUID) {
        currentItemId = itemId
    }

    fun trackPlaybackSession(
        sessionId: String,
        itemId: UUID,
        mediaSourceId: String,
        liveStreamId: String? = null,
    ) {
        currentSessionId = sessionId
        currentItemId = itemId
        lastKnownMediaSourceId = mediaSourceId
        lastKnownLiveStreamId = liveStreamId
    }

    fun updatePlaybackPosition(positionMs: Long) {
        lastKnownPosition = positionMs
    }

    fun notifyPlaybackStopped(
        itemId: UUID,
        positionMs: Long,
        runtimeTicks: Long = 0L,
        isEnded: Boolean = false,
    ) {
        val capturedSessionId = currentSessionId
        val capturedMediaSourceId = lastKnownMediaSourceId
        val capturedLiveStreamId = lastKnownLiveStreamId
        scope.launch {
            withContext(NonCancellable) {
                val positionTicks = positionMs * 10000
                val resolved =
                    PlaybackCompletion.playbackCompletionResolved(
                        positionTicks,
                        runtimeTicks,
                        isEnded,
                    )
                _playbackEvents.emit(
                    PlaybackEvent.Stopped(itemId, resolved.positionTicks, resolved.played),
                )

                try {
                    updatePlaybackPosition(positionMs)
                    val reported =
                        reportPlaybackStop(
                            itemId,
                            capturedSessionId,
                            capturedMediaSourceId,
                            capturedLiveStreamId,
                            positionTicks,
                            runtimeTicks,
                            isEnded,
                        )
                    if (!reported) _playbackEvents.emit(PlaybackEvent.SavedLocally(itemId))
                    val versionId =
                        if (capturedLiveStreamId == null) {
                            capturedMediaSourceId?.toUUIDOrNull()?.takeIf { it != itemId }
                        } else {
                            null
                        }
                    handlePlaybackStopped(itemId, versionId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Error in notifyPlaybackStopped")
                }
            }
        }
    }

    private suspend fun reportPlaybackStop(
        itemId: UUID,
        sessionId: String?,
        mediaSourceId: String?,
        liveStreamId: String?,
        positionTicks: Long,
        runtimeTicks: Long,
        isEnded: Boolean,
    ): Boolean {
        return try {
            if (sessionId != null && !mediaSourceId.isNullOrEmpty()) {
                val success =
                    playbackRepository.reportPlaybackStop(
                        itemId = itemId,
                        sessionId = sessionId,
                        positionTicks = positionTicks,
                        mediaSourceId = mediaSourceId,
                        liveStreamId = liveStreamId,
                        runtimeTicks = runtimeTicks,
                        isEnded = isEnded,
                    )

                if (success) {
                    Timber.d(
                        "Playback stop reported to Jellyfin: item=$itemId, positionTicks=$positionTicks",
                    )
                } else {
                    Timber.w(
                        "Failed to report playback stop, progress saved locally. Scheduling sync...",
                    )
                    syncScheduler.triggerSync()
                }
                success
            } else {
                Timber.w(
                    "Cannot report playback stop - missing data: item=$itemId, session=$sessionId, source=$mediaSourceId. Saving locally.",
                )
                playbackRepository.savePlaybackStopOffline(
                    itemId = itemId,
                    positionTicks = positionTicks,
                    runtimeTicks = runtimeTicks,
                    isEnded = isEnded,
                )
                syncScheduler.triggerSync()
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to report playback stop to Jellyfin")
            syncScheduler.triggerSync()
            false
        }
    }

    private suspend fun handlePlaybackStopped(itemId: UUID, versionId: UUID?) {
        try {
            val version = versionId?.let { refreshAndPublish(it) }
            val item = if (version == null || version.played) refreshAndPublish(itemId) else null
            if (version != null || item != null) {
                mediaRefreshBus.emit(RefreshTrigger.USER_DATA_CHANGED)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to handle playback stopped")
        }
    }

    private suspend fun refreshAndPublish(id: UUID): AfinityItem? {
        val refreshedItem =
            mediaRepository.refreshItemUserData(id, FieldSets.REFRESH_USER_DATA) ?: return null
        val episode = refreshedItem as? AfinityEpisode
        appDataRepository.updateItemInCaches(refreshedItem)
        mediaChangeManager.publishKnownChange(
            updatedItem = refreshedItem,
            knownSeriesId = episode?.seriesId,
            knownSeasonId = episode?.seasonId,
            source = MediaChangeSource.PLAYBACK,
        )
        return refreshedItem
    }

    fun clearSession() {
        currentItemId = null
        currentSessionId = null
        lastKnownPosition = 0L
        lastKnownMediaSourceId = null
        lastKnownLiveStreamId = null
    }
}

sealed class PlaybackEvent {
    data class Stopped(val itemId: UUID, val positionTicks: Long, val played: Boolean) :
        PlaybackEvent()

    data class SavedLocally(val itemId: UUID) : PlaybackEvent()
}
