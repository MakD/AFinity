package com.makd.afinity.ui.item.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.download.DownloadQuality
import com.makd.afinity.data.models.media.AfinityMediaStream
import com.makd.afinity.data.models.media.AfinitySource
import com.makd.afinity.data.models.player.MusicQuality
import com.makd.afinity.data.models.player.VideoQuality
import com.makd.afinity.data.storage.StorageVolumeInfo
import com.makd.afinity.player.profile.AndroidDeviceProfileFactory
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityOptionMenuItem
import com.makd.afinity.ui.components.AfinityOptionRow
import com.makd.afinity.ui.components.RowDropdownMenu
import com.makd.afinity.ui.components.SettingsPickerArrow
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.player.components.musicQualityLabel
import com.makd.afinity.ui.player.components.settingsQualityLabel
import com.makd.afinity.util.formatFileSize
import org.jellyfin.sdk.model.api.MediaStreamType

@Composable
fun QualitySelectionDialog(
    sources: List<AfinitySource>,
    onSourceSelected: (AfinitySource) -> Unit,
    onDismiss: () -> Unit,
    volumes: List<StorageVolumeInfo> = emptyList(),
    selectedVolumeId: String? = null,
    onVolumeSelected: (String) -> Unit = {},
    initialQualityBitrate: Int = VideoQuality.ORIGINAL_BITRATE,
    onConfirm: (source: AfinitySource, volumeId: String?, quality: DownloadQuality) -> Unit =
        { source, _, _ ->
            onSourceSelected(source)
        },
) {
    val context = LocalContext.current
    var selectedSource by remember(sources) { mutableStateOf(sources.singleOrNull()) }
    val showSourcePicker = sources.size > 1
    var burnSubtitleIndex by remember(selectedSource) { mutableStateOf<Int?>(null) }
    val qualityOptions =
        remember(selectedSource) {
            val source = selectedSource
            val options =
                if (source == null) {
                    VideoQuality.settingsLadder()
                } else {
                    VideoQuality.optionsFor(
                        sourceBitrate = source.bitrate?.toInt(),
                        sourceWidth =
                            source.mediaStreams
                                .firstOrNull { it.type == MediaStreamType.VIDEO }
                                ?.width ?: source.width,
                    )
                }
            options.filterNot { it.isAuto }.map { it.maxBitrate }
        }
    var qualityBitrate by
        remember(initialQualityBitrate, qualityOptions) {
            mutableStateOf(
                initialQualityBitrate.takeIf { it in qualityOptions }
                    ?: VideoQuality.ORIGINAL_BITRATE,
            )
        }
    val imageSubtitles =
        remember(selectedSource) {
            selectedSource?.mediaStreams.orEmpty().filter { stream ->
                stream.type == MediaStreamType.SUBTITLE &&
                    !stream.isExternal &&
                    stream.codec.lowercase() !in
                        AndroidDeviceProfileFactory.DOWNLOAD_TEXT_SUBTITLE_CODECS
            }
        }
    val isConverting = qualityBitrate > 0
    val audioStreams =
        remember(selectedSource) {
            selectedSource?.mediaStreams.orEmpty().filter { stream ->
                stream.type == MediaStreamType.AUDIO && !stream.isExternal
            }
        }
    var audioStreamIndex by
        remember(selectedSource) {
            mutableStateOf(
                (audioStreams.firstOrNull { it.isDefault } ?: audioStreams.firstOrNull())?.index,
            )
        }

    AfinityConfirmDialog(
        title =
            stringResource(
                if (showSourcePicker) R.string.quality_dialog_title else R.string.action_download,
            ),
        message = if (showSourcePicker) stringResource(R.string.quality_dialog_subtitle) else null,
        confirmLabel = stringResource(R.string.action_download),
        destructive = false,
        enabled = selectedSource != null,
        onConfirm = {
            selectedSource?.let { source ->
                onConfirm(
                    source,
                    selectedVolumeId,
                    DownloadQuality(
                        bitrate = qualityBitrate,
                        burnSubtitleIndex = burnSubtitleIndex.takeIf { isConverting },
                        audioStreamIndex =
                            audioStreamIndex.takeIf { isConverting && audioStreams.size > 1 },
                    ),
                )
            }
            onDismiss()
        },
        onDismiss = onDismiss,
        extra = {
            if (showSourcePicker) {
                OptionGroup {
                    sources.forEach { source ->
                        AfinityOptionRow(
                            label = source.name,
                            description =
                                listOfNotNull(
                                        source.runtimeTicks
                                            ?.takeIf { it > 0L }
                                            ?.let { formatRuntimeTicks(it) },
                                        formatFileSize(context, source.size),
                                    )
                                    .joinToString(" · "),
                            selected = selectedSource == source,
                            onClick = { selectedSource = source },
                        )
                    }
                }
            }

            PickerDropdown(
                label = stringResource(R.string.download_quality_title),
                selected = qualityBitrate,
                options = qualityOptions,
                optionLabel = { bitrate ->
                    settingsQualityLabel(VideoQuality.fromBitrate(bitrate))
                },
                onSelected = { qualityBitrate = it },
            )

            if (isConverting && audioStreams.size > 1) {
                PickerDropdown(
                    label = stringResource(R.string.download_audio_track_title),
                    selected = audioStreamIndex,
                    options = audioStreams.map<AfinityMediaStream, Int?> { it.index },
                    optionLabel = { index ->
                        audioStreams
                            .firstOrNull { it.index == index }
                            ?.let { it.displayTitle ?: it.language }
                            .orEmpty()
                    },
                    onSelected = { audioStreamIndex = it },
                )
            }

            if (isConverting && imageSubtitles.isNotEmpty()) {
                val noneLabel = stringResource(R.string.download_burn_subtitles_none)

                PickerDropdown(
                    label = stringResource(R.string.download_burn_subtitles_title),
                    selected = burnSubtitleIndex,
                    options = listOf<Int?>(null) + imageSubtitles.map { it.index },
                    optionLabel = { index ->
                        imageSubtitles
                            .firstOrNull { it.index == index }
                            ?.let { it.displayTitle ?: it.language } ?: noneLabel
                    },
                    onSelected = { burnSubtitleIndex = it },
                )
            }

            StorageVolumeOptions(
                volumes = volumes,
                selectedVolumeId = selectedVolumeId,
                onVolumeSelected = onVolumeSelected,
            )
        },
    )
}

