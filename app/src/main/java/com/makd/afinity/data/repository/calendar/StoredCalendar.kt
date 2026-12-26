package com.makd.afinity.data.repository.calendar

import androidx.core.net.toUri
import com.makd.afinity.data.database.AfinityTypeConverters
import com.makd.afinity.data.models.calendar.CalendarContent
import com.makd.afinity.data.models.calendar.CalendarEpisodes
import com.makd.afinity.data.models.calendar.CalendarMoment
import com.makd.afinity.data.models.calendar.CalendarMovie
import com.makd.afinity.data.models.calendar.CalendarShow
import com.makd.afinity.data.models.calendar.MonthRange
import com.makd.afinity.data.models.calendar.MovieReleases
import com.makd.afinity.data.models.calendar.RequestedEpisode
import com.makd.afinity.data.models.calendar.RequestedIds
import com.makd.afinity.data.models.calendar.RequestedMovie
import com.makd.afinity.data.models.calendar.RequestedTitle
import com.makd.afinity.data.models.calendar.parseDate
import com.makd.afinity.data.models.calendar.zoneOrNull
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityImages
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID
import kotlinx.serialization.Serializable

private const val MARGIN_DAYS = 2L
private val converters = AfinityTypeConverters()

@Serializable
internal data class StoredCalendar(
    val firstMonth: String,
    val lastMonth: String,
    val episodes: List<StoredEpisode>,
    val shows: List<StoredShow>,
    val movies: List<StoredMovie>,
    val requestedShows: List<StoredRequestedShow>,
    val requestedMovies: List<StoredRequestedMovie>,
    val requestedMovieTmdbIds: Set<String>,
    val requestedShowTmdbIds: Set<String>,
    val requestedShowTvdbIds: Set<String>,
)

@Serializable
internal data class StoredEpisode(
    val id: String,
    val name: String,
    val originalTitle: String? = null,
    val overview: String,
    val number: Int,
    val lastNumber: Int? = null,
    val season: Int,
    val played: Boolean,
    val favorite: Boolean,
    val liked: Boolean,
    val canPlay: Boolean,
    val canDownload: Boolean,
    val runtimeTicks: Long,
    val playbackPositionTicks: Long,
    val premiereDate: String? = null,
    val seriesName: String,
    val seriesId: String,
    val seriesLogo: String? = null,
    val seriesLogoBlurHash: String? = null,
    val seasonId: String,
    val communityRating: Float? = null,
    val missing: Boolean,
    val images: String? = null,
    val providerIds: Map<String, String>? = null,
)

@Serializable
internal data class StoredShow(
    val show: String,
    val providerIds: Map<String, String>? = null,
    val airTime: String? = null,
    val network: String? = null,
    val language: String? = null,
    val lookedUpZone: String? = null,
    val airDays: List<String>,
)

@Serializable
internal data class StoredMovie(
    val movie: String,
    val providerIds: Map<String, String>? = null,
    val digital: String? = null,
    val disc: String? = null,
)

@Serializable
internal data class StoredTitle(
    val tmdbId: Int,
    val tvdbId: String? = null,
    val title: String,
    val imageUrl: String? = null,
    val status: Int,
)

@Serializable
internal data class StoredRequestedShow(
    val title: StoredTitle,
    val episodes: List<StoredRequestedEpisode>,
)

@Serializable
internal data class StoredRequestedEpisode(
    val date: String,
    val time: String? = null,
    val airDate: String,
    val season: Int,
    val number: Int,
    val name: String,
)

@Serializable
internal data class StoredRequestedMovie(
    val title: StoredTitle,
    val digital: String? = null,
    val disc: String? = null,
)

internal fun CalendarSnapshot.within(range: MonthRange): CalendarSnapshot? {
    val first = maxOf(months.first, range.first)
    val last = minOf(months.last, range.last)
    if (first > last) return null
    val kept = MonthRange(first, last)
    val window = kept.window
    val dates = window.start.minusDays(MARGIN_DAYS)..window.end.plusDays(MARGIN_DAYS)
    val episodes =
        content.library.episodes.filter { episode ->
            episode.premiereDate?.toLocalDate()?.let { it in dates } == true
        }
    val showIds = episodes.mapTo(HashSet()) { it.seriesId }
    return copy(
        months = kept,
        content =
            content.copy(
                library =
                    CalendarEpisodes(
                        episodes = episodes,
                        shows = content.library.shows.filter { it.show.id in showIds },
                    ),
                movies =
                    content.movies.filter { movie ->
                        movie.releases.byDate.keys.any { it in window }
                    },
            ),
    )
}

internal fun CalendarSnapshot.toStored(): StoredCalendar =
    StoredCalendar(
        firstMonth = months.first.toString(),
        lastMonth = months.last.toString(),
        episodes = content.library.episodes.map { it.toStored() },
        shows = content.library.shows.mapNotNull { it.toStored() },
        movies = content.movies.mapNotNull { it.toStored() },
        requestedShows =
            content.requestedEpisodes
                .groupBy { it.show }
                .map { (show, episodes) ->
                    StoredRequestedShow(show.toStored(), episodes.map { it.toStored() })
                },
        requestedMovies =
            content.requestedMovies.map { (releases, title) ->
                StoredRequestedMovie(
                    title = title.toStored(),
                    digital = releases.digital?.toString(),
                    disc = releases.disc?.toString(),
                )
            },
        requestedMovieTmdbIds = content.requested.movieTmdbIds,
        requestedShowTmdbIds = content.requested.showTmdbIds,
        requestedShowTvdbIds = content.requested.showTvdbIds,
    )

