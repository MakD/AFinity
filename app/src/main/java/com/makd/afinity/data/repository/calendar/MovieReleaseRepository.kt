package com.makd.afinity.data.repository.calendar

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.calendar.MovieReleases
import com.makd.afinity.data.models.calendar.parseDate
import com.makd.afinity.data.models.calendar.toMovieReleases
import com.makd.afinity.data.network.TmdbApiService
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.home.HomeCacheRepository
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import timber.log.Timber

@Serializable
internal data class StoredReleases(
    val digital: String? = null,
    val disc: String? = null,
    val checkedAt: Long = 0L,
) {
    val releases: MovieReleases
        get() = MovieReleases(digital = parseDate(digital), disc = parseDate(disc))

    fun isDue(now: Long, today: LocalDate): Boolean {
        val known = releases
        val isSettled =
            known.digital?.isBefore(today) == true && known.disc?.isBefore(today) == true
        return now - checkedAt !in 0 until if (isSettled) SETTLED_TTL_MS else OPEN_TTL_MS
    }

    companion object {
        private val SETTLED_TTL_MS = 90.days.inWholeMilliseconds
        private val OPEN_TTL_MS = 3.days.inWholeMilliseconds
        val KEEP_MS = 180.days.inWholeMilliseconds
    }
}

@Singleton
class MovieReleaseRepository
@Inject
constructor(
    private val tmdbApiService: TmdbApiService,
    private val jellyseerrRepository: JellyseerrRepository,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val sessionManager: SessionManager,
    homeCacheRepository: HomeCacheRepository,
) {
    private val cache =
        PublicLookupCache(homeCacheRepository, "movie_releases", StoredReleases.serializer())
    private val tmdbPermits = Semaphore(PARALLEL_TMDB_LOOKUPS)
    private val seerrPermits = Semaphore(PARALLEL_SEERR_LOOKUPS)

    fun releases(tmdbIds: List<Int>): Flow<Map<Int, MovieReleases>> = flow {
        val stored = cache.read()
        emit(stored.forTitles(tmdbIds))

        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val due = tmdbIds.filter { stored[it.toString()]?.isDue(now, today) != false }
        val apiKey = apiKey()
        val lookups =
            when {
                apiKey != null -> due
                jellyseerrRepository.isAuthenticated.value -> due.take(MAX_SEERR_LOOKUPS)
                else -> emptyList()
            }
        for (page in lookups.chunked(LOOKUPS_PER_UPDATE)) {
            val loaded = coroutineScope {
                page.map { id -> async { id to load(id, apiKey) } }.awaitAll()
            }
            val found = loaded.mapNotNull { (id, releases) ->
                releases?.let { id.toString() to it.toStored(now) }
            }
            if (found.isEmpty()) return@flow
            val updated =
                cache.putAll(found.toMap()) { now - it.checkedAt < StoredReleases.KEEP_MS }
            emit(updated.forTitles(tmdbIds))
        }
    }

    private suspend fun load(tmdbId: Int, apiKey: String?): MovieReleases? =
        if (apiKey != null) {
            tmdbPermits.withPermit { fromTmdb(tmdbId, apiKey) }
        } else {
            seerrPermits.withPermit {
                jellyseerrRepository
                    .getMovieDetails(tmdbId)
                    .getOrNull()
                    ?.releases
                    ?.toMovieReleases()
            }
        }

    private suspend fun fromTmdb(tmdbId: Int, apiKey: String): MovieReleases? =
        try {
            tmdbApiService.getMovieReleaseDates(tmdbId, apiKey).toMovieReleases()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w("Release dates of $tmdbId failed: ${e.javaClass.simpleName}")
            null
        }

    private suspend fun apiKey(): String? {
        val session = sessionManager.currentSession.value ?: return null
        return securePreferencesRepository
            .getTmdbApiKey(session.serverId, session.userId.toString())
            ?.takeIf { it.isNotBlank() }
    }

    private fun MovieReleases.toStored(now: Long) =
        StoredReleases(digital = digital?.toString(), disc = disc?.toString(), checkedAt = now)

    private fun Map<String, StoredReleases>.forTitles(ids: List<Int>): Map<Int, MovieReleases> =
        ids.mapNotNull { id -> this[id.toString()]?.let { id to it.releases } }.toMap()

    private companion object {
        const val PARALLEL_TMDB_LOOKUPS = 8
        const val PARALLEL_SEERR_LOOKUPS = 4
        const val LOOKUPS_PER_UPDATE = 24
        const val MAX_SEERR_LOOKUPS = 60
    }
}