@Composable
fun StorageLocationDialog(
    volumes: List<StorageVolumeInfo>,
    selectedVolumeId: String?,
    onVolumeSelected: (String) -> Unit,
    onConfirm: (DownloadQuality) -> Unit,
    onDismiss: () -> Unit,
    initialQualityBitrate: Int = VideoQuality.ORIGINAL_BITRATE,
    showQuality: Boolean = true,
) {
    var qualityBitrate by remember(initialQualityBitrate) { mutableStateOf(initialQualityBitrate) }
    val qualityOptions = remember {
        VideoQuality.settingsLadder().filterNot { it.isAuto }.map { it.maxBitrate }
    }

    AfinityConfirmDialog(
        title = stringResource(R.string.action_download),
        message = null,
        confirmLabel = stringResource(R.string.action_download),
        destructive = false,
        enabled = volumes.size <= 1 || selectedVolumeId != null,
        onConfirm = {
            onConfirm(DownloadQuality(bitrate = qualityBitrate))
            onDismiss()
        },
        onDismiss = onDismiss,
        extra = {
            if (showQuality) {
                PickerDropdown(
                    label = stringResource(R.string.download_quality_title),
                    selected = qualityBitrate,
                    options = qualityOptions,
                    optionLabel = { bitrate ->
                        settingsQualityLabel(VideoQuality.fromBitrate(bitrate))
                    },
                    onSelected = { qualityBitrate = it },
                )
            }

            StorageVolumeOptions(
                volumes = volumes,
                selectedVolumeId = selectedVolumeId,
                onVolumeSelected = onVolumeSelected,
            )
        },
    )
}

@Composable
fun MusicDownloadQualityDialog(
    initialBitrate: Int,
    onConfirm: (DownloadQuality, String?) -> Unit,
    onDismiss: () -> Unit,
    volumes: List<StorageVolumeInfo> = emptyList(),
    initialVolumeId: String? = null,
) {
    var selectedBitrate by remember(initialBitrate) { mutableStateOf(initialBitrate) }
    var selectedVolumeId by remember(initialVolumeId) { mutableStateOf(initialVolumeId) }
    val showVolumePicker = volumes.size > 1
    val options = remember { MusicQuality.options() }

    AfinityConfirmDialog(
        title = stringResource(R.string.download_quality_title),
        message = null,
        confirmLabel = stringResource(R.string.action_download),
        destructive = false,
        enabled = !showVolumePicker || selectedVolumeId != null,
        onConfirm = {
            onConfirm(
                DownloadQuality(bitrate = selectedBitrate),
                selectedVolumeId.takeIf { showVolumePicker },
            )
            onDismiss()
        },
        onDismiss = onDismiss,
        extra = {
            OptionGroup {
                options.forEach { option ->
                    AfinityOptionRow(
                        label = musicQualityLabel(option),
                        selected = selectedBitrate == option.maxBitrate,
                        onClick = { selectedBitrate = option.maxBitrate },
                    )
                }
            }

            StorageVolumeOptions(
                volumes = volumes,
                selectedVolumeId = selectedVolumeId,
                onVolumeSelected = { selectedVolumeId = it },
            )
        },
    )
}

@Composable
private fun OptionGroup(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
}

@Composable
private fun StorageVolumeOptions(
    volumes: List<StorageVolumeInfo>,
    selectedVolumeId: String?,
    onVolumeSelected: (String) -> Unit,
) {
    if (volumes.size <= 1) return

    Text(
        text = stringResource(R.string.download_location_section),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp),
    )

    OptionGroup {
        volumes.forEach { volume ->
            AfinityOptionRow(
                label = volume.displayName,
                selected = selectedVolumeId == volume.id,
                onClick = { onVolumeSelected(volume.id) },
            )
        }
    }
}

@Composable
private fun <T> PickerDropdown(
    label: String,
    selected: T,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onSelected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = optionLabel(selected),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SettingsPickerArrow()
            }
        }

        RowDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                AfinityOptionMenuItem(
                    text = optionLabel(option),
                    selected = option == selected,
                    onClick = {
                        onSelected(option)
                        expanded = false
                    },
                )
            }
        }
    }
}
