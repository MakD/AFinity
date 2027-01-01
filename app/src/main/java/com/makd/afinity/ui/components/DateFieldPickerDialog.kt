package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
private class DatesFrom(private val firstDay: LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(firstDay)

    override fun isSelectableYear(year: Int): Boolean = year >= firstDay.year
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateFieldPickerDialog(
    initialDate: String?,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
    onClear: (() -> Unit)? = null,
    firstDay: LocalDate? = null,
) {
    val initialMillis = initialDate?.let {
        runCatching {
            LocalDate.parse(it, DateTimeFormatter.ISO_LOCAL_DATE)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
            .getOrNull()
    }
    val isCompactHeight = isCompactHeightWindow()
    val datePickerState =
        rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            initialDisplayMode = if (isCompactHeight) DisplayMode.Input else DisplayMode.Picker,
            selectableDates =
                remember(firstDay) {
                    if (firstDay == null) DatePickerDefaults.AllDates else DatesFrom(firstDay)
                },
        )

    DatePickerDialog(
        properties = afinityDialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onConfirm(date.format(DateTimeFormatter.ISO_LOCAL_DATE))
                    } else {
                        onConfirm(null)
                    }
                },
                enabled = firstDay == null || datePickerState.selectedDateMillis != null,
            ) {
                Text(stringResource(R.string.action_apply))
            }
        },
        dismissButton = {
            Row {
                if (onClear != null) {
                    TextButton(onClick = onClear) { Text(stringResource(R.string.action_clear)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    ) {
        DatePicker(state = datePickerState)
    }
}
