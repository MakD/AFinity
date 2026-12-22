package com.makd.afinity.ui.tv.weather

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.weather.WeatherNow
import com.makd.afinity.ui.tv.apps.LocalIsTvHomeScreen

@Composable
internal fun TvWeather(modifier: Modifier = Modifier) {
    if (LocalIsTvHomeScreen.current) CurrentWeather(modifier)
}

@Composable
private fun CurrentWeather(modifier: Modifier, viewModel: TvWeatherViewModel = hiltViewModel()) {
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    weather?.let { WeatherLabel(weather = it, modifier = modifier) }
}

@Composable
private fun WeatherLabel(weather: WeatherNow, modifier: Modifier) {
    val degrees = stringResource(R.string.weather_degrees, weather.degrees)
    val spoken =
        listOfNotNull(
                weather.condition?.let { stringResource(it.labelRes) },
                degrees,
                weather.cityName,
            )
            .joinToString(", ")

    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        weather.condition?.let { condition ->
            Image(
                painter = painterResource(condition.iconRes(weather.isDay)),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = degrees,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
