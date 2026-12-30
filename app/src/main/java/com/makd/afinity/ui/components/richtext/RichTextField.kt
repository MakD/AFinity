package com.makd.afinity.ui.components.richtext

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.utils.rememberTvTextEditing
import kotlinx.coroutines.flow.collectLatest

@Composable
fun RichTextField(
    value: RichText,
    onValueChange: (RichText) -> Unit,
    label: String,
    resetKey: Any?,
    modifier: Modifier = Modifier,
    minLines: Int = 4,
    maxLines: Int = 8,
) {
    val editor = remember(resetKey) { RichTextEditorState(value) }
    var isFocused by remember { mutableStateOf(false) }
    var editedLink by remember(resetKey) { mutableStateOf<EditedLink?>(null) }
    val tvEditing = rememberTvTextEditing()
    val linkColor = MaterialTheme.colorScheme.primary
    val showToolbar = isFocused || editedLink != null

    ReportChanges(editor, onValueChange)

    editedLink?.let { link ->
        LinkDialog(
            link = link,
            onConfirm = { address ->
                editor.setLink(link, address)
                editedLink = null
            },
            onRemove = {
                editor.removeLink(link)
                editedLink = null
            },
            onDismiss = { editedLink = null },
        )
    }

    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .onFocusChanged { isFocused = it.hasFocus },
    ) {
        TextField(
            state = editor.textField,
            modifier = Modifier.fillMaxWidth().then(tvEditing.modifier),
            readOnly = tvEditing.waitsForOk,
            lineLimits =
                TextFieldLineLimits.MultiLine(
                    minHeightInLines = minLines,
                    maxHeightInLines = maxLines,
                ),
            label = { Text(label) },
            inputTransformation = editor.input,
            outputTransformation =
                remember(editor, linkColor) {
                    OutputTransformation { showStyled(editor.content, linkColor) }
                },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
        )
        if (showToolbar) {
            RichTextToolbar(
                editor = editor,
                onMark = editor::toggle,
                onLine = editor::toggle,
                onLink = { editedLink = editor.linkToEdit() },
                modifier = Modifier.keepAboveKeyboard(),
            )
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun ReportChanges(editor: RichTextEditorState, onValueChange: (RichText) -> Unit) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(editor) {
        var reported = editor.content
        snapshotFlow { editor.textField.text.toString() to editor.content }
            .collect {
                editor.adoptFieldText()
                val content = editor.content
                if (content != reported) {
                    reported = content
                    currentOnValueChange(content)
                }
            }
    }
}

@Composable
private fun Modifier.keepAboveKeyboard(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(requester, ime, density) {
        snapshotFlow { ime.getBottom(density) }.collectLatest { requester.bringIntoView() }
    }
    return bringIntoViewRequester(requester)
}

@Composable
private fun RichTextToolbar(
    editor: RichTextEditorState,
    onMark: (RichMark) -> Unit,
    onLine: (RichLine) -> Unit,
    onLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val marks = editor.activeMarks
    val line = editor.activeLine
    Row(modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 4.dp)) {
        ToolbarButton(
            iconRes = R.drawable.ic_bold,
            labelRes = R.string.cd_rich_text_bold,
            isActive = RichMark.Bold in marks,
            onClick = { onMark(RichMark.Bold) },
        )
        ToolbarButton(
            iconRes = R.drawable.ic_italic,
            labelRes = R.string.cd_rich_text_italic,
            isActive = RichMark.Italic in marks,
            onClick = { onMark(RichMark.Italic) },
        )
        ToolbarButton(
            iconRes = R.drawable.ic_strikethrough,
            labelRes = R.string.cd_rich_text_strikethrough,
            isActive = RichMark.Strikethrough in marks,
            onClick = { onMark(RichMark.Strikethrough) },
        )
        ToolbarButton(
            iconRes = R.drawable.ic_list,
            labelRes = R.string.cd_rich_text_bullets,
            isActive = line == RichLine.BULLET,
            onClick = { onLine(RichLine.BULLET) },
        )
        ToolbarButton(
            iconRes = R.drawable.ic_list_numbers,
            labelRes = R.string.cd_rich_text_numbers,
            isActive = line == RichLine.NUMBER,
            onClick = { onLine(RichLine.NUMBER) },
        )
        ToolbarButton(
            iconRes = R.drawable.ic_link_rotated,
            labelRes = R.string.rich_text_link,
            isActive = editor.hasLink,
            onClick = onLink,
        )
    }
}

@Composable
private fun ToolbarButton(
    @DrawableRes iconRes: Int,
    @StringRes labelRes: Int,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    IconToggleButton(
        checked = isActive,
        onCheckedChange = { onClick() },
        colors =
            IconButtonDefaults.iconToggleButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = stringResource(labelRes),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LinkDialog(
    link: EditedLink,
    onConfirm: (address: String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(link.url.orEmpty()) }
    val address = linkAddressOrNull(text)
    AfinityConfirmDialog(
        title = stringResource(R.string.rich_text_link),
        subject = link.label.takeIf { it.isNotBlank() },
        message = null,
        confirmLabel = stringResource(R.string.action_done),
        destructive = false,
        enabled = address != null,
        onConfirm = { address?.let(onConfirm) },
        onDismiss = onDismiss,
        extraAction =
            if (link.url != null) {
                {
                    TextButton(onClick = onRemove) {
                        Text(stringResource(R.string.action_remove))
                    }
                }
            } else null,
        extra = {
            AfinityTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.rich_text_link_address),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
        },
    )
}