internal fun StoredCalendar.toSnapshot(owner: CalendarOwner): CalendarSnapshot =
    CalendarSnapshot(
        owner = owner,
        months = MonthRange(YearMonth.parse(firstMonth), YearMonth.parse(lastMonth)),
        content =
            CalendarContent(
                library =
                    CalendarEpisodes(
                        episodes = episodes.map { it.toEpisode() },
                        shows = shows.mapNotNull { it.toShow() },
                    ),
                movies = movies.mapNotNull { it.toMovie() },
                requestedEpisodes =
                    requestedShows.flatMap { stored ->
                        val show = stored.title.toTitle()
                        stored.episodes.map { it.toEpisode(show) }
                    },
                requestedMovies =
                    requestedMovies.map {
                        RequestedMovie(releasesOf(it.digital, it.disc), it.title.toTitle())
                    },
                requested =
                    RequestedIds(
                        movieTmdbIds = requestedMovieTmdbIds,
                        showTmdbIds = requestedShowTmdbIds,
                        showTvdbIds = requestedShowTvdbIds,
                    ),
            ),
    )

private fun releasesOf(digital: String?, disc: String?): MovieReleases =
    MovieReleases(digital = parseDate(digital), disc = parseDate(disc))

private fun AfinityEpisode.toStored(): StoredEpisode =
    StoredEpisode(
        id = id.toString(),
        name = name,
        originalTitle = originalTitle,
        overview = overview,
        number = indexNumber,
        lastNumber = indexNumberEnd,
        season = parentIndexNumber,
        played = played,
        favorite = favorite,
        liked = liked,
        canPlay = canPlay,
        canDownload = canDownload,
        runtimeTicks = runtimeTicks,
        playbackPositionTicks = playbackPositionTicks,
        premiereDate = premiereDate?.toString(),
        seriesName = seriesName,
        seriesId = seriesId.toString(),
        seriesLogo = seriesLogo?.toString(),
        seriesLogoBlurHash = seriesLogoBlurHash,
        seasonId = seasonId.toString(),
        communityRating = communityRating,
        missing = missing,
        images = converters.fromAfinityImages(images),
        providerIds = providerIds,
    )

private fun StoredEpisode.toEpisode(): AfinityEpisode =
    AfinityEpisode(
        id = UUID.fromString(id),
        name = name,
        originalTitle = originalTitle,
        overview = overview,
        indexNumber = number,
        indexNumberEnd = lastNumber,
        parentIndexNumber = season,
        sources = emptyList(),
        played = played,
        favorite = favorite,
        liked = liked,
        canPlay = canPlay,
        canDownload = canDownload,
        runtimeTicks = runtimeTicks,
        playbackPositionTicks = playbackPositionTicks,
        premiereDate = premiereDate?.let { LocalDateTime.parse(it) },
        seriesName = seriesName,
        seriesId = UUID.fromString(seriesId),
        seriesLogo = seriesLogo?.toUri(),
        seriesLogoBlurHash = seriesLogoBlurHash,
        seasonId = UUID.fromString(seasonId),
        communityRating = communityRating,
        people = emptyList(),
        missing = missing,
        images = converters.toAfinityImages(images) ?: AfinityImages(),
        chapters = emptyList(),
        trickplayInfo = null,
        providerIds = providerIds,
        externalUrls = null,
    )

private fun CalendarShow.toStored(): StoredShow? {
    val stored = converters.fromAfinityShow(show) ?: return null
    return StoredShow(
        show = stored,
        providerIds = show.providerIds,
        airTime = airTime,
        network = network,
        language = language,
        lookedUpZone = lookedUpZone?.id,
        airDays = airDays.map { it.name },
    )
}

private fun StoredShow.toShow(): CalendarShow? {
    val restored = converters.toAfinityShow(show) ?: return null
    return CalendarShow(
        show = restored.copy(providerIds = providerIds),
        airTime = airTime,
        network = network,
        language = language,
        lookedUpZone = zoneOrNull(lookedUpZone),
        airDays = airDays.mapTo(HashSet()) { DayOfWeek.valueOf(it) },
    )
}

private fun CalendarMovie.toStored(): StoredMovie? {
    val stored = converters.fromAfinityMovie(movie) ?: return null
    return StoredMovie(
        movie = stored,
        providerIds = movie.providerIds,
        digital = releases.digital?.toString(),
        disc = releases.disc?.toString(),
    )
}

private fun StoredMovie.toMovie(): CalendarMovie? {
    val restored = converters.toAfinityMovie(movie) ?: return null
    return CalendarMovie(
        releases = releasesOf(digital, disc),
        movie = restored.copy(providerIds = providerIds),
    )
}

private fun RequestedTitle.toStored(): StoredTitle =
    StoredTitle(
        tmdbId = tmdbId,
        tvdbId = tvdbId,
        title = title,
        imageUrl = imageUrl,
        status = status.value,
    )

private fun StoredTitle.toTitle(): RequestedTitle =
    RequestedTitle(
        tmdbId = tmdbId,
        tvdbId = tvdbId,
        title = title,
        imageUrl = imageUrl,
        status = MediaStatus.fromValue(status),
    )

private fun RequestedEpisode.toStored(): StoredRequestedEpisode =
    StoredRequestedEpisode(
        date = moment.date.toString(),
        time = moment.time?.toString(),
        airDate = airDate.toString(),
        season = season,
        number = number,
        name = name,
    )

private fun StoredRequestedEpisode.toEpisode(show: RequestedTitle): RequestedEpisode =
    RequestedEpisode(
        moment = CalendarMoment(LocalDate.parse(date), time?.let { LocalTime.parse(it) }),
        season = season,
        number = number,
        name = name,
        show = show,
        airDate = LocalDate.parse(airDate),
    )
