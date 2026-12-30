package com.makd.afinity.ui.audiobookshelf.item.components

import androidx.annotation.StringRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.DeleteItemDialog
import com.makd.afinity.ui.components.SettingsSwitchItem

@Composable
fun AbsDeleteItemDialog(
    title: String,
    isPodcast: Boolean,
    isSingleFile: Boolean,
    deleting: Boolean,
    @StringRes errorRes: Int?,
    onConfirm: (withFiles: Boolean) -> Unit,
    onDismiss: () -> Unit,
    isSeveral: Boolean = false,
) {
    var withFiles by rememberSaveable { mutableStateOf(false) }

    DeleteItemDialog(
        title =
            stringResource(
                if (isSeveral) R.string.abs_batch_delete_title
                else R.string.admin_delete_dialog_title,
            ),
        targetName = title,
        message =
            stringResource(
                if (isSeveral) R.string.abs_batch_delete_message else R.string.abs_delete_message,
            ),
        deleting = deleting,
        errorRes = errorRes,
        onConfirm = { onConfirm(withFiles) },
        onDismiss = onDismiss,
        details = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                SettingsSwitchItem(
                    title = stringResource(R.string.abs_delete_files),
                    subtitle =
                        when {
                            withFiles -> null
                            isSeveral -> stringResource(R.string.abs_batch_delete_files_kept)
                            isPodcast -> stringResource(R.string.abs_delete_files_kept_podcast)
                            else -> stringResource(R.string.abs_delete_files_kept_book)
                        },
                    checked = withFiles,
                    onCheckedChange = { withFiles = it },
                    enabled = !deleting,
                )
            }
            if (withFiles) {
                AfinityErrorBanner(
                    message =
                        stringResource(
                            when {
                                isSeveral -> R.string.abs_batch_delete_files_warning
                                isSingleFile -> R.string.abs_delete_file_warning
                                else -> R.string.abs_delete_folder_warning
                            },
                        ),
                )
            }
        },
    )
}
