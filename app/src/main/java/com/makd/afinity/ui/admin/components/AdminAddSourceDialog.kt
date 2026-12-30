package com.makd.afinity.ui.admin.components

import androidx.compose.foundation.layout.ColumnScope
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
import com.makd.afinity.util.isHttpAddress

@Composable
internal fun AdminAddSourceDialog(
    title: String,
    addressLabel: String,
    onConfirm: (name: String, address: String) -> Unit,
    onDismiss: () -> Unit,
    working: Boolean = false,
    warning: String? = null,
    extraFields: @Composable ColumnScope.() -> Unit = {},
) {
    var name by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    val isAddressValid = isHttpAddress(address)

    AfinityConfirmDialog(
        title = title,
        message = null,
        confirmLabel = stringResource(R.string.action_add),
        destructive = false,
        enabled = name.isNotBlank() && isAddressValid,
        working = working,
        warning = warning,
        onConfirm = { onConfirm(name.trim(), address.trim()) },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.plugin_repository_name_label),
            )
            AfinityTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.fillMaxWidth(),
                label = addressLabel,
                isError = address.isNotBlank() && !isAddressValid,
                supportingText = stringResource(R.string.plugin_repository_url_hint),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            extraFields()
        },
    )
}
