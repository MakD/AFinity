package com.makd.afinity.ui.admin.abs

import android.icu.text.ListFormatter
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.ui.admin.tasks.formatDurationMinutes
import com.makd.afinity.ui.admin.tasks.formatTimeOfDay
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

internal const val DEFAULT_SCHEDULE = "0 0 * * 1"

private const val ANY = "*"
private const val STEP_PREFIX = "*/"
private const val MINUTES_PER_HOUR = 60
private const val HOURS_PER_DAY = 24
private const val DAYS_PER_WEEK = 7
private const val NEXT_RUN_SEARCH_DAYS = 366 * 4

private val WHITESPACE = Regex("\\s+")
private val DAILY_PATTERN = Regex("""^(\d+) (\d+) \* \* \*$""")
private val WEEKLY_PATTERN = Regex("""^(\d+) (\d+) \* \* (\d+(?:,\d+)*)$""")

private val INTERVALS =
    linkedMapOf(
        15 to "*/15 * * * *",
        30 to "*/30 * * * *",
        60 to "0 * * * *",
        120 to "0 */2 * * *",
        360 to "0 */6 * * *",
        720 to "0 */12 * * *",
    )

internal val SCHEDULE_INTERVAL_MINUTES = INTERVALS.keys.toList()

private enum class CronPart(val range: IntRange, @param:StringRes val problem: Int) {
    MINUTE(0..59, R.string.abs_cron_minute),
    HOUR(0..23, R.string.abs_cron_hour),
    DAY(1..31, R.string.abs_cron_day),
    MONTH(1..12, R.string.abs_cron_month),
    WEEKDAY(0..7, R.string.abs_cron_weekday),
}

internal sealed interface AbsSchedule {
    val expression: String

    data class Daily(val minuteOfDay: Int) : AbsSchedule {
        override val expression: String
            get() = "${clockPart(minuteOfDay)} * * *"
    }

    data class Weekly(val days: Set<DayOfWeek>, val minuteOfDay: Int) : AbsSchedule {
        val isEveryDay: Boolean
            get() = days.isEmpty() || days.size == DAYS_PER_WEEK

        override val expression: String
            get() {
                val weekdays =
                    if (isEveryDay) ANY
                    else days.map { it.value % DAYS_PER_WEEK }.sorted().joinToString(",")
                return "${clockPart(minuteOfDay)} * * $weekdays"
            }
    }

    data class Interval(val minutes: Int) : AbsSchedule {
        override val expression: String
            get() = INTERVALS.getValue(minutes)
    }

    data class Custom(override val expression: String) : AbsSchedule

    companion object {
        private fun clockPart(minuteOfDay: Int): String =
            "${minuteOfDay % MINUTES_PER_HOUR} ${minuteOfDay / MINUTES_PER_HOUR}"

        fun parse(expression: String): AbsSchedule {
            val text = expression.trim().replace(WHITESPACE, " ")
            INTERVALS.entries
                .firstOrNull { it.value == text }
                ?.let {
                    return Interval(it.key)
                }
            if (cronProblemRes(text) != null) return Custom(text)
            DAILY_PATTERN.find(text)?.destructured?.let { (minute, hour) ->
                return Daily(minuteOfDay(hour, minute))
            }
            WEEKLY_PATTERN.find(text)?.destructured?.let { (minute, hour, weekdays) ->
                val days = weekdays.split(',').map { weekday(it.toInt()) }.toSet()
                return Weekly(days, minuteOfDay(hour, minute))
            }
            return Custom(text)
        }

        private fun minuteOfDay(hour: String, minute: String): Int =
            hour.toInt() * MINUTES_PER_HOUR + minute.toInt()

        private fun weekday(number: Int): DayOfWeek =
            if (number % DAYS_PER_WEEK == 0) DayOfWeek.SUNDAY else DayOfWeek.of(number)
    }
}

@StringRes
internal fun cronProblemRes(expression: String): Int? {
    val fields = expression.trim().split(WHITESPACE)
    if (fields.size != CronPart.entries.size) return R.string.abs_cron_parts
    return CronPart.entries
        .firstOrNull { part -> !isValidCronField(fields[part.ordinal], part.range) }
        ?.problem
}

