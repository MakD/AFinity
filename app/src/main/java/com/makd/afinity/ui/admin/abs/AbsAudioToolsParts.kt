package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_CODEC_AAC
import com.makd.afinity.data.models.audiobookshelf.ABS_CODEC_COPY
import com.makd.afinity.data.models.audiobookshelf.ABS_CODEC_OPUS
import com.makd.afinity.data.models.audiobookshelf.ABS_M4B_BITRATES
import com.makd.afinity.data.models.audiobookshelf.ABS_M4B_CHANNELS
import com.makd.afinity.data.models.audiobookshelf.ABS_M4B_CODECS
import com.makd.afinity.data.models.audiobookshelf.AbsFileTag
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.audiobookshelf.AbsTrackFile
import com.makd.afinity.data.models.audiobookshelf.AbsTrackSort
import com.makd.afinity.data.models.audiobookshelf.AudioFile
import com.makd.afinity.data.models.audiobookshelf.availableSorts
import com.makd.afinity.ui.admin.components.AdminCardShape
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminFieldHeader
import com.makd.afinity.ui.admin.components.AdminProgressRow
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.adminGroupShape
import com.makd.afinity.ui.admin.config.RankPill
import com.makd.afinity.ui.admin.tasks.formatTaskProgress
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.util.formatFileSize
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState

private const val MONO = "1"
private const val STEREO = "2"
private const val FULL_PERCENT = 100.0
private const val LEFT_OUT_ALPHA = 0.5f
private const val NO_POSITION = "–"

private val TAG_LABELS =
    mapOf(
        "title" to R.string.admin_field_title,
        "TIT3" to R.string.abs_edit_subtitle,
        "artist" to R.string.abs_author_label,
        "composer" to R.string.abs_tags_narrator,
        "grouping" to R.string.abs_tab_series,
        "date" to R.string.admin_field_year,
        "genre" to R.string.admin_section_genres,
        "publisher" to R.string.abs_publisher,
        "description" to R.string.abs_edit_description,
    )

@get:StringRes
private val AbsTrackSort.labelRes: Int
    get() =
        when (this) {
            AbsTrackSort.CUSTOM -> R.string.abs_tracks_sort_own
            AbsTrackSort.CURRENT -> R.string.abs_tracks_sort_current
            AbsTrackSort.TRACK_FROM_NAME -> R.string.abs_tracks_sort_track_name
            AbsTrackSort.TRACK_FROM_TAGS -> R.string.abs_tracks_sort_track_tags
            AbsTrackSort.DISC_FROM_NAME -> R.string.abs_tracks_sort_disc_name
            AbsTrackSort.DISC_FROM_TAGS -> R.string.abs_tracks_sort_disc_tags
            AbsTrackSort.FILE_NAME -> R.string.abs_tracks_sort_file_name
        }

