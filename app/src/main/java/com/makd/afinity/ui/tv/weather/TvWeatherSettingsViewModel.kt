package com.makd.afinity.ui.tv.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.weather.TemperatureUnit
import com.makd.afinity.data.models.weather.WeatherCity
import com.makd.afinity.data.models.weather.WeatherSettings
import com.makd.afinity.data.repository.weather.WeatherRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SHORTEST_NAME = 2
private val TYPING_PAUSE = 500.milliseconds

sealed interface CitySearch {
    data object Idle : CitySearch

    data object Searching : CitySearch

    data object NothingFound : CitySearch

    data object Failed : CitySearch

    data class Found(val cities: List<WeatherCity>) : CitySearch
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TvWeatherSettingsViewModel @Inject constructor(private val repository: WeatherRepository) :
    ViewModel() {

    val settings: StateFlow<WeatherSettings?> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _cityName = MutableStateFlow("")
    val cityName: StateFlow<String> = _cityName.asStateFlow()

    private val attempt = MutableStateFlow(0)

    val search: StateFlow<CitySearch> =
        combine(_cityName.map { it.trim() }.distinctUntilChanged(), attempt, ::Pair)
            .transformLatest { (name, _) ->
                if (name.length < SHORTEST_NAME) {
                    emit(CitySearch.Idle)
                } else {
                    emit(CitySearch.Searching)
                    delay(TYPING_PAUSE)
                    emit(find(name))
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CitySearch.Idle)

    fun setOn(isOn: Boolean) {
        viewModelScope.launch { repository.setOn(isOn) }
    }

    fun setUnit(unit: TemperatureUnit) {
        viewModelScope.launch { repository.setUnit(unit) }
    }

    fun choose(city: WeatherCity) {
        viewModelScope.launch { repository.setCityAndTurnOn(city) }
    }

    fun typeCityName(name: String) {
        _cityName.value = name
    }

    fun searchAgain() = attempt.update { it + 1 }

    private suspend fun find(name: String): CitySearch =
        repository
            .findCities(name)
            .fold(
                onSuccess = { cities ->
                    if (cities.isEmpty()) CitySearch.NothingFound else CitySearch.Found(cities)
                },
                onFailure = { CitySearch.Failed },
            )
}
