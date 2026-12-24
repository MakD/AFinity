package com.makd.afinity.ui.settings.logs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.quietScrollStopOnTv

private const val STOP_LINES = 8
private const val STOP_CHARS = 800

@Composable
internal fun LogText(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    onTvClick: (() -> Unit)? = null,
) {
    if (!LocalIsTelevision.current) {
        Text(text = text, style = style, color = color, modifier = modifier)
        return
    }
    val stops = remember(text) { text.focusStops() }
    Column(modifier = modifier.fillMaxWidth()) {
        stops.forEach { stop ->
            Text(
                text = stop,
                style = style,
                color = color,
                modifier = Modifier.fillMaxWidth().quietScrollStopOnTv(onClick = onTvClick),
            )
        }
    }
}

private fun AnnotatedString.focusStops(): List<AnnotatedString> {
    val stops = mutableListOf<AnnotatedString>()
    val end = text.trimEnd().length
    var start = 0
    while (start < end) {
        val limit = minOf(start + STOP_CHARS, end)
        var lines = 0
        var lastBreak = start
        var nextBreak = text.indexOf('\n', start)
        while (nextBreak in start until limit && lines < STOP_LINES) {
            lastBreak = nextBreak
            lines++
            nextBreak = text.indexOf('\n', nextBreak + 1)
        }
        val stop =
            when {
                lines == STOP_LINES -> lastBreak
                limit == end -> end
                lines > 0 -> lastBreak
                else -> limit
            }
        if (stop > start) stops += subSequence(start, stop)
        start = if (stop < end && text[stop] == '\n') stop + 1 else stop
    }
    return stops.ifEmpty { listOf(this) }
}
