package com.makd.afinity.ui.admin.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityConfirmDialog

class AdminNavigationGuard {
    var hasUnsavedChanges by mutableStateOf(false)
}

val LocalAdminNavigationGuard = staticCompositionLocalOf<AdminNavigationGuard?> { null }

@Composable
fun ReportUnsavedChanges(hasUnsavedChanges: Boolean) {
    val guard = LocalAdminNavigationGuard.current ?: return
    DisposableEffect(guard, hasUnsavedChanges) {
        guard.hasUnsavedChanges = hasUnsavedChanges
        onDispose { guard.hasUnsavedChanges = false }
    }
}

@Composable
fun AdminDiscardDialog(message: String, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    AfinityConfirmDialog(
        title = stringResource(R.string.admin_metadata_discard_title),
        message = message,
        confirmLabel = stringResource(R.string.admin_metadata_discard),
        dismissLabel = stringResource(R.string.admin_metadata_keep_editing),
        onConfirm = onDiscard,
        onDismiss = onDismiss,
    )
}
