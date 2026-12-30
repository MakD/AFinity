package com.makd.afinity.ui.admin.logs

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.makd.afinity.data.models.admin.ServerLogTail
import com.makd.afinity.ui.settings.logs.LogTagCount
import com.makd.afinity.util.logging.LabelPart
import com.makd.afinity.util.logging.LogLevel
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.BitSet

private const val VARIABLE_MARK = '\u0001'
private const val PREFIX_TOKENS = 3
private const val MERGE_MIN_SHAPES = 5
private const val CHECK_INTERVAL = 1_000
private const val ENTRY_CACHE_SIZE = 256
private const val READ_BUFFER_BYTES = 64 * 1024
private const val MAX_ENTRY_BYTES = 256 * 1024
private const val MAX_LISTED_TIMES = 3
private const val INITIAL_CAPACITY = 4_096
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600
private const val NEWLINE: Byte = 10
private const val FILE_KEY_PREFIX = "e"
private const val NO_GROUP = -1

private val headerPattern =
    Regex(
        "^\\[\\d{4}-\\d{2}-\\d{2} (\\d{2}):(\\d{2}):(\\d{2})\\.\\d{3} [+-]\\d{2}:\\d{2}\\] " +
            "\\[(\\w{3})\\] \\[\\d+\\] ([^:]+): (.*)$",
    )

private val variablePattern =
    Regex(
        "https?://\\S+" +
            "|[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}" +
            "|\\b[0-9a-fA-F]{8,}\\b" +
            "|\"[^\"]*\"" +
            "|\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b" +
            "|\\b\\d+(?:\\.\\d+)?(?:ms|s|kb|mb|gb|%)?\\b",
    )

private val whitespacePattern = Regex("\\s+")

data class ServerLogEntry(val message: String, val trace: String?)

data class ServerLogFilter(
    val level: LogLevel? = null,
    val tags: Set<String> = emptySet(),
    val query: String = "",
    val grouped: Boolean = false,
    val groupKey: String? = null,
)

internal interface ServerLogText : Closeable {
    fun keyAt(index: Int): String

    fun indexOfKey(key: String): Int

    fun entry(index: Int): ServerLogEntry

    fun rawText(fromIndex: Int, toIndex: Int): String

    fun rawText(indices: IntArray, maxBytes: Long): String

    fun search(query: String, checkActive: () -> Unit): BitSet
}

@Immutable
data class ServerLogRow(
    val key: String,
    val groupKey: String,
    val entryIndex: Int,
    val tag: String,
    val level: LogLevel,
    val time: String,
    val count: Int,
    val label: List<LabelPart>,
    val truncated: Boolean,
    val times: String,
)

@Immutable
class ServerLogView
internal constructor(
    val document: ServerLogDocument,
    val filter: ServerLogFilter,
    val matchCount: Int,
    val groupCount: Int,
    private val groupRows: List<ServerLogRow>?,
    internal val entryIndices: IntArray,
) {
    val size: Int
        get() = groupRows?.size ?: entryIndices.size

    val grouped: Boolean
        get() = groupRows != null

    fun keyAt(index: Int): String =
        groupRows?.get(index)?.key ?: document.keyAt(entryIndices[index])

    fun indexOf(key: String, hint: Int): Int {
        if (hint in 0 until size && keyAt(hint) == key) return hint
        return groupRows?.indexOfFirst { it.key == key }
            ?: entryIndices.binarySearch(document.indexOfKey(key)).coerceAtLeast(-1)
    }

    fun rowAt(index: Int): ServerLogRow =
        groupRows?.get(index) ?: document.entryRow(entryIndices[index])

    val errorRowIndices: List<Int> by lazy {
        (0 until size).filter { index ->
            val rows = groupRows
            if (rows != null) rows[index].level == LogLevel.ERROR
            else document.isError(entryIndices[index])
        }
    }
}

internal class ServerLogGroup(
    val tagId: Int,
    val level: LogLevel,
    val label: List<LabelPart>,
    val truncated: Boolean,
    val firstEntry: Int,
)

