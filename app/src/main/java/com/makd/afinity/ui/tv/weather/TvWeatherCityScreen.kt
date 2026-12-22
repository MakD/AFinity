package com.makd.afinity.ui.tv.weather

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.weather.WeatherCity
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.settings.appearance.AppearanceSettingsLayout
import com.makd.afinity.ui.utils.rememberHideKeyboard
import com.makd.afinity.ui.utils.requestFocusWhenReady

@Composable
internal fun TvWeatherCityScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TvWeatherSettingsViewModel = hiltViewModel(),
) {
    val cityName by viewModel.cityName.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val fieldFocus = remember { FocusRequester() }
    val hideKeyboard = rememberHideKeyboard()
    val close = {
        viewModel.typeCityName("")
        onBackClick()
    }

    BackHandler(onBack = close)
    LaunchedEffect(Unit) { fieldFocus.requestFocusWhenReady() }

    AppearanceSettingsLayout(
        onBackClick = close,
        modifier = modifier,
        showBackButton = false,
        title = stringResource(R.string.tv_weather_city_title),
    ) {
        item(key = "name") {
            Column {
                AfinityTextField(
                    value = cityName,
                    onValueChange = viewModel::typeCityName,
                    label = stringResource(R.string.tv_weather_city),
                    leadingIcon = painterResource(R.drawable.ic_search),
                    keyboardOptions =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Search,
                        ),
                    keyboardActions = KeyboardActions(onSearch = { hideKeyboard() }),
                    keyboardOnFocus = true,
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .focusRequester(fieldFocus),
                )
                OpenMeteoNote(R.string.tv_weather_city_note)
            }
        }
        item(key = "cities") {
            SearchResult(
                search = search,
                onChoose = { city ->
                    viewModel.choose(city)
                    close()
                },
                onRetry = viewModel::searchAgain,
            )
        }
    }
}

@Composable
private fun SearchResult(
    search: CitySearch,
    onChoose: (WeatherCity) -> Unit,
    onRetry: () -> Unit,
) {
    when (search) {
        CitySearch.Idle -> Unit
        CitySearch.Searching ->
            SettingsGroup {
                SettingsItem(title = stringResource(R.string.tv_weather_city_searching))
            }
        CitySearch.NothingFound ->
            SettingsGroup {
                SettingsItem(
                    title = stringResource(R.string.tv_weather_city_none),
                    subtitle = stringResource(R.string.tv_weather_city_none_message),
                )
            }
        CitySearch.Failed ->
            SettingsGroup {
                SettingsItem(
                    icon = painterResource(R.drawable.ic_refresh),
                    title = stringResource(R.string.action_retry),
                    subtitle = stringResource(R.string.tv_weather_city_failed),
                    onClick = onRetry,
                )
            }
        is CitySearch.Found ->
            SettingsGroup {
                search.cities.forEachIndexed { index, city ->
                    if (index > 0) SettingsDivider()
                    SettingsItem(
                        icon = painterResource(R.drawable.ic_map_pin),
                        title = city.fullName,
                        onClick = { onChoose(city) },
                    )
                }
            }
    }
}
