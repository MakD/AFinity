package com.makd.afinity.data.history.sync

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

object PlayHistoryCodec {

    const val CLIENT = "afinity-history"
    const val INDEX_ID = "afinity-plays-index"
    const val KEY_VERSION = "v"
    const val KEY_PLAYS = "plays"
    const val VERSION = "1"

    val SERVER_KEYS =
        setOf(
            "chromecastVersion",
            "skipForwardLength",
            "skipBackLength",
            "enableNextVideoInfoOverlay",
            "tvhome",
            "dashboardTheme",
        )

    private const val FLAG_NATURAL_END = 1
    private const val FLAG_LIVE = 2
    private const val FLAG_TRANSCODED = 4
    private const val TICKS_PER_SECOND = 10_000_000L

    data class Record(
        val itemId: String,
        val startedAt: Long,
        val playedMs: Long,
        val runtimeTicks: Long,
        val naturalEnd: Boolean,
        val isLive: Boolean,
        val transcoded: Boolean,
    )

    data class IndexEntry(
        val deviceKey: String,
        val deviceName: String,
        val firstMonth: String,
        val lastMonth: String,
    )

    fun encode(records: List<Record>): String =
        records.joinToString(";") { r ->
            val flags =
                (if (r.naturalEnd) FLAG_NATURAL_END else 0) or
                    (if (r.isLive) FLAG_LIVE else 0) or
                    (if (r.transcoded) FLAG_TRANSCODED else 0)
            listOf(
                    r.itemId.replace("-", ""),
                    (r.startedAt / 1000).toString(36),
                    (r.playedMs / 1000).toString(),
                    (r.runtimeTicks / TICKS_PER_SECOND).toString(),
                    flags.toString(),
                )
                .joinToString(",")
        }

    fun decode(raw: String?): List<Record> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(';').mapNotNull { part ->
            val fields = part.split(',')
            if (fields.size < 5) return@mapNotNull null
            val id = dashed(fields[0]) ?: return@mapNotNull null
            val startedSec = fields[1].toLongOrNull(36) ?: return@mapNotNull null
            val playedSec = fields[2].toLongOrNull() ?: return@mapNotNull null
            val runtimeSec = fields[3].toLongOrNull() ?: return@mapNotNull null
            val flags = fields[4].toIntOrNull() ?: return@mapNotNull null
            Record(
                itemId = id,
                startedAt = startedSec * 1000,
                playedMs = playedSec * 1000,
                runtimeTicks = runtimeSec * TICKS_PER_SECOND,
                naturalEnd = flags and FLAG_NATURAL_END != 0,
                isLive = flags and FLAG_LIVE != 0,
                transcoded = flags and FLAG_TRANSCODED != 0,
            )
        }
    }

    fun encodeIndexEntry(entry: IndexEntry): String =
        listOf(entry.deviceName.replace("|", "/"), entry.firstMonth, entry.lastMonth)
            .joinToString("|")

    fun decodeIndex(prefs: Map<String, String?>): List<IndexEntry> =
        prefs.mapNotNull { (key, value) ->
            if (key in SERVER_KEYS || value == null) return@mapNotNull null
            val parts = value.split('|')
            if (parts.size < 3) return@mapNotNull null
            val first = parts[1].takeIf { isMonth(it) } ?: return@mapNotNull null
            val last = parts[2].takeIf { isMonth(it) } ?: return@mapNotNull null
            IndexEntry(key, parts[0], first, last)
        }

    fun preferencesId(month: String, deviceKey: String) = "afinity-plays-$month-$deviceKey"

    fun monthOf(epochMs: Long, zone: ZoneId): String =
        YearMonth.from(Instant.ofEpochMilli(epochMs).atZone(zone)).toString()

    fun monthRange(month: String, zone: ZoneId): Pair<Long, Long> {
        val yearMonth = YearMonth.parse(month)
        val from = yearMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return from to to
    }

    fun monthsBetween(first: String, last: String): List<String> {
        val start = YearMonth.parse(first)
        val end = YearMonth.parse(last)
        if (end.isBefore(start)) return emptyList()
        val out = mutableListOf<String>()
        var current = start
        while (!current.isAfter(end)) {
            out += current.toString()
            current = current.plusMonths(1)
        }
        return out
    }

    private fun isMonth(value: String): Boolean =
        try {
            YearMonth.parse(value)
            true
        } catch (e: java.time.format.DateTimeParseException) {
            false
        }

    private fun dashed(hex: String): String? {
        if (hex.length != 32 || hex.any { !it.isLetterOrDigit() }) return null
        return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}"
    }
}
