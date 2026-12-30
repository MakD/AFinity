package com.makd.afinity.ui.components.richtext

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

private const val BULLET_PREFIX = "\u2022  "

fun RichText.toAnnotatedString(linkColor: Color): AnnotatedString = buildAnnotatedString {
    val offsets = RichTextOffsets(this@toAnnotatedString)
    text.split('\n').forEachIndexed { index, line ->
        if (index > 0) append('\n')
        append(offsets.prefixes[index])
        append(line)
    }
    ranges.forEach { range ->
        val style = range.mark.spanStyle(linkColor)
        val start = offsets.shownStart(range)
        val end = offsets.shownEnd(range)
        when (val mark = range.mark) {
            is RichMark.Link ->
                addLink(LinkAnnotation.Url(mark.url, TextLinkStyles(style)), start, end)
            else -> addStyle(style, start, end)
        }
    }
}

internal fun TextFieldBuffer.showStyled(content: RichText, linkColor: Color) {
    if (!asCharSequence().contentEquals(content.text)) return
    val offsets = RichTextOffsets(content)
    for (index in offsets.prefixes.indices.reversed()) {
        val prefix = offsets.prefixes[index]
        val lineStart = offsets.lineStarts[index]
        when {
            prefix.isEmpty() -> Unit
            index == 0 -> replace(0, 0, prefix)
            else -> replace(lineStart - 1, lineStart, "\n$prefix")
        }
    }
    content.ranges.forEach { range ->
        addStyle(
            range.mark.spanStyle(linkColor),
            offsets.shownStart(range),
            offsets.shownEnd(range),
        )
    }
}

private fun RichMark.spanStyle(linkColor: Color): SpanStyle =
    when (this) {
        RichMark.Bold -> SpanStyle(fontWeight = FontWeight.Bold)
        RichMark.Italic -> SpanStyle(fontStyle = FontStyle.Italic)
        RichMark.Strikethrough -> SpanStyle(textDecoration = TextDecoration.LineThrough)
        is RichMark.Link -> SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
    }

private fun RichText.linePrefixes(): List<String> {
    var number = 0
    return lines.map { line ->
        number = if (line == RichLine.NUMBER) number + 1 else 0
        when (line) {
            RichLine.PARAGRAPH -> ""
            RichLine.BULLET -> BULLET_PREFIX
            RichLine.NUMBER -> "$number.  "
        }
    }
}

private class RichTextOffsets(content: RichText) {
    val prefixes: List<String> = content.linePrefixes()
    val lineStarts: List<Int> =
        content.text.split('\n').runningFold(0) { offset, line -> offset + line.length + 1 }
    private val prefixTotals: List<Int> =
        prefixes.runningFold(0) { sum, prefix -> sum + prefix.length }

    fun shownStart(range: RichRange): Int = shown(range.start)

    fun shownEnd(range: RichRange): Int = shown(range.end - 1) + 1

    private fun shown(offset: Int): Int = offset + prefixTotals[lineOf(offset) + 1]

    private fun lineOf(offset: Int): Int {
        var low = 0
        var high = prefixes.lastIndex
        while (low < high) {
            val middle = (low + high + 1) / 2
            if (lineStarts[middle] <= offset) low = middle else high = middle - 1
        }
        return low
    }
}
