package com.makd.afinity.ui.tv.homebutton

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.homebutton.HomeButtonHelper
import com.makd.afinity.homebutton.HomeButtonState
import com.makd.afinity.ui.components.SETTINGS_TEXT_START_PADDING
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.settings.appearance.AppearanceSettingsLayout
import com.makd.afinity.ui.tv.weather.TvWeatherCityScreen
import com.makd.afinity.ui.tv.weather.TvWeatherSettingsGroup
import com.makd.afinity.ui.utils.requestFocusWhenReady
import com.makd.afinity.ui.utils.scrollStopOnTv
import com.makd.afinity.util.tryToStart

internal const val LONG_SUBTITLE_LINES = 4
private const val HOME_BUTTON_PAGE = "home_button"
private const val WEATHER_CITY_PAGE = "weather_city"

@Composable
fun TvHomeButtonSettingsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
) {
    var showsWeatherCity by rememberSaveable { mutableStateOf(false) }
    val pages = rememberSaveableStateHolder()

    if (showsWeatherCity) {
        pages.SaveableStateProvider(WEATHER_CITY_PAGE) {
            TvWeatherCityScreen(onBackClick = { showsWeatherCity = false }, modifier = modifier)
        }
    } else {
        pages.SaveableStateProvider(HOME_BUTTON_PAGE) {
            HomeButtonPage(
                onBackClick = onBackClick,
                onChooseWeatherCity = { showsWeatherCity = true },
                modifier = modifier,
                showBackButton = showBackButton,
            )
        }
    }
}

@Composable
private fun HomeButtonPage(
    onBackClick: () -> Unit,
    onChooseWeatherCity: () -> Unit,
    modifier: Modifier,
    showBackButton: Boolean,
    viewModel: TvHomeButtonViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isTurnedOnInTvSettings by viewModel.isTurnedOnInTvSettings.collectAsStateWithLifecycle()
    val backStartsScreensaver by viewModel.backStartsScreensaver.collectAsStateWithLifecycle()
    val switchFocus = remember { FocusRequester() }
    var wasAllowed by remember { mutableStateOf(state.isAllowed) }

    LifecycleResumeEffect(viewModel) {
        viewModel.checkTvSettings()
        onPauseOrDispose {}
    }

    LaunchedEffect(state.isAllowed) {
        val wasJustAllowed = state.isAllowed && !wasAllowed
        wasAllowed = state.isAllowed
        if (wasJustAllowed) switchFocus.requestFocusWhenReady()
    }

    AppearanceSettingsLayout(
        title = stringResource(R.string.home_button_title),
        onBackClick = onBackClick,
        modifier = modifier,
        showBackButton = showBackButton,
    ) {
        if (!state.replacement.isRealHome) {
            when {
                state.helper == HomeButtonHelper.NOT_INSTALLED ->
                    item(key = "install") {
                        InstallGroup(
                            fileName = viewModel.helperFileName,
                            command = viewModel.installCommand,
                            onCheckAgain = viewModel::checkTvSettings,
                        )
                    }
                state.helper == HomeButtonHelper.OTHER_SIGNATURE ->
                    item(key = "other_key") {
                        OtherKeyGroup(onCheckAgain = viewModel::checkTvSettings)
                    }
                !state.isAllowed ->
                    item(key = "allow") {
                        if (isTurnedOnInTvSettings) NotRunningGroup()
                        else AllowGroup(commands = viewModel.allowCommands)
                    }
            }
            item(key = "switch") {
                SwitchGroup(
                    state = state,
                    switchFocus = switchFocus,
                    onTurnOn = viewModel::tryOut,
                    onTurnOff = viewModel::turnOff,
                    onOpenTvHome = { viewModel.openTvHome() },
                )
            }
        }
        if (state.isHomeScreen) {
            backStartsScreensaver?.let { isOn ->
                item(key = "screensaver") {
                    ScreensaverGroup(
                        isOn = isOn,
                        onChange = viewModel::setBackStartsScreensaver,
                    )
                }
            }
            item(key = "other_music") {
                OtherAppMusicGroup(state = state, onChange = viewModel::useMusic)
            }
            if (state.helper == HomeButtonHelper.OTHER_SIGNATURE) {
                if (state.replacement.isRealHome) {
                    item(key = "other_music_key") {
                        OtherKeyGroup(onCheckAgain = viewModel::checkTvSettings)
                    }
                }
            } else if (!state.knowsMusic) {
                item(key = "other_music_install") {
                    InstallGroup(
                        fileName = viewModel.helperFileName,
                        command = viewModel.installCommand,
                        onCheckAgain = viewModel::checkTvSettings,
                    )
                }
            } else if (state.isMusicOn == true && !state.isMusicAllowed) {
                item(key = "other_music_allow") {
                    OtherAppMusicAllowGroup(command = viewModel.allowMusicCommand)
                }
            }
            item(key = "weather") { TvWeatherSettingsGroup(onChooseCity = onChooseWeatherCity) }
        }
        if (!state.replacement.isRealHome) {
            if (state.isInstalled && viewModel.autoStartCommands.isNotEmpty()) {
                item(key = "auto_start") { AutoStartGroup(commands = viewModel.autoStartCommands) }
            }
            item(key = "ways_back") { WaysBackGroup() }
        }
        item(key = "replace") {
            TvReplaceHomeGroup(
                replacement = state.replacement,
                setHomeCommand = viewModel.setHomeCommand,
                onPrepare = viewModel::prepareReplacement,
                onEnd = viewModel::endReplacement,
            )
        }
    }
}

