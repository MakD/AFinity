package com.makd.afinity.data.repository.calendar

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.calendar.CalendarContent
import com.makd.afinity.data.models.calendar.CalendarEpisodes
import com.makd.afinity.data.models.calendar.CalendarMovie
import com.makd.afinity.data.models.calendar.CalendarShow
import com.makd.afinity.data.models.calendar.CalendarWindow
import com.makd.afinity.data.models.calendar.MonthRange
import com.makd.afinity.data.models.calendar.RequestedEpisode
import com.makd.afinity.data.models.calendar.RequestedMovie
import com.makd.afinity.data.models.calendar.RequestedTitle
import com.makd.afinity.data.models.calendar.airMoment
import com.makd.afinity.data.models.calendar.awaited
import com.makd.afinity.data.models.calendar.externalId
import com.makd.afinity.data.models.calendar.notDeclined
import com.makd.afinity.data.models.calendar.parseDate
import com.makd.afinity.data.models.calendar.requestedSeasons
import com.makd.afinity.data.models.calendar.toMovieReleases
import com.makd.afinity.data.models.calendar.withoutDuplicates
import com.makd.afinity.data.models.extensions.toAfinityShow
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.data.repository.home.HomeCacheRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.di.ApplicationScope
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.ItemFields
import timber.log.Timber

data class CalendarOwner(val serverId: String, val userId: UUID)

data class CalendarSnapshot(
    val owner: CalendarOwner,
    val months: MonthRange,
    val content: CalendarContent,
)

