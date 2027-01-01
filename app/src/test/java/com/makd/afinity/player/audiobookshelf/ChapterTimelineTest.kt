package com.makd.afinity.player.audiobookshelf

import com.makd.afinity.data.models.audiobookshelf.BookChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterTimelineTest {

    private val chapters =
        listOf(
            BookChapter(id = 0, start = 0.0, end = 100.4567, title = "One"),
            BookChapter(id = 1, start = 100.4567, end = 300.0, title = "Two"),
            BookChapter(id = 2, start = 300.0, end = 450.0, title = "Three"),
        )

    @Test
    fun positionAndLengthAreThoseOfTheChapter() {
        val window = chapters.windowAt(350.0)!!
        assertEquals(150_000L, window.durationMs)
        assertEquals(50_000L, window.positionMsAt(350.0))
        assertEquals(350.0, window.secondsAt(50_000L), 0.0001)
    }

    @Test
    fun aSeekToAChapterStartLandsInThatChapter() {
        assertEquals(1, chapters.indexAt(100.456))
        assertEquals(0L, chapters.windowAt(100.456)!!.positionMsAt(100.456))
        assertEquals(0, chapters.indexAt(100.44))
    }

    @Test
    fun previousRestartsTheChapterThenGoesBack() {
        assertEquals(300.0, chapters.windowAt(320.0)!!.previousTarget(320.0, 3_000L), 0.0)
        assertEquals(100.4567, chapters.windowAt(302.0)!!.previousTarget(302.0, 3_000L), 0.0)
        assertEquals(0.0, chapters.windowAt(1.0)!!.previousTarget(1.0, 3_000L), 0.0)
    }

    @Test
    fun theLastChapterHasNoNext() {
        assertEquals(300.0, chapters.windowAt(200.0)!!.nextStart!!, 0.0)
        assertNull(chapters.windowAt(400.0)!!.nextStart)
    }

    @Test
    fun aDragStaysInsideTheChapter() {
        val window = chapters.windowAt(200.0)!!
        assertEquals(300.0, window.secondsAt(999_999L), 0.0)
        assertEquals(100.4567, window.secondsAt(-5L), 0.0)
    }

    @Test
    fun outsideEveryChapterThereIsNoWindow() {
        assertNull(chapters.windowAt(450.0))
        assertNull(emptyList<BookChapter>().windowAt(10.0))
    }
}
