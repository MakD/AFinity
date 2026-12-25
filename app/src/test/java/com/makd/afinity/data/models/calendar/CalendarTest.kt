package com.makd.afinity.data.models.calendar

import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.MediaInfo
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.ReleaseDate
import com.makd.afinity.data.models.jellyseerr.ReleaseResult
import com.makd.afinity.data.models.jellyseerr.Releases
import com.makd.afinity.data.models.jellyseerr.RequestUser
import com.makd.afinity.data.models.jellyseerr.SeasonRequest
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityShow
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private val newYork = ZoneId.of("America/New_York")
    private val auckland = ZoneId.of("Pacific/Auckland")

    private fun premiere(instant: String, zone: ZoneId): LocalDateTime =
        LocalDateTime.ofInstant(Instant.parse(instant), zone)

    private fun date(value: String) = LocalDate.parse(value)

    @Test
    fun `air date is the same for every server and device zone`() {
        val midnights =
            listOf("2026-12-27T18:30:00Z", "2026-12-28T00:00:00Z", "2026-12-28T05:00:00Z")
        for (midnight in midnights) {
            for (zone in listOf(india, newYork, auckland)) {
                assertEquals(date("2026-12-28"), nominalAirDate(premiere(midnight, zone), zone))
            }
        }
    }

    @Test
    fun `air time moves to the device zone`() {
        assertEquals(
            CalendarMoment(date("2026-12-29"), LocalTime.of(6, 30)),
            airMoment(premiere("2026-12-27T18:30:00Z", india), "20:00", newYork, india),
        )
        assertEquals(
            CalendarMoment(date("2026-12-28"), LocalTime.of(20, 0)),
            airMoment(premiere("2026-12-28T05:00:00Z", newYork), "8:00 PM", newYork, newYork),
        )
    }

    @Test
    fun `air time is left out when it cannot be placed`() {
        val premiereDate = premiere("2026-12-27T18:30:00Z", india)
        val dateOnly = CalendarMoment(date("2026-12-28"))
        assertEquals(dateOnly, airMoment(premiereDate, "20:00", null, india))
        assertEquals(dateOnly, airMoment(premiereDate, "", newYork, india))
        assertEquals(dateOnly, airMoment(premiereDate, "late", newYork, india))
    }

    @Test
    fun `streaming placeholder times are ignored`() {
        val stamp = "2026-12-28T12:00:00+00:00"
        assertEquals(
            CalendarMoment(date("2026-12-28")),
            airMoment("2026-12-28", "", stamp, india),
        )
        assertEquals(
            CalendarMoment(date("2026-12-28"), LocalTime.of(17, 30)),
            airMoment("2026-12-28", "07:00", stamp, india),
        )
        assertNull(airMoment("", "07:00", stamp, india))
    }

    @Test
    fun `month covers whole weeks`() {
        val window = monthWindow(YearMonth.of(2026, 12), DayOfWeek.MONDAY)
        assertEquals(CalendarWindow(date("2026-11-30"), date("2027-01-03")), window)
        assertEquals(5, window.weeks.size)
        assertEquals(
            CalendarWindow(date("2026-11-29"), date("2027-01-02")),
            monthWindow(YearMonth.of(2026, 12), DayOfWeek.SUNDAY),
        )
    }

    @Test
    fun `current month always includes next week`() {
        val december = YearMonth.of(2026, 12)
        val monday = DayOfWeek.MONDAY
        assertEquals(
            date("2027-01-10"),
            calendarWindow(december, date("2026-12-30"), monday).end,
        )
        assertEquals(
            date("2027-01-03"),
            calendarWindow(december, date("2026-12-10"), monday).end,
        )
        assertEquals(
            date("2027-01-03"),
            calendarWindow(december, date("2026-11-10"), monday).end,
        )
    }

    @Test
    fun `two weeks start with the selected day and stay in the month`() {
        val monday = DayOfWeek.MONDAY
        val window = monthWindow(YearMonth.of(2026, 12), monday)
        assertEquals(date("2026-12-07"), compactStart(date("2026-12-10"), window, monday))
        assertEquals(date("2026-12-21"), compactStart(date("2026-12-31"), window, monday))
        assertEquals(date("2026-11-30"), compactStart(date("2026-10-01"), window, monday))
    }

    @Test
    fun `network name decides the zone`() {
        assertEquals("Asia/Kolkata", knownZone("JioHotstar", null)?.id)
        assertEquals("Asia/Kolkata", knownZone("SonyLIV", "en")?.id)
        assertEquals("Asia/Kolkata", knownZone("hoichoi", null)?.id)
        assertEquals("Europe/London", knownZone("BBC One", null)?.id)
        assertEquals("Europe/London", knownZone("Sky Atlantic (UK)", null)?.id)
        assertEquals("Europe/London", knownZone("Some Channel (UK)", null)?.id)
        assertEquals("America/Toronto", knownZone("CBC", "en")?.id)
        assertEquals("America/New_York", knownZone("HBO", null)?.id)
        assertNull(knownZone("Unknown Channel", "hi"))
        assertNull(knownZone(null, "hi"))
    }

    @Test
    fun `language decides the zone on worldwide streamers`() {
        assertEquals("Asia/Kolkata", knownZone("Netflix", "hi")?.id)
        assertEquals("Asia/Kolkata", knownZone("Prime Video", "ta-IN")?.id)
        assertEquals("America/New_York", knownZone("Netflix", "en")?.id)
        assertNull(knownZone("Netflix", null))
        assertEquals("Asia/Kolkata", languageZone("Hindi").id)
        assertEquals("America/New_York", languageZone(null).id)
    }

    @Test
    fun `looked up zones only fill in what the network cannot tell`() {
        fun show(network: String) =
            CalendarShow(show = plainShow(), airTime = "20:00", network = network)

        assertEquals(newYork, show("Netflix").zone)
        assertTrue(show("Netflix").needsZoneLookup)
        assertEquals(india, show("Netflix").copy(lookedUpZone = india).zone)
        assertEquals(newYork, show("HBO").copy(lookedUpZone = india).zone)
        assertTrue(!show("HBO").needsZoneLookup)
        assertTrue(!show("Netflix").copy(airTime = null).needsZoneLookup)
    }

    @Test
    fun `months grow until they cover what is wanted`() {
        val december = YearMonth.of(2026, 12)
        val wanted = MonthRange.around(december)
        assertEquals(MonthRange(YearMonth.of(2026, 11), YearMonth.of(2027, 1)), wanted)
        assertEquals(CalendarWindow(date("2026-11-01"), date("2027-01-31")), wanted.window)

        var loaded = MonthRange(december, december)
        val steps = ArrayList<MonthRange>()
        while (true) {
            val step = wanted.missingFrom(loaded) ?: break
            steps += step
            loaded = loaded.including(step)
        }
        assertEquals(
            listOf(YearMonth.of(2027, 1), YearMonth.of(2026, 11)),
            steps.map { it.first },
        )
        assertEquals(wanted, loaded)
        assertNull(MonthRange(december, december).missingFrom(wanted))
    }

    private fun plainShow() =
        AfinityShow(
            id = UUID(0, 1),
            name = "Show",
            originalTitle = null,
            overview = "",
            sources = emptyList(),
            seasons = emptyList(),
            played = false,
            favorite = false,
            liked = false,
            canPlay = false,
            canDownload = false,
            unplayedItemCount = null,
            genres = emptyList(),
            people = emptyList(),
            runtimeTicks = 0,
            communityRating = null,
            officialRating = null,
            status = "",
            productionYear = null,
            premiereDate = null,
            dateCreated = null,
            dateLastContentAdded = null,
            endDate = null,
            trailer = null,
            tagline = null,
            seasonCount = null,
            episodeCount = null,
            images = AfinityImages(),
            providerIds = null,
            externalUrls = null,
        )

    @Test
    fun `earliest home release in any country counts`() {
        val releases =
            Releases(
                listOf(
                    ReleaseResult(
                        "US",
                        listOf(
                            ReleaseDate(release_date = "2026-10-01T00:00:00.000Z", type = 3),
                            ReleaseDate(release_date = "2027-01-05T00:00:00.000Z", type = 4),
                        ),
                    ),
                    ReleaseResult(
                        "GB",
                        listOf(
                            ReleaseDate(release_date = "2026-12-29T00:00:00.000Z", type = 4),
                            ReleaseDate(release_date = "2027-01-12T00:00:00.000Z", type = 5),
                        ),
                    ),
                ),
            )
        assertEquals(
            MovieReleases(digital = date("2026-12-29"), disc = date("2027-01-12")),
            releases.toMovieReleases(),
        )
        assertEquals(MovieReleases(), null.toMovieReleases())
    }

    @Test
    fun `episodes of a show on one day share an entry`() {
        val day = date("2026-12-28")
        val content =
            CalendarContent(
                requestedEpisodes =
                    listOf(
                        requested("Show", day, number = 2),
                        requested("Show", day, number = 1),
                        requested("Other", day, number = 3, tmdbId = 2, name = "Episode 3"),
                        requested("Show", day.plusDays(40), number = 9),
                    ),
            )
        val window = CalendarWindow(date("2026-12-21"), date("2027-01-03"))
        val days = content.daysIn(window, CalendarFilters())

        assertEquals(listOf(day), days.map { it.date })
        assertEquals(listOf("Other", "Show"), days.single().entries.map { it.title })
        assertEquals(EpisodeSpan(1, 3, 3, 1, null), days.single().entries.first().episodes)
        assertEquals(EpisodeSpan(1, 1, 2, 2, null), days.single().entries.last().episodes)
    }

    @Test
    fun `filters combine`() {
        val day = date("2026-12-28")
        val content =
            CalendarContent(
                requestedEpisodes = listOf(requested("Show", day, number = 1)),
                requestedMovies =
                    listOf(RequestedMovie(MovieReleases(day, day), title("Movie", tmdbId = 9))),
            )
        val window = CalendarWindow(day, day)
        fun titles(filters: CalendarFilters) =
            content.daysIn(window, filters).flatMap { it.entries }.map { it.title }

        assertEquals(listOf("Show", "Movie"), titles(CalendarFilters()))
        assertEquals(listOf("Show"), titles(CalendarFilters(episodes = true)))
        assertEquals(listOf("Movie"), titles(CalendarFilters(movies = true)))
        assertEquals(
            listOf("Show", "Movie"),
            titles(CalendarFilters(episodes = true, movies = true, requested = true)),
        )
        assertTrue(titles(CalendarFilters(favorites = true)).isEmpty())
    }

    @Test
    fun `requested episodes join the show in the library`() {
        val friday = date("2026-12-25")
        val sunday = date("2027-01-03")
        val content =
            CalendarContent(
                library =
                    CalendarEpisodes(
                        episodes = listOf(episode(1, friday), episode(2, friday)),
                        shows = listOf(sundayShow("20:00")),
                    ),
                requestedEpisodes =
                    listOf(
                        requested("Show", friday, number = 1),
                        requested("Show", friday, number = 2),
                        requested("Show", sunday, number = 3),
                    ),
            )

        val window = CalendarWindow(friday, date("2027-01-31"))
        val days = content.daysIn(window, CalendarFilters(), india)

        assertEquals(listOf(friday, date("2027-01-04")), days.map { it.date })
        val (premiere, weekly) = days.map { it.entries.single() }
        assertEquals(MediaStatus.AVAILABLE, premiere.status)
        assertEquals(EpisodeSpan(1, 1, 2, 2, null), premiere.episodes)
        assertNull(premiere.time)
        assertEquals(MediaStatus.PENDING, weekly.status)
        assertEquals(LocalTime.of(6, 30), weekly.time)
    }

    @Test
    fun `only evening shows lose their time on an unusual day`() {
        val thursday = date("2026-12-24")
        val sunday = date("2026-12-27")
        fun times(airTime: String, vararg dates: LocalDate) =
            CalendarContent(
                    library =
                        CalendarEpisodes(
                            episodes = dates.mapIndexed { index, day -> episode(index + 1, day) },
                            shows = listOf(sundayShow(airTime)),
                        ),
                )
                .daysIn(CalendarWindow(thursday, date("2026-12-31")), CalendarFilters(), newYork)
                .map { it.entries.single().time }

        assertEquals(listOf(null, LocalTime.of(20, 0)), times("20:00", thursday, sunday))
        assertEquals(List(2) { LocalTime.of(3, 0) }, times("03:00", thursday, sunday))
        assertEquals(listOf(LocalTime.of(20, 0)), times("20:00", thursday))
    }

    @Test
    fun `partly available shows are still awaited`() {
        val requests =
            listOf(
                request(1, "tv", MediaStatus.PARTIALLY_AVAILABLE, season = 1),
                request(1, "tv", MediaStatus.PARTIALLY_AVAILABLE, season = 3),
                request(2, "tv", MediaStatus.AVAILABLE, season = 5),
                request(3, "movie", MediaStatus.PARTIALLY_AVAILABLE, season = 6),
            )

        assertEquals(listOf(1), requests.awaited(MediaType.TV).map { it.media.tmdbId })
        assertTrue(requests.awaited(MediaType.MOVIE).isEmpty())
        assertEquals(setOf(1, 3), requests.requestedSeasons(1))
    }

    private fun request(tmdbId: Int, type: String, status: MediaStatus, season: Int) =
        JellyseerrRequest(
            id = tmdbId,
            status = 2,
            media = MediaInfo(tmdbId, type, tmdbId, null, status.value),
            requestedBy = RequestUser(1, null, null),
            createdAt = "",
            updatedAt = "",
            seasons = listOf(SeasonRequest(season, season, 2)),
        )

    private fun sundayShow(airTime: String) =
        CalendarShow(
            show = plainShow().copy(providerIds = mapOf("Tmdb" to "1")),
            airTime = airTime,
            network = "HBO",
            airDays = setOf(DayOfWeek.SUNDAY),
        )

    private fun episode(number: Int, date: LocalDate) =
        AfinityEpisode(
            id = UUID(1, number.toLong()),
            name = "Name",
            originalTitle = null,
            overview = "",
            indexNumber = number,
            indexNumberEnd = null,
            parentIndexNumber = 1,
            sources = emptyList(),
            played = false,
            favorite = false,
            liked = false,
            canPlay = true,
            canDownload = false,
            runtimeTicks = 0,
            playbackPositionTicks = 0,
            premiereDate = date.atStartOfDay(),
            seriesName = "Show",
            seriesId = UUID(0, 1),
            seriesLogo = null,
            seriesLogoBlurHash = null,
            seasonId = UUID(0, 2),
            communityRating = null,
            people = emptyList(),
            images = AfinityImages(),
            chapters = emptyList(),
            trickplayInfo = null,
            providerIds = null,
            externalUrls = null,
        )

    private fun requested(
        title: String,
        date: LocalDate,
        number: Int,
        tmdbId: Int = 1,
        name: String = "Name",
    ) = RequestedEpisode(CalendarMoment(date), 1, number, name, title(title, tmdbId))

    private fun title(title: String, tmdbId: Int) =
        RequestedTitle(tmdbId, null, title, null, MediaStatus.PENDING)
}
