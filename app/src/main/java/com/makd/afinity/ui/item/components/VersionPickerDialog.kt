package com.makd.afinity.ui.item.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinitySource
import com.makd.afinity.ui.components.AfinityOptionRow
import com.makd.afinity.ui.components.AfinityPickerDialog
import com.makd.afinity.ui.components.formatRuntimeTicks

@Composable
fun VersionPickerDialog(
    sources: List<AfinitySource>,
    onVersionSelected: (AfinitySource) -> Unit,
    onDismiss: () -> Unit,
    selectedSourceId: String? = null,
) {
    AfinityPickerDialog(
        title = stringResource(R.string.player_version_title),
        subtitle = stringResource(R.string.version_dialog_subtitle),
        onDismiss = onDismiss,
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(sources, key = { it.id }) { source ->
                AfinityOptionRow(
                    label =
                        source.name.takeIf { it.isNotBlank() && it != "Default" }
                            ?: stringResource(R.string.player_version_default_label),
                    description = buildVersionDetail(source),
                    selected = source.id == selectedSourceId,
                    onClick = { onVersionSelected(source) },
                )
            }
        }
    }
}

internal fun resolutionLabel(height: Int): String =
    when {
        height > 2160 -> "8K"
        height > 1080 -> "4K"
        height > 720 -> "1080p"
        height > 480 -> "720p"
        else -> "${height}p"
    }

@Composable
private fun buildVersionDetail(source: AfinitySource): String {
    val parts = mutableListOf<String>()
    source.runtimeTicks?.takeIf { it > 0L }?.let { parts += formatRuntimeTicks(it) }
    val h = source.height
    val w = source.width
    if (h != null && h > 0) {
        parts += resolutionLabel(h)
    } else if (w != null && w > 0) {
        parts += "${w}×?"
    }
    source.videoCodec?.uppercase()?.let { parts += it }
    source.audioCodec?.uppercase()?.let { parts += it }
    val bitrate = source.bitrate
    if (bitrate != null && bitrate > 0) {
        parts += stringResource(R.string.unit_mbps_fmt, (bitrate / 1_000_000).toInt())
    }
    return parts.joinToString(" · ")
}
