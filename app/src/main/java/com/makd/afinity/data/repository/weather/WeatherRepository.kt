package com.makd.afinity.data.repository.weather

import com.makd.afinity.data.models.weather.TemperatureUnit
import com.makd.afinity.data.models.weather.WeatherCity
import com.makd.afinity.data.models.weather.WeatherNow
import com.makd.afinity.data.models.weather.WeatherSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface WeatherRepository {

    val settings: Flow<WeatherSettings>

    val weather: StateFlow<WeatherNow?>

    suspend fun setOn(isOn: Boolean)

    suspend fun setCityAndTurnOn(city: WeatherCity)

    suspend fun setUnit(unit: TemperatureUnit)

    suspend fun findCities(name: String): Result<List<WeatherCity>>
}
