package com.makd.afinity.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderScrubberMappingTest {

    private val width = 1000f
    private val radius = 30f

    @Test
    fun fingerPastEitherEndMapsToExactEnds() {
        assertEquals(0f, scrubValueAt(-50f, width, radius, rtl = false), 0f)
        assertEquals(0f, scrubValueAt(radius, width, radius, rtl = false), 0f)
        assertEquals(1f, scrubValueAt(width - radius, width, radius, rtl = false), 0f)
        assertEquals(1f, scrubValueAt(width + 80f, width, radius, rtl = false), 0f)
        assertEquals(0.5f, scrubValueAt(width / 2, width, radius, rtl = false), 1e-6f)
    }

    @Test
    fun rightToLeftMirrorsTheTrack() {
        assertEquals(1f, scrubValueAt(0f, width, radius, rtl = true), 0f)
        assertEquals(0f, scrubValueAt(width, width, radius, rtl = true), 0f)
    }

    @Test
    fun endsMapToFirstAndLastPage() {
        for (count in listOf(2, 3, 100, 302, 320)) {
            assertEquals(0, scrubPage(0f, count))
            assertEquals(count - 1, scrubPage(1f, count))
            assertEquals(count - 1, scrubPage(scrubValueAt(width, width, radius, false), count))
            assertEquals(0, scrubPage(scrubValueAt(0f, width, radius, false), count))
        }
        assertEquals(0, scrubPage(1f, 1))
    }

    @Test
    fun pageAndFractionRoundTrip() {
        for (count in listOf(2, 100, 320)) {
            for (page in 0 until count) {
                assertEquals(page, scrubPage(scrubFraction(page, count), count))
            }
        }
        assertEquals(0f, scrubFraction(0, 1), 0f)
    }

    @Test
    fun continuousReaderKeepsSeekTargetNearTheEnd() {
        assertEquals(315, scrollReaderPage(312, 319, false, 320, seekedPage = 315))
        assertEquals(319, scrollReaderPage(312, 319, false, 320, seekedPage = null))
        assertEquals(150, scrollReaderPage(150, 151, true, 320, seekedPage = null))
        assertEquals(40, scrollReaderPage(40, 41, true, 320, seekedPage = 315))
        assertEquals(0, scrollReaderPage(0, 1, true, 320, seekedPage = 0))
    }
}
