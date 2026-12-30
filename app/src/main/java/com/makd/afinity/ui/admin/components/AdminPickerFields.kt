package com.makd.afinity.ui.admin.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityOptionMenuItem
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.DateFieldPickerDialog
import com.makd.afinity.ui.components.RowDropdownMenu
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormatter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val MINUTES_PER_HOUR = 60

@Composable
internal fun AdminDateField(
    label: String,
    value: String?,
    onPick: (String?) -> Unit,
    clearable: Boolean,
    modifier: Modifier = Modifier,
    firstDay: LocalDate? = null,
    supportingText: String? = null,
    enabled: Boolean = true,
) {
    var picking by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { localizedDateFormatter(locale, DateSkeleton.MONTH_DAY_YEAR) }
    val text =
        remember(value, formatter) {
            value?.let { runCatching { LocalDate.parse(it).format(formatter) }.getOrNull() }
        }
    Box(modifier = modifier) {
        AfinityTextField(
            value = text.orEmpty(),
            onValueChange = {},
            label = label,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            supportingText = supportingText,
            trailingIcon = {
                Icon(
                    painterResource(R.drawable.ic_calendar),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        Box(
            modifier =
                Modifier.matchParentSize().clip(RoundedCornerShape(14.dp)).clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = label,
                ) {
                    picking = true
                },
        )
    }
    if (picking) {
        DateFieldPickerDialog(
            initialDate = value,
            onConfirm = { picked ->
                if (picked != null || clearable) onPick(picked)
                picking = false
            },
            onDismiss = { picking = false },
            onClear =
                if (clearable && value != null) {
                    {
                        onPick(null)
                        picking = false
                    }
                } else null,
            firstDay = firstDay,
        )
    }
}

@Composable
internal fun AdminDateTimeFields(
    dateLabel: String,
    value: LocalDateTime?,
    onChange: (LocalDateTime) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AdminDateField(
            label = dateLabel,
            value = value?.toLocalDate()?.toString(),
            onPick = { picked ->
                if (picked != null) {
                    val time = value?.toLocalTime() ?: LocalTime.MIDNIGHT
                    onChange(LocalDate.parse(picked).atTime(time))
                }
            },
            clearable = false,
            modifier = Modifier.weight(1.4f),
            enabled = enabled,
        )
        AdminTimeField(
            value = value?.toLocalTime(),
            onPick = { time -> value?.let { onChange(it.toLocalDate().atTime(time)) } },
            enabled = enabled && value != null,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AdminTimeField(
    value: LocalTime?,
    onPick: (LocalTime) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.admin_field_time)
    val formatter = rememberAdminTimeFormatter()

    Box(modifier = modifier) {
        AfinityTextField(
            value = value?.format(formatter).orEmpty(),
            onValueChange = {},
            label = label,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier =
                Modifier.matchParentSize().clip(RoundedCornerShape(14.dp)).clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = label,
                ) {
                    picking = true
                },
        )
    }
    if (picking && value != null) {
        AdminTimeDialog(
            title = label,
            initialMinutes = value.hour * MINUTES_PER_HOUR + value.minute,
            onConfirm = { minutes ->
                onPick(LocalTime.of(minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR))
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
internal fun <T> AdminDropdownField(
    label: String,
    valueLabel: String,
    entries: List<Pair<String, T>>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    entryDescription: @Composable (T) -> String? = { null },
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        AfinityTextField(
            value = valueLabel,
            onValueChange = {},
            label = label,
            modifier = Modifier.fillMaxWidth(),
            supportingText = supportingText,
            trailingIcon = {
                Icon(
                    painterResource(R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        Box(
            modifier =
                Modifier.matchParentSize().clip(RoundedCornerShape(14.dp)).clickable {
                    expanded = true
                },
        )
        RowDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            maxHeight = 320.dp,
        ) {
            entries.forEach { (entryLabel, value) ->
                AfinityOptionMenuItem(
                    text = entryLabel,
                    selected = isSelected(value),
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                    description = entryDescription(value),
                )
            }
        }
    }
}
