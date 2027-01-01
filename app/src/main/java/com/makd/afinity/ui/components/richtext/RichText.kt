package com.makd.afinity.ui.components.richtext

sealed interface RichMark {
    data object Bold : RichMark

    data object Italic : RichMark

    data object Strikethrough : RichMark

    data class Link(val url: String) : RichMark
}

enum class RichLine {
    PARAGRAPH,
    BULLET,
    NUMBER,
}

data class RichRange(val mark: RichMark, val start: Int, val end: Int)

data class RichText(
    val text: String = "",
    val ranges: List<RichRange> = emptyList(),
    val lines: List<RichLine> = List(text.count { it == '\n' } + 1) { RichLine.PARAGRAPH },
) {
    val isBlank: Boolean
        get() = text.isBlank()

    fun lineIndexAt(offset: Int): Int = text.substring(0, offset).count { it == '\n' }

    fun marksAt(index: Int): Set<RichMark> =
        ranges.filter { index >= it.start && index < it.end }.mapTo(mutableSetOf()) { it.mark }

    fun marksIn(start: Int, end: Int): Set<RichMark> {
        val offsets = (start until end).filter { text[it] != '\n' }
        if (offsets.isEmpty()) return emptySet()
        return ranges
            .groupBy { it.mark }
            .filterValues { covering ->
                offsets.all { offset -> covering.any { offset >= it.start && offset < it.end } }
            }
            .keys
    }

    fun marksForTypingAt(offset: Int): Set<RichMark> {
        if (offset == 0) return emptySet()
        val before = marksAt(offset - 1)
        val after = if (offset < text.length) marksAt(offset) else emptySet()
        return before.filterTo(mutableSetOf()) { it !is RichMark.Link || it in after }
    }

    fun linkAround(start: Int, end: Int): RichRange? = ranges.firstOrNull { range ->
        range.mark is RichMark.Link &&
            if (start == end) start in range.start..range.end
            else range.start < end && range.end > start
    }

    fun replace(start: Int, end: Int, inserted: String, marks: Set<RichMark>): RichText {
        val shift = inserted.length - (end - start)
        val kept = ranges.flatMap { range ->
            listOf(
                range.copy(end = minOf(range.end, start)),
                range.copy(start = maxOf(range.start, end) + shift, end = range.end + shift),
            )
        }
        val added = marks.map { RichRange(it, start, start + inserted.length) }
        val firstLine = lineIndexAt(start)
        val lastLine = lineIndexAt(end)
        return RichText(
            text = text.replaceRange(start, end, inserted),
            ranges = (kept + added).merged(),
            lines =
                lines.take(firstLine) +
                    List(inserted.count { it == '\n' } + 1) { lines[firstLine] } +
                    lines.drop(lastLine + 1),
        )
    }

    fun withMark(mark: RichMark, start: Int, end: Int): RichText {
        val base = if (mark is RichMark.Link) withoutLinks(start, end) else this
        return base.copy(ranges = (base.ranges + RichRange(mark, start, end)).merged())
    }

    fun withoutMark(mark: RichMark, start: Int, end: Int): RichText =
        without(start, end) { it == mark }

    fun withoutLinks(start: Int, end: Int): RichText = without(start, end) { it is RichMark.Link }

    fun toggleLines(kind: RichLine, start: Int, end: Int): RichText {
        val touched = linesIn(start, end)
        val newKind = if (touched.all { lines[it] == kind }) RichLine.PARAGRAPH else kind
        return copy(
            lines = lines.mapIndexed { index, line -> if (index in touched) newKind else line },
        )
    }

    fun commonLine(start: Int, end: Int): RichLine? =
        linesIn(start, end).map { lines[it] }.distinct().singleOrNull()

    private fun linesIn(start: Int, end: Int): List<Int> {
        val first = lineIndexAt(start)
        val endsAtLineStart = end > start && text[end - 1] == '\n'
        val last = lineIndexAt(if (endsAtLineStart) end - 1 else end)
        val all = (first..last).toList()
        val texts = text.split('\n')
        return all.filter { texts[it].isNotBlank() }.ifEmpty { all }
    }

    private fun without(start: Int, end: Int, matches: (RichMark) -> Boolean): RichText =
        copy(
            ranges =
                ranges
                    .flatMap { range ->
                        if (!matches(range.mark)) {
                            listOf(range)
                        } else {
                            listOf(
                                range.copy(end = minOf(range.end, start)),
                                range.copy(start = maxOf(range.start, end)),
                            )
                        }
                    }
                    .merged(),
        )
}

