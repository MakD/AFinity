package com.makd.afinity.ui.admin.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityTextField

private const val MAX_SUGGESTIONS = 5

@Composable
fun AdminChipInput(
    chips: List<String>,
    pendingText: String,
    onPendingChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    errorText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Unspecified,
    suggestions: List<String> = emptyList(),
    onPickSuggestion: (String) -> Unit = {},
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    val showField = adding || pendingText.isNotEmpty()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(adding) { if (adding) focusRequester.requestFocus() }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AdminChipRow(
            chips = chips,
            onRemove = { index -> onRemove(chips[index]) },
            onAddClick = if (showField) null else ({ adding = true }),
            enabled = enabled,
        )

        if (showField) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AfinityTextField(
                    value = pendingText,
                    onValueChange = onPendingChange,
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                    placeholder = stringResource(R.string.admin_add_item_placeholder),
                    enabled = enabled,
                    isError = isError,
                    keyboardOptions =
                        KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onAdd() }),
                )
                IconButton(onClick = onAdd, enabled = enabled && pendingText.isNotBlank()) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.cd_admin_add),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = {
                        onPendingChange("")
                        adding = false
                    },
                ) {
                    Icon(
                        painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AdminSuggestions(
                text = pendingText,
                names = suggestions,
                taken = chips,
                onPick = onPickSuggestion,
            )
        }

        errorText?.let { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminChipRow(
    chips: List<String>,
    onRemove: (index: Int) -> Unit,
    onAddClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onChipClick: (index: Int) -> Unit = {},
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chips.forEachIndexed { index, chip ->
            InputChip(
                selected = false,
                onClick = { onChipClick(index) },
                label = { Text(chip, style = MaterialTheme.typography.bodyMedium) },
                enabled = enabled,
                shape = CircleShape,
                colors =
                    InputChipDefaults.inputChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                border = null,
                trailingIcon = {
                    IconButton(
                        onClick = { onRemove(index) },
                        enabled = enabled,
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.cd_admin_remove),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                },
            )
        }
        if (onAddClick != null) {
            FilterChip(
                selected = false,
                onClick = onAddClick,
                label = { Text(stringResource(R.string.cd_admin_add)) },
                enabled = enabled,
                leadingIcon = {
                    Icon(
                        painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                shape = CircleShape,
                border = null,
                colors =
                    FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        labelColor = MaterialTheme.colorScheme.primary,
                        iconColor = MaterialTheme.colorScheme.primary,
                    ),
            )
        }
    }
}

@Composable
fun AdminSuggestions(
    text: String,
    names: List<String>,
    taken: List<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    val matches = remember(text, names, taken) { suggestionsFor(text.trim(), names, taken) }
    if (matches.isEmpty()) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.abs_edit_known_names),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            matches.forEach { name ->
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable { onPick(name) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

private fun suggestionsFor(
    text: String,
    names: List<String>,
    taken: List<String>,
): List<String> {
    if (text.isEmpty()) return emptyList()
    return names
        .filter { name ->
            name.contains(text, ignoreCase = true) &&
                name != text &&
                taken.none { it.equals(name, ignoreCase = true) }
        }
        .sortedBy { !it.startsWith(text, ignoreCase = true) }
        .take(MAX_SUGGESTIONS)
}
