package com.makd.afinity.player.audiobookshelf

import com.makd.afinity.data.models.audiobookshelf.BookChapter
import kotlin.math.roundToLong

private const val CHAPTER_EDGE_SECONDS = 0.002

internal data class ChapterWindow(
    val start: Double,
    val end: Double,
    val previousStart: Double?,
    val nextStart: Double?,
) {
    val durationMs: Long
        get() = ((end - start) * 1000).roundToLong()

    fun positionMsAt(positionSeconds: Double): Long =
        ((positionSeconds - start) * 1000).roundToLong().coerceIn(0L, durationMs)

    fun secondsAt(positionMs: Long): Double = (start + positionMs / 1000.0).coerceIn(start, end)

    fun previousTarget(positionSeconds: Double, restartAfterMs: Long): Double =
        previousStart?.takeIf { positionMsAt(positionSeconds) <= restartAfterMs } ?: start
}

internal fun List<BookChapter>.indexAt(positionSeconds: Double): Int {
    val position = positionSeconds + CHAPTER_EDGE_SECONDS
    return indexOfFirst { position >= it.start && position < it.end }
}

internal fun List<BookChapter>.windowAt(positionSeconds: Double): ChapterWindow? {
    val index = indexAt(positionSeconds)
    val chapter = getOrNull(index) ?: return null
    return ChapterWindow(
        start = chapter.start,
        end = chapter.end,
        previousStart = getOrNull(index - 1)?.start,
        nextStart = getOrNull(index + 1)?.start,
    )
}
