package com.makd.afinity.data.models.audiobookshelf

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AbsChaptersRequest(@SerialName("chapters") val chapters: List<AbsChapterPayload>)

@Serializable
data class AbsChapterPayload(
    @SerialName("title") val title: String,
    @SerialName("start") val start: Double,
    @SerialName("end") val end: Double,
)

@Serializable
data class AbsChaptersUpdateResponse(
    @SerialName("success") val success: Boolean = false,
    @SerialName("updated") val updated: Boolean = false,
)

@Serializable
data class AbsChapterSearchResponse(
    @SerialName("error") val error: String? = null,
    @SerialName("stringKey") val stringKey: String? = null,
    @SerialName("brandIntroDurationMs") val introMs: Long = 0L,
    @SerialName("brandOutroDurationMs") val outroMs: Long = 0L,
    @SerialName("runtimeLengthMs") val runtimeMs: Long = 0L,
    @SerialName("chapters") val chapters: List<AbsFoundChapter> = emptyList(),
)

@Serializable
data class AbsFoundChapter(
    @SerialName("title") val title: String = "",
    @SerialName("startOffsetMs") val startMs: Long = 0L,
    @SerialName("lengthMs") val lengthMs: Long = 0L,
)

data class AbsFoundChapters(
    val introMs: Long,
    val outroMs: Long,
    val runtimeMs: Long,
    val chapters: List<AbsFoundChapter>,
) {
    val hasBranding: Boolean
        get() = introMs > 0L || outroMs > 0L

    fun withoutBranding(): AbsFoundChapters {
        val shifted = chapters.mapIndexed { index, chapter ->
            chapter.copy(
                startMs =
                    if (chapter.startMs < introMs) index * MS_PER_SECOND
                    else chapter.startMs - introMs,
            )
        }
        val lastIsOutro = shifted.lastOrNull()?.let { it.lengthMs <= outroMs } == true
        return copy(
            introMs = 0L,
            outroMs = 0L,
            runtimeMs = runtimeMs - introMs - outroMs,
            chapters = if (lastIsOutro) shifted.dropLast(1) else shifted,
        )
    }

    private companion object {
        const val MS_PER_SECOND = 1000L
    }
}

sealed interface AbsChapterSearchResult {
    data class Found(val chapters: AbsFoundChapters) : AbsChapterSearchResult

    data object NotFound : AbsChapterSearchResult

    data object InvalidAsin : AbsChapterSearchResult
}

fun AbsChapterSearchResponse.toResult(): AbsChapterSearchResult =
    when {
        stringKey == "MessageInvalidAsin" -> AbsChapterSearchResult.InvalidAsin
        error != null || chapters.isEmpty() -> AbsChapterSearchResult.NotFound
        else ->
            AbsChapterSearchResult.Found(
                AbsFoundChapters(
                    introMs = introMs,
                    outroMs = outroMs,
                    runtimeMs = runtimeMs,
                    chapters = chapters,
                ),
            )
    }

enum class AbsChapterSaveResult {
    SAVED,
    UNCHANGED,
    CHANGED_MEANWHILE,
}

data class AbsChapterFile(val title: String, val start: Double)

data class AbsChapterBook(
    val item: AbsEditableItem,
    val duration: Double,
    val chapters: List<BookChapter>,
    val tracks: List<AudioTrack>,
    val files: List<AbsChapterFile>,
)

fun ItemResponse.toChapterBook(): AbsChapterBook? {
    val item = toEditableItem() ?: return null
    val media = media ?: return null
    val tracks = media.tracks.orEmpty().sortedBy { it.startOffset }
    return AbsChapterBook(
        item = item,
        duration = media.duration ?: tracks.sumOf { it.duration },
        chapters = media.chapters.orEmpty(),
        tracks = tracks,
        files =
            tracks.map { track ->
                val fileName = track.metadata?.filename ?: track.title.orEmpty()
                AbsChapterFile(title = fileName.withoutExtension(), start = track.startOffset)
            },
    )
}

private fun String.withoutExtension(): String {
    val dot = lastIndexOf('.')
    return if (dot < 0) this else substring(0, dot)
}

data class AbsDraftChapter(val key: Long, val title: String, val start: Double)

enum class AbsChapterProblem {
    NO_TITLE,
    NOT_AFTER_PREVIOUS,
    PAST_THE_END,
}

object AbsChapterRules {
    const val MAX_ADDED = 150
    private const val SAME_TIME = 0.001
    private const val MATCH_WINDOW_SECONDS = 45L
    private const val START_WEIGHT = 0.85
    private const val TITLE_WEIGHT = 0.15
    private val NUMBER = Regex("\\d+")

    val regions = listOf("US", "CA", "UK", "AU", "FR", "DE", "JP", "IT", "IN", "ES")

