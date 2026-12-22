package com.makd.afinity.data.models.weather

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val london = WeatherCity("London", "England", "United Kingdom", 51.51, -0.13)

    @Test
    fun everyDocumentedCodeHasACondition() {
        val codes =
            listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67) +
                listOf(71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 97, 99)

        codes.forEach { assertNotNull("code $it", WeatherCondition.fromCode(it)) }
        assertEquals(
            WeatherCondition.entries.toSet(),
            codes.map { WeatherCondition.fromCode(it) }.toSet(),
        )
    }

    @Test
    fun unknownCodeHasNoCondition() {
        assertNull(WeatherCondition.fromCode(42))
        assertNull(WeatherCondition.fromCode(null))
    }

    @Test
    fun degreesAreRoundedWithoutMinusZero() {
        assertEquals("0", TemperatureUnit.CELSIUS.degrees(-0.4).toString())
        assertEquals(-1, TemperatureUnit.CELSIUS.degrees(-0.6))
        assertEquals(24, TemperatureUnit.CELSIUS.degrees(23.5))
        assertEquals(32, TemperatureUnit.FAHRENHEIT.degrees(0.0))
        assertEquals(-40, TemperatureUnit.FAHRENHEIT.degrees(-40.0))
    }

    @Test
    fun cityKeepsOnlyARoughLocation() {
        val found =
            json
                .decodeFromString<OpenMeteoCities>(
                    """{"results":[{"id":1,"name":"London","latitude":51.50853,"longitude":-0.12574,"admin1":"England","country":"United Kingdom"}]}""",
                )
                .results
                .single()
                .toWeatherCity()

        assertEquals(london, found)
        assertEquals("London, England, United Kingdom", found.fullName)
    }

    @Test
    fun repeatedNamesAreShownOnce() {
        assertEquals(
            "Luxembourg",
            WeatherCity("Luxembourg", "Luxembourg", "Luxembourg", 49.61, 6.13).fullName,
        )
        assertEquals("Atlantis", WeatherCity("Atlantis", null, "", 0.0, 0.0).fullName)
    }

    @Test
    fun noCityFoundIsAnEmptyList() {
        assertTrue(
            json
                .decodeFromString<OpenMeteoCities>("""{"generationtime_ms":0.5}""")
                .results
                .isEmpty(),
        )
    }

    @Test
    fun readingNeedsATemperatureButNoCode() {
        val night =
            json.decodeFromString<OpenMeteoForecast>(
                """{"current":{"temperature_2m":7.8,"weather_code":3,"is_day":0}}""",
            )
        val noCode =
            json.decodeFromString<OpenMeteoForecast>("""{"current":{"temperature_2m":7.8}}""")

        assertFalse(checkNotNull(night.toReading(london, 5L)).isDay)
        assertNull(checkNotNull(noCode.toReading(london, 5L)).code)
        assertNull(json.decodeFromString<OpenMeteoForecast>("{}").toReading(london, 5L))
        assertNull(
            json
                .decodeFromString<OpenMeteoForecast>("""{"current":{"weather_code":3}}""")
                .toReading(london, 5L),
        )
    }
}
