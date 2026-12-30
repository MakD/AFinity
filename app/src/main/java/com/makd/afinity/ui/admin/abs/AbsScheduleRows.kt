package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem

@Composable
internal fun AbsScheduleRows(
    label: String,
    expression: String,
    defaultExpression: String,
    @StringRes nextRunFormat: Int,
    enabled: Boolean,
    timeZone: String?,
    onChange: (expression: String) -> Unit,
    onValidate: suspend (expression: String) -> Result<Unit>,
) {
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var lastExpression by rememberSaveable { mutableStateOf(defaultExpression) }
    val isScheduled = expression.isNotBlank()

    if (showEditor && isScheduled) {
        AbsScheduleDialog(
            initialExpression = expression,
            timeZone = timeZone,
            nextRunFormat = nextRunFormat,
            onValidate = onValidate,
            onSave = {
                onChange(it)
                showEditor = false
            },
            onDismiss = { showEditor = false },
        )
    }

    SettingsSwitchItem(
        title = label,
        checked = isScheduled,
        onCheckedChange = { isOn ->
            if (!isOn) lastExpression = expression
            onChange(if (isOn) lastExpression else "")
        },
        enabled = enabled,
    )
    if (isScheduled) {
        val schedule = AbsSchedule.parse(expression)
        val nextRun = nextRunLabel(expression, timeZone)?.let { stringResource(nextRunFormat, it) }
        SettingsDivider(startPadding = 16.dp)
        SettingsItem(
            title = stringResource(R.string.abs_schedule_when),
            subtitle = listOfNotNull(schedule.summary(), nextRun).joinToString("\n"),
            subtitleMaxLines = Int.MAX_VALUE,
            onClick = { showEditor = true },
            enabled = enabled,
        )
    }
}
