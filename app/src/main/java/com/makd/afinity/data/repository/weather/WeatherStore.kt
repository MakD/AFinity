package com.makd.afinity.data.repository.weather

import androidx.core.text.util.LocalePreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.makd.afinity.data.models.weather.TemperatureUnit
import com.makd.afinity.data.models.weather.WeatherCity
import com.makd.afinity.data.models.weather.WeatherReading
import com.makd.afinity.data.models.weather.WeatherSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Singleton
class WeatherStore @Inject constructor(private val dataStore: DataStore<Preferences>) {

    private val json = Json { ignoreUnknownKeys = true }

    val settings: Flow<WeatherSettings> =
        dataStore.data
            .map { prefs ->
                WeatherSettings(
                    isOn = prefs[KEY_ON] ?: false,
                    city = decode<WeatherCity>(prefs[KEY_CITY]),
                    unit =
                        TemperatureUnit.entries.firstOrNull { it.name == prefs[KEY_UNIT] }
                            ?: unitOfThisRegion(),
                )
            }
            .distinctUntilChanged()

    suspend fun setOn(isOn: Boolean) {
        dataStore.edit { it[KEY_ON] = isOn }
    }

    suspend fun setCityAndTurnOn(city: WeatherCity) {
        dataStore.edit {
            it[KEY_CITY] = json.encodeToString(city)
            it[KEY_ON] = true
        }
    }

    suspend fun setUnit(unit: TemperatureUnit) {
        dataStore.edit { it[KEY_UNIT] = unit.name }
    }

    suspend fun lastReading(): WeatherReading? =
        decode<WeatherReading>(dataStore.data.first()[KEY_READING])

    suspend fun saveReading(reading: WeatherReading) {
        dataStore.edit { it[KEY_READING] = json.encodeToString(reading) }
    }

    private inline fun <reified T> decode(text: String?): T? =
        try {
            text?.let { json.decodeFromString<T>(it) }
        } catch (_: SerializationException) {
            null
        }

    private fun unitOfThisRegion(): TemperatureUnit =
        if (
            LocalePreferences.getTemperatureUnit() == LocalePreferences.TemperatureUnit.FAHRENHEIT
        ) {
            TemperatureUnit.FAHRENHEIT
        } else {
            TemperatureUnit.CELSIUS
        }

    private companion object {
        val KEY_ON = booleanPreferencesKey("tv_weather_on")
        val KEY_CITY = stringPreferencesKey("tv_weather_city")
        val KEY_UNIT = stringPreferencesKey("tv_weather_unit")
        val KEY_READING = stringPreferencesKey("tv_weather_reading")
    }
}