@Stable
class ServerLogDocument
internal constructor(
    private val text: ServerLogText,
    private val seconds: IntArray,
    private val levels: ByteArray,
    private val tagIds: IntArray,
    private val groupIds: IntArray,
    private val tags: List<String>,
    private val groups: List<ServerLogGroup>,
) : Closeable {

    val entryCount: Int
        get() = seconds.size

    val warningCount: Int = levels.count { it.toInt() == LogLevel.WARN.ordinal }

    val errorCount: Int = levels.count { it.toInt() == LogLevel.ERROR.ordinal }

    val tagCounts: List<LogTagCount> = countTags()

    internal fun keyAt(index: Int): String = text.keyAt(index)

    internal fun indexOfKey(key: String): Int = text.indexOfKey(key)

    fun entry(index: Int): ServerLogEntry = text.entry(index)

    fun rawText(fromIndex: Int, toIndex: Int): String = text.rawText(fromIndex, toIndex)

    fun rawText(indices: IntArray, maxBytes: Long): String = text.rawText(indices, maxBytes)

    fun search(query: String, checkActive: () -> Unit): BitSet = text.search(query, checkActive)

    fun view(filter: ServerLogFilter, matches: BitSet?): ServerLogView {
        val levelOrdinal = filter.level?.ordinal ?: -1
        val allowedTags =
            if (filter.tags.isEmpty()) null else BooleanArray(tags.size) { tags[it] in filter.tags }
        val groupId =
            filter.groupKey?.let { key ->
                val index = text.indexOfKey(key)
                if (index in groupIds.indices) groupIds[index] else NO_GROUP
            }
        val accepted = IntList()
        for (index in 0 until entryCount) {
            if (levelOrdinal >= 0 && levels[index].toInt() != levelOrdinal) continue
            if (allowedTags != null && !allowedTags[tagIds[index]]) continue
            if (matches != null && !matches.get(index)) continue
            if (groupId != null && groupIds[index] != groupId) continue
            accepted.add(index)
        }
        val indices = accepted.toArray()
        if (!filter.grouped) {
            return ServerLogView(
                document = this,
                filter = filter,
                matchCount = indices.size,
                groupCount = 0,
                groupRows = null,
                entryIndices = indices,
            )
        }
        val rows = groupRows(indices)
        return ServerLogView(
            document = this,
            filter = filter,
            matchCount = indices.size,
            groupCount = rows.size,
            groupRows = rows,
            entryIndices = indices,
        )
    }

    internal fun isError(index: Int): Boolean = levels[index].toInt() == LogLevel.ERROR.ordinal

    internal fun entryRow(index: Int): ServerLogRow =
        ServerLogRow(
            key = text.keyAt(index),
            groupKey = text.keyAt(index),
            entryIndex = index,
            tag = tags[tagIds[index]],
            level = LogLevel.entries[levels[index].toInt()],
            time = clock(seconds[index]),
            count = 1,
            label = emptyList(),
            truncated = false,
            times = "",
        )

    override fun close() {
        text.close()
    }

    private fun groupRows(indices: IntArray): List<ServerLogRow> {
        val counts = IntArray(groups.size)
        val occurrences = Array(MAX_LISTED_TIMES) { IntArray(groups.size) }
        val last = IntArray(groups.size)
        for (index in indices) {
            val group = groupIds[index]
            val seen = counts[group]
            if (seen < MAX_LISTED_TIMES) occurrences[seen][group] = index
            last[group] = index
            counts[group] = seen + 1
        }
        return groups.indices
            .filter { counts[it] > 0 }
            .sortedBy { occurrences[0][it] }
            .map { id ->
                val group = groups[id]
                val count = counts[id]
                val first = occurrences[0][id]
                val repeated = count > 1
                ServerLogRow(
                    key = "g${text.keyAt(group.firstEntry)}",
                    groupKey = text.keyAt(last[id]),
                    entryIndex = first,
                    tag = tags[group.tagId],
                    level = group.level,
                    time = clock(seconds[first]),
                    count = count,
                    label = if (repeated) group.label else emptyList(),
                    truncated = repeated && group.truncated,
                    times =
                        when {
                            !repeated -> ""
                            count <= MAX_LISTED_TIMES ->
                                (0 until count).joinToString(" · ") {
                                    clock(seconds[occurrences[it][id]])
                                }
                            else -> "${clock(seconds[first])} – ${clock(seconds[last[id]])}"
                        },
                )
            }
    }

    private fun countTags(): List<LogTagCount> {
        val totals = IntArray(tags.size)
        val warnings = IntArray(tags.size)
        val errors = IntArray(tags.size)
        for (index in 0 until entryCount) {
            val tag = tagIds[index]
            totals[tag]++
            when (levels[index].toInt()) {
                LogLevel.WARN.ordinal -> warnings[tag]++
                LogLevel.ERROR.ordinal -> errors[tag]++
            }
        }
        return tags.indices
            .map { LogTagCount(tags[it], totals[it], warnings[it], errors[it]) }
            .sortedWith(compareByDescending<LogTagCount> { it.total }.thenBy { it.tag })
    }

    companion object {

        fun open(file: File, checkActive: () -> Unit): ServerLogDocument? {
            val starts = LongList()
            val indexer = ServerLogIndexer()
            var end = 0L

            file.inputStream().use { input ->
                val lines = LineReader(input)
                var lineNumber = 0
                while (true) {
                    val lineStart = lines.offset
                    val line = lines.next() ?: break
                    if (lineNumber++ % CHECK_INTERVAL == 0) checkActive()
                    if (!line.startsWith('[')) continue
                    val match = headerPattern.matchEntire(line) ?: continue
                    val (hours, minutes, secs, levelCode, source, message) = match.destructured
                    starts.add(lineStart)
                    indexer.add(
                        tag = source.trim().substringAfterLast('.'),
                        level = levelOf(levelCode),
                        secondOfDay = secondOfDay(hours, minutes, secs),
                        message = message,
                    )
                }
                end = lines.offset
            }

            if (indexer.size == 0) return null
            starts.add(end)
            return indexer.build(ServerLogFileText(file, starts.toArray()))
        }

        fun readTail(file: File, maxLines: Int, checkActive: () -> Unit): ServerLogTail {
            val tail = ArrayDeque<String>()
            var total = 0
            file.bufferedReader().useLines { lines ->
                for (line in lines) {
                    if (total % CHECK_INTERVAL == 0) checkActive()
                    total++
                    if (tail.size == maxLines) tail.removeFirst()
                    tail.addLast(line)
                }
            }
            return ServerLogTail(lines = tail.toList(), totalLines = total)
        }

        private fun levelOf(code: String): LogLevel =
            when (code) {
                "ERR",
                "FTL" -> LogLevel.ERROR
                "WRN" -> LogLevel.WARN
                "INF" -> LogLevel.INFO
                else -> LogLevel.DEBUG
            }
    }
}

