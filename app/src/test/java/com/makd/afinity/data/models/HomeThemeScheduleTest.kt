package com.makd.afinity.data.models

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeThemeScheduleTest {
    private fun seasonal(date: String) =
        HomeThemeSchedule.seasonalAt(LocalDate.parse(date).atTime(12, 0))

    private fun weekend(dateTime: String) =
        HomeThemeSchedule.weekendAt(LocalDateTime.parse(dateTime))

    @Test
    fun `easter follows the calendar`() {
        assertEquals(LocalDate.of(2024, 3, 31), HomeThemeSchedule.easterSunday(2024))
        assertEquals(LocalDate.of(2025, 4, 20), HomeThemeSchedule.easterSunday(2025))
        assertEquals(LocalDate.of(2026, 4, 5), HomeThemeSchedule.easterSunday(2026))
        assertEquals(LocalDate.of(2027, 3, 28), HomeThemeSchedule.easterSunday(2027))
        assertEquals(LocalDate.of(2038, 4, 25), HomeThemeSchedule.easterSunday(2038))
    }

    @Test
    fun `easter lasts from palm sunday to easter monday`() {
        assertEquals(emptyList<HomeTheme>(), seasonal("2027-03-20"))
        assertEquals(listOf(HomeTheme.EASTER), seasonal("2027-03-21"))
        assertEquals(listOf(HomeTheme.EASTER), seasonal("2027-03-29"))
        assertEquals(emptyList<HomeTheme>(), seasonal("2027-03-30"))
    }

    @Test
    fun `new year takes over from christmas`() {
        assertEquals(listOf(HomeTheme.CHRISTMAS), seasonal("2026-12-25"))
        assertEquals(listOf(HomeTheme.NEW_YEAR, HomeTheme.CHRISTMAS), seasonal("2026-12-26"))
        assertEquals(listOf(HomeTheme.NEW_YEAR), seasonal("2027-01-01"))
        assertEquals(emptyList<HomeTheme>(), seasonal("2027-01-02"))
    }

    @Test
    fun `fixed seasons start and end on their days`() {
        assertEquals(emptyList<HomeTheme>(), seasonal("2027-02-06"))
        assertEquals(listOf(HomeTheme.VALENTINES), seasonal("2027-02-14"))
        assertEquals(listOf(HomeTheme.ST_PATRICKS), seasonal("2027-03-17"))
        assertEquals(listOf(HomeTheme.SUMMER), seasonal("2027-08-31"))
        assertEquals(emptyList<HomeTheme>(), seasonal("2027-09-01"))
        assertEquals(listOf(HomeTheme.HALLOWEEN), seasonal("2027-10-31"))
        assertEquals(listOf(HomeTheme.THANKSGIVING), seasonal("2027-11-30"))
        assertEquals(listOf(HomeTheme.CHRISTMAS), seasonal("2027-12-01"))
    }

    @Test
    fun `weekend rows follow the clock`() {
        assertEquals(emptyList<HomeTheme>(), weekend("2027-01-08T16:59"))
        assertEquals(listOf(HomeTheme.FAMILY_MOVIE_NIGHT), weekend("2027-01-08T17:00"))
        assertEquals(listOf(HomeTheme.SATURDAY_MORNING), weekend("2027-01-09T00:00"))
        assertEquals(listOf(HomeTheme.SATURDAY_MORNING), weekend("2027-01-09T12:59"))
        assertEquals(emptyList<HomeTheme>(), weekend("2027-01-09T13:00"))
        assertEquals(listOf(HomeTheme.FAMILY_MOVIE_NIGHT), weekend("2027-01-09T23:59"))
        assertEquals(emptyList<HomeTheme>(), weekend("2027-01-10T18:00"))
    }

    @Test
    fun `next change is the next boundary of the day`() {
        val zone = ZoneId.of("UTC")
        fun until(dateTime: String) =
            HomeThemeSchedule.untilNextChange(ZonedDateTime.of(LocalDateTime.parse(dateTime), zone))
        assertEquals(3.hours + 1.seconds, until("2027-01-09T10:00"))
        assertEquals(4.hours + 1.seconds, until("2027-01-09T13:00"))
        assertEquals(2.hours + 1.seconds, until("2027-01-09T22:00"))
    }
}
