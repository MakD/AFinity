package com.makd.afinity.data.models

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.MonthDay
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

object HomeThemeSchedule {
    private val saturdayMorningEnd = LocalTime.of(13, 0)
    private val movieNightStart = LocalTime.of(17, 0)
    private val margin = 1.seconds

    private class Season(val theme: HomeTheme, val start: MonthDay, val end: MonthDay) {
        fun contains(day: MonthDay): Boolean =
            if (start <= end) day in start..end else day >= start || day <= end
    }

    private val shortSeasons =
        listOf(
            season(HomeTheme.VALENTINES, Month.FEBRUARY, 7, Month.FEBRUARY, 14),
            season(HomeTheme.ST_PATRICKS, Month.MARCH, 15, Month.MARCH, 17),
            season(HomeTheme.THANKSGIVING, Month.NOVEMBER, 22, Month.NOVEMBER, 30),
            season(HomeTheme.NEW_YEAR, Month.DECEMBER, 26, Month.JANUARY, 1),
        )

    private val longSeasons =
        listOf(
            season(HomeTheme.HALLOWEEN, Month.OCTOBER, 1, Month.OCTOBER, 31),
            season(HomeTheme.CHRISTMAS, Month.DECEMBER, 1, Month.DECEMBER, 31),
            season(HomeTheme.SUMMER, Month.JUNE, 1, Month.AUGUST, 31),
        )

    fun seasonalAt(now: LocalDateTime): List<HomeTheme> {
        val date = now.toLocalDate()
        val day = MonthDay.from(date)
        return buildList {
            shortSeasons.filter { it.contains(day) }.mapTo(this) { it.theme }
            if (isEasterWeek(date)) add(HomeTheme.EASTER)
            longSeasons.filter { it.contains(day) }.mapTo(this) { it.theme }
        }
    }

    fun weekendAt(now: LocalDateTime): List<HomeTheme> {
        val day = now.dayOfWeek
        val time = now.toLocalTime()
        return when {
            day == DayOfWeek.SATURDAY && time < saturdayMorningEnd ->
                listOf(HomeTheme.SATURDAY_MORNING)
            (day == DayOfWeek.FRIDAY || day == DayOfWeek.SATURDAY) && time >= movieNightStart ->
                listOf(HomeTheme.FAMILY_MOVIE_NIGHT)
            else -> emptyList()
        }
    }

    fun untilNextChange(now: ZonedDateTime): Duration {
        val today = now.toLocalDate()
        val next =
            listOf(
                    today.atTime(saturdayMorningEnd).atZone(now.zone),
                    today.atTime(movieNightStart).atZone(now.zone),
                )
                .firstOrNull { it.isAfter(now) } ?: today.plusDays(1).atStartOfDay(now.zone)
        return ChronoUnit.MILLIS.between(now, next).milliseconds + margin
    }

    fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
        val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val n = h + l - 7 * m + 114
        return LocalDate.of(year, n / 31, n % 31 + 1)
    }

    private fun isEasterWeek(date: LocalDate): Boolean {
        val easter = easterSunday(date.year)
        return date in easter.minusDays(7)..easter.plusDays(1)
    }

    private fun season(
        theme: HomeTheme,
        startMonth: Month,
        startDay: Int,
        endMonth: Month,
        endDay: Int,
    ) = Season(theme, MonthDay.of(startMonth, startDay), MonthDay.of(endMonth, endDay))
}