@Composable
internal fun homeButtonSummary(state: HomeButtonState): String =
    stringResource(
        when {
            state.opensAfinity -> R.string.home_button_summary_on
            !state.isInstalled -> R.string.home_button_summary_no_helper
            state.isOn -> R.string.home_button_summary_not_allowed
            else -> R.string.home_button_summary_off
        },
    )

@Composable
private fun InstallGroup(fileName: String, command: String, onCheckAgain: () -> Unit) {
    SettingsGroup(title = stringResource(R.string.home_button_helper_group)) {
        SettingsItem(
            icon = painterResource(R.drawable.ic_download),
            title = stringResource(R.string.home_button_helper_title),
            subtitle = stringResource(R.string.home_button_helper_message, fileName),
            subtitleMaxLines = LONG_SUBTITLE_LINES,
            modifier = Modifier.scrollStopOnTv(),
        )
        SettingsDivider()
        CommandList(
            text = stringResource(R.string.home_button_helper_with_computer),
            commands = listOf(command),
        )
        SettingsDivider()
        CheckAgainItem(onCheckAgain = onCheckAgain)
    }
}

@Composable
private fun OtherKeyGroup(onCheckAgain: () -> Unit) {
    SettingsGroup(title = stringResource(R.string.home_button_helper_group)) {
        SettingsItem(
            icon = painterResource(R.drawable.ic_alert_triangle),
            title = stringResource(R.string.home_button_other_key_title),
            subtitle = stringResource(R.string.home_button_other_key_message),
            subtitleMaxLines = LONG_SUBTITLE_LINES,
            modifier = Modifier.scrollStopOnTv(),
        )
        SettingsDivider()
        CheckAgainItem(onCheckAgain = onCheckAgain)
    }
}

@Composable
private fun CheckAgainItem(onCheckAgain: () -> Unit) {
    SettingsItem(
        icon = painterResource(R.drawable.ic_refresh),
        title = stringResource(R.string.home_button_check_again),
        onClick = onCheckAgain,
    )
}

@Composable
private fun NotRunningGroup() {
    val context = LocalContext.current
    SettingsGroup(title = stringResource(R.string.home_button_not_running_group)) {
        SettingsItem(
            icon = painterResource(R.drawable.ic_shield_check_filled),
            title = stringResource(R.string.home_button_not_running_title),
            subtitle = stringResource(R.string.home_button_not_running_message),
            subtitleMaxLines = LONG_SUBTITLE_LINES,
            onClick = { openAccessibilitySettings(context) },
        )
    }
}

