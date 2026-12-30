package com.makd.afinity.ui.admin.abs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsCachePart
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem

@Composable
internal fun itemFilesWaitText(task: AbsTask): String =
    stringResource(R.string.abs_cache_wait_fmt, absTaskTitle(task))

@Composable
internal fun AbsCacheSection(
    isClearing: Boolean,
    itemFilesTask: AbsTask?,
    onClear: (AbsCachePart) -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf<AbsCachePart?>(null) }
    val waitText =
        when {
            isClearing -> stringResource(R.string.abs_cache_clearing)
            itemFilesTask != null -> itemFilesWaitText(itemFilesTask)
            else -> null
        }

    SettingsGroup(title = stringResource(R.string.abs_cache_title)) {
        SettingsItem(
            title = stringResource(R.string.abs_cache_clear_all),
            subtitle = waitText ?: stringResource(R.string.abs_cache_clear_all_summary),
            onClick = { asking = AbsCachePart.ALL },
            enabled = waitText == null,
            trailing = {},
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsItem(
            title = stringResource(R.string.abs_cache_clear_items),
            subtitle = waitText ?: stringResource(R.string.abs_cache_clear_items_summary),
            onClick = { asking = AbsCachePart.ITEM_FILES },
            enabled = waitText == null,
            trailing = {},
        )
    }

    asking?.let { part ->
        AfinityConfirmDialog(
            title =
                stringResource(
                    when (part) {
                        AbsCachePart.ALL -> R.string.abs_cache_clear_all_title
                        AbsCachePart.ITEM_FILES -> R.string.abs_cache_clear_items_title
                    },
                ),
            message =
                stringResource(
                    when (part) {
                        AbsCachePart.ALL -> R.string.abs_cache_clear_all_message
                        AbsCachePart.ITEM_FILES -> R.string.abs_cache_clear_items_message
                    },
                ),
            warning = waitText ?: stringResource(R.string.abs_cache_originals_warning),
            confirmLabel = stringResource(R.string.action_clear),
            enabled = waitText == null,
            onConfirm = {
                asking = null
                onClear(part)
            },
            onDismiss = { asking = null },
        )
    }
}