@Composable
internal fun TrackFields(state: AbsAudioToolsUiState, viewModel: AbsAudioToolsViewModel) {
    AdminDropdownField(
        label = stringResource(R.string.sort_title),
        valueLabel = stringResource(state.sort.labelRes),
        entries =
            state.tracks
                .availableSorts()
                .filter { it != AbsTrackSort.CUSTOM }
                .map { stringResource(it.labelRes) to it },
        isSelected = { it == state.sort },
        onSelect = viewModel::sortBy,
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.tracks.none { it.isUsed }) {
        Text(
            text = stringResource(R.string.abs_tracks_none_used),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

internal fun LazyListScope.trackRows(
    state: AbsAudioToolsUiState,
    viewModel: AbsAudioToolsViewModel,
    reorderState: ReorderableLazyListState,
) {
    val tracks = state.tracks
    val canMove = tracks.size > 1 && !state.isBusy
    itemsIndexed(items = tracks, key = { _, track -> track.ino }) { index, track ->
        ReorderableItem(reorderState, key = track.ino) { isDragging ->
            val elevation by animateDpAsState(if (isDragging) 8.dp else 0.dp, label = "drag_elev")
            val previous = tracks.getOrNull(index - 1)
            val next = tracks.getOrNull(index + 1)
            TrackRow(
                track = track,
                position =
                    if (track.isUsed) tracks.take(index + 1).count { it.isUsed }.toString()
                    else NO_POSITION,
                isFirst = previous == null,
                isLast = next == null,
                enabled = !state.isBusy,
                elevation = elevation,
                handleModifier = Modifier.draggableHandle(enabled = canMove),
                onToggleUsed = { viewModel.toggleUsed(track.ino) },
                onMoveUp =
                    previous?.takeIf { canMove }?.let { { viewModel.move(track.ino, it.ino) } },
                onMoveDown =
                    next?.takeIf { canMove }?.let { { viewModel.move(track.ino, it.ino) } },
            )
        }
    }
}

@Composable
private fun TrackRow(
    track: AbsTrackFile,
    position: String,
    isFirst: Boolean,
    isLast: Boolean,
    enabled: Boolean,
    elevation: Dp,
    handleModifier: Modifier,
    onToggleUsed: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
) {
    val moveUpLabel = stringResource(R.string.cd_provider_move_up, track.name)
    val moveDownLabel = stringResource(R.string.cd_provider_move_down, track.name)
    val contentAlpha = if (track.isUsed) 1f else LEFT_OUT_ALPHA
    Surface(
        shape =
            if (elevation > 0.dp) AdminCardShape
            else adminGroupShape(isFirst = isFirst, isLast = isLast),
        color =
            if (elevation > 0.dp) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = elevation,
        modifier =
            Modifier.fillMaxWidth().semantics {
                customActions =
                    listOfNotNull(
                        onMoveUp?.let { move ->
                            CustomAccessibilityAction(moveUpLabel) {
                                move()
                                true
                            }
                        },
                        onMoveDown?.let { move ->
                            CustomAccessibilityAction(moveDownLabel) {
                                move()
                                true
                            }
                        },
                    )
            },
    ) {
        Column {
            if (!isFirst && elevation == 0.dp) SettingsDivider(startPadding = 16.dp)
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RankPill(text = position)
                Column(modifier = Modifier.weight(1f).alpha(contentAlpha)) {
                    Text(
                        text = track.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val facts = track.file.factsText()
                    if (facts.isNotEmpty()) {
                        Text(
                            text = facts,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AdminRowButton(
                        iconRes =
                            if (track.isUsed) R.drawable.ic_circle_minus
                            else R.drawable.ic_circle_plus,
                        contentDescription =
                            stringResource(
                                if (track.isUsed) R.string.cd_abs_tracks_leave_out_fmt
                                else R.string.cd_abs_tracks_use_fmt,
                                track.name,
                            ),
                        onClick = onToggleUsed,
                        enabled = enabled,
                        active = !track.isUsed,
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.ic_swap_vert),
                        contentDescription = stringResource(R.string.cd_provider_drag_reorder),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = handleModifier.padding(12.dp).size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioFile.factsText(): String {
    val context = LocalContext.current
    return listOfNotNull(
            duration?.takeIf { it > 0 }?.let { formatRuntimeSeconds(it) },
            metadata.size?.let { formatFileSize(context, it) },
        )
        .joinToString(" • ")
}

@Composable
internal fun TagFields(
    state: AbsAudioToolsUiState,
    viewModel: AbsAudioToolsViewModel,
    onWriteTags: () -> Unit,
) {
    val fileCount = state.audio?.usedFiles.orEmpty().size
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        SettingsSwitchItem(
            title = stringResource(R.string.abs_tags_keep_copy),
            subtitle = stringResource(R.string.abs_tags_keep_copy_summary),
            checked = state.keepsCopy,
            onCheckedChange = viewModel::setKeepsCopy,
            enabled = !state.isWorking,
        )
    }
    val embedTask = state.embedTask
    when {
        embedTask != null ->
            RunningGroup(
                title = stringResource(R.string.abs_task_embed_metadata),
                task = embedTask,
                state = state,
            )
        state.areTagsQueued ->
            SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
                AdminProgressRow(
                    title = stringResource(R.string.abs_task_embed_metadata),
                    subtitle = stringResource(R.string.abs_find_episodes_waiting),
                    iconRes = R.drawable.ic_bookmark,
                )
            }
        else ->
            Button(
                onClick = onWriteTags,
                enabled = !state.isBusy && !state.isWorking && fileCount > 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    text =
                        stringResource(R.string.abs_tags_write_into_fmt, fileCountText(fileCount)),
                )
            }
    }
    InfoList(
        listOfNotNull(
            stringResource(R.string.abs_tags_info_what),
            stringResource(R.string.abs_tags_info_chapters).takeIf { fileCount > 1 },
            stringResource(R.string.abs_tags_info_leave),
        ),
    )
}

internal fun LazyListScope.tagRows(
    state: AbsAudioToolsUiState,
    viewModel: AbsAudioToolsViewModel,
) {
    val tags = state.tags
    if (tags == null) {
        if (state.tagsFailed) {
            item(key = "tags_failed") {
                AdminStateMessage(
                    iconRes = R.drawable.ic_cloud_off,
                    title = stringResource(R.string.abs_tags_list_title),
                    message = stringResource(R.string.abs_tags_list_failed),
                    actionText = stringResource(R.string.action_retry),
                    onAction = viewModel::retryTags,
                )
            }
        }
        return
    }
    item(key = "tags_title") {
        AdminFieldHeader(
            title = stringResource(R.string.abs_tags_list_title),
            modifier = Modifier.padding(start = 16.dp),
        )
    }
    val chapterCount =
        state.audio?.takeIf { it.usedFiles.size == 1 }?.chapterCount?.takeIf { it > 0 }
    val lastIndex = if (chapterCount == null) tags.lastIndex else tags.size
    itemsIndexed(items = tags, key = { _, tag -> "tag_${tag.key}" }) { index, tag ->
        GroupedRow(isFirst = index == 0, isLast = index == lastIndex) { TagRow(tag) }
    }
    if (chapterCount != null) {
        item(key = "tag_chapters") {
            GroupedRow(isFirst = tags.isEmpty(), isLast = true) {
                SettingsItem(
                    title = stringResource(R.string.chapters_title),
                    subtitle = chapterCount.toString(),
                )
            }
        }
    }
}

@Composable
private fun TagRow(tag: AbsFileTag) {
    SettingsItem(
        title = TAG_LABELS[tag.key]?.let { stringResource(it) } ?: tag.key,
        subtitle = tag.value,
    )
}

@Composable
private fun GroupedRow(isFirst: Boolean, isLast: Boolean, content: @Composable () -> Unit) {
    Surface(
        shape = adminGroupShape(isFirst = isFirst, isLast = isLast),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            if (!isFirst) SettingsDivider(startPadding = 16.dp)
            content()
        }
    }
}

@Composable
internal fun M4bFields(state: AbsAudioToolsUiState, viewModel: AbsAudioToolsViewModel) {
    val current = state.current
    val nowCodec =
        current?.codec?.ifBlank { null }?.let { stringResource(R.string.abs_m4b_now_fmt, it) }
    val nowBitrate =
        current
            ?.bitrateKbps
            ?.takeIf { it > 0 }
            ?.let {
                val bitrate = stringResource(R.string.abs_m4b_kbps_fmt, it)
                stringResource(R.string.abs_m4b_now_fmt, bitrate)
            }
    val nowChannels =
        current?.channels?.let { channels ->
            val layout = current.channelLayout
            stringResource(
                R.string.abs_m4b_now_fmt,
                if (layout == null) channels.toString() else "$channels ($layout)",
            )
        }
    if (state.typesOwnValues) {
        val own = state.ownOptions
        OwnValueField(R.string.media_info_label_codec, own.codec, nowCodec) {
            viewModel.setOptions { copy(codec = it) }
        }
        OwnValueField(R.string.media_info_label_bitrate, own.bitrate, nowBitrate) {
            viewModel.setOptions { copy(bitrate = it) }
        }
        OwnValueField(R.string.media_info_label_channels, own.channels, nowChannels) {
            viewModel.setOptions { copy(channels = it) }
        }
    } else {
        val options = state.options
        AdminDropdownField(
            label = stringResource(R.string.media_info_label_codec),
            valueLabel = codecLabel(options.codec),
            entries = ABS_M4B_CODECS.map { codecLabel(it) to it },
            isSelected = { it == options.codec },
            onSelect = { viewModel.setOptions { copy(codec = it) } },
            modifier = Modifier.fillMaxWidth(),
            supportingText = nowCodec,
        )
        if (options.codec != ABS_CODEC_COPY) {
            AdminDropdownField(
                label = stringResource(R.string.media_info_label_bitrate),
                valueLabel = options.bitrate,
                entries = ABS_M4B_BITRATES.map { it to it },
                isSelected = { it == options.bitrate },
                onSelect = { viewModel.setOptions { copy(bitrate = it) } },
                modifier = Modifier.fillMaxWidth(),
                supportingText = nowBitrate,
            )
            AdminDropdownField(
                label = stringResource(R.string.media_info_label_channels),
                valueLabel = channelsLabel(options.channels),
                entries = ABS_M4B_CHANNELS.map { channelsLabel(it) to it },
                isSelected = { it == options.channels },
                onSelect = { viewModel.setOptions { copy(channels = it) } },
                modifier = Modifier.fillMaxWidth(),
                supportingText = nowChannels,
            )
        }
    }
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        SettingsSwitchItem(
            title = stringResource(R.string.abs_m4b_own_values),
            subtitle = stringResource(R.string.abs_m4b_own_values_summary),
            checked = state.typesOwnValues,
            onCheckedChange = viewModel::setTypesOwnValues,
            enabled = !state.isWorking,
        )
    }
}

@Composable
private fun OwnValueField(
    @StringRes labelRes: Int,
    value: String,
    supportingText: String?,
    onChange: (String) -> Unit,
) {
    AfinityTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(labelRes),
        supportingText = supportingText,
    )
}

@Composable
private fun codecLabel(codec: String): String =
    when (codec) {
        ABS_CODEC_COPY -> stringResource(R.string.abs_m4b_codec_copy)
        ABS_CODEC_AAC,
        ABS_CODEC_OPUS -> codec.uppercase()
        else -> codec
    }

@Composable
private fun channelsLabel(channels: String): String =
    when (channels) {
        MONO -> stringResource(R.string.audio_channels_mono)
        STEREO -> stringResource(R.string.audio_channels_stereo)
        else -> channels
    }

internal fun LazyListScope.m4bItems(
    state: AbsAudioToolsUiState,
    viewModel: AbsAudioToolsViewModel,
) {
    item(key = "m4b") {
        val fileCount = state.audio?.usedFiles.orEmpty().size
        val encodeTask = state.encodeTask
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (encodeTask != null) {
                RunningGroup(
                    title = stringResource(R.string.abs_m4b_running),
                    task = encodeTask,
                    state = state,
                    onStop = viewModel::stopM4b,
                )
            } else {
                Button(
                    onClick = viewModel::makeM4b,
                    enabled = !state.isBusy && !state.isWorking && fileCount > 0,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(text = stringResource(R.string.abs_m4b_make))
                }
            }
            InfoList(
                listOf(
                    stringResource(R.string.abs_m4b_info_result_fmt, fileCountText(fileCount)),
                    stringResource(R.string.abs_m4b_info_originals),
                    stringResource(R.string.abs_m4b_info_time),
                    stringResource(R.string.abs_m4b_info_watcher),
                ),
            )
        }
    }
}

@Composable
private fun RunningGroup(
    title: String,
    task: AbsTask,
    state: AbsAudioToolsUiState,
    onStop: (() -> Unit)? = null,
) {
    val encoding = task.data?.encodeOptions
    val progress =
        task.progress?.let { formatTaskProgress(it.toDouble()) }
            ?: stringResource(R.string.category_running)
    val settings =
        listOfNotNull(
                encoding?.codec?.let { codecLabel(it) },
                encoding?.bitrate.takeIf { encoding?.codec != ABS_CODEC_COPY },
                encoding
                    ?.channels
                    .takeIf { encoding?.codec != ABS_CODEC_COPY }
                    ?.let { channelsLabel(it) },
            )
            .joinToString(", ")
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        AdminProgressRow(
            title = title,
            subtitle = listOf(progress, settings).filter { it.isNotEmpty() }.joinToString(" • "),
            iconRes = R.drawable.ic_book_audio,
            percent = task.progress,
        )
        if (onStop != null) {
            AbsDangerButton(
                label = stringResource(R.string.task_stop_run),
                onClick = onStop,
                enabled = !state.isBusy,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
        val files = state.audio?.usedFiles.orEmpty()
        if (files.size > 1) {
            files.forEach { file ->
                SettingsDivider(startPadding = 16.dp)
                val percent = state.trackPercents[file.ino]
                SettingsItem(
                    title = file.metadata.filename,
                    subtitle =
                        when {
                            percent == null -> stringResource(R.string.abs_find_episodes_waiting)
                            percent >= FULL_PERCENT -> stringResource(R.string.abs_finished)
                            else -> formatTaskProgress(percent)
                        },
                    trailing =
                        if (percent != null && percent >= FULL_PERCENT) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_circle_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            null
                        },
                )
            }
        }
    }
}

@Composable
private fun InfoList(texts: List<String>) {
    Surface(
        shape = AdminCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_info),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                texts.forEach { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
