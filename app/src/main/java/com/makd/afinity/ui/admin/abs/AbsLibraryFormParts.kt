package com.makd.afinity.ui.admin.abs

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.admin.config.ConfigFieldRow
import com.makd.afinity.ui.admin.config.ConfigFormEditor
import com.makd.afinity.ui.admin.config.ConfigFormSections
import com.makd.afinity.ui.admin.config.ConfigFormUiState
import com.makd.afinity.ui.components.AfinityPickerDialog
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem

private const val ICONS_PER_ROW = 5

private val LIBRARY_ICONS =
    linkedMapOf(
        "audiobookshelf" to R.drawable.ic_audiobookshelf_light,
        "books-1" to R.drawable.ic_books,
        "microphone-1" to R.drawable.ic_mic,
        "radio" to R.drawable.ic_radio,
        "podcast" to R.drawable.ic_apple_podcast,
        "database" to R.drawable.ic_database,
        "microphone-2" to R.drawable.ic_microphone,
        "headphones" to R.drawable.ic_headphones,
        "music" to R.drawable.ic_music,
        "video" to R.drawable.ic_video,
        "microphone-3" to R.drawable.ic_broadcast,
        "book-1" to R.drawable.ic_book,
        "books-2" to R.drawable.ic_book_audio,
        "file-picture" to R.drawable.ic_photo,
        "database-1" to R.drawable.ic_server,
        "rocket" to R.drawable.ic_rocket,
        "power" to R.drawable.ic_power,
        "star" to R.drawable.ic_star,
        "heart" to R.drawable.ic_heart,
        "rss" to R.drawable.ic_rss,
    )

@DrawableRes
internal fun absLibraryIconRes(icon: String?, isPodcast: Boolean): Int =
    LIBRARY_ICONS[icon] ?: if (isPodcast) R.drawable.ic_apple_podcast else R.drawable.ic_book_audio

@Composable
internal fun AbsLibraryDetails(
    editor: ConfigFormEditor,
    state: ConfigFormUiState,
    enabled: Boolean,
    isPodcast: Boolean,
    contentType: @Composable () -> Unit,
) {
    var showIcons by rememberSaveable { mutableStateOf(false) }
    val icon = state.choice(LIBRARY_ICON)

    if (showIcons) {
        LibraryIconDialog(
            selected = icon,
            onSelect = { picked ->
                editor.setValue(LIBRARY_ICON, picked)
                showIcons = false
            },
            onDismiss = { showIcons = false },
        )
    }

    SettingsGroup {
        contentType()
        if (state.document != null) {
            state.spec
                ?.sections
                .orEmpty()
                .take(LIBRARY_DETAIL_SECTIONS)
                .flatMap { it.fields }
                .forEach { field ->
                    SettingsDivider(startPadding = 16.dp)
                    ConfigFieldRow(
                        field = field,
                        state = state,
                        enabled = enabled,
                        onSetFlag = editor::setFlag,
                        onSetChoice = editor::setChoice,
                        onSetSelected = editor::setSelected,
                        onSetText = editor::setText,
                        onEditProvider = editor::editProvider,
                        onSetImageOptions = editor::setImageOptions,
                    )
                    if (field.key == LIBRARY_NAME) {
                        SettingsDivider(startPadding = 16.dp)
                        SettingsItem(
                            title = stringResource(R.string.abs_library_icon),
                            onClick = { showIcons = true },
                            enabled = enabled,
                            trailing = {
                                Icon(
                                    painter =
                                        painterResource(id = absLibraryIconRes(icon, isPodcast)),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                        )
                    }
                }
        }
    }
}

@Composable
internal fun AbsLibraryOptions(
    editor: ConfigFormEditor,
    state: ConfigFormUiState,
    enabled: Boolean,
    timeZone: String?,
    onValidateSchedule: suspend (expression: String) -> Result<Unit>,
) {
    if (state.failed) {
        SettingsGroup(title = stringResource(R.string.library_options_title)) {
            SettingsItem(
                icon = painterResource(id = R.drawable.ic_refresh),
                title = stringResource(R.string.library_options_load_failed),
                subtitle = stringResource(R.string.action_retry),
                onClick = editor::load,
            )
        }
    } else if (state.document != null) {
        ConfigFormSections(
            state = state,
            enabled = enabled,
            showAdvanced = true,
            onSetFlag = editor::setFlag,
            onSetChoice = editor::setChoice,
            onSetSelected = editor::setSelected,
            onSetText = editor::setText,
            onEditProvider = editor::editProvider,
            onSetImageOptions = editor::setImageOptions,
            sections = state.spec?.sections.orEmpty().drop(LIBRARY_DETAIL_SECTIONS),
        )
        SettingsGroup(title = stringResource(R.string.task_schedule_title)) {
            AbsScheduleRows(
                label = stringResource(R.string.abs_schedule_scan),
                expression = state.choice(LIBRARY_SCHEDULE),
                defaultExpression = DEFAULT_SCHEDULE,
                nextRunFormat = R.string.abs_schedule_next_scan_fmt,
                enabled = enabled,
                timeZone = timeZone,
                onChange = { editor.setValue(LIBRARY_SCHEDULE, it) },
                onValidate = onValidateSchedule,
            )
        }
    }
}

@Composable
private fun LibraryIconDialog(
    selected: String,
    onSelect: (icon: String) -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityPickerDialog(
        title = stringResource(R.string.abs_library_icon),
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LIBRARY_ICONS.entries.chunked(ICONS_PER_ROW).forEachIndexed { rowIndex, icons ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    icons.forEachIndexed { index, (name, iconRes) ->
                        IconTile(
                            iconRes = iconRes,
                            number = rowIndex * ICONS_PER_ROW + index + 1,
                            selected = name == selected,
                            onClick = { onSelect(name) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IconTile(
    @DrawableRes iconRes: Int,
    number: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color =
            if (selected) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor =
            if (selected) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.height(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = stringResource(R.string.abs_library_icon_fmt, number),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
