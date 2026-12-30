package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.makd.afinity.R

data class SelectionBarAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

@Composable
internal fun AfinitySelectionTopBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    actions: List<DetailMenuAction>,
) {
    AfinityTopBar(
        title = { AfinityTopAppBarTitle(stringResource(R.string.downloads_selected_fmt, count)) },
        navigationIcon = {
            AfinityTopBarButton(
                onClick = onClose,
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.cd_downloads_exit_selection),
            )
        },
        actions = {
            TextButton(onClick = onSelectAll) {
                Text(stringResource(R.string.downloads_select_all))
            }
            if (actions.isNotEmpty()) SelectionMenu(actions)
        },
        backgroundOpacity = { 1f },
    )
}

@Composable
private fun SelectionMenu(actions: List<DetailMenuAction>) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        AfinityTopBarButton(
            onClick = { expanded = true },
            iconRes = R.drawable.ic_dots_vertical,
            contentDescription = stringResource(R.string.watch_path_more_options),
        )
        AfinityActionMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = actions,
        )
    }
}

@Composable
internal fun AfinitySelectionBar(
    primary: SelectionBarAction?,
    delete: SelectionBarAction?,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Row(
            modifier =
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (primary != null) {
                FilledTonalButton(
                    onClick = primary.onClick,
                    enabled = primary.enabled,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(text = primary.label, textAlign = TextAlign.Center)
                }
            }
            if (delete != null) {
                AfinityDangerButton(
                    label = delete.label,
                    onClick = delete.onClick,
                    enabled = delete.enabled,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun AfinityDangerButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(text = label)
    }
}
