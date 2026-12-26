package com.makd.afinity.ui.tv.homebutton

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.tvhome.OtherAppMusicRepository
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.util.tryToStart

@Composable
internal fun OtherAppMusicGroup(isOn: Boolean, onChange: (Boolean) -> Unit) {
    SettingsGroup(title = stringResource(R.string.section_music)) {
        SettingsSwitchItem(
            icon = painterResource(R.drawable.ic_music),
            title = stringResource(R.string.tv_other_music_title),
            subtitle = stringResource(R.string.tv_other_music_summary),
            checked = isOn,
            onCheckedChange = onChange,
        )
    }
}

@Composable
internal fun OtherAppMusicAllowGroup(command: String) {
    val context = LocalContext.current
    SettingsGroup(title = stringResource(R.string.home_button_allow_group)) {
        SettingsItem(
            icon = painterResource(R.drawable.ic_shield_check_filled),
            title = stringResource(R.string.home_button_allow_title),
            subtitle = stringResource(R.string.tv_other_music_allow_message),
            subtitleMaxLines = LONG_SUBTITLE_LINES,
            onClick = { openNotificationAccess(context) },
        )
        SettingsDivider()
        CommandList(
            text = stringResource(R.string.tv_other_music_with_computer),
            commands = listOf(command),
        )
    }
}

private fun openNotificationAccess(context: Context): Boolean =
    context.tryToStart(Intent(OtherAppMusicRepository.ACCESS_SETTINGS_ACTION)) ||
        context.tryToStart(Intent(Settings.ACTION_SETTINGS))