private class ServerLogFileText(private val file: File, private val starts: LongArray) :
    ServerLogText {

    private val reader = RandomAccessFile(file, "r")

    private val cache =
        object : LinkedHashMap<Int, ServerLogEntry>(ENTRY_CACHE_SIZE, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<Int, ServerLogEntry>?,
            ): Boolean = size > ENTRY_CACHE_SIZE
        }

    private val entryCount = starts.size - 1

    override fun keyAt(index: Int): String = "$FILE_KEY_PREFIX$index"

    override fun indexOfKey(key: String): Int =
        key.removePrefix(FILE_KEY_PREFIX).toIntOrNull() ?: -1

    override fun entry(index: Int): ServerLogEntry =
        synchronized(reader) {
            cache[index]
                ?: parseEntry(readText(index, index, MAX_ENTRY_BYTES)).also { cache[index] = it }
        }

    override fun rawText(fromIndex: Int, toIndex: Int): String =
        synchronized(reader) { readText(fromIndex.coerceAtLeast(0), toIndex, Int.MAX_VALUE) }
            .trimEnd()

    override fun rawText(indices: IntArray, maxBytes: Long): String {
        var budget = maxBytes
        var from = indices.size
        while (from > 0) {
            val index = indices[from - 1]
            val length = starts[index + 1] - starts[index]
            if (length > budget) break
            budget -= length
            from--
        }
        return synchronized(reader) {
                buildString {
                    for (position in from until indices.size) {
                        val index = indices[position]
                        append(readText(index, index, Int.MAX_VALUE))
                    }
                }
            }
            .trimEnd()
    }

    override fun search(query: String, checkActive: () -> Unit): BitSet {
        val matches = BitSet(entryCount)
        if (entryCount == 0) return matches
        file.inputStream().buffered(READ_BUFFER_BYTES).use { input ->
            skipFully(input, starts[0])
            var buffer = ByteArray(INITIAL_CAPACITY)
            for (index in 0 until entryCount) {
                if (index % CHECK_INTERVAL == 0) checkActive()
                val length = (starts[index + 1] - starts[index]).toInt()
                if (buffer.size < length) buffer = ByteArray(length)
                val read = readFully(input, buffer, length)
                val text = String(buffer, 0, read, Charsets.UTF_8)
                if (text.contains(query, ignoreCase = true)) matches.set(index)
                if (read < length) break
            }
        }
        return matches
    }

    override fun close() {
        synchronized(reader) {
            cache.clear()
            try {
                reader.close()
            } catch (_: IOException) {}
        }
    }

    private fun readText(fromIndex: Int, toIndex: Int, maxBytes: Int): String {
        val start = starts[fromIndex]
        val length = (starts[toIndex + 1] - start).coerceAtMost(maxBytes.toLong()).toInt()
        return try {
            val bytes = ByteArray(length)
            reader.seek(start)
            reader.readFully(bytes)
            String(bytes, Charsets.UTF_8)
        } catch (_: IOException) {
            ""
        }
    }
}

