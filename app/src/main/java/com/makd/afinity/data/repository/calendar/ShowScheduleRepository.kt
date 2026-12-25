package com.makd.afinity.data.repository.calendar

import com.makd.afinity.data.models.calendar.externalId
import com.makd.afinity.data.models.calendar.zoneOrNull
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.tvmaze.TvMazeEpisode
import com.makd.afinity.data.models.tvmaze.TvMazeShow
import com.makd.afinity.data.network.TvMazeApiService
import com.makd.afinity.data.repository.home.HomeCacheRepository
import java.io.IOException
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import retrofit2.HttpException
import timber.log.Timber

@Serializable
internal data class StoredZone(val zone: String? = null, val checkedAt: Long = 0L) {
    fun isDue(now: Long): Boolean =
        now - checkedAt !in 0 until if (zone != null) KNOWN_TTL_MS else UNKNOWN_TTL_MS

    companion object {
        val KNOWN_TTL_MS = 365.days.inWholeMilliseconds
        private val UNKNOWN_TTL_MS = 30.days.inWholeMilliseconds
    }
}

@Singleton
class ShowScheduleRepository
@Inject
constructor(
    private val tvMazeApiService: TvMazeApiService,
    homeCacheRepository: HomeCacheRepository,
) {
    private val cache =
        PublicLookupCache(homeCacheRepository, "show_time_zones", StoredZone.serializer())
    private val permits = Semaphore(PARALLEL_LOOKUPS)

    suspend fun savedZones(shows: List<AfinityShow>): Map<UUID, ZoneId> =
        cache.read().forShows(shows)

    suspend fun zones(shows: List<AfinityShow>): Map<UUID, ZoneId> {
        val stored = cache.read()
        val now = System.currentTimeMillis()
        val due = shows.filter { show ->
            show.lookupKey()?.let { stored[it]?.isDue(now) != false } == true
        }
        if (due.isEmpty()) return stored.forShows(shows)
        val found = coroutineScope {
            due.map { show ->
                    async {
                        val key = show.lookupKey() ?: return@async null
                        findShow(show.externalId("tvdb"), show.externalId("imdb"))
                            .map { key to StoredZone(it?.zoneId, now) }
                            .getOrNull()
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
        if (found.isEmpty()) return stored.forShows(shows)
        val updated = cache.putAll(found.toMap()) { now - it.checkedAt < StoredZone.KNOWN_TTL_MS }
        return updated.forShows(shows)
    }

    suspend fun episodes(tvdbId: String?, imdbId: String?): List<TvMazeEpisode>? {
        val show = findShow(tvdbId, imdbId).getOrNull() ?: return null
        return ask { tvMazeApiService.getEpisodes(show.id) }.getOrNull()
    }

    private suspend fun findShow(tvdbId: String?, imdbId: String?): Result<TvMazeShow?> {
        if (tvdbId == null && imdbId == null) return Result.success(null)
        val byTvdb =
            if (tvdbId == null) Result.success(null)
            else ask { tvMazeApiService.findShow(tvdbId = tvdbId) }
        if (byTvdb.isFailure || byTvdb.getOrNull() != null || imdbId == null) return byTvdb
        return ask { tvMazeApiService.findShow(imdbId = imdbId) }
    }

    private suspend fun <T> ask(request: suspend () -> T): Result<T?> {
        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                return Result.success(permits.withPermit { request() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                when ((e as? HttpException)?.code()) {
                    HTTP_NOT_FOUND -> return Result.success(null)
                    HTTP_TOO_MANY_REQUESTS -> if (attempt < MAX_ATTEMPTS - 1) delay(RATE_WINDOW)
                    else -> return failed(e)
                }
            }
        }
        return failed(IOException("TVmaze is busy"))
    }

    private fun <T> failed(e: Exception): Result<T?> {
        Timber.w("TVmaze lookup failed: ${e.javaClass.simpleName}")
        return Result.failure(e)
    }

    private fun Map<String, StoredZone>.forShows(shows: List<AfinityShow>): Map<UUID, ZoneId> =
        shows
            .mapNotNull { show ->
                zoneOrNull(show.lookupKey()?.let { this[it]?.zone })?.let { show.id to it }
            }
            .toMap()

    private fun AfinityShow.lookupKey(): String? =
        externalId("tvdb")?.let { "tvdb_$it" } ?: externalId("imdb")?.let { "imdb_$it" }

    private companion object {
        const val PARALLEL_LOOKUPS = 4
        const val MAX_ATTEMPTS = 3
        const val HTTP_NOT_FOUND = 404
        const val HTTP_TOO_MANY_REQUESTS = 429
        val RATE_WINDOW = 10.seconds
    }
}
