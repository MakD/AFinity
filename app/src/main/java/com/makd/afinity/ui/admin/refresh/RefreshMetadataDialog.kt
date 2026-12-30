package com.makd.afinity.ui.admin.refresh

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AfinityOptionRow
import com.makd.afinity.ui.components.AfinitySwitchRow
import com.makd.afinity.ui.components.afinityDialogProperties

private val OptionShape = RoundedCornerShape(12.dp)

@Composable
fun RefreshMetadataDialog(
    itemId: String,
    itemName: String,
    onDismiss: () -> Unit,
    includesChildren: Boolean = false,
    showTrickplay: Boolean = true,
    viewModel: RefreshMetadataViewModel = hiltViewModel(),
    onQueued: (() -> Unit)? = null,
) {
    RefreshMetadataDialog(
        itemIds = listOf(itemId),
        subject = itemName,
        onDismiss = onDismiss,
        includesChildren = includesChildren,
        showTrickplay = showTrickplay,
        viewModel = viewModel,
        onQueued = onQueued,
    )
}

@Composable
fun RefreshMetadataDialog(
    itemIds: List<String>,
    subject: String,
    onDismiss: () -> Unit,
    includesChildren: Boolean = false,
    showTrickplay: Boolean = true,
    viewModel: RefreshMetadataViewModel = hiltViewModel(),
    onQueued: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var mode by remember(itemIds) { mutableStateOf(RefreshMode.Scan) }
    var replaceImages by remember(itemIds) { mutableStateOf(false) }
    var regenerateTrickplay by remember(itemIds) { mutableStateOf(false) }
    var refreshing by remember(itemIds) { mutableStateOf(false) }
    var failed by remember(itemIds) { mutableStateOf(false) }

    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = { if (!refreshing) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AfinityDialogTitle(text = stringResource(R.string.admin_refresh_title))
                Text(
                    text = subject,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (includesChildren) {
                    Text(
                        text = stringResource(R.string.admin_refresh_includes_children),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AfinityOptionRow(
                        label = stringResource(R.string.admin_refresh_mode_scan),
                        selected = mode == RefreshMode.Scan,
                        onClick = { mode = RefreshMode.Scan },
                        description = stringResource(R.string.admin_refresh_mode_scan_desc),
                        enabled = !refreshing,
                    )
                    AfinityOptionRow(
                        label = stringResource(R.string.admin_refresh_mode_missing),
                        selected = mode == RefreshMode.Missing,
                        onClick = { mode = RefreshMode.Missing },
                        description = stringResource(R.string.admin_refresh_mode_missing_desc),
                        enabled = !refreshing,
                    )
                    AfinityOptionRow(
                        label = stringResource(R.string.admin_refresh_mode_replace),
                        selected = mode == RefreshMode.ReplaceAll,
                        onClick = { mode = RefreshMode.ReplaceAll },
                        description = stringResource(R.string.admin_refresh_mode_replace_desc),
                        enabled = !refreshing,
                    )
                }

                if (mode != RefreshMode.Scan) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SwitchRow(
                        label = stringResource(R.string.admin_refresh_replace_images),
                        checked = replaceImages,
                        enabled = !refreshing,
                        onToggle = { replaceImages = it },
                    )
                    if (showTrickplay) {
                        SwitchRow(
                            label = stringResource(R.string.admin_refresh_replace_trickplay),
                            checked = regenerateTrickplay,
                            enabled = !refreshing,
                            onToggle = { regenerateTrickplay = it },
                        )
                    }
                }

                if (failed) {
                    Text(
                        text = stringResource(R.string.admin_refresh_failed),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    refreshing = true
                    failed = false
                    viewModel.refresh(itemIds, mode, replaceImages, regenerateTrickplay) { queued ->
                        refreshing = false
                        if (queued) {
                            if (onQueued != null) {
                                onQueued()
                            } else {
                                Toast.makeText(
                                        context,
                                        R.string.admin_refresh_queued,
                                        Toast.LENGTH_SHORT,
                                    )
                                    .show()
                            }
                            currentOnDismiss()
                        } else {
                            failed = true
                        }
                    }
                },
                enabled = !refreshing,
            ) {
                if (refreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(R.string.admin_btn_refresh))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !refreshing) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    AfinitySwitchRow(
        checked = checked,
        onCheckedChange = onToggle,
        modifier = Modifier.clip(OptionShape).heightIn(min = 48.dp),
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
