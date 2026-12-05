package com.makd.afinity.data.history

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.ZoneId

object YearEstimateRules {

    enum class Decision {
        KEEP,
        SKIP,
        STOP,
    }

    fun seasonYear(today: LocalDate): Int? =
        when (today.month) {
            Month.DECEMBER -> today.year
            Month.JANUARY -> today.year - 1
            else -> null
        }

    fun decide(lastPlayedLocal: LocalDateTime?, year: Int): Decision {
        if (lastPlayedLocal == null) return Decision.STOP
        return when {
            lastPlayedLocal.year == year -> Decision.KEEP
            lastPlayedLocal.year > year -> Decision.SKIP
            else -> Decision.STOP
        }
    }

    fun epochMillis(lastPlayedLocal: LocalDateTime, zone: ZoneId): Long =
        lastPlayedLocal.atZone(zone).toInstant().toEpochMilli()
}
