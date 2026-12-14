package com.makd.afinity.data.repository

import com.makd.afinity.data.manager.BackgroundRequest
import com.makd.afinity.data.manager.ConnectionFailureSignal
import com.makd.afinity.data.manager.SessionManager
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import timber.log.Timber

class NoActiveSessionException : Exception("No active Jellyfin session")

@Singleton
class JellyfinApiInvoker
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val connectionFailureSignal: ConnectionFailureSignal,
) {

    suspend fun <T> apiResult(block: suspend (apiClient: ApiClient, userId: UUID) -> T): Result<T> =
        withContext(Dispatchers.IO) {
            val isBackground = coroutineContext[BackgroundRequest] != null
            val apiClient =
                (if (isBackground) sessionManager.getBackgroundApiClient()
                else sessionManager.getCurrentApiClient())
                    ?: return@withContext Result.failure(NoActiveSessionException())
            val userId =
                sessionManager.currentSession.value?.userId
                    ?: return@withContext Result.failure(NoActiveSessionException())
            try {
                Result.success(block(apiClient, userId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                connectionFailureSignal.report(e)
                Result.failure(e)
            }
        }

    suspend fun <T> apiCall(
        default: T,
        errorMessage: String,
        block: suspend (apiClient: ApiClient, userId: UUID) -> T,
    ): T =
        apiResult(block).getOrElse { e ->
            if (e !is NoActiveSessionException) Timber.e(e, errorMessage)
            default
        }
}
