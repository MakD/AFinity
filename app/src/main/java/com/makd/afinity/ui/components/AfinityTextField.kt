package com.makd.afinity.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.utils.moveFocusVerticallyOnTv
import com.makd.afinity.ui.utils.rememberTvTextEditing

private val FieldShape = RoundedCornerShape(14.dp)

@Composable
fun AfinityTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    labelColor: Color? = null,
    placeholder: String? = null,
    leadingIcon: Painter? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    keyboardOnFocus: Boolean = false,
) {
    val tvEditing = rememberTvTextEditing(keyboardOnFocus)
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier =
            modifier
                .then(tvEditing.modifier)
                .then(
                    if (singleLine) {
                        Modifier.moveFocusVerticallyOnTv(sideways = tvEditing.waitsForOk)
                    } else {
                        Modifier
                    },
                ),
        enabled = enabled,
        readOnly = tvEditing.waitsForOk,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        isError = isError,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let { { Icon(painter = it, contentDescription = null) } },
        trailingIcon = trailingIcon,
        supportingText = supportingText?.let { { Text(it) } },
        shape = FieldShape,
        colors = fieldColors(labelColor),
    )
}

@Composable
fun AfinityTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val tvEditing = rememberTvTextEditing()
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier =
            modifier
                .then(tvEditing.modifier)
                .then(
                    if (singleLine) {
                        Modifier.moveFocusVerticallyOnTv(sideways = tvEditing.waitsForOk)
                    } else {
                        Modifier
                    },
                ),
        enabled = enabled,
        readOnly = tvEditing.waitsForOk,
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = keyboardOptions,
        label = label?.let { { Text(it) } },
        shape = FieldShape,
        colors = fieldColors(),
    )
}

@Composable
private fun fieldColors(labelColor: Color? = null): TextFieldColors {
    val container = MaterialTheme.colorScheme.surfaceContainerHighest
    return TextFieldDefaults.colors(
        focusedContainerColor = container,
        unfocusedContainerColor = container,
        disabledContainerColor = container,
        errorContainerColor = container,
        focusedIndicatorColor = MaterialTheme.colorScheme.primary,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = MaterialTheme.colorScheme.error,
        focusedLabelColor = labelColor ?: MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = labelColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
