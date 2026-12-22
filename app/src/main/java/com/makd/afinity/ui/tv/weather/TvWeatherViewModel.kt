package com.makd.afinity.ui.tv.weather

import androidx.lifecycle.ViewModel
import com.makd.afinity.data.models.weather.WeatherNow
import com.makd.afinity.data.repository.weather.WeatherRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class TvWeatherViewModel @Inject constructor(repository: WeatherRepository) : ViewModel() {
    val weather: StateFlow<WeatherNow?> = repository.weather
}