internal class ServerLogIndexer {
    private val seconds = IntList()
    private val levels = IntList()
    private val tagIds = IntList()
    private val shapeIds = IntList()
    private val tags = ArrayList<String>()
    private val tagIndex = HashMap<String, Int>()
    private val shapes = ArrayList<Shape>()
    private val shapeIndex = HashMap<String, Int>()

    val size: Int
        get() = seconds.size

    fun add(tag: String, level: LogLevel, secondOfDay: Int, message: String) {
        val tagId = tagIndex.getOrPut(tag) { tags.add(tag).let { tags.lastIndex } }
        val values = ArrayList<String>()
        val signature = signatureOf(message, values)
        val shapeKey = "$tagId|${level.ordinal}|$signature"
        val known = shapeIndex[shapeKey]
        val shapeId =
            if (known == null) {
                shapes.add(Shape(tagId, level, signature, values, size))
                shapeIndex[shapeKey] = shapes.lastIndex
                shapes.lastIndex
            } else {
                shapes[known].absorb(values)
                known
            }
        seconds.add(secondOfDay)
        levels.add(level.ordinal)
        tagIds.add(tagId)
        shapeIds.add(shapeId)
    }

    fun build(text: ServerLogText): ServerLogDocument {
        val shapeToGroup = IntArray(shapes.size)
        val groups = buildGroups(shapes, shapeToGroup)
        val shapeOfEntry = shapeIds.toArray()
        return ServerLogDocument(
            text = text,
            seconds = seconds.toArray(),
            levels = levels.toArray().let { all -> ByteArray(all.size) { all[it].toByte() } },
            tagIds = tagIds.toArray(),
            groupIds = IntArray(shapeOfEntry.size) { shapeToGroup[shapeOfEntry[it]] },
            tags = tags.toList(),
            groups = groups,
        )
    }

    private companion object {

        private fun buildGroups(shapes: List<Shape>, shapeToGroup: IntArray): List<ServerLogGroup> {
            val tokens = shapes.map { tokensOf(it.signature) }
            val buckets = LinkedHashMap<String, MutableList<Int>>()
            shapes.forEachIndexed { id, shape ->
                val prefix = tokens[id].take(PREFIX_TOKENS).joinToString(" ")
                buckets
                    .getOrPut("${shape.tagId}|${shape.level.ordinal}|$prefix") { mutableListOf() }
                    .add(id)
            }

            val drafts = ArrayList<Draft>()
            buckets.values.forEach { ids ->
                if (ids.size >= MERGE_MIN_SHAPES) {
                    val members = ids.map { shapes[it] }
                    val first = members.first()
                    drafts.add(
                        Draft(
                            firstEntry = first.firstEntry,
                            shapeIds = ids,
                            group =
                                ServerLogGroup(
                                    tagId = first.tagId,
                                    level = first.level,
                                    label = mergedLabel(members, ids.map { tokens[it] }),
                                    truncated = true,
                                    firstEntry = first.firstEntry,
                                ),
                        ),
                    )
                } else {
                    ids.forEach { id ->
                        val shape = shapes[id]
                        drafts.add(
                            Draft(
                                firstEntry = shape.firstEntry,
                                shapeIds = listOf(id),
                                group =
                                    ServerLogGroup(
                                        tagId = shape.tagId,
                                        level = shape.level,
                                        label =
                                            labelOf(shape.signature) { slot ->
                                                shape.values[slot].takeUnless { shape.varies[slot] }
                                            },
                                        truncated = false,
                                        firstEntry = shape.firstEntry,
                                    ),
                            ),
                        )
                    }
                }
            }

            drafts.sortBy { it.firstEntry }
            drafts.forEachIndexed { groupId, draft ->
                draft.shapeIds.forEach { shapeToGroup[it] = groupId }
            }
            return drafts.map { it.group }
        }

        private fun mergedLabel(members: List<Shape>, tokens: List<List<String>>): List<LabelPart> {
            val first = tokens.first()
            val shortest = tokens.minOf { it.size }
            var common = 0
            while (common < shortest && tokens.all { it[common] == first[common] }) common++
            val lead = members.first()
            return labelOf(first.take(common).joinToString(" ")) { slot ->
                lead.values.getOrNull(slot)?.takeIf { value ->
                    members.all {
                        slot < it.varies.size && !it.varies[slot] && it.values[slot] == value
                    }
                }
            }
        }

        private fun labelOf(template: String, stableValue: (Int) -> String?): List<LabelPart> {
            val parts = ArrayList<LabelPart>()
            val literal = StringBuilder()
            var slot = 0
            for (char in template) {
                if (char != VARIABLE_MARK) {
                    literal.append(char)
                    continue
                }
                val value = stableValue(slot++)
                if (value != null) {
                    literal.append(value)
                } else {
                    if (literal.isNotEmpty()) {
                        parts.add(LabelPart.Literal(literal.toString()))
                        literal.clear()
                    }
                    parts.add(LabelPart.Variable)
                }
            }
            if (literal.isNotEmpty()) parts.add(LabelPart.Literal(literal.toString()))
            return parts
        }

        private fun signatureOf(message: String, values: MutableList<String>): String {
            val signature = StringBuilder(message.length)
            var cursor = 0
            variablePattern.findAll(message).forEach { match ->
                signature.append(message, cursor, match.range.first).append(VARIABLE_MARK)
                values.add(match.value)
                cursor = match.range.last + 1
            }
            signature.append(message, cursor, message.length)
            return signature.toString()
        }

        private fun tokensOf(signature: String): List<String> =
            signature.trim().split(whitespacePattern).filter { it.isNotEmpty() }
    }
}