    fun draftOf(saved: List<BookChapter>): List<AbsDraftChapter> =
        saved
            .mapIndexed { index, chapter ->
                AbsDraftChapter(
                    key = index.toLong(),
                    title = chapter.title.trim(),
                    start = chapter.start,
                )
            }
            .startingAtZero()

    fun endOf(chapters: List<AbsDraftChapter>, index: Int, duration: Double): Double =
        chapters.getOrNull(index + 1)?.start ?: duration

    fun isDirty(
        chapters: List<AbsDraftChapter>,
        saved: List<BookChapter>,
        duration: Double,
    ): Boolean {
        val before = draftOf(saved)
        if (chapters.size != before.size) return true
        return chapters.indices.any { index ->
            chapters[index].title.trim() != before[index].title ||
                !sameTime(chapters[index].start, before[index].start) ||
                !sameTime(endOf(chapters, index, duration), endOf(before, index, duration))
        }
    }

    fun problems(
        chapters: List<AbsDraftChapter>,
        duration: Double,
    ): Map<Long, AbsChapterProblem> = buildMap {
        chapters.forEachIndexed { index, chapter ->
            val previous = chapters.getOrNull(index - 1)
            val problem =
                when {
                    previous != null && chapter.start <= previous.start ->
                        AbsChapterProblem.NOT_AFTER_PREVIOUS
                    chapter.start >= duration -> AbsChapterProblem.PAST_THE_END
                    chapter.title.isBlank() -> AbsChapterProblem.NO_TITLE
                    else -> null
                }
            if (problem != null) put(chapter.key, problem)
        }
    }

    fun payload(chapters: List<AbsDraftChapter>, duration: Double): List<AbsChapterPayload> =
        chapters.mapIndexed { index, chapter ->
            AbsChapterPayload(
                title = chapter.title.trim(),
                start = chapter.start,
                end = endOf(chapters, index, duration),
            )
        }

    fun chaptersOf(payload: List<AbsChapterPayload>): List<BookChapter> =
        payload.mapIndexed { index, chapter ->
            BookChapter(
                id = index,
                start = chapter.start,
                end = chapter.end,
                title = chapter.title,
            )
        }

    fun isSame(one: List<BookChapter>, other: List<BookChapter>): Boolean =
        one.size == other.size &&
            one.zip(other).all { (before, now) ->
                before.title == now.title &&
                    sameTime(before.start, now.start) &&
                    sameTime(before.end, now.end)
            }

    fun change(
        chapters: List<AbsDraftChapter>,
        key: Long,
        title: String,
        start: Double,
    ): List<AbsDraftChapter> = chapters.mapIndexed { index, chapter ->
        when {
            chapter.key != key -> chapter
            index == 0 -> chapter.copy(title = title.trim())
            else -> chapter.copy(title = title.trim(), start = start)
        }
    }

    fun remove(chapters: List<AbsDraftChapter>, keys: Set<Long>): List<AbsDraftChapter> =
        chapters.filterNot { it.key in keys }.startingAtZero()

    fun insertBelow(chapters: List<AbsDraftChapter>, key: Long): List<AbsDraftChapter> {
        val index = chapters.indexOfFirst { it.key == key }
        if (index < 0) return chapters
        val current = chapters[index]
        val next = chapters.getOrNull(index + 1)
        val start =
            if (next != null && next.start > current.start + 1.0) {
                val middle = floor((current.start + next.start) / 2.0)
                if (middle > current.start) middle else (current.start + next.start) / 2.0
            } else {
                current.start + 1.0
            }
        val inserted = AbsDraftChapter(key = chapters.nextKey(), title = "", start = start)
        return chapters.take(index + 1) + inserted + chapters.drop(index + 1)
    }

    fun shift(
        chapters: List<AbsDraftChapter>,
        seconds: Long,
        keys: Set<Long>,
    ): List<AbsDraftChapter> = chapters.mapIndexed { index, chapter ->
        if (index == 0 || (keys.isNotEmpty() && chapter.key !in keys)) chapter
        else chapter.copy(start = max(0.0, chapter.start + seconds))
    }

    fun addedTitles(title: String, count: Int): List<String> {
        val trimmed = title.trim()
        val amount = count.coerceIn(1, MAX_ADDED)
        val match = NUMBER.find(trimmed)
        val first = match?.value?.toLongOrNull()
        if (match == null || first == null) return List(amount) { trimmed }
        val width = if (match.value.startsWith("0")) match.value.length else 0
        return List(amount) { index ->
            trimmed.replaceRange(match.range, (first + index).toString().padStart(width, '0'))
        }
    }

