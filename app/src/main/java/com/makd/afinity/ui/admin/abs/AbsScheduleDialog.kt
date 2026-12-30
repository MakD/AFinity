package com.makd.afinity.ui.admin.abs

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsRequestException
import com.makd.afinity.ui.admin.components.AdminDayToggles
import com.makd.afinity.ui.admin.components.AdminKindTile
import com.makd.afinity.ui.admin.components.AdminMenuTile
import com.makd.afinity.ui.admin.components.AdminTimeDialog
import com.makd.afinity.ui.admin.components.AdminValueTile
import com.makd.afinity.ui.admin.components.rememberAdminTimeFormatter
import com.makd.afinity.ui.admin.tasks.formatDurationCompact
import com.makd.afinity.ui.admin.tasks.formatDurationMinutes
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.util.DateSkeleton
import java.net.HttpURLConnection
import java.time.DayOfWeek
import kotlinx.coroutines.launch

private const val DEFAULT_INTERVAL_MINUTES = 720

private enum class ScheduleKind(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    DAILY(R.string.task_trigger_type_daily, R.drawable.ic_clock),
    WEEKLY(R.string.task_trigger_type_weekly, R.drawable.ic_calendar),
    INTERVAL(R.string.task_trigger_type_interval, R.drawable.ic_repeat),
    CUSTOM(R.string.abs_schedule_custom, R.drawable.ic_code),
}

private fun AbsSchedule.kind(): ScheduleKind =
    when (this) {
        is AbsSchedule.Daily -> ScheduleKind.DAILY
        is AbsSchedule.Weekly -> ScheduleKind.WEEKLY
        is AbsSchedule.Interval -> ScheduleKind.INTERVAL
        is AbsSchedule.Custom -> ScheduleKind.CUSTOM
    }

@Composable
internal fun AbsScheduleDialog(
    initialExpression: String,
    timeZone: String?,
    @StringRes nextRunFormat: Int,
    onValidate: suspend (expression: String) -> Result<Unit>,
    onSave: (expression: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = remember(initialExpression) { AbsSchedule.parse(initialExpression) }
    val scope = rememberCoroutineScope()
    var kind by rememberSaveable { mutableStateOf(initial.kind()) }
    var timeMinutes by rememberSaveable {
        mutableIntStateOf(
            when (initial) {
                is AbsSchedule.Daily -> initial.minuteOfDay
                is AbsSchedule.Weekly -> initial.minuteOfDay
                else -> 0
            },
        )
    }
    var days by rememberSaveable {
        mutableStateOf((initial as? AbsSchedule.Weekly)?.days ?: setOf(DayOfWeek.MONDAY))
    }
    var intervalMinutes by rememberSaveable {
        mutableIntStateOf((initial as? AbsSchedule.Interval)?.minutes ?: DEFAULT_INTERVAL_MINUTES)
    }
    var customText by rememberSaveable { mutableStateOf(initial.expression) }
    var checkProblem by rememberSaveable { mutableStateOf<Int?>(null) }
    var isChecking by remember { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    val draft =
        when (kind) {
            ScheduleKind.DAILY -> AbsSchedule.Daily(timeMinutes)
            ScheduleKind.WEEKLY -> AbsSchedule.Weekly(days, timeMinutes)
            ScheduleKind.INTERVAL -> AbsSchedule.Interval(intervalMinutes)
            ScheduleKind.CUSTOM -> AbsSchedule.Custom(customText.trim())
        }
    val problem = cronProblemRes(draft.expression) ?: checkProblem
    val dismiss: () -> Unit = { if (!isChecking) onDismiss() }

    if (showTimePicker) {
        AdminTimeDialog(
            title = stringResource(R.string.task_trigger_server_time),
            initialMinutes = timeMinutes,
            onConfirm = { minutes ->
                timeMinutes = minutes
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }

    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = dismiss,
        title = { AfinityDialogTitle(text = stringResource(R.string.task_schedule_edit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScheduleKind.entries.forEach { option ->
                        AdminKindTile(
                            label = stringResource(option.label),
                            iconRes = option.icon,
                            selected = option == kind,
                            onClick = {
                                if (option == ScheduleKind.CUSTOM && kind != option) {
                                    customText = draft.expression
                                }
                                checkProblem = null
                                kind = option
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                when (kind) {
                    ScheduleKind.DAILY,
                    ScheduleKind.WEEKLY -> {
                        if (kind == ScheduleKind.WEEKLY) {
                            AdminDayToggles(
                                selected = days,
                                onToggle = { day ->
                                    val toggled = if (day in days) days - day else days + day
                                    if (toggled.isNotEmpty()) days = toggled
                                },
                            )
                        }
                        AdminValueTile(
                            label = stringResource(R.string.task_trigger_server_time),
                            value = timeLabel(timeMinutes),
                            onClick = { showTimePicker = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    ScheduleKind.INTERVAL ->
                        AdminMenuTile(
                            label = stringResource(R.string.task_trigger_interval_label),
                            value = formatDurationCompact(intervalMinutes.toLong()),
                            options = SCHEDULE_INTERVAL_MINUTES,
                            selected = intervalMinutes,
                            optionLabel = { formatDurationMinutes(it.toLong()) },
                            onSelect = { intervalMinutes = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    ScheduleKind.CUSTOM ->
                        AfinityTextField(
                            value = customText,
                            onValueChange = {
                                customText = it
                                checkProblem = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = stringResource(R.string.abs_cron_label),
                            enabled = !isChecking,
                            isError = problem != null,
                            supportingText = stringResource(problem ?: R.string.abs_cron_order),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (kind != ScheduleKind.CUSTOM) ScheduleNote(text = draft.summary())
                    nextRunLabel(draft.expression, timeZone)?.let { label ->
                        ScheduleNote(text = stringResource(nextRunFormat, label))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val expression = draft.expression
                    if (kind != ScheduleKind.CUSTOM) {
                        onSave(expression)
                    } else {
                        isChecking = true
                        scope.launch {
                            val result = onValidate(expression)
                            isChecking = false
                            result
                                .onSuccess { onSave(expression) }
                                .onFailure { checkProblem = it.scheduleProblemRes() }
                        }
                    }
                },
                enabled = problem == null && !isChecking,
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !isChecking) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
internal fun nextRunLabel(expression: String, timeZone: String?): String? {
    val nextRun =
        remember(expression, timeZone) { nextScheduledRun(expression, timeZone) } ?: return null
    return nextRun.format(rememberAdminTimeFormatter(DateSkeleton.WEEKDAY_MONTH_DAY))
}

@Composable
private fun ScheduleNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@StringRes
private fun Throwable.scheduleProblemRes(): Int {
    val isRefused = (this as? AbsRequestException)?.status == HttpURLConnection.HTTP_BAD_REQUEST
    return if (isRefused) R.string.abs_cron_refused else R.string.abs_cron_unchecked
}
