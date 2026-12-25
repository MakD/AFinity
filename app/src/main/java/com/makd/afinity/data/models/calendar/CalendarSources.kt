package com.makd.afinity.data.models.calendar

import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.Releases
import com.makd.afinity.data.models.jellyseerr.RequestStatus
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityShow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

private const val TMDB_RELEASE_DIGITAL = 4
private const val TMDB_RELEASE_PHYSICAL = 5

enum class HomeRelease {
    DIGITAL,
    DISC,
}

data class MovieReleases(val digital: LocalDate? = null, val disc: LocalDate? = null) {
    val byDate: Map<LocalDate, Set<HomeRelease>>
        get() =
            listOfNotNull(
                    digital?.let { it to HomeRelease.DIGITAL },
                    disc?.let { it to HomeRelease.DISC },
                )
                .groupBy({ it.first }, { it.second })
                .mapValues { it.value.toSet() }
}

data class CalendarShow(
    val show: AfinityShow,
    val airTime: String? = null,
    val network: String? = null,
    val language: String? = null,
    val lookedUpZone: ZoneId? = null,
    val airDays: Set<DayOfWeek> = emptySet(),
) {
    private val knownZone: ZoneId? = knownZone(network, language)

    val zone: ZoneId
        get() = knownZone ?: lookedUpZone ?: languageZone(language)

    val needsZoneLookup: Boolean
        get() = airTime != null && knownZone == null
}

data class CalendarEpisodes(
    val episodes: List<AfinityEpisode> = emptyList(),
    val shows: List<CalendarShow> = emptyList(),
) {
    operator fun plus(other: CalendarEpisodes): CalendarEpisodes =
        CalendarEpisodes(
            episodes = (episodes + other.episodes).withoutDuplicates(),
            shows = (shows + other.shows).distinctBy { it.show.id },
        )

    fun withZones(zones: Map<UUID, ZoneId>): CalendarEpisodes {
        val isChanged = shows.any { show ->
            zones[show.show.id].let { it != null && it != show.lookedUpZone }
        }
        if (!isChanged) return this
        return copy(
            shows = shows.map { it.copy(lookedUpZone = zones[it.show.id] ?: it.lookedUpZone) },
        )
    }
}

fun List<AfinityEpisode>.withoutDuplicates(): List<AfinityEpisode> = sortedBy {
    it.missing
}
    .distinctBy { Triple(it.seriesName.lowercase(), it.parentIndexNumber, it.indexNumber) }

data class CalendarMovie(val releases: MovieReleases, val movie: AfinityMovie)

data class RequestedEpisode(
    val moment: CalendarMoment,
    val season: Int,
    val number: Int,
    val name: String,
    val show: RequestedTitle,
    val airDate: LocalDate = moment.date,
)

data class RequestedMovie(val releases: MovieReleases, val movie: RequestedTitle)

data class RequestedTitle(
    val tmdbId: Int,
    val tvdbId: String?,
    val title: String,
    val imageUrl: String?,
    val status: MediaStatus,
)

data class RequestedIds(
    val movieTmdbIds: Set<String> = emptySet(),
    val showTmdbIds: Set<String> = emptySet(),
    val showTvdbIds: Set<String> = emptySet(),
) {
    fun hasMovie(movie: AfinityMovie): Boolean = movie.externalId("tmdb") in movieTmdbIds

    fun hasShow(show: AfinityShow): Boolean =
        show.externalId("tmdb") in showTmdbIds || show.externalId("tvdb") in showTvdbIds
}

fun List<JellyseerrRequest>.notDeclined(): List<JellyseerrRequest> = filter {
    it.getRequestStatus() != RequestStatus.DECLINED
}

fun List<JellyseerrRequest>.toRequestedIds(): RequestedIds {
    val (movies, shows) =
        filter { it.getMediaType() != null }.partition { it.getMediaType() == MediaType.MOVIE }
    return RequestedIds(
        movieTmdbIds = movies.mapNotNullTo(HashSet()) { it.media.tmdbId?.toString() },
        showTmdbIds = shows.mapNotNullTo(HashSet()) { it.media.tmdbId?.toString() },
        showTvdbIds = shows.mapNotNullTo(HashSet()) { it.media.tvdbId?.toString() },
    )
}

fun List<JellyseerrRequest>.awaited(type: MediaType): List<JellyseerrRequest> = filter {
    val status = MediaStatus.fromValue(it.media.status ?: 0)
    it.getMediaType() == type &&
        it.media.tmdbId != null &&
        (status == MediaStatus.PENDING ||
            status == MediaStatus.PROCESSING ||
            type == MediaType.TV && status == MediaStatus.PARTIALLY_AVAILABLE)
}
    .distinctBy { it.media.tmdbId }

fun List<JellyseerrRequest>.requestedSeasons(tmdbId: Int): Set<Int> = filter {
    it.getMediaType() == MediaType.TV && it.media.tmdbId == tmdbId
}
    .flatMapTo(HashSet()) { request -> request.seasons.orEmpty().map { it.seasonNumber } }

fun Releases?.toMovieReleases(): MovieReleases {
    val dates = this?.results.orEmpty().flatMap { it.release_dates.orEmpty() }
    fun earliest(type: Int): LocalDate? =
        dates.filter { it.type == type }.mapNotNull { parseDate(it.release_date) }.minOrNull()
    return MovieReleases(
        digital = earliest(TMDB_RELEASE_DIGITAL),
        disc = earliest(TMDB_RELEASE_PHYSICAL),
    )
}

fun AfinityItem.externalId(provider: String): String? =
    providerIds
        ?.entries
        ?.firstOrNull { it.key.equals(provider, ignoreCase = true) }
        ?.value
        ?.takeIf { it.isNotBlank() }
