package com.makd.afinity.data.repository.music

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.home.HomeCacheRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import timber.log.Timber

private const val MAX_AGE_MS = 24L * 60L * 60L * 1000L

@Singleton
class CoverWallCache
@Inject
constructor(
    private val homeCacheRepository: HomeCacheRepository,
    private val sessionManager: SessionManager,
) {
    private fun cacheKey(libraryId: UUID): String? {
        val session = sessionManager.currentSession.value ?: return null
        if (session.serverId.isBlank()) return null
        return "music_cover_wall_${session.serverId}_${session.userId}_$libraryId"
    }

    suspend fun getOrLoad(libraryId: UUID, load: suspend () -> List<String>): List<String> {
        val key = cacheKey(libraryId) ?: return load()
        read(key)?.let {
            return it
        }
        val coverUrls = load()
        if (coverUrls.isNotEmpty()) write(key, coverUrls)
        return coverUrls
    }

    private suspend fun read(key: String): List<String>? =
        try {
            homeCacheRepository
                .getRaw(key, MAX_AGE_MS)
                ?.let { Json.decodeFromString<List<String>>(it) }
                ?.ifEmpty { null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to read the saved cover wall")
            null
        }

    private suspend fun write(key: String, coverUrls: List<String>) {
        try {
            homeCacheRepository.putRaw(key, Json.encodeToString(coverUrls))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to save the cover wall")
        }
    }
}