@Composable
private fun AutoStartGroup(commands: List<String>) {
    SettingsGroup(title = stringResource(R.string.home_button_tcl_group)) {
        CommandList(text = stringResource(R.string.home_button_tcl_message), commands = commands)
    }
}

@Composable
private fun AllowGroup(commands: List<String>) {
    val context = LocalContext.current
    SettingsGroup(title = stringResource(R.string.home_button_allow_group)) {
        SettingsItem(
            icon = painterResource(R.drawable.ic_shield_check_filled),
            title = stringResource(R.string.home_button_allow_title),
            subtitle = stringResource(R.string.home_button_allow_message),
            subtitleMaxLines = LONG_SUBTITLE_LINES,
            onClick = { openAccessibilitySettings(context) },
        )
        if (commands.isNotEmpty()) {
            SettingsDivider()
            CommandList(
                text = stringResource(R.string.home_button_allow_with_computer),
                commands = commands,
            )
        }
    }
}

@Composable
internal fun CommandList(text: String, commands: List<String>) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .scrollStopOnTv()
                .padding(
                    start = SETTINGS_TEXT_START_PADDING,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 12.dp,
                ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        commands.forEach { command -> CommandText(command) }
    }
}

@Composable
internal fun CommandText(command: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = command,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun SwitchGroup(
    state: HomeButtonState,
    switchFocus: FocusRequester,
    onTurnOn: () -> Unit,
    onTurnOff: () -> Unit,
    onOpenTvHome: () -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.home_button_group)) {
        SettingsSwitchItem(
            icon = painterResource(R.drawable.ic_home),
            title = stringResource(R.string.home_button_title),
            subtitle = homeButtonSummary(state),
            checked = state.isOn,
            onCheckedChange = { isOn -> if (isOn) onTurnOn() else onTurnOff() },
            enabled = state.isAllowed || state.isOn,
            modifier = Modifier.focusRequester(switchFocus),
        )
        SettingsDivider()
        SettingsItem(
            icon = painterResource(R.drawable.ic_device_tv),
            title = stringResource(R.string.home_button_open_tv_home),
            subtitle = stringResource(R.string.home_button_open_tv_home_summary),
            onClick = onOpenTvHome,
        )
    }
}

@Composable
private fun ScreensaverGroup(isOn: Boolean, onChange: (Boolean) -> Unit) {
    SettingsGroup(title = stringResource(R.string.home_screensaver_group)) {
        SettingsSwitchItem(
            icon = painterResource(R.drawable.ic_moon),
            title = stringResource(R.string.home_screensaver_title),
            subtitle = stringResource(R.string.home_screensaver_summary),
            checked = isOn,
            onCheckedChange = onChange,
        )
    }
}

@Composable
private fun WaysBackGroup() {
    SettingsGroup(title = stringResource(R.string.home_button_ways_back_group)) {
        WayBack(R.string.home_button_way_presses, R.string.home_button_way_presses_summary)
        SettingsDivider()
        WayBack(R.string.home_button_way_automatic, R.string.home_button_way_automatic_summary)
        SettingsDivider()
        WayBack(R.string.home_button_way_settings, R.string.home_button_way_settings_summary)
    }
}

@Composable
private fun WayBack(@StringRes title: Int, @StringRes summary: Int) {
    SettingsItem(
        title = stringResource(title),
        subtitle = stringResource(summary),
        subtitleMaxLines = LONG_SUBTITLE_LINES,
        modifier = Modifier.scrollStopOnTv(),
    )
}

private fun openAccessibilitySettings(context: Context): Boolean =
    context.tryToStart(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) ||
        context.tryToStart(Intent(Settings.ACTION_SETTINGS))
