package com.makd.afinity.data.models.calendar

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

const val DAYS_IN_WEEK = 7
const val COMPACT_WEEKS = 2

private const val MIDNIGHT_TOLERANCE_HOURS = 13L
private val TwelveHourTime = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

data class CalendarMoment(val date: LocalDate, val time: LocalTime? = null)

data class CalendarWindow(val start: LocalDate, val end: LocalDate) {
    val weeks: List<LocalDate>
        get() =
            generateSequence(start) { it.plusDays(DAYS_IN_WEEK.toLong()) }
                .takeWhile { it <= end }
                .toList()

    operator fun contains(date: LocalDate): Boolean = date in start..end
}

data class MonthRange(val first: YearMonth, val last: YearMonth) {
    val window: CalendarWindow
        get() = CalendarWindow(first.atDay(1), last.atEndOfMonth())

    operator fun contains(month: YearMonth): Boolean = month in first..last

    fun including(month: YearMonth): MonthRange =
        MonthRange(minOf(first, month), maxOf(last, month))

    fun including(other: MonthRange): MonthRange = including(other.first).including(other.last)

    fun missingFrom(loaded: MonthRange): MonthRange? =
        when {
            last > loaded.last -> MonthRange(loaded.last.plusMonths(1), last)
            first < loaded.first -> MonthRange(first, loaded.first.minusMonths(1))
            else -> null
        }

    companion object {
        fun around(month: YearMonth): MonthRange =
            MonthRange(month.minusMonths(1), month.plusMonths(1))
    }
}

fun weekStart(date: LocalDate, firstDayOfWeek: DayOfWeek): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))

fun monthWindow(month: YearMonth, firstDayOfWeek: DayOfWeek): CalendarWindow =
    CalendarWindow(
        start = weekStart(month.atDay(1), firstDayOfWeek),
        end = weekStart(month.atEndOfMonth(), firstDayOfWeek).plusDays(DAYS_IN_WEEK - 1L),
    )

fun calendarWindow(
    month: YearMonth,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
): CalendarWindow {
    val shown = monthWindow(month, firstDayOfWeek)
    if (month != YearMonth.from(today)) return shown
    val comingWeeksEnd =
        weekStart(today, firstDayOfWeek).plusDays(COMPACT_WEEKS * DAYS_IN_WEEK - 1L)
    return shown.copy(end = maxOf(shown.end, comingWeeksEnd))
}

fun compactStart(
    selected: LocalDate,
    window: CalendarWindow,
    firstDayOfWeek: DayOfWeek,
): LocalDate {
    val latest = window.end.minusDays(COMPACT_WEEKS * DAYS_IN_WEEK - 1L)
    return weekStart(selected, firstDayOfWeek).coerceIn(window.start, latest)
}

fun compactWindow(
    selected: LocalDate,
    window: CalendarWindow,
    firstDayOfWeek: DayOfWeek,
): CalendarWindow {
    val start = compactStart(selected, window, firstDayOfWeek)
    return CalendarWindow(start, start.plusDays(COMPACT_WEEKS * DAYS_IN_WEEK - 1L))
}

fun nominalAirDate(premiereDate: LocalDateTime, deviceZone: ZoneId): LocalDate =
    premiereDate
        .atZone(deviceZone)
        .withZoneSameInstant(ZoneOffset.UTC)
        .plusHours(MIDNIGHT_TOLERANCE_HOURS)
        .toLocalDate()

fun airMoment(
    premiereDate: LocalDateTime,
    airTime: String?,
    showZone: ZoneId?,
    deviceZone: ZoneId,
): CalendarMoment =
    airMoment(nominalAirDate(premiereDate, deviceZone), airTime, showZone, deviceZone)

fun airMoment(
    date: LocalDate,
    airTime: String?,
    showZone: ZoneId?,
    deviceZone: ZoneId,
): CalendarMoment {
    val time = parseAirTime(airTime)
    if (time == null || showZone == null) return CalendarMoment(date)
    return ZonedDateTime.of(date, time, showZone).toMoment(deviceZone)
}

fun airMoment(
    airDate: String?,
    airTime: String?,
    airStamp: String?,
    deviceZone: ZoneId,
): CalendarMoment? {
    val date = parseDate(airDate) ?: return null
    if (airTime.isNullOrBlank() || airStamp.isNullOrBlank()) return CalendarMoment(date)
    return try {
        DateTimeFormatter.ISO_OFFSET_DATE_TIME.parse(airStamp, Instant::from)
            .atZone(deviceZone)
            .toMoment(deviceZone)
    } catch (_: DateTimeException) {
        CalendarMoment(date)
    }
}

fun parseAirTime(value: String?): LocalTime? {
    val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return try {
        LocalTime.parse(text)
    } catch (_: DateTimeException) {
        try {
            LocalTime.parse(text.uppercase(Locale.US), TwelveHourTime)
        } catch (_: DateTimeException) {
            null
        }
    }
}

fun parseDate(value: String?): LocalDate? {
    val text = value?.take(ISO_DATE_LENGTH)?.takeIf { it.length == ISO_DATE_LENGTH } ?: return null
    return try {
        LocalDate.parse(text)
    } catch (_: DateTimeException) {
        null
    }
}

fun zoneOrNull(id: String?): ZoneId? {
    if (id.isNullOrBlank()) return null
    return try {
        ZoneId.of(id)
    } catch (_: DateTimeException) {
        null
    }
}

private const val ISO_DATE_LENGTH = 10

private fun ZonedDateTime.toMoment(zone: ZoneId): CalendarMoment {
    val local = withZoneSameInstant(zone)
    return CalendarMoment(local.toLocalDate(), local.toLocalTime())
}
