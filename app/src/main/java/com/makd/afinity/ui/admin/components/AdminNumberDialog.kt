package com.makd.afinity.ui.admin.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField

@Composable
internal fun AdminNumberDialog(
    title: String,
    label: String,
    help: String,
    invalidText: String,
    range: IntRange,
    current: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
    warning: (Int) -> String? = { null },
) {
    var text by rememberSaveable { mutableStateOf(current.toString()) }
    val number = text.trim().toIntOrNull()?.takeIf { it in range }
    val isInvalid = number == null && text.isNotBlank()

    AfinityConfirmDialog(
        title = title,
        message = null,
        confirmLabel = stringResource(R.string.action_save),
        destructive = false,
        enabled = number != null && number != current,
        onConfirm = { number?.let(onConfirm) },
        onDismiss = onDismiss,
        warning = number?.let(warning),
        extra = {
            AfinityTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = label,
                isError = isInvalid,
                supportingText = if (isInvalid) invalidText else help,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
    )
}