private fun isValidCronField(field: String, range: IntRange): Boolean =
    when {
        field == ANY -> true
        field.startsWith(STEP_PREFIX) ->
            field.removePrefix(STEP_PREFIX).toCronNumber()?.let { it in 1..range.last } == true
        '-' in field -> {
            val first = field.substringBefore('-').toCronNumber()
            val last = field.substringAfter('-').toCronNumber()
            first != null && last != null && first in range && last in range && first <= last
        }
        else -> field.split(',').all { part -> part.toCronNumber()?.let { it in range } == true }
    }

private fun String.toCronNumber(): Int? = takeIf { text ->
    text.isNotEmpty() && text.all { it in '0'..'9' }
}
    ?.toIntOrNull()

private fun cronValues(field: String, range: IntRange): List<Int> =
    when {
        field == ANY -> range.toList()
        field.startsWith(STEP_PREFIX) -> {
            val step = field.removePrefix(STEP_PREFIX).toInt()
            range.filter { it % step == 0 }
        }
        '-' in field -> {
            val first = field.substringBefore('-').toInt()
            val last = field.substringAfter('-').toInt()
            (first..last).toList()
        }
        else -> field.split(',').map { it.toInt() }.sorted()
    }

internal fun nextScheduledRun(expression: String, timeZone: String?): ZonedDateTime? {
    val zone = timeZone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: return null
    if (cronProblemRes(expression) != null) return null
    val fields = expression.trim().split(WHITESPACE)
    val values = CronPart.entries.map { part -> cronValues(fields[part.ordinal], part.range) }
    val (minutes, hours, daysOfMonth, months, weekdays) = values
    val sundayFirstWeekdays = weekdays.map { it % DAYS_PER_WEEK }.toSet()
    val earliest = ZonedDateTime.now(zone).truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
    var date = earliest.toLocalDate()
    repeat(NEXT_RUN_SEARCH_DAYS) {
        val isRunDay =
            date.monthValue in months &&
                date.dayOfMonth in daysOfMonth &&
                date.dayOfWeek.value % DAYS_PER_WEEK in sundayFirstWeekdays
        if (isRunDay) {
            hours.forEach { hour ->
                minutes.forEach { minute ->
                    val run = date.atTime(hour, minute).atZone(zone)
                    if (!run.isBefore(earliest)) return run
                }
            }
        }
        date = date.plusDays(1)
    }
    return null
}

@Composable
internal fun AbsSchedule.summary(): String =
    when (this) {
        is AbsSchedule.Interval ->
            stringResource(
                R.string.task_schedule_summary_fmt,
                stringResource(
                    R.string.task_trigger_interval_fmt,
                    formatDurationMinutes(minutes.toLong()),
                ),
            )
        is AbsSchedule.Daily -> serverTimeSummary(dailyLabel(minuteOfDay))
        is AbsSchedule.Weekly ->
            serverTimeSummary(
                if (isEveryDay) {
                    dailyLabel(minuteOfDay)
                } else {
                    stringResource(
                        R.string.task_trigger_weekly_fmt,
                        dayNames(days),
                        timeLabel(minuteOfDay),
                    )
                },
            )
        is AbsSchedule.Custom -> serverTimeSummary(expression)
    }

@Composable
private fun serverTimeSummary(schedule: String): String =
    stringResource(R.string.task_schedule_summary_server_time_fmt, schedule)

@Composable
private fun dailyLabel(minuteOfDay: Int): String =
    stringResource(R.string.task_trigger_daily_fmt, timeLabel(minuteOfDay))

@Composable
internal fun timeLabel(minuteOfDay: Int): String =
    formatTimeOfDay(
        (minuteOfDay / MINUTES_PER_HOUR).coerceIn(0, HOURS_PER_DAY - 1),
        minuteOfDay % MINUTES_PER_HOUR,
    )

private fun dayNames(days: Set<DayOfWeek>): String {
    val locale = Locale.getDefault()
    return ListFormatter.getInstance(locale)
        .format(days.sorted().map { it.getDisplayName(TextStyle.FULL, locale) })
}
