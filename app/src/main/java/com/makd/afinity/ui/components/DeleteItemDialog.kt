package com.makd.afinity.ui.components

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R

@Composable
fun DeleteItemDialog(
    targetName: String,
    message: String,
    deleting: Boolean,
    @StringRes errorRes: Int?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.admin_delete_dialog_title),
    details: (@Composable () -> Unit)? = null,
) {
    AfinityConfirmDialog(
        title = title,
        subject = targetName,
        message = message,
        confirmLabel = stringResource(R.string.admin_action_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        working = deleting,
        extra = {
            details?.invoke()
            if (errorRes != null) {
                Text(
                    text = stringResource(errorRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
    )
}
