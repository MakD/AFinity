package com.makd.afinity.ui.tv.weather

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.weather.TemperatureUnit
import com.makd.afinity.ui.components.EndAlignedDropdownMenu
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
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
                UnitItem(unit = settings.unit, onUnitChange = viewModel::setUnit)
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

@Composable
private fun UnitItem(unit: TemperatureUnit, onUnitChange: (TemperatureUnit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        SettingsItem(
            icon = painterResource(R.drawable.ic_temperature),
            title = stringResource(R.string.tv_weather_unit),
            subtitle = stringResource(unit.labelRes),
            onClick = { expanded = true },
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            },
        )
        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            TemperatureUnit.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.labelRes)) },
                    onClick = {
                        onUnitChange(option)
                        expanded = false
                    },
                    leadingIcon =
                        if (option == unit) {
                            {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@get:StringRes
private val TemperatureUnit.labelRes: Int
    get() =
        when (this) {
            TemperatureUnit.CELSIUS -> R.string.tv_weather_unit_celsius
            TemperatureUnit.FAHRENHEIT -> R.string.tv_weather_unit_fahrenheit
        }
