package com.makd.afinity.ui.admin.keys

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import com.makd.afinity.R
import com.makd.afinity.ui.admin.components.AdminCodeBox
import com.makd.afinity.ui.admin.components.AdminNewButton
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.afinityDialogProperties

@Composable
internal fun NewApiKeyButton(onClick: () -> Unit) {
    AdminNewButton(label = stringResource(R.string.api_key_new), onClick = onClick)
}

@Composable
internal fun ApiKeyRow(
    name: String,
    onClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
    details: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_lock_filled),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            details()
        }
        actions()
    }
}

@Composable
internal fun ApiKeyDetail(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
internal fun DeleteApiKeyButton(
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AdminRowButton(
        iconRes = R.drawable.ic_delete,
        contentDescription = contentDescription,
        onClick = onClick,
        enabled = enabled,
        destructive = true,
    )
}

@Composable
internal fun KeyCreatedDialog(
    message: String,
    keyText: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    closesOutside: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { AfinityDialogTitle(text = stringResource(R.string.api_key_created_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AdminCodeBox(text = keyText)
            }
        },
        confirmButton = {
            TextButton(onClick = onCopy) { Text(stringResource(R.string.action_copy)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done)) }
        },
        properties =
            afinityDialogProperties(
                dismissOnBackPress = closesOutside,
                dismissOnClickOutside = closesOutside,
                securePolicy = SecureFlagPolicy.SecureOn,
            ),
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
