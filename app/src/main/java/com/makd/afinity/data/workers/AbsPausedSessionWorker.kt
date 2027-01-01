package com.makd.afinity.data.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.makd.afinity.cast.CastManager
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsProgressSyncScheduler
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackManager
import dagger.Lazy
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

@HiltWorker
class AbsPausedSessionWorker
@AssistedInject
constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val audiobookshelfRepository: Lazy<AudiobookshelfRepository>,
    private val authRepository: Lazy<AuthRepository>,
    private val castManager: Lazy<CastManager>,
    private val playbackManager: AudiobookshelfPlaybackManager,
    private val preferencesRepository: PreferencesRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val sessionId = inputData.getString(AbsProgressSyncScheduler.KEY_SESSION_ID)
        val serverId = inputData.getString(AbsProgressSyncScheduler.KEY_SERVER_ID)
        val userId = inputData.getString(AbsProgressSyncScheduler.KEY_USER_ID)
        if (sessionId == null || serverId == null || userId == null) return Result.failure()

        val playback = playbackManager.playbackState.value
        if (playback.sessionId == sessionId) {
            if (playback.isPlaying) return Result.success()
            if (castManager.get().castState.value.isAbsCasting) return tryLater()
        }
        if (preferencesRepository.getOfflineMode()) return tryLater()

        val restored = authRepository.get().ensureAuthenticationRestored()
        if (restored is AuthRepository.RestoreResult.Failed) return Result.success()
        val repository = audiobookshelfRepository.get()
        withTimeoutOrNull(SIGN_IN_TIMEOUT) { repository.isAuthenticated.first { it } }
            ?: return tryLater()
        val active = repository.currentActiveContext
        if (active?.first != serverId || active.second.toString() != userId) {
            return Result.success()
        }

        return repository
            .closeSyncedPlaybackSession(sessionId)
            .fold(
                onSuccess = {
                    Timber.d("Closed paused session $sessionId")
                    Result.success()
                },
                onFailure = { tryLater() },
            )
    }

    private fun tryLater(): Result =
        if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()

    private companion object {
        const val MAX_RETRIES = 5
        val SIGN_IN_TIMEOUT = 30.seconds
    }
}
