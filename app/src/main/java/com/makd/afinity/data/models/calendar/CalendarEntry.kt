package com.makd.afinity.data.models.calendar

import com.makd.afinity.data.models.extensions.landscapeBlurHash
import com.makd.afinity.data.models.extensions.landscapeImageUrl
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.extensions.showBackdropBlurHash
import com.makd.afinity.data.models.extensions.showBackdropImageUrl
import com.makd.afinity.data.models.extensions.showPrimaryBlurHash
import com.makd.afinity.data.models.extensions.showPrimaryImageUrl
import com.makd.afinity.data.models.extensions.showThumbBlurHash
import com.makd.afinity.data.models.extensions.showThumbImageUrl
import com.makd.afinity.data.models.extensions.thumbBlurHash
import com.makd.afinity.data.models.extensions.thumbImageUrl
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityMovie
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

enum class CalendarKind {
    EPISODE,
    MOVIE,
}

sealed interface CalendarTarget {
    data class Episode(val episode: AfinityEpisode) : CalendarTarget

    data class Series(val seriesId: UUID) : CalendarTarget

    data class Movie(val movie: AfinityMovie) : CalendarTarget

    data class Request(val mediaType: MediaType, val tmdbId: Int, val title: String) :
        CalendarTarget
}

data class EpisodeSpan(
    val season: Int,
    val first: Int,
    val last: Int,
    val count: Int,
    val name: String?,
)

data class CalendarEntry(
    val key: String,
    val date: LocalDate,
    val time: LocalTime?,
    val kind: CalendarKind,
    val title: String,
    val imageUrl: String?,
    val blurHash: String?,
    val status: MediaStatus?,
    val target: CalendarTarget,
    val isFavorite: Boolean,
    val isRequested: Boolean,
    val episodes: EpisodeSpan? = null,
    val releases: Set<HomeRelease> = emptySet(),
)

data class CalendarDay(val date: LocalDate, val entries: List<CalendarEntry>)

data class CalendarFilters(
    val episodes: Boolean = false,
    val movies: Boolean = false,
    val favorites: Boolean = false,
    val requested: Boolean = false,
) {
    val activeCount: Int
        get() = listOf(episodes, movies, favorites, requested).count { it }

    fun allows(entry: CalendarEntry): Boolean {
        val isAnyKind = episodes == movies
        val hasKind = isAnyKind || (entry.kind == CalendarKind.EPISODE) == episodes
        return hasKind && (!favorites || entry.isFavorite) && (!requested || entry.isRequested)
    }
}

