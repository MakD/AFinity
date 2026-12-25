package com.makd.afinity.data.repository.calendar

import com.makd.afinity.data.models.calendar.CalendarEpisode
import com.makd.afinity.data.models.calendar.CalendarEpisodes
import com.makd.afinity.data.models.calendar.CalendarMovie
import com.makd.afinity.data.models.calendar.CalendarWindow
import com.makd.afinity.data.models.calendar.RequestedEpisode
import com.makd.afinity.data.models.calendar.RequestedMovie
import com.makd.afinity.data.models.calendar.RequestedTitle
import com.makd.afinity.data.models.calendar.airMoment
import com.makd.afinity.data.models.calendar.awaited
import com.makd.afinity.data.models.calendar.externalId
import com.makd.afinity.data.models.calendar.notDeclined
import com.makd.afinity.data.models.calendar.toMovieReleases
import com.makd.afinity.data.models.extensions.toAfinityShow
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.media.MediaRepository
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import org.jellyfin.sdk.model.api.ItemFields
import timber.log.Timber

@Singleton
class CalendarRepository
@Inject
constructor(
    private val mediaRepository: MediaRepository,
    private val jellyseerrRepository: JellyseerrRepository,
    private val showScheduleRepository: ShowScheduleRepository,
    private val movieReleaseRepository: MovieReleaseRepository,
) {
    private class RequestedShow(
        val details: MediaDetails,
        val episodes: List<AiringEpisode>,
        val loadedAt: Long,
    ) {
        val isFresh: Boolean
            get() = System.currentTimeMillis() - loadedAt in 0 until SHOW_TTL_MS
    }

    private data class AiringEpisode(
        val season: Int,
        val number: Int,
        val name: String,
        val airDate: String?,
        val airTime: String?,
        val airStamp: String?,
    )

    private class ScheduledShow(val show: AfinityShow, val airTime: String?)

    private val requestedShows = ConcurrentHashMap<Int, RequestedShow>()
    private val seerrPermits = Semaphore(PARALLEL_SEERR_LOOKUPS)

    fun libraryEpisodes(window: CalendarWindow): Flow<CalendarEpisodes> = flow {
        val episodes = loadEpisodes(window)
        val scheduled = loadShows(episodes)
        val shows = scheduled.map { it.show }
        val timedShows = scheduled.filter { it.airTime != null }.map { it.show }
        coroutineScope {
            val lookup = async { showScheduleRepository.zones(timedShows) }
            val inTime = withTimeoutOrNull(ZONE_WAIT) { lookup.await() }
            if (inTime == null) {
                val saved = showScheduleRepository.savedZones(timedShows)
                emit(CalendarEpisodes(episodes.scheduled(scheduled, saved), shows))
            }
            val zones = inTime ?: lookup.await()
            emit(CalendarEpisodes(episodes.scheduled(scheduled, zones), shows))
        }
    }
        .flowOn(Dispatchers.Default)

    fun libraryMovies(): Flow<List<CalendarMovie>> = flow {
        val since = LocalDate.now().minusMonths(MOVIE_MONTHS).atStartOfDay()
        val movies =
            mediaRepository.getMoviesPremieredSinceResult(since).getOrThrow().mapNotNull { movie ->
                movie.externalId("tmdb")?.toIntOrNull()?.let { it to movie }
            }
        movieReleaseRepository
            .releases(movies.map { it.first }.distinct())
            .map { releases ->
                movies.mapNotNull { (tmdbId, movie) ->
                    releases[tmdbId]
                        ?.takeIf { it.byDate.isNotEmpty() }
                        ?.let { CalendarMovie(it, movie) }
                }
            }
            .collect { emit(it) }
    }
        .flowOn(Dispatchers.Default)

    suspend fun requests(): List<JellyseerrRequest> {
        if (!jellyseerrRepository.isAuthenticated.value) return emptyList()
        return jellyseerrRepository
            .getRequests()
            .onFailure { Timber.w(it, "Failed to load requests for the calendar") }
            .getOrDefault(emptyList())
            .notDeclined()
    }

    suspend fun requestedEpisodes(requests: List<JellyseerrRequest>): List<RequestedEpisode> {
        val deviceZone = ZoneId.systemDefault()
        return inParallel(requests.awaited(MediaType.TV)) { request, tmdbId ->
                val show = requestedShow(request, tmdbId) ?: return@inParallel emptyList()
                val title =
                    show.details.toRequestedTitle(request, tmdbId) ?: return@inParallel emptyList()
                show.episodes.mapNotNull { episode ->
                    airMoment(
                            airDate = episode.airDate,
                            airTime = episode.airTime,
                            airStamp = episode.airStamp,
                            deviceZone = deviceZone,
                        )
                        ?.let {
                            RequestedEpisode(
                                moment = it,
                                season = episode.season,
                                number = episode.number,
                                name = episode.name,
                                show = title,
                            )
                        }
                }
            }
            .flatten()
    }

    suspend fun requestedMovies(requests: List<JellyseerrRequest>): List<RequestedMovie> =
        inParallel(requests.awaited(MediaType.MOVIE)) { request, tmdbId ->
                val details = seerrPermits.withPermit {
                    jellyseerrRepository.getMovieDetails(tmdbId).getOrNull()
                }
                val releases = details?.releases.toMovieReleases()
                if (releases.byDate.isEmpty()) return@inParallel null
                details?.toRequestedTitle(request, tmdbId)?.let { RequestedMovie(releases, it) }
            }
            .filterNotNull()

    private suspend fun loadEpisodes(window: CalendarWindow): List<AfinityEpisode> =
        mediaRepository
            .getEpisodesPremieringResult(
                from = window.start.minusDays(DATE_MARGIN_DAYS).atStartOfDay(),
                to = window.end.plusDays(DATE_MARGIN_DAYS).atStartOfDay(),
            )
            .getOrThrow()
            .sortedBy { it.missing }
            .distinctBy {
                Triple(it.seriesName.lowercase(), it.parentIndexNumber, it.indexNumber)
            }

    private suspend fun loadShows(episodes: List<AfinityEpisode>): List<ScheduledShow> {
        val baseUrl = mediaRepository.getBaseUrl()
        return episodes
            .map { it.seriesId }
            .distinct()
            .chunked(SHOWS_PER_QUERY)
            .flatMap { ids ->
                mediaRepository
                    .getItemsByIdsResult(
                        ids = ids,
                        fields = listOf(ItemFields.PROVIDER_IDS),
                        enableUserData = true,
                    )
                    .getOrThrow()
            }
            .map { ScheduledShow(it.toAfinityShow(baseUrl), it.airTime?.ifBlank { null }) }
    }

    private fun List<AfinityEpisode>.scheduled(
        shows: List<ScheduledShow>,
        zones: Map<UUID, ZoneId>,
    ): List<CalendarEpisode> {
        val deviceZone = ZoneId.systemDefault()
        val airTimes = shows.associate { it.show.id to it.airTime }
        return mapNotNull { episode ->
            val premiereDate = episode.premiereDate ?: return@mapNotNull null
            CalendarEpisode(
                moment =
                    airMoment(
                        premiereDate = premiereDate,
                        airTime = airTimes[episode.seriesId],
                        showZone = zones[episode.seriesId],
                        deviceZone = deviceZone,
                    ),
                episode = episode,
            )
        }
    }

    private suspend fun requestedShow(request: JellyseerrRequest, tmdbId: Int): RequestedShow? {
        requestedShows[tmdbId]
            ?.takeIf { it.isFresh }
            ?.let {
                return it
            }
        val details =
            seerrPermits.withPermit { jellyseerrRepository.getTvDetails(tmdbId).getOrNull() }
                ?: return null
        val listed =
            showScheduleRepository.episodes(
                tvdbId = (request.media.tvdbId ?: details.externalIds?.tvdbId)?.toString(),
                imdbId = details.externalIds?.imdbId?.ifBlank { null },
            )
        val episodes =
            listed?.mapNotNull { episode ->
                val number = episode.number ?: return@mapNotNull null
                AiringEpisode(
                    season = episode.season,
                    number = number,
                    name = episode.name.orEmpty(),
                    airDate = episode.airdate,
                    airTime = episode.airtime,
                    airStamp = episode.airstamp,
                )
            } ?: listOfNotNull(details.nextEpisode())
        val show = RequestedShow(details, episodes, System.currentTimeMillis())
        if (listed != null) requestedShows[tmdbId] = show
        return show
    }

    private fun MediaDetails.nextEpisode(): AiringEpisode? {
        val next = nextEpisodeToAir ?: return null
        return AiringEpisode(
            season = next.seasonNumber ?: return null,
            number = next.episodeNumber ?: return null,
            name = "",
            airDate = next.airDate,
            airTime = null,
            airStamp = null,
        )
    }

    private fun MediaDetails.toRequestedTitle(
        request: JellyseerrRequest,
        tmdbId: Int,
    ): RequestedTitle? {
        val shownTitle = title ?: name ?: return null
        return RequestedTitle(
            tmdbId = tmdbId,
            tvdbId = (request.media.tvdbId ?: externalIds?.tvdbId)?.toString(),
            title = shownTitle,
            imageUrl = getBackdropUrl(BACKDROP_BASE_URL) ?: getPosterUrl(),
            status = MediaStatus.fromValue(request.media.status ?: 0),
        )
    }

    private suspend fun <T> inParallel(
        requests: List<JellyseerrRequest>,
        load: suspend (JellyseerrRequest, Int) -> T,
    ): List<T> = coroutineScope {
        requests
            .take(MAX_REQUESTED_TITLES)
            .mapNotNull { request -> request.media.tmdbId?.let { request to it } }
            .map { (request, tmdbId) -> async(Dispatchers.Default) { load(request, tmdbId) } }
            .awaitAll()
    }

    private companion object {
        const val BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/w780"
        const val MOVIE_MONTHS = 12L
        const val DATE_MARGIN_DAYS = 2L
        const val SHOWS_PER_QUERY = 50
        const val PARALLEL_SEERR_LOOKUPS = 4
        const val MAX_REQUESTED_TITLES = 100
        val ZONE_WAIT = 3.seconds
        val SHOW_TTL_MS = 6.hours.inWholeMilliseconds
    }
}
