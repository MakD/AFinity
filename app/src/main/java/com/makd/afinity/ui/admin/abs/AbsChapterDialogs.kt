package com.makd.afinity.ui.admin.abs

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsChapterRules
import com.makd.afinity.data.models.audiobookshelf.AbsDraftChapter
import com.makd.afinity.player.audiobookshelf.AbsChapterPreview
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityToggleChip
import com.makd.afinity.ui.components.formatClockSeconds
import kotlin.math.ceil
import kotlin.math.floor

private const val MAX_SHIFT_DIGITS = 6
private const val MAX_COUNT_DIGITS = 3

@Composable
internal fun ChapterEditDialog(
    chapters: List<AbsDraftChapter>,
    index: Int,
    duration: Double,
    preview: State<AbsChapterPreview?>,
    onListen: (start: Double) -> Unit,
    onStopListening: () -> Unit,
    onConfirm: (title: String, start: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val chapter = chapters[index]
    val isFirst = index == 0
    val savedStart = formatClockSeconds(chapter.start)
    var title by rememberSaveable { mutableStateOf(chapter.title) }
    var startText by rememberSaveable { mutableStateOf(savedStart) }
    val start =
        if (startText.trim() == savedStart) chapter.start else AbsChapterRules.parseTime(startText)

    fun setStart(text: String) {
        startText = text
        onStopListening()
    }

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_chapters_number_fmt, index + 1),
        message = null,
        confirmLabel = stringResource(R.string.action_done),
        destructive = false,
        enabled = start != null,
        onConfirm = { start?.let { onConfirm(title, it) } },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.admin_field_title),
            )
            if (isFirst) {
                AfinityTextField(
                    value = startText,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.abs_chapters_start),
                    enabled = false,
                    supportingText = stringResource(R.string.abs_chapters_first_start),
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    StepButton(
                        iconRes = R.drawable.ic_minus,
                        contentDescription = stringResource(R.string.cd_abs_chapters_earlier),
                        enabled = start != null && start >= 1.0,
                        onClick = { start?.let { setStart(formatClockSeconds(it - 1.0)) } },
                    )
                    AfinityTextField(
                        value = startText,
                        onValueChange = ::setStart,
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.abs_chapters_start),
                        isError = start == null,
                        supportingText =
                            if (start == null) stringResource(R.string.abs_chapters_start_invalid)
                            else startHelp(chapters, index, duration),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    StepButton(
                        iconRes = R.drawable.ic_plus,
                        contentDescription = stringResource(R.string.cd_abs_chapters_later),
                        enabled = start != null,
                        onClick = { start?.let { setStart(formatClockSeconds(it + 1.0)) } },
                    )
                }
            }
            ListenButton(
                playing = preview.value?.takeIf { it.key == chapter.key },
                enabled = start != null && start < duration,
                onClick = { start?.let(onListen) },
            )
        },
    )
}

@Composable
private fun startHelp(chapters: List<AbsDraftChapter>, index: Int, duration: Double): String {
    val earliest = floor(chapters[index - 1].start) + 1.0
    val latest = ceil(AbsChapterRules.endOf(chapters, index, duration)) - 1.0
    return if (earliest <= latest) {
        stringResource(
            R.string.abs_chapters_start_range_fmt,
            formatClockSeconds(earliest),
            formatClockSeconds(latest),
        )
    } else {
        stringResource(R.string.abs_chapters_start_help)
    }
}

@Composable
private fun ListenButton(playing: AbsChapterPreview?, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Icon(
            painter =
                painterResource(
                    if (playing == null) R.drawable.ic_player_play_filled
                    else R.drawable.ic_player_stop_filled,
                ),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            when {
                playing == null -> stringResource(R.string.abs_chapters_listen)
                playing.elapsedSeconds == null -> stringResource(R.string.abs_chapters_listen_stop)
                else ->
                    stringResource(
                        R.string.abs_chapters_listen_stop_fmt,
                        formatClockSeconds(playing.elapsedSeconds),
                    )
            },
        )
    }
}

@Composable
private fun StepButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
        modifier = Modifier.size(width = 48.dp, height = 56.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun ChapterShiftDialog(
    selectedCount: Int?,
    onConfirm: (seconds: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var isEarlier by rememberSaveable { mutableStateOf(false) }
    val seconds = text.toLongOrNull()?.takeIf { it > 0L }

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_chapters_shift),
        message =
            if (selectedCount == null) stringResource(R.string.abs_chapters_shift_all)
            else stringResource(R.string.abs_chapters_shift_selected_fmt, selectedCount),
        confirmLabel = stringResource(R.string.action_apply),
        destructive = false,
        enabled = seconds != null,
        onConfirm = { seconds?.let { onConfirm(if (isEarlier) -it else it) } },
        onDismiss = onDismiss,
        extra = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AfinityToggleChip(
                    label = stringResource(R.string.abs_chapters_shift_later),
                    selected = !isEarlier,
                    onSelectedChange = { isEarlier = false },
                )
                AfinityToggleChip(
                    label = stringResource(R.string.abs_chapters_shift_earlier),
                    selected = isEarlier,
                    onSelectedChange = { isEarlier = true },
                )
            }
            AfinityTextField(
                value = text,
                onValueChange = { text = it.digits(MAX_SHIFT_DIGITS) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_chapters_shift_seconds),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
    )
}

@Composable
internal fun ChapterAddDialog(
    suggestedTitle: String,
    onConfirm: (title: String, count: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(suggestedTitle) }
    var countText by rememberSaveable { mutableStateOf("1") }
    val count = countText.toIntOrNull()?.takeIf { it in 1..AbsChapterRules.MAX_ADDED }
    val hasTitle = title.isNotBlank()

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_chapters_add),
        message = null,
        confirmLabel = stringResource(R.string.action_add),
        destructive = false,
        enabled = hasTitle && count != null,
        onConfirm = { count?.let { onConfirm(title, it) } },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.admin_field_title),
                supportingText = stringResource(R.string.abs_chapters_add_title_help),
            )
            AfinityTextField(
                value = countText,
                onValueChange = { countText = it.digits(MAX_COUNT_DIGITS) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_chapters_add_count),
                isError = count == null && countText.isNotEmpty(),
                supportingText =
                    stringResource(
                        R.string.abs_chapters_add_count_help_fmt,
                        AbsChapterRules.MAX_ADDED,
                    ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            if (hasTitle && count != null) {
                val titles = AbsChapterRules.addedTitles(title, count)
                Text(
                    text =
                        if (count == 1) {
                            stringResource(R.string.abs_chapters_add_one_fmt, titles.first())
                        } else {
                            stringResource(
                                R.string.abs_chapters_add_many_fmt,
                                titles.first(),
                                titles.last(),
                            )
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
internal fun ChapterReplaceDialog(message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AfinityConfirmDialog(
        title = stringResource(R.string.abs_chapters_replace_title),
        message = message,
        confirmLabel = stringResource(R.string.abs_chapters_replace),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun ChapterQuestionDialog(
    question: AbsChapterQuestion,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (question) {
        AbsChapterQuestion.REMOVE_ALL ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_chapters_remove_all_title),
                message = stringResource(R.string.abs_chapters_remove_all_message),
                confirmLabel = stringResource(R.string.abs_chapters_remove_all),
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        AbsChapterQuestion.CHANGED_MEANWHILE ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_chapters_changed_title),
                message = stringResource(R.string.abs_chapters_changed_message),
                confirmLabel = stringResource(R.string.abs_chapters_save_anyway),
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
    }
}

private fun String.digits(max: Int): String = filter { it in '0'..'9' }.take(max)
