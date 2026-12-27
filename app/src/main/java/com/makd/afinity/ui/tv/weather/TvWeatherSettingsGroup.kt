package com.makd.afinity.ui.tv.weather

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.weather.TemperatureUnit
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsPickerItem
import com.makd.afinity.ui.components.SettingsSwitchItem

@Composable
internal fun TvWeatherSettingsGroup(
    onChooseCity: () -> Unit,
    viewModel: TvWeatherSettingsViewModel = hiltViewModel(),
) {
    val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return
    val city = settings.city

    Column {
        SettingsGroup(title = stringResource(R.string.tv_weather_group)) {
            SettingsSwitchItem(
                icon = painterResource(R.drawable.ic_cloud),
                title = stringResource(R.string.tv_weather_show),
                subtitle = stringResource(R.string.tv_weather_show_summary),
                checked = settings.isOn && city != null,
                onCheckedChange = { isOn ->
                    if (isOn && city == null) onChooseCity() else viewModel.setOn(isOn)
                },
            )
            if (settings.isOn && city != null) {
                SettingsDivider()
                SettingsItem(
                    icon = painterResource(R.drawable.ic_map_pin),
                    title = stringResource(R.string.tv_weather_city),
                    subtitle = city.fullName,
                    onClick = onChooseCity,
                )
                SettingsDivider()
                SettingsPickerItem(
                    title = stringResource(R.string.tv_weather_unit),
                    icon = painterResource(R.drawable.ic_temperature),
                    selectedOption = settings.unit,
                    options = TemperatureUnit.entries,
                    labelProvider = { stringResource(it.labelRes) },
                    onValueChange = viewModel::setUnit,
                )
            }
        }
        OpenMeteoNote(R.string.tv_weather_source)
    }
}

@Composable
internal fun OpenMeteoNote(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 8.dp),
    )
}

@get:StringRes
private val TemperatureUnit.labelRes: Int
    get() =
        when (this) {
            TemperatureUnit.CELSIUS -> R.string.tv_weather_unit_celsius
            TemperatureUnit.FAHRENHEIT -> R.string.tv_weather_unit_fahrenheit
        }
