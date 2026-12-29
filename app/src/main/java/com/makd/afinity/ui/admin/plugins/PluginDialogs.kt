package com.makd.afinity.ui.admin.plugins

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityConfirmDialog

@Composable
internal fun PluginInstallDialog(
    plugin: CatalogPluginRow,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityConfirmDialog(
        title = stringResource(R.string.plugin_install_title),
        message =
            stringResource(
                R.string.plugin_install_message,
                plugin.name,
                plugin.latestVersion,
                plugin.repositoryName,
            ),
        confirmLabel =
            stringResource(
                if (plugin.hasUpdate) R.string.plugin_action_update
                else R.string.plugin_action_install,
            ),
        destructive = false,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
