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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import retrofit2.HttpException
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
    private val seerrPermits = Semaphore(PARALLEL_SEERR_LOOKUPS)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun releases(tmdbIds: List<Int>): Flow<Map<Int, MovieReleases>> = flow {
        val stored = cache.read()
        emit(stored.forTitles(tmdbIds))

        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val due = tmdbIds.filter { stored[it.toString()]?.isDue(now, today) != false }
        val apiKey = apiKey()
        val lookups =
            when {
                apiKey != null || jellyseerrRepository.isAuthenticated.value -> due
                else -> emptyList()
            }
        val found = HashMap<String, StoredReleases>()
        suspend fun save(): Map<Int, MovieReleases> {
            val updated =
                cache.putAll(found.toMap()) { now - it.checkedAt < StoredReleases.KEEP_MS }
            found.clear()
            return updated.forTitles(tmdbIds)
        }
        var misses = 0
        lookups
            .asFlow()
            .flatMapMerge(PARALLEL_LOOKUPS) { id -> flow { emit(id to load(id, apiKey)) } }
            .takeWhile { (_, releases) ->
                misses = if (releases == null) misses + 1 else 0
                misses < MAX_MISSES_IN_A_ROW
            }
            .collect { (id, releases) ->
                if (releases == null) return@collect
                found[id.toString()] = releases.toStored(now)
                if (found.size >= LOOKUPS_PER_UPDATE) emit(save())
            }
        if (found.isNotEmpty()) emit(save())
    }

    private suspend fun load(tmdbId: Int, apiKey: String?): MovieReleases? =
        apiKey?.let { fromTmdb(tmdbId, it) } ?: fromSeerr(tmdbId)

    private suspend fun fromTmdb(tmdbId: Int, apiKey: String): MovieReleases? =
        try {
            tmdbApiService.getMovieReleaseDates(tmdbId, apiKey).toMovieReleases()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w("Release dates of $tmdbId failed: ${e.javaClass.simpleName}")
            if ((e as? HttpException)?.code() == HTTP_NOT_FOUND) MovieReleases() else null
        }

    private suspend fun fromSeerr(tmdbId: Int): MovieReleases? {
        if (!jellyseerrRepository.isAuthenticated.value) return null
        return seerrPermits.withPermit {
            jellyseerrRepository.getMovieDetails(tmdbId).getOrNull()?.releases?.toMovieReleases()
        }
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
        const val PARALLEL_LOOKUPS = 10
        const val PARALLEL_SEERR_LOOKUPS = 4
        const val LOOKUPS_PER_UPDATE = 10
        const val MAX_MISSES_IN_A_ROW = 20
        const val HTTP_NOT_FOUND = 404
    }
}
