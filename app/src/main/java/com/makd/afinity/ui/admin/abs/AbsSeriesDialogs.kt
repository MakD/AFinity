package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsSeriesEntry
import com.makd.afinity.ui.admin.components.AdminChipRow
import com.makd.afinity.ui.admin.components.AdminSuggestions
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField

@Composable
internal fun AbsSeriesInput(
    series: List<AbsSeriesEntry>,
    knownSeries: List<String>,
    onChange: (List<AbsSeriesEntry>) -> Unit,
) {
    var isAdding by rememberSaveable { mutableStateOf(false) }
    var editedIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    if (isAdding) {
        AddSeriesDialog(
            series = series,
            knownSeries = knownSeries,
            onAdd = { name, number ->
                onChange(series.withSeries(name, number, knownSeries))
                isAdding = false
            },
            onDismiss = { isAdding = false },
        )
    }

    editedIndex?.let { index ->
        series.getOrNull(index)?.let { entry ->
            SeriesNumberDialog(
                entry = entry,
                onDone = { number ->
                    onChange(series.withSeriesNumber(index, number))
                    editedIndex = null
                },
                onDismiss = { editedIndex = null },
            )
        }
    }

    AdminChipRow(
        chips = series.map { it.label },
        onRemove = { index -> onChange(series.withoutSeries(index)) },
        onAddClick = { isAdding = true },
        onChipClick = { editedIndex = it },
    )
}

@Composable
private fun AddSeriesDialog(
    series: List<AbsSeriesEntry>,
    knownSeries: List<String>,
    onAdd: (name: String, number: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var number by rememberSaveable { mutableStateOf("") }
    val isTaken = series.hasSeries(name)

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_edit_series_add),
        message = null,
        confirmLabel = stringResource(R.string.action_add),
        destructive = false,
        enabled = name.isNotBlank() && !isTaken,
        onConfirm = { onAdd(name, number) },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_tab_series),
                isError = isTaken,
                supportingText =
                    if (isTaken) stringResource(R.string.abs_edit_series_taken) else null,
            )
            AdminSuggestions(
                text = name,
                names = knownSeries,
                taken = series.map { it.name },
                onPick = { name = it },
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            )
            SeriesNumberField(number = number, onChange = { number = it })
        },
    )
}

@Composable
private fun SeriesNumberDialog(
    entry: AbsSeriesEntry,
    onDone: (number: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var number by rememberSaveable { mutableStateOf(entry.sequence) }
    AfinityConfirmDialog(
        title = stringResource(R.string.abs_edit_series_number),
        subject = entry.name,
        message = null,
        confirmLabel = stringResource(R.string.action_done),
        destructive = false,
        onConfirm = { onDone(number) },
        onDismiss = onDismiss,
        extra = { SeriesNumberField(number = number, onChange = { number = it }) },
    )
}

@Composable
private fun SeriesNumberField(number: String, onChange: (String) -> Unit) {
    AfinityTextField(
        value = number,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.abs_edit_series_number),
    )
}
