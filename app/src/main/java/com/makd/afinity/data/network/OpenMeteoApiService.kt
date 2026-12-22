package com.makd.afinity.data.network

import com.makd.afinity.data.models.weather.OpenMeteoCities
import com.makd.afinity.data.models.weather.OpenMeteoForecast
import retrofit2.http.GET
import retrofit2.http.Query

interface OpenMeteoApiService {
    @GET("https://geocoding-api.open-meteo.com/v1/search")
    suspend fun findCities(
        @Query("name") name: String,
        @Query("language") language: String,
        @Query("count") count: Int,
    ): OpenMeteoCities

    @GET("v1/forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") fields: String = "temperature_2m,weather_code,is_day",
        @Query("timezone") timezone: String = "auto",
    ): OpenMeteoForecast

    companion object {
        const val BASE_URL = "https://api.open-meteo.com/"
    }
}