data class CalendarContent(
    val library: CalendarEpisodes = CalendarEpisodes(),
    val movies: List<CalendarMovie> = emptyList(),
    val requestedEpisodes: List<RequestedEpisode> = emptyList(),
    val requestedMovies: List<RequestedMovie> = emptyList(),
    val requested: RequestedIds = RequestedIds(),
) {
    fun daysIn(
        window: CalendarWindow,
        filters: CalendarFilters,
        deviceZone: ZoneId = ZoneId.systemDefault(),
    ): List<CalendarDay> {
        val schedule = LibrarySchedule(library, requestedEpisodes, deviceZone)
        return (episodeEntries(schedule, deviceZone) +
                requestedEpisodeEntries(schedule) +
                movieEntries() +
                requestedMovieEntries())
            .filter { it.date in window && filters.allows(it) }
            .distinctBy { it.key }
            .groupBy { it.date }
            .map { (date, entries) -> CalendarDay(date, entries.sortedWith(EntryOrder)) }
            .sortedBy { it.date }
    }

    private fun episodeEntries(
        schedule: LibrarySchedule,
        deviceZone: ZoneId,
    ): List<CalendarEntry> =
        library.episodes
            .mapNotNull { episode ->
                val premiereDate = episode.premiereDate ?: return@mapNotNull null
                val moment =
                    schedule.moment(
                        show = schedule.show(episode.seriesId),
                        season = episode.parentIndexNumber,
                        date = nominalAirDate(premiereDate, deviceZone),
                    )
                moment to episode
            }
            .groupBy { (moment, episode) ->
                Triple(episode.seriesId, moment.date, episode.parentIndexNumber)
            }
            .map { (group, timed) ->
                val (seriesId, date, season) = group
                val episodes = timed.map { it.second }.sortedBy { it.indexNumber }
                val first = episodes.first()
                val show = schedule.show(seriesId)?.show
                val images = first.images
                CalendarEntry(
                    key = "episode_${seriesId}_${date}_$season",
                    date = date,
                    time = timed.mapNotNull { it.first.time }.minOrNull(),
                    kind = CalendarKind.EPISODE,
                    title = first.seriesName,
                    imageUrl =
                        images.thumbImageUrl
                            ?: images.showThumbImageUrl
                            ?: images.showBackdropImageUrl
                            ?: images.showPrimaryImageUrl
                            ?: images.primaryImageUrl,
                    blurHash =
                        images.thumbBlurHash
                            ?: images.showThumbBlurHash
                            ?: images.showBackdropBlurHash
                            ?: images.showPrimaryBlurHash
                            ?: images.primaryBlurHash,
                    status = availability(episodes),
                    target =
                        if (episodes.size == 1) CalendarTarget.Episode(first)
                        else CalendarTarget.Series(seriesId),
                    isFavorite = show?.favorite == true || episodes.any { it.favorite },
                    isRequested = show != null && requested.hasShow(show),
                    episodes =
                        EpisodeSpan(
                            season = season,
                            first = first.indexNumber,
                            last = episodes.last().let { it.indexNumberEnd ?: it.indexNumber },
                            count = episodes.size,
                            name = first.name.takeIf { episodes.size == 1 && it.isNotBlank() },
                        ),
                )
            }

    private fun availability(episodes: List<AfinityEpisode>): MediaStatus? =
        when {
            episodes.none { it.missing } -> MediaStatus.AVAILABLE
            episodes.all { it.missing } -> null
            else -> MediaStatus.PARTIALLY_AVAILABLE
        }

    private fun requestedEpisodeEntries(schedule: LibrarySchedule): List<CalendarEntry> =
        requestedEpisodes
            .mapNotNull { episode ->
                val show = schedule.show(episode.show) ?: return@mapNotNull episode
                when {
                    schedule.hasEpisode(show, episode.season, episode.number) -> null
                    episode.moment.time != null -> episode
                    else ->
                        episode.copy(
                            moment = schedule.moment(show, episode.season, episode.airDate),
                        )
                }
            }
            .groupBy { Triple(it.show, it.moment.date, it.season) }
            .map { (group, scheduled) ->
                val (show, date, season) = group
                val episodes = scheduled.sortedBy { it.number }
                CalendarEntry(
                    key = "requested_episode_${show.tmdbId}_${date}_$season",
                    date = date,
                    time = episodes.mapNotNull { it.moment.time }.minOrNull(),
                    kind = CalendarKind.EPISODE,
                    title = show.title,
                    imageUrl = show.imageUrl,
                    blurHash = null,
                    status = show.status,
                    target = CalendarTarget.Request(MediaType.TV, show.tmdbId, show.title),
                    isFavorite = false,
                    isRequested = true,
                    episodes =
                        EpisodeSpan(
                            season = season,
                            first = episodes.first().number,
                            last = episodes.last().number,
                            count = episodes.size,
                            name =
                                episodes.first().name.takeIf {
                                    episodes.size == 1 &&
                                        it.isNotBlank() &&
                                        !PlaceholderName.matches(it)
                                },
                        ),
                )
            }

    private fun movieEntries(): List<CalendarEntry> = movies.flatMap { (releases, movie) ->
        releases.byDate.map { (date, kinds) ->
            CalendarEntry(
                key = "movie_${movie.id}_$date",
                date = date,
                time = null,
                kind = CalendarKind.MOVIE,
                title = movie.name,
                imageUrl = movie.images.landscapeImageUrl,
                blurHash = movie.images.landscapeBlurHash,
                status = MediaStatus.AVAILABLE,
                target = CalendarTarget.Movie(movie),
                isFavorite = movie.favorite,
                isRequested = requested.hasMovie(movie),
                releases = kinds,
            )
        }
    }

    private fun requestedMovieEntries(): List<CalendarEntry> {
        val libraryTmdbIds = movies.mapNotNullTo(HashSet()) { it.movie.externalId("tmdb") }
        return requestedMovies
            .filter { it.movie.tmdbId.toString() !in libraryTmdbIds }
            .flatMap { (releases, movie) ->
                releases.byDate.map { (date, kinds) ->
                    CalendarEntry(
                        key = "requested_movie_${movie.tmdbId}_$date",
                        date = date,
                        time = null,
                        kind = CalendarKind.MOVIE,
                        title = movie.title,
                        imageUrl = movie.imageUrl,
                        blurHash = null,
                        status = movie.status,
                        target = CalendarTarget.Request(MediaType.MOVIE, movie.tmdbId, movie.title),
                        isFavorite = false,
                        isRequested = true,
                        releases = kinds,
                    )
                }
            }
    }

    private companion object {
        val PlaceholderName = Regex("""Episode \d+""")

        val EntryOrder: Comparator<CalendarEntry> =
            compareBy({ it.kind }, { it.time ?: LocalTime.MAX }, { it.title })
    }
}
