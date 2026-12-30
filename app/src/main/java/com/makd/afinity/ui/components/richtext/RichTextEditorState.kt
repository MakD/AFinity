package com.makd.afinity.ui.components.richtext

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange

data class EditedLink(val start: Int, val end: Int, val label: String, val url: String?)

@Stable
class RichTextEditorState(initial: RichText) {
    var content by mutableStateOf(initial)
        private set

    val textField = TextFieldState(initial.text, TextRange.Zero)

    val input = InputTransformation { acceptInput() }

    private var typingMarks by mutableStateOf<Set<RichMark>?>(null)

    val activeMarks: Set<RichMark>
        get() {
            val selection = textField.selection
            return when {
                !selection.collapsed -> content.marksIn(selection.min, selection.max)
                else -> typingMarks ?: content.marksForTypingAt(selection.min)
            }
        }

    val activeLine: RichLine?
        get() = content.commonLine(textField.selection.min, textField.selection.max)

    val hasLink: Boolean
        get() = content.linkAround(textField.selection.min, textField.selection.max) != null

    fun adoptFieldText() = adopt(textField.text.toString())

    fun toggle(mark: RichMark) {
        val selection = textField.selection
        val isActive = mark in activeMarks
        if (selection.collapsed) {
            typingMarks = if (isActive) activeMarks - mark else activeMarks + mark
            return
        }
        content =
            if (isActive) content.withoutMark(mark, selection.min, selection.max)
            else content.withMark(mark, selection.min, selection.max)
    }

    fun toggle(line: RichLine) {
        val selection = textField.selection
        content = content.toggleLines(line, selection.min, selection.max)
    }

    fun linkToEdit(): EditedLink {
        val selection = textField.selection
        val existing = content.linkAround(selection.min, selection.max)
        val start = if (selection.collapsed && existing != null) existing.start else selection.min
        val end = if (selection.collapsed && existing != null) existing.end else selection.max
        return EditedLink(
            start = start,
            end = end,
            label = content.text.substring(start, end).replace('\n', ' '),
            url = (existing?.mark as? RichMark.Link)?.url,
        )
    }

    fun setLink(link: EditedLink, address: String) {
        val mark = RichMark.Link(address)
        if (link.start < link.end) {
            content = content.withMark(mark, link.start, link.end)
            return
        }
        content =
            content.replace(
                start = link.start,
                end = link.end,
                inserted = address,
                marks = content.marksForTypingAt(link.start) + mark,
            )
        textField.edit {
            replace(link.start, link.end, address)
            selection = TextRange(link.start + address.length)
        }
        typingMarks = null
    }

    fun removeLink(link: EditedLink) {
        content = content.withoutLinks(link.start, link.end)
    }

    private fun TextFieldBuffer.acceptInput() {
        adopt(originalText.toString())
        val newText = asCharSequence().toString()
        if (newText == content.text) {
            if (selection != originalSelection) typingMarks = null
            return
        }
        content =
            content.afterTyping(
                newText = newText,
                newCursor = selection.max,
                oldStart = originalSelection.min,
                oldEnd = originalSelection.max,
                typingMarks = typingMarks,
            )
        if (content.text != newText) revertAllChanges()
        typingMarks = null
    }

    private fun adopt(text: String) {
        if (text == content.text) return
        content = content.withText(text)
        typingMarks = null
    }
}
