package com.makd.afinity.ui.admin.abs

import com.makd.afinity.data.models.audiobookshelf.AbsLogLevels
import com.makd.afinity.data.models.audiobookshelf.AbsLogLine
import com.makd.afinity.data.models.audiobookshelf.AbsServerLog
import com.makd.afinity.ui.admin.logs.ServerLogDocument
import com.makd.afinity.ui.admin.logs.ServerLogEntry
import com.makd.afinity.ui.admin.logs.ServerLogIndexer
import com.makd.afinity.ui.admin.logs.ServerLogMemoryLine
import com.makd.afinity.ui.admin.logs.ServerLogMemoryText
import com.makd.afinity.ui.admin.logs.secondOfDay
import com.makd.afinity.util.logging.LogLevel

private const val MAX_LINES = 5_000
private const val TRIMMED_LINES = 1_000
private const val UNKNOWN_SOURCE = "Server"

private val clockPattern = Regex("(\\d{2}):(\\d{2}):(\\d{2})")
private val prefixPattern = Regex("^\\[([^\\[\\]]{1,60})\\]:?\\s+(?=\\S)")

private class BufferedLine(
    val timestamp: String,
    val rank: Int,
    val tag: String,
    val level: LogLevel,
    val second: Int,
    val text: ServerLogMemoryLine,
)

internal class AbsServerLogBuffer {

    private val lines = ArrayList<BufferedLine>()
    private val occurrences = HashMap<String, Int>()
    private val shown = ArrayList<ServerLogMemoryLine>()
    private var indexer = ServerLogIndexer()
    private var minimumRank = AbsLogLevels.TRACE

    fun replace(log: AbsServerLog, arrived: List<AbsLogLine>): ServerLogDocument {
        lines.clear()
        occurrences.clear()
        minimumRank = log.level
        log.lines.forEach { lines.add(buffered(it)) }
        missingFrom(log.lines, arrived).forEach { lines.add(buffered(it)) }
        trim()
        return reindex()
    }

    fun append(arrived: List<AbsLogLine>): ServerLogDocument {
        val added = arrived.map(::buffered)
        lines.addAll(added)
        if (trim()) return reindex()
        added.forEach(::index)
        return build()
    }

    fun setLevel(level: Int): ServerLogDocument {
        minimumRank = level
        return reindex()
    }

    private fun reindex(): ServerLogDocument {
        shown.clear()
        indexer = ServerLogIndexer()
        lines.forEach(::index)
        return build()
    }

    private fun index(line: BufferedLine) {
        if (line.rank < minimumRank) return
        shown.add(line.text)
        indexer.add(line.tag, line.level, line.second, line.text.entry.message)
    }

    private fun build(): ServerLogDocument = indexer.build(ServerLogMemoryText(shown.toList()))

    private fun trim(): Boolean {
        if (lines.size <= MAX_LINES) return false
        val excess = lines.size - MAX_LINES
        lines.subList(0, maxOf(excess, TRIMMED_LINES)).clear()
        occurrences.keys.retainAll(lines.mapTo(HashSet()) { it.timestamp })
        return true
    }

    private fun buffered(line: AbsLogLine): BufferedLine {
        val occurrence = occurrences.merge(line.timestamp, 1, Int::plus)
        val prefix = prefixPattern.find(line.message)
        val body = line.message.substring(prefix?.value?.length ?: 0)
        val lineEnd = body.indexOf('\n')
        val message = (if (lineEnd < 0) body else body.substring(0, lineEnd)).trimEnd()
        val trace = if (lineEnd < 0) null else body.substring(lineEnd + 1).trimEnd()
        return BufferedLine(
            timestamp = line.timestamp,
            rank = line.level,
            tag = prefix?.groupValues?.get(1) ?: sourceName(line.source),
            level = levelOf(line.level),
            second = secondOf(line.timestamp),
            text =
                ServerLogMemoryLine(
                    key = "${line.timestamp}#$occurrence",
                    entry = ServerLogEntry(message, trace?.ifEmpty { null }),
                    header =
                        "[${line.timestamp}] ${line.levelName} ${line.source} " +
                            prefix?.value.orEmpty(),
                ),
        )
    }

    private fun missingFrom(
        snapshot: List<AbsLogLine>,
        arrived: List<AbsLogLine>,
    ): List<AbsLogLine> {
        if (arrived.isEmpty()) return arrived
        val earliest = arrived.minOf { it.timestamp }
        val known = HashMap<AbsLogLine, Int>()
        snapshot.forEach { if (it.timestamp >= earliest) known.merge(it, 1, Int::plus) }
        return arrived.filter { line ->
            val count = known[line] ?: 0
            if (count > 0) known[line] = count - 1
            count == 0
        }
    }

    private fun sourceName(source: String): String =
        source.substringBefore(':').substringBefore('.').ifBlank { UNKNOWN_SOURCE }

    private fun secondOf(timestamp: String): Int {
        val match = clockPattern.find(timestamp) ?: return 0
        val (hours, minutes, seconds) = match.destructured
        return secondOfDay(hours, minutes, seconds)
    }

    private fun levelOf(level: Int): LogLevel =
        when (level) {
            AbsLogLevels.TRACE,
            AbsLogLevels.DEBUG -> LogLevel.DEBUG
            AbsLogLevels.WARN -> LogLevel.WARN
            AbsLogLevels.ERROR,
            AbsLogLevels.FATAL -> LogLevel.ERROR
            else -> LogLevel.INFO
        }
}
