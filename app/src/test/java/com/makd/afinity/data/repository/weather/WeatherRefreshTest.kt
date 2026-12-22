package com.makd.afinity.data.repository.weather

import com.makd.afinity.data.models.weather.WeatherCity
import com.makd.afinity.data.models.weather.WeatherReading
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherRefreshTest {

    private val now = 1_800_000_000_000L

    private fun readingFrom(age: Duration) =
        WeatherReading(
            city = WeatherCity("London", latitude = 51.51, longitude = -0.13),
            celsius = 8.0,
            takenAtMillis = now - age.inWholeMilliseconds,
        )

    @Test
    fun loadsStraightAwayWithoutAReading() {
        assertEquals(Duration.ZERO, waitBeforeLoading(null, 0, now))
    }

    @Test
    fun freshReadingIsKeptForHalfAnHour() {
        assertEquals(20.minutes, waitBeforeLoading(readingFrom(10.minutes), 0, now))
        assertEquals(Duration.ZERO, waitBeforeLoading(readingFrom(45.minutes), 0, now))
    }

    @Test
    fun failuresWaitLongerEachTime() {
        val waits = (1..5).map { waitBeforeLoading(readingFrom(1.hours), it, now) }

        assertEquals(listOf(2.minutes, 5.minutes, 15.minutes, 15.minutes, 15.minutes), waits)
    }

    @Test
    fun oldReadingIsHidden() {
        assertTrue(readingFrom(179.minutes).isRecent(now))
        assertFalse(readingFrom(3.hours).isRecent(now))
    }

    @Test
    fun readingFromTheFutureIsReplaced() {
        assertFalse(readingFrom((-10).hours).isRecent(now))
        assertEquals(Duration.ZERO, waitBeforeLoading(readingFrom((-10).hours), 0, now))
    }
}
