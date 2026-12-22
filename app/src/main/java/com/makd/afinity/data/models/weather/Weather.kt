package com.makd.afinity.data.models.weather

import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class WeatherCity(
    val name: String,
    val region: String? = null,
    val country: String? = null,
    val latitude: Double,
    val longitude: Double,
) {
    val fullName: String
        get() =
            listOfNotNull(name, region, country)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
}

@Serializable
data class WeatherReading(
    val city: WeatherCity,
    val celsius: Double,
    val code: Int? = null,
    val isDay: Boolean = true,
    val takenAtMillis: Long,
)

data class WeatherSettings(
    val isOn: Boolean = false,
    val city: WeatherCity? = null,
    val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
)

data class WeatherNow(
    val cityName: String,
    val degrees: Int,
    val condition: WeatherCondition?,
    val isDay: Boolean,
)

enum class TemperatureUnit {
    CELSIUS,
    FAHRENHEIT;

    fun degrees(celsius: Double): Int =
        when (this) {
            CELSIUS -> celsius
            FAHRENHEIT -> celsius * 9 / 5 + 32
        }.roundToInt()
}

enum class WeatherCondition {
    CLEAR,
    MOSTLY_CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    FREEZING_FOG,
    DRIZZLE,
    FREEZING_DRIZZLE,
    LIGHT_RAIN,
    RAIN,
    HEAVY_RAIN,
    FREEZING_RAIN,
    LIGHT_SNOW,
    SNOW,
    HEAVY_SNOW,
    RAIN_SHOWERS,
    SNOW_SHOWERS,
    THUNDERSTORM,
    HEAVY_THUNDERSTORM,
    THUNDERSTORM_WITH_HAIL;

    companion object {
        fun fromCode(code: Int?): WeatherCondition? =
            when (code) {
                0 -> CLEAR
                1 -> MOSTLY_CLEAR
                2 -> PARTLY_CLOUDY
                3 -> CLOUDY
                45 -> FOG
                48 -> FREEZING_FOG
                51,
                53,
                55 -> DRIZZLE
                56,
                57 -> FREEZING_DRIZZLE
                61 -> LIGHT_RAIN
                63 -> RAIN
                65 -> HEAVY_RAIN
                66,
                67 -> FREEZING_RAIN
                71,
                77 -> LIGHT_SNOW
                73 -> SNOW
                75 -> HEAVY_SNOW
                80,
                81,
                82 -> RAIN_SHOWERS
                85,
                86 -> SNOW_SHOWERS
                95 -> THUNDERSTORM
                97 -> HEAVY_THUNDERSTORM
                96,
                99 -> THUNDERSTORM_WITH_HAIL
                else -> null
            }
    }
}
