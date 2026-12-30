package com.makd.afinity.data.repository.audiobookshelf

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.makd.afinity.data.workers.AbsPausedSessionWorker
import com.makd.afinity.data.workers.AbsProgressSyncWorker
import com.makd.afinity.util.requireServerNetwork
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

@Singleton
class AbsProgressSyncScheduler
@Inject
constructor(@param:ApplicationContext private val context: Context) {
    fun scheduleSync(serverId: String, userId: UUID) {
        try {
            val constraints = Constraints.Builder().requireServerNetwork().build()

            val inputData = workDataOf(KEY_SERVER_ID to serverId, KEY_USER_ID to userId.toString())

            val request =
                OneTimeWorkRequestBuilder<AbsProgressSyncWorker>()
                    .setConstraints(constraints)
                    .setInputData(inputData)
                    .addTag(SYNC_WORK_TAG)
                    .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork(SYNC_WORK_NAME, ExistingWorkPolicy.REPLACE, request)

            Timber.d(
                "ABS progress sync scheduled for serverId=$serverId (runs when network available)",
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed to schedule ABS progress sync")
        }
    }

    fun schedulePausedSessionClose(sessionId: String, serverId: String, userId: UUID) {
        try {
            val request =
                OneTimeWorkRequestBuilder<AbsPausedSessionWorker>()
                    .setConstraints(Constraints.Builder().requireServerNetwork().build())
                    .setInitialDelay(PAUSED_SESSION_MINUTES, TimeUnit.MINUTES)
                    .setBackoffCriteria(
                        BackoffPolicy.LINEAR,
                        PAUSED_SESSION_MINUTES,
                        TimeUnit.MINUTES,
                    )
                    .setInputData(
                        workDataOf(
                            KEY_SESSION_ID to sessionId,
                            KEY_SERVER_ID to serverId,
                            KEY_USER_ID to userId.toString(),
                        ),
                    )
                    .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork(PAUSED_SESSION_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        } catch (e: Exception) {
            Timber.e(e, "Failed to schedule closing the paused ABS session")
        }
    }

    fun cancelPausedSessionClose() {
        try {
            WorkManager.getInstance(context).cancelUniqueWork(PAUSED_SESSION_WORK_NAME)
        } catch (e: Exception) {
            Timber.e(e, "Failed to cancel closing the paused ABS session")
        }
    }

    companion object {
        const val SYNC_WORK_NAME = "abs_progress_sync"
        const val SYNC_WORK_TAG = "abs_sync"
        const val KEY_SERVER_ID = "serverId"
        const val KEY_USER_ID = "userId"
        const val KEY_SESSION_ID = "sessionId"
        private const val PAUSED_SESSION_WORK_NAME = "abs_paused_session"
        private const val PAUSED_SESSION_MINUTES = 10L
    }
}
