package com.makd.afinity.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R

@Composable
fun ForgetAccountDialog(userName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AfinityConfirmDialog(
        title = stringResource(R.string.forget_account_title, userName),
        message = stringResource(R.string.forget_account_message),
        confirmLabel = stringResource(R.string.forget_account_confirm),
        onConfirm = {
            onConfirm()
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}
