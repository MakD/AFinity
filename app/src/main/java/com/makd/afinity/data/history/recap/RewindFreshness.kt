package com.makd.afinity.data.history.recap

import java.time.LocalDate
import java.time.Month
import java.time.ZoneId

private const val REFRESH_INTERVAL_MS = 24 * 60 * 60 * 1000L

data class SavedRewind<T>(val value: T, val isOutdated: Boolean)

internal fun isRewindCopyOutdated(
    year: Int,
    savedAt: Long,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): Boolean {
    fun startOf(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()

    val yearEnd = startOf(LocalDate.of(year + 1, Month.JANUARY, 1))
    val finalFrom = startOf(LocalDate.of(year + 1, Month.FEBRUARY, 1))
    return when {
        savedAt >= finalFrom -> false
        yearEnd in (savedAt + 1)..now -> true
        else -> now - savedAt > REFRESH_INTERVAL_MS
    }
}
