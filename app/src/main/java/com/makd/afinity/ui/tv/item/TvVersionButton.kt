package com.makd.afinity.ui.tv.item

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.item.components.shared.MediaSourceOption
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.utils.takeFocusOnTv

private const val MAX_HEIGHT_FRACTION = 0.8f
private val WindowMaxWidth = 460.dp

@Composable
internal fun TvVersionButton(
    options: List<MediaSourceOption>,
    selected: MediaSourceOption?,
    onSelect: (MediaSourceOption) -> Unit,
    size: Dp,
) {
    if (options.size < 2) return
    var isOpen by remember { mutableStateOf(false) }
    val title = stringResource(R.string.player_version_title)

    TvActionButton(
        iconRes = R.drawable.ic_versions,
        label = selected?.name ?: title,
        onClick = { isOpen = true },
        size = size,
        description = listOfNotNull(title, selected?.name).joinToString(", "),
    )

    if (isOpen) {
        TvVersionWindow(
            title = title,
            options = options,
            selected = selected ?: options.first(),
            onSelect = { option ->
                isOpen = false
                onSelect(option)
            },
            onDismiss = { isOpen = false },
        )
    }
}

@Composable
private fun TvVersionWindow(
    title: String,
    options: List<MediaSourceOption>,
    selected: MediaSourceOption,
    onSelect: (MediaSourceOption) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = afinityDialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier =
                    Modifier.widthIn(max = WindowMaxWidth)
                        .fillMaxWidth()
                        .heightIn(max = windowHeightDp() * MAX_HEIGHT_FRACTION),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AfinityDialogTitle(text = title)
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        options.forEach { option ->
                            TvVersionRow(
                                option = option,
                                isSelected = option.id == selected.id,
                                onClick = { onSelect(option) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvVersionRow(option: MediaSourceOption, isSelected: Boolean, onClick: () -> Unit) {
    val details =
        listOfNotNull(
                option.runtimeTicks?.let { formatRuntimeTicks(it) },
                "${option.quality} ${option.codec}".takeIf { it != option.name },
            )
            .joinToString(" · ")
    Row(
        modifier =
            Modifier.takeFocusOnTv(enabled = isSelected)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(modifier = Modifier.size(24.dp)) {
            if (isSelected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Column {
            Text(
                text = option.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (details.isNotEmpty()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
