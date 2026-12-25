package com.makd.afinity.data.models.calendar

import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

private const val FIRST_BROADCAST_HOUR = 6

internal class LibrarySchedule(
    library: CalendarEpisodes,
    requested: List<RequestedEpisode>,
    private val deviceZone: ZoneId,
) {
    private val shows = library.shows.associateBy { it.show.id }
    private val showsByTvdbId = library.shows.associateBy { it.show.externalId("tvdb") }
    private val showsByTmdbId = library.shows.associateBy { it.show.externalId("tmdb") }

    private val libraryEpisodes =
        library.episodes.flatMapTo(HashSet()) { episode ->
            (episode.indexNumber..(episode.indexNumberEnd ?: episode.indexNumber)).map {
                Triple(episode.seriesId, episode.parentIndexNumber, it)
            }
        }

    private val seasonsOnUsualDays = buildSet {
        library.episodes.forEach { episode ->
            val premiereDate = episode.premiereDate ?: return@forEach
            if (show(episode.seriesId).airsOn(nominalAirDate(premiereDate, deviceZone))) {
                add(episode.seriesId to episode.parentIndexNumber)
            }
        }
        requested.forEach { episode ->
            val show = show(episode.show) ?: return@forEach
            if (show.airsOn(episode.airDate)) add(show.show.id to episode.season)
        }
    }

    fun show(seriesId: UUID): CalendarShow? = shows[seriesId]

    fun show(title: RequestedTitle): CalendarShow? =
        title.tvdbId?.let { showsByTvdbId[it] } ?: showsByTmdbId[title.tmdbId.toString()]

    fun hasEpisode(show: CalendarShow, season: Int, number: Int): Boolean =
        Triple(show.show.id, season, number) in libraryEpisodes

    fun moment(show: CalendarShow?, season: Int, date: LocalDate): CalendarMoment =
        if (show == null || isSpecialDate(show, season, date)) CalendarMoment(date)
        else airMoment(date, show.airTime, show.zone, deviceZone)

    private fun isSpecialDate(show: CalendarShow, season: Int, date: LocalDate): Boolean {
        val time = parseAirTime(show.airTime) ?: return false
        return time.hour >= FIRST_BROADCAST_HOUR &&
            !show.airsOn(date) &&
            (show.show.id to season) in seasonsOnUsualDays
    }

    private fun CalendarShow?.airsOn(date: LocalDate): Boolean =
        this != null && date.dayOfWeek in airDays
}