private class Shape(
    val tagId: Int,
    val level: LogLevel,
    val signature: String,
    val values: List<String>,
    val firstEntry: Int,
) {
    val varies = BooleanArray(values.size)

    fun absorb(other: List<String>) {
        for (slot in varies.indices) {
            if (!varies[slot] && other.getOrNull(slot) != values[slot]) varies[slot] = true
        }
    }
}

private class Draft(val firstEntry: Int, val shapeIds: List<Int>, val group: ServerLogGroup)

private class IntList {
    private var data = IntArray(INITIAL_CAPACITY)
    var size = 0
        private set

    fun add(value: Int) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = value
    }

    fun toArray(): IntArray = data.copyOf(size)
}

private class LongList {
    private var data = LongArray(INITIAL_CAPACITY)
    private var size = 0

    fun add(value: Long) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = value
    }

    fun toArray(): LongArray = data.copyOf(size)
}

private class LineReader(private val input: InputStream) {
    private val buffer = ByteArray(READ_BUFFER_BYTES)
    private val line = ByteArrayOutputStream(INITIAL_CAPACITY)
    private var position = 0
    private var limit = 0

    var offset = 0L
        private set

    fun next(): String? {
        line.reset()
        var pending = false
        while (true) {
            if (position == limit) {
                limit = input.read(buffer).coerceAtLeast(0)
                position = 0
                if (limit == 0) return if (pending) text() else null
            }
            val start = position
            while (position < limit && buffer[position] != NEWLINE) position++
            if (position > start) {
                line.write(buffer, start, position - start)
                pending = true
            }
            offset += position - start
            if (position < limit) {
                position++
                offset++
                return text()
            }
        }
    }

    private fun text(): String = line.toString(Charsets.UTF_8.name()).removeSuffix("\r")
}

internal fun secondOfDay(hours: String, minutes: String, seconds: String): Int =
    hours.toInt() * SECONDS_PER_HOUR + minutes.toInt() * SECONDS_PER_MINUTE + seconds.toInt()

private fun parseEntry(text: String): ServerLogEntry {
    val lineEnd = text.indexOf('\n')
    val head = (if (lineEnd < 0) text else text.substring(0, lineEnd)).removeSuffix("\r")
    val message = headerPattern.matchEntire(head)?.groupValues?.get(6) ?: head
    val trace =
        if (lineEnd < 0) null
        else text.substring(lineEnd + 1).replace("\r\n", "\n").trimEnd().ifEmpty { null }
    return ServerLogEntry(message = message, trace = trace)
}

private fun clock(seconds: Int): String {
    val hours = seconds / SECONDS_PER_HOUR
    val minutes = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    return "${pad(hours)}:${pad(minutes)}:${pad(seconds % SECONDS_PER_MINUTE)}"
}

private fun pad(value: Int): String = value.toString().padStart(2, '0')

private fun skipFully(input: InputStream, count: Long) {
    var remaining = count
    while (remaining > 0) {
        val skipped = input.skip(remaining)
        if (skipped <= 0) {
            if (input.read() < 0) return
            remaining--
        } else {
            remaining -= skipped
        }
    }
}

private fun readFully(input: InputStream, buffer: ByteArray, length: Int): Int {
    var total = 0
    while (total < length) {
        val read = input.read(buffer, total, length - total)
        if (read < 0) break
        total += read
    }
    return total
}
