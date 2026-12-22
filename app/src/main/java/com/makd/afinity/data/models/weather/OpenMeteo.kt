package com.makd.afinity.data.models.weather

import kotlin.math.roundToLong
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class OpenMeteoCities(val results: List<OpenMeteoCity> = emptyList())

@Serializable
data class OpenMeteoCity(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    @SerialName("admin1") val region: String? = null,
    val country: String? = null,
)

@Serializable data class OpenMeteoForecast(val current: OpenMeteoCurrent? = null)

@Serializable
data class OpenMeteoCurrent(
    @SerialName("temperature_2m") val celsius: Double? = null,
    @SerialName("weather_code") val code: Int? = null,
    @SerialName("is_day") val isDay: Int? = null,
)

fun OpenMeteoCity.toWeatherCity(): WeatherCity =
    WeatherCity(
        name = name,
        region = region,
        country = country,
        latitude = latitude.toCityPrecision(),
        longitude = longitude.toCityPrecision(),
    )

fun OpenMeteoForecast.toReading(city: WeatherCity, nowMillis: Long): WeatherReading? {
    val celsius = current?.celsius ?: return null
    return WeatherReading(
        city = city,
        celsius = celsius,
        code = current.code,
        isDay = current.isDay != 0,
        takenAtMillis = nowMillis,
    )
}

private fun Double.toCityPrecision(): Double = (this * 100).roundToLong() / 100.0
