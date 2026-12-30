package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsMetadataProvider
import com.makd.afinity.data.models.audiobookshelf.AbsNewMetadataProvider
import com.makd.afinity.ui.admin.components.AdminAddSourceDialog
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AfinityPasswordField
import com.makd.afinity.ui.components.afinityDialogProperties

private const val GOOGLE_BOOKS = "Google Books"
private const val ITUNES = "iTunes"
private const val HIDDEN_VALUE = "••••••••••••"

@Composable
internal fun AddAbsMetadataProviderDialog(
    working: Boolean,
    error: AbsCommandError?,
    onConfirm: (AbsNewMetadataProvider) -> Unit,
    onDismiss: () -> Unit,
) {
    var authorization by remember { mutableStateOf("") }
    var isRevealed by remember { mutableStateOf(false) }

    AdminAddSourceDialog(
        title = stringResource(R.string.abs_providers_add),
        addressLabel = stringResource(R.string.abs_providers_address),
        working = working,
        warning = error?.text(),
        onConfirm = { name, address ->
            onConfirm(
                AbsNewMetadataProvider(
                    name = name,
                    address = address.trimEnd('/'),
                    authorization = authorization.trim().ifEmpty { null },
                ),
            )
        },
        onDismiss = onDismiss,
        extraFields = {
            AfinityPasswordField(
                value = authorization,
                onValueChange = { authorization = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_providers_authorization_optional),
                revealed = isRevealed,
                trailingIcon = {
                    RevealButton(isRevealed = isRevealed, onClick = { isRevealed = !isRevealed })
                },
            )
        },
    )
}

@Composable
internal fun AbsMetadataProviderDetailsDialog(
    provider: AbsMetadataProvider,
    onDismiss: () -> Unit,
) {
    var isRevealed by remember(provider.id) { mutableStateOf(false) }
    val authorization = provider.authorization?.takeIf { it.isNotEmpty() }

    AlertDialog(
        properties =
            afinityDialogProperties(
                securePolicy =
                    if (isRevealed) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit,
            ),
        onDismissRequest = onDismiss,
        title = { AfinityDialogTitle(text = provider.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DetailValue(
                    label = stringResource(R.string.abs_providers_address),
                    value = provider.address,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DetailValue(
                        label = stringResource(R.string.abs_providers_authorization),
                        value =
                            when {
                                authorization == null -> stringResource(R.string.config_not_set)
                                isRevealed -> authorization
                                else -> HIDDEN_VALUE
                            },
                        modifier = Modifier.weight(1f),
                    )
                    if (authorization != null) {
                        RevealButton(
                            isRevealed = isRevealed,
                            onClick = { isRevealed = !isRevealed },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
internal fun RemoveAbsMetadataProviderDialog(
    provider: AbsMetadataProvider,
    libraryNames: List<String>?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val replacement = if (provider.isForPodcasts) ITUNES else GOOGLE_BOOKS
    val libraryNote =
        when {
            libraryNames == null ->
                stringResource(R.string.abs_providers_remove_libraries_unknown_fmt, replacement)
            libraryNames.isEmpty() -> null
            else ->
                stringResource(
                    R.string.abs_providers_remove_libraries_fmt,
                    replacement,
                    libraryNames.joinToString(", "),
                )
        }

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_providers_remove_title),
        message =
            listOfNotNull(
                    stringResource(R.string.abs_providers_remove_message_fmt, provider.name),
                    libraryNote,
                )
                .joinToString("\n\n"),
        confirmLabel = stringResource(R.string.action_remove),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
private fun DetailValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun RevealButton(isRevealed: Boolean, onClick: () -> Unit) {
    AdminRowButton(
        iconRes = if (isRevealed) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
        contentDescription =
            stringResource(
                if (isRevealed) R.string.cd_abs_providers_authorization_hide
                else R.string.cd_abs_providers_authorization_show,
            ),
        onClick = onClick,
    )
}