internal fun List<RichRange>.merged(): List<RichRange> = filter {
    it.start < it.end
}
    .groupBy { it.mark }
    .flatMap { (_, ranges) ->
        ranges
            .sortedBy { it.start }
            .fold(emptyList<RichRange>()) { done, range ->
                val last = done.lastOrNull()
                if (last != null && range.start <= last.end) {
                    done.dropLast(1) + last.copy(end = maxOf(last.end, range.end))
                } else {
                    done + range
                }
            }
    }
    .sortedWith(compareBy({ it.start }, { it.end }, { it.mark.order }))

internal val RichMark.order: Int
    get() =
        when (this) {
            is RichMark.Link -> 0
            RichMark.Bold -> 1
            RichMark.Italic -> 2
            RichMark.Strikethrough -> 3
        }

fun RichText.afterTyping(
    newText: String,
    newCursor: Int,
    oldStart: Int,
    oldEnd: Int,
    typingMarks: Set<RichMark>?,
): RichText {
    var suffix = text.commonSuffixWith(newText).length.coerceAtMost(newText.length - newCursor)
    val shorter = minOf(text.length, newText.length)
    suffix = suffix.coerceAtMost(shorter)
    val prefix = text.commonPrefixWith(newText).length.coerceAtMost(shorter - suffix)
    var end = text.length - suffix
    var newEnd = newText.length - suffix
    if (end > prefix && newEnd > prefix) {
        val same =
            text.substring(prefix, end).commonSuffixWith(newText.substring(prefix, newEnd)).length
        end -= same
        newEnd -= same
    }
    val inserted = newText.substring(prefix, newEnd)

    val lineIndex = lineIndexAt(prefix)
    if (inserted == "\n" && end == prefix && isEmptyListLine(lineIndex)) {
        return withLine(lineIndex, RichLine.PARAGRAPH)
    }
    val removesLineStart =
        inserted.isEmpty() &&
            end - prefix == 1 &&
            text[prefix] == '\n' &&
            oldStart == oldEnd &&
            oldEnd == end
    if (removesLineStart && lines[lineIndex + 1] != RichLine.PARAGRAPH) {
        return withLine(lineIndex + 1, RichLine.PARAGRAPH)
    }

    val marks = typingMarks ?: if (end > prefix) marksAt(prefix) else marksForTypingAt(prefix)
    return replace(prefix, end, inserted, marks)
}

internal fun RichText.withText(newText: String): RichText {
    val start = text.commonPrefixWith(newText).length
    val rest = minOf(text.length, newText.length) - start
    val same = text.commonSuffixWith(newText).length.coerceAtMost(rest)
    return replace(
        start = start,
        end = text.length - same,
        inserted = newText.substring(start, newText.length - same),
        marks = marksForTypingAt(start),
    )
}

private fun RichText.isEmptyListLine(index: Int): Boolean =
    lines[index] != RichLine.PARAGRAPH && text.split('\n')[index].isEmpty()

private fun RichText.withLine(index: Int, kind: RichLine): RichText =
    copy(lines = lines.toMutableList().also { it[index] = kind })

fun linkAddressOrNull(input: String): String? {
    val address = input.trim()
    val hasScheme =
        listOf("http://", "https://", "mailto:").any { address.startsWith(it, ignoreCase = true) }
    return when {
        address.isEmpty() || address.any { it.isWhitespace() } -> null
        hasScheme -> address
        "://" in address -> null
        '@' in address && '/' !in address -> "mailto:$address"
        else -> "https://$address"
    }
}
