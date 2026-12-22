package com.makd.afinity.ui.tv.homebutton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.homebutton.HomeReplacement
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.utils.takeFocusOnTv

private const val SUMMARY_LINES = 3

@Composable
internal fun TvReplaceHomeGroup(
    replacement: HomeReplacement,
    setHomeCommand: String,
    onPrepare: () -> Unit,
    onEnd: () -> Boolean,
) {
    var showsWarning by remember { mutableStateOf(false) }
    var showsTurnOnFirst by remember { mutableStateOf(false) }
    val isOn = replacement.isPrepared || replacement.isRealHome

    SettingsGroup(title = stringResource(R.string.home_replace_group)) {
        SettingsSwitchItem(
            icon = painterResource(R.drawable.ic_alert_triangle),
            title = stringResource(R.string.home_replace_title),
            subtitle =
                stringResource(
                    when {
                        replacement.isRealHome -> R.string.home_replace_summary_on
                        replacement.isPrepared -> R.string.home_replace_summary_prepared
                        else -> R.string.home_replace_summary_off
                    },
                ),
            subtitleMaxLines = SUMMARY_LINES,
            checked = isOn,
            onCheckedChange = { turnOn ->
                if (turnOn) {
                    showsWarning = true
                } else {
                    showsTurnOnFirst = !onEnd()
                }
            },
        )
        if (isOn) {
            if (replacement.launchers.isNotEmpty()) {
                SettingsDivider()
                CommandList(
                    text = stringResource(R.string.home_replace_way_back),
                    commands = replacement.wayBackCommands,
                )
            }
            if (!replacement.isRealHome) {
                SettingsDivider()
                CommandList(
                    text = stringResource(R.string.home_replace_step_choose),
                    commands = listOf(setHomeCommand),
                )
                if (replacement.launchers.isNotEmpty()) {
                    SettingsDivider()
                    CommandList(
                        text = stringResource(R.string.home_replace_step_turn_off),
                        commands = replacement.turnOffCommands,
                    )
                }
            }
            SettingsDivider()
            CommandList(
                text = stringResource(R.string.home_replace_buttons),
                commands = emptyList(),
            )
        }
    }

    if (showsWarning) {
        WarningDialog(
            onContinue = {
                showsWarning = false
                onPrepare()
            },
            onDismiss = { showsWarning = false },
        )
    }
    if (showsTurnOnFirst) {
        TurnOnFirstDialog(
            commands = replacement.wayBackCommands,
            onDismiss = { showsTurnOnFirst = false },
        )
    }
}

@Composable
private fun WarningDialog(onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        title = { AfinityDialogTitle(text = stringResource(R.string.home_replace_warning_title)) },
        text = { Text(stringResource(R.string.home_replace_warning_message)) },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text(stringResource(R.string.home_replace_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.takeFocusOnTv(enabled = true)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun TurnOnFirstDialog(commands: List<String>, onDismiss: () -> Unit) {
    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        title = {
            AfinityDialogTitle(text = stringResource(R.string.home_replace_turn_on_first_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.home_replace_turn_on_first_message))
                commands.forEach { command -> CommandText(command) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.takeFocusOnTv(enabled = true)) {
                Text(stringResource(R.string.action_ok))
            }
        },
    )
}
