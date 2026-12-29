package com.makd.afinity.ui.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinitySource
import com.makd.afinity.data.models.media.runtimeTicksFor
import com.makd.afinity.ui.components.AfinityOptionRow
import com.makd.afinity.ui.components.formatRuntimeTicks
import java.util.Locale

@Composable
fun VersionPickerSheet(
    sources: List<AfinitySource>,
    currentSourceId: String?,
    onVersionSelected: (AfinitySource) -> Unit,
    onDismiss: () -> Unit,
) {
    val selectedFocus = remember { FocusRequester() }
    PlayerPanel(
        onDismiss = onDismiss,
        maxWidth = 420.dp,
        maxHeight = 440.dp,
        startFocus = selectedFocus.takeIf { sources.any { it.id == currentSourceId } },
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            PlayerPanelHeader(
                title = stringResource(R.string.player_version_title),
                onClose = onDismiss,
                modifier = Modifier.padding(bottom = 16.dp),
            )
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                sources.forEach { source ->
                    val selected = source.id == currentSourceId
                    AfinityOptionRow(
                        label =
                            source.name.ifBlank {
                                stringResource(R.string.player_version_default_label)
                            },
                        description =
                            buildVersionSubLabel(source, sources.runtimeTicksFor(source.id)),
                        selected = selected,
                        onClick = {
                            onVersionSelected(source)
                            onDismiss()
                        },
                        modifier =
                            if (selected) Modifier.focusRequester(selectedFocus) else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun buildVersionSubLabel(source: AfinitySource, runtimeTicks: Long?): String {
    return buildList {
            runtimeTicks?.let { add(formatRuntimeTicks(it)) }
            val w = source.width
            val h = source.height
            if (w != null && h != null && w > 0 && h > 0) add("${w}×${h}")
            source.videoCodec?.uppercase()?.let { if (it.isNotBlank()) add(it) }
            source.bitrate?.let { bps ->
                val mbps = bps / 1_000_000.0
                val formatted = String.format(Locale.getDefault(), "%.1f", mbps)
                add(stringResource(R.string.player_quality_mbps_fmt, formatted))
            }
            source.container?.uppercase()?.let { if (it.isNotBlank()) add(it) }
        }
        .joinToString(" · ")
}
