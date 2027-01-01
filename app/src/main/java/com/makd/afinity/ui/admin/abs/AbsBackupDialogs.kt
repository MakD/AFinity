package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.ui.admin.components.AdminNumberDialog
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.AfinityTextField

private val BACKUPS_TO_KEEP_RANGE = 1..99
private val MAX_SIZE_RANGE = 0..Int.MAX_VALUE

@Composable
internal fun BackupsToKeepDialog(
    current: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AdminNumberDialog(
        title = stringResource(R.string.abs_backup_keep),
        label = stringResource(R.string.abs_backup_keep),
        help = stringResource(R.string.abs_backup_keep_help),
        invalidText = stringResource(R.string.abs_backup_keep_invalid),
        range = BACKUPS_TO_KEEP_RANGE,
        current = current,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun MaxBackupSizeDialog(
    current: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AdminNumberDialog(
        title = stringResource(R.string.abs_backup_max_size),
        label = stringResource(R.string.abs_backup_max_size_label),
        help = stringResource(R.string.abs_backup_max_size_help),
        invalidText = stringResource(R.string.abs_backup_max_size_invalid),
        range = MAX_SIZE_RANGE,
        current = current,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun RestoreBackupDialog(
    created: String,
    itemFilesTask: AbsTask?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val word = stringResource(R.string.abs_backup_restore_word)
    var typed by rememberSaveable { mutableStateOf("") }

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_backup_restore_title),
        subject = created,
        message = stringResource(R.string.abs_backup_restore_message),
        confirmLabel = stringResource(R.string.abs_backup_restore),
        warning = itemFilesTask?.let { itemFilesWaitText(it) },
        enabled = itemFilesTask == null && typed.trim().equals(word, ignoreCase = true),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        extra = {
            AfinityErrorBanner(message = stringResource(R.string.abs_backup_restore_warning))
            AfinityTextField(
                value = typed,
                onValueChange = { typed = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_backup_restore_type_fmt, word),
                keyboardOptions =
                    KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                    ),
            )
        },
    )
}
