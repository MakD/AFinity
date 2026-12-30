package com.makd.afinity.ui.admin.libraries

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.ui.admin.refresh.RefreshMetadataDialog
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import java.util.UUID
import org.jellyfin.sdk.model.api.CollectionTypeOptions

private val TRICKPLAY_LIBRARY_TYPES =
    setOf(
        CollectionTypeOptions.MOVIES,
        CollectionTypeOptions.TVSHOWS,
        CollectionTypeOptions.HOMEVIDEOS,
        CollectionTypeOptions.MUSICVIDEOS,
        CollectionTypeOptions.MIXED,
    )

@Composable
internal fun RenameLibraryDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(currentName) }

    AfinityConfirmDialog(
        title = stringResource(R.string.library_rename_title),
        message = stringResource(R.string.library_rename_summary),
        confirmLabel = stringResource(R.string.action_save),
        destructive = false,
        enabled = name.isNotBlank() && name.trim() != currentName,
        onConfirm = { onConfirm(name) },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.library_name_label),
            )
        },
    )
}

@Composable
internal fun RemoveLibraryDialog(
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String = stringResource(R.string.library_remove_message, name),
) {
    var typed by rememberSaveable { mutableStateOf("") }

    AfinityConfirmDialog(
        title = stringResource(R.string.library_remove_title),
        message = message,
        confirmLabel = stringResource(R.string.action_remove),
        enabled = typed.trim() == name,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = typed,
                onValueChange = { typed = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.library_remove_type_name),
            )
        },
    )
}

@Composable
internal fun ScanLibraryDialog(
    itemId: UUID,
    name: String,
    type: CollectionTypeOptions?,
    onQueued: () -> Unit,
    onDismiss: () -> Unit,
) {
    RefreshMetadataDialog(
        itemId = itemId.toString(),
        itemName = name,
        onDismiss = onDismiss,
        includesChildren = true,
        showTrickplay = type == null || type in TRICKPLAY_LIBRARY_TYPES,
        onQueued = onQueued,
    )
}