@OptIn(FlowPreview::class)
@Singleton
class CalendarRepository
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val mediaRepository: MediaRepository,
    private val jellyseerrRepository: JellyseerrRepository,
    private val showScheduleRepository: ShowScheduleRepository,
    private val movieReleaseRepository: MovieReleaseRepository,
    private val homeCacheRepository: HomeCacheRepository,
    private val calendarStore: CalendarStore,
    @param:ApplicationScope private val scope: CoroutineScope,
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

    private val requestedShows = ConcurrentHashMap<Int, RequestedShow>()
    private val seerrPermits = Semaphore(PARALLEL_SEERR_LOOKUPS)
    private val zoneLookups = Mutex()
    private val unsaved =
        MutableSharedFlow<CalendarSnapshot>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    @Volatile private var snapshot: CalendarSnapshot? = null
    @Volatile private var movieDatesJob: Job? = null

    init {
        scope.launch { unsaved.debounce(SAVE_DEBOUNCE).collect { calendarStore.write(it) } }
    }

    fun currentOwner(): CalendarOwner? =
        sessionManager.currentSession.value?.let { CalendarOwner(it.serverId, it.userId) }

    fun savedCalendar(owner: CalendarOwner?): CalendarSnapshot? = snapshot?.takeIf {
        it.owner == owner
    }

    fun saveCalendar(calendar: CalendarSnapshot) {
        if (calendar.owner != currentOwner()) return
        snapshot = calendar
        unsaved.tryEmit(calendar)
    }

    suspend fun restoreCalendar(owner: CalendarOwner): CalendarSnapshot? {
        savedCalendar(owner)?.let {
            return it
        }
        val stored = calendarStore.read(owner) ?: return null
        savedCalendar(owner)?.let {
            return it
        }
        snapshot = stored
        return stored
    }

    suspend fun clearSavedCalendars() {
        snapshot = null
        calendarStore.deleteAll()
    }

    suspend fun libraryEpisodes(months: MonthRange): CalendarEpisodes =
        withContext(Dispatchers.Default) {
            val episodes = loadEpisodes(months.window)
            val shows = loadShows(episodes)
            val saved = showScheduleRepository.savedZones(shows.toLookUp())
            CalendarEpisodes(episodes, shows).withZones(saved)
        }

    suspend fun lookUpZones(shows: List<CalendarShow>): Map<UUID, ZoneId> {
        val unknown = shows.toLookUp()
        if (unknown.isEmpty()) return emptyMap()
        return withContext(Dispatchers.Default) {
            zoneLookups.withLock { showScheduleRepository.zones(unknown) }
        }
    }

    private fun List<CalendarShow>.toLookUp(): List<AfinityShow> = filter {
        it.needsZoneLookup
    }
        .map { it.show }

    fun libraryMovies(): Flow<List<CalendarMovie>> = flow {
        movieDatesJob?.cancelAndJoin()
        emitAll(datedMovies())
    }

    suspend fun lookUpMovieDates(owner: CalendarOwner) {
        val key = "calendar_movie_dates_${owner.serverId}_${owner.userId}"
        try {
            val checkedAt = homeCacheRepository.cachedAt(key) ?: 0L
            if (System.currentTimeMillis() - checkedAt in 0 until MOVIE_DATES_INTERVAL_MS) return
            coroutineScope {
                movieDatesJob = launch {
                    datedMovies().collect {}
                    homeCacheRepository.putRaw(key, "")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is NoActiveSessionException) {
                Timber.w(e, "Failed to look up movie dates for the calendar")
            }
        }
    }

    private fun datedMovies(): Flow<List<CalendarMovie>> = flow {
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

    suspend fun requests(): List<JellyseerrRequest>? {
        if (!jellyseerrRepository.isAuthenticated.value) return emptyList()
        return jellyseerrRepository
            .getRequests()
            .onFailure { Timber.w(it, "Failed to load requests for the calendar") }
            .getOrNull()
            ?.notDeclined()
    }

    suspend fun requestedEpisodes(requests: List<JellyseerrRequest>): List<RequestedEpisode> {
        val deviceZone = ZoneId.systemDefault()
        return inParallel(requests.awaited(MediaType.TV)) { request, tmdbId ->
                val show = requestedShow(request, tmdbId) ?: return@inParallel emptyList()
                val title =
                    show.details.toRequestedTitle(request, tmdbId) ?: return@inParallel emptyList()
                val seasons =
                    if (request.media.status == MediaStatus.PARTIALLY_AVAILABLE.value) {
                        requests.requestedSeasons(tmdbId)
                    } else {
                        emptySet()
                    }
                show.episodes.mapNotNull { episode ->
                    if (seasons.isNotEmpty() && episode.season !in seasons) return@mapNotNull null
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
                                airDate = parseDate(episode.airDate) ?: it.date,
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
            .withoutDuplicates()

    private suspend fun loadShows(episodes: List<AfinityEpisode>): List<CalendarShow> {
        val baseUrl = mediaRepository.getBaseUrl()
        return episodes
            .map { it.seriesId }
            .distinct()
            .chunked(SHOWS_PER_QUERY)
            .flatMap { ids ->
                mediaRepository
                    .getItemsByIdsResult(
                        ids = ids,
                        fields = listOf(ItemFields.PROVIDER_IDS, ItemFields.STUDIOS),
                        enableUserData = true,
                    )
                    .getOrThrow()
            }
            .map { item ->
                CalendarShow(
                    show = item.toAfinityShow(baseUrl),
                    airTime = item.airTime?.ifBlank { null },
                    network = item.studios?.firstOrNull()?.name,
                    language = item.originalLanguage?.ifBlank { null },
                    airDays =
                        item.airDays.orEmpty().mapTo(HashSet()) { DayOfWeek.valueOf(it.name) },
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
            status =
                MediaStatus.fromValue(request.media.status ?: 0).let {
                    if (it == MediaStatus.PARTIALLY_AVAILABLE) MediaStatus.PROCESSING else it
                },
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
        val SHOW_TTL_MS = 6.hours.inWholeMilliseconds
        val MOVIE_DATES_INTERVAL_MS = 12.hours.inWholeMilliseconds
        val SAVE_DEBOUNCE = 2.seconds
    }
}
