package com.makd.afinity.data.repository.weather

import com.makd.afinity.data.models.weather.TemperatureUnit
import com.makd.afinity.data.models.weather.WeatherCity
import com.makd.afinity.data.models.weather.WeatherCondition
import com.makd.afinity.data.models.weather.WeatherNow
import com.makd.afinity.data.models.weather.WeatherReading
import com.makd.afinity.data.models.weather.WeatherSettings
import com.makd.afinity.data.models.weather.toReading
import com.makd.afinity.data.models.weather.toWeatherCity
import com.makd.afinity.data.network.OpenMeteoApiService
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.util.NetworkConnectivityMonitor
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import timber.log.Timber

private const val KEEP_WATCHING_MILLIS = 5_000L
private const val MAX_CITIES = 8

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class OpenMeteoWeatherRepository
@Inject
constructor(
    private val api: OpenMeteoApiService,
    private val store: WeatherStore,
    networkMonitor: NetworkConnectivityMonitor,
    preferencesRepository: PreferencesRepository,
    @ApplicationScope scope: CoroutineScope,
) : WeatherRepository {

    override val settings: Flow<WeatherSettings> = store.settings

    private val shownCity: Flow<WeatherCity?> =
        store.settings
            .map { settings -> settings.city.takeIf { settings.isOn } }
            .distinctUntilChanged()

    private val mayLoad: Flow<Boolean> =
        combine(
                networkMonitor.isNetworkAvailable,
                preferencesRepository.getOfflineModeFlow(),
            ) { hasNetwork, isOfflineMode ->
                hasNetwork && !isOfflineMode
            }
            .distinctUntilChanged()

    override val weather: StateFlow<WeatherNow?> =
        combine(
                combine(shownCity, mayLoad, ::Pair).flatMapLatest { (city, mayLoad) ->
                    if (city == null) flowOf(null) else readings(city, mayLoad)
                },
                store.settings,
            ) { reading, settings ->
                reading?.toWeatherNow(settings.unit)
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(KEEP_WATCHING_MILLIS), null)

    override suspend fun setOn(isOn: Boolean) = store.setOn(isOn)

    override suspend fun setCityAndTurnOn(city: WeatherCity) = store.setCityAndTurnOn(city)

    override suspend fun setUnit(unit: TemperatureUnit) = store.setUnit(unit)

    override suspend fun findCities(name: String): Result<List<WeatherCity>> =
        ask("City search") {
            api.findCities(name, Locale.getDefault().language, MAX_CITIES).results.map {
                it.toWeatherCity()
            }
        }

    private fun readings(city: WeatherCity, mayLoad: Boolean): Flow<WeatherReading?> = flow {
        var reading = store.lastReading()?.takeIf { it.city == city }
        var failures = 0
        while (true) {
            val now = System.currentTimeMillis()
            emit(reading?.takeIf { it.isRecent(now) })
            if (!mayLoad) {
                delay(LONGEST_RETRY)
                continue
            }
            delay(waitBeforeLoading(reading, failures, now))
            val loaded = load(city)
            if (loaded == null) {
                failures++
            } else {
                failures = 0
                reading = loaded
                store.saveReading(loaded)
            }
        }
    }

    private suspend fun load(city: WeatherCity): WeatherReading? =
        ask("Weather") { api.getCurrentWeather(city.latitude, city.longitude) }
            .getOrNull()
            ?.toReading(city, System.currentTimeMillis())

    private suspend fun <T> ask(what: String, request: suspend () -> T): Result<T> =
        try {
            Result.success(request())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w("$what failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        }

    private fun WeatherReading.toWeatherNow(unit: TemperatureUnit): WeatherNow =
        WeatherNow(
            cityName = city.name,
            degrees = unit.degrees(celsius),
            condition = WeatherCondition.fromCode(code),
            isDay = isDay,
        )
}