    fun add(chapters: List<AbsDraftChapter>, title: String, count: Int): List<AbsDraftChapter> {
        val firstStart = chapters.lastOrNull()?.let { it.start + 1.0 } ?: 0.0
        val firstKey = chapters.nextKey()
        return chapters +
            addedTitles(title, count).mapIndexed { index, added ->
                AbsDraftChapter(key = firstKey + index, title = added, start = firstStart + index)
            }
    }

    fun fromFiles(
        files: List<AbsChapterFile>,
        saved: List<BookChapter>,
    ): List<AbsDraftChapter> =
        replaceWith(files.map { Incoming(it.title, it.start) }, saved, keepStarts = false)

    fun fromFound(
        found: AbsFoundChapters,
        saved: List<BookChapter>,
        duration: Double,
        keepStarts: Boolean,
        withoutBranding: Boolean,
    ): List<AbsDraftChapter> {
        val source = if (withoutBranding) found.withoutBranding() else found
        val incoming =
            source.chapters
                .map { Incoming(it.title.trim(), it.startMs / 1000.0) }
                .filter { it.start < duration }
        return replaceWith(incoming, saved, keepStarts)
    }

    private data class Incoming(val title: String, val start: Double)

    private fun replaceWith(
        incoming: List<Incoming>,
        saved: List<BookChapter>,
        keepStarts: Boolean,
    ): List<AbsDraftChapter> {
        val before = draftOf(saved)
        val matches = if (keepStarts) match(before, incoming) else emptyMap()
        return incoming
            .mapIndexed { index, chapter ->
                AbsDraftChapter(
                    key = index.toLong(),
                    title = chapter.title,
                    start = matches[index]?.let { before[it].start } ?: chapter.start,
                )
            }
            .startingAtZero()
    }

    private fun match(
        existing: List<AbsDraftChapter>,
        incoming: List<Incoming>,
    ): Map<Int, Int> {
        val matches = mutableMapOf<Int, Int>()
        var firstFree = 0
        incoming.forEachIndexed { index, chapter ->
            val start = chapter.start.roundToLong()
            val best =
                (firstFree..existing.lastIndex)
                    .filter {
                        abs(existing[it].start.roundToLong() - start) <= MATCH_WINDOW_SECONDS
                    }
                    .minByOrNull { matchCost(existing[it], chapter.title, start) }
            if (best != null) {
                matches[index] = best
                firstFree = best + 1
            }
        }
        return matches
    }

    private fun matchCost(existing: AbsDraftChapter, title: String, start: Long): Double {
        val distance = abs(existing.start.roundToLong() - start).toDouble() / MATCH_WINDOW_SECONDS
        val one = existing.title.trim().lowercase()
        val other = title.trim().lowercase()
        val longest = maxOf(one.length, other.length, 1)
        return START_WEIGHT * distance +
            TITLE_WEIGHT * editDistance(one, other).toDouble() / longest
    }

    private fun editDistance(one: String, other: String): Int {
        if (one == other) return 0
        var previous = IntArray(other.length + 1) { it }
        for (row in 1..one.length) {
            val current = IntArray(other.length + 1)
            current[0] = row
            for (column in 1..other.length) {
                val replaced =
                    previous[column - 1] + if (one[row - 1] == other[column - 1]) 0 else 1
                current[column] = min(replaced, min(previous[column], current[column - 1]) + 1)
            }
            previous = current
        }
        return previous[other.length]
    }

    fun parseTime(text: String): Double? {
        val parts = text.trim().replace(',', '.').split(':')
        if (parts.size > 3) return null
        val whole = parts.dropLast(1).map { part -> part.digitsOrNull() ?: return null }
        val seconds = parts.last().secondsOrNull() ?: return null
        if (parts.size > 1 && seconds >= 60.0) return null
        if (whole.size == 2 && whole[1] >= 60L) return null
        val minutes = whole.fold(0L) { total, part -> total * 60L + part }
        return minutes * 60.0 + seconds
    }

    private fun String.digitsOrNull(): Long? = takeIf {
        it.length in 1..5 && it.all(Char::isAsciiDigit)
    }
        ?.toLong()

    private fun String.secondsOrNull(): Double? {
        val pieces = split('.')
        val valid =
            pieces.size <= 2 &&
                pieces.first().length in 1..7 &&
                pieces.all { piece -> piece.isNotEmpty() && piece.all(Char::isAsciiDigit) }
        return if (valid) toDoubleOrNull() else null
    }

    private fun sameTime(one: Double, other: Double): Boolean = abs(one - other) < SAME_TIME

    private fun List<AbsDraftChapter>.nextKey(): Long = (maxOfOrNull { it.key } ?: -1L) + 1L

    private fun List<AbsDraftChapter>.startingAtZero(): List<AbsDraftChapter> {
        val first = firstOrNull() ?: return this
        return if (first.start == 0.0) this else listOf(first.copy(start = 0.0)) + drop(1)
    }
}

private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'
