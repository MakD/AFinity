package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.utils.takeFocusOnTv

@Composable
fun AfinityConfirmDialog(
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = stringResource(R.string.action_cancel),
    subject: String? = null,
    warning: String? = null,
    destructive: Boolean = true,
    enabled: Boolean = true,
    working: Boolean = false,
    focusDismissOnTv: Boolean = false,
    extraAction: (@Composable () -> Unit)? = null,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val currentWorking by rememberUpdatedState(working)
    val confirmContent: @Composable RowScope.() -> Unit = {
        if (working) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(confirmLabel)
    }

    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = { if (!currentWorking) onDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AfinityDialogTitle(text = title)
                if (subject != null) {
                    Text(
                        text = subject,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (message != null) {
                    Text(text = message, style = MaterialTheme.typography.bodyMedium)
                }
                extra?.invoke(this)
                if (warning != null) AfinityErrorBanner(message = warning)
            }
        },
        confirmButton = {
            if (destructive) {
                Button(
                    onClick = onConfirm,
                    enabled = enabled && !working,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    content = confirmContent,
                )
            } else {
                TextButton(
                    onClick = onConfirm,
                    enabled = enabled && !working,
                    content = confirmContent,
                )
            }
        },
        dismissButton = {
            extraAction?.invoke()
            TextButton(
                onClick = onDismiss,
                enabled = !working,
                modifier = Modifier.takeFocusOnTv(enabled = focusDismissOnTv),
            ) {
                Text(dismissLabel)
            }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
