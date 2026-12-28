package com.makd.afinity.ui.livetv.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.data.models.livetv.GuideIndicator
import java.time.format.DateTimeFormatter

private val MinLabelWidth = 24.dp

@Composable
fun EpgProgramCell(
    program: AfinityProgram,
    start: Dp,
    width: Dp,
    cellHeight: Dp,
    scrollState: ScrollState,
    isAiring: Boolean,
    timeFormatter: DateTimeFormatter,
    indicators: Set<GuideIndicator>,
    colorCoded: Boolean,
    showContent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val labelPin = remember(scrollState, start) { LabelPin(scrollState) }

    val categoryColor =
        if (showContent && colorCoded && !isAiring) program.categoryColor() else null
    val containerColor =
        when {
            isAiring -> MaterialTheme.colorScheme.primaryContainer
            categoryColor != null -> categoryColor
            else -> MaterialTheme.colorScheme.surfaceVariant
        }
    val contentColor =
        when {
            isAiring -> MaterialTheme.colorScheme.onPrimaryContainer
            categoryColor != null -> Color.White
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val indicator = program.guideIndicator(indicators)
    val showHd = program.isHd && GuideIndicator.HD in indicators

    Box(
        modifier =
            modifier
                .offset(x = start)
                .width((width - 2.dp).coerceAtLeast(1.dp))
                .height(cellHeight - 2.dp)
                .clip(MaterialTheme.shapes.small)
                .background(containerColor)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    shape = MaterialTheme.shapes.small,
                )
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        if (!showContent) return@Box
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column {
                Column(modifier = Modifier.pinToStart(labelPin, start)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = program.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isAiring) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = contentColor,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        indicator?.let { ProgramIndicatorBadge(it) }
                        if (showHd) ProgramIndicatorBadge(GuideIndicator.HD)
                        ProgramTimerIcon(program = program, size = 14.dp)
                    }

                    val timeText =
                        if (isAiring) {
                            program.endDate?.let {
                                stringResource(R.string.livetv_until_fmt, it.format(timeFormatter))
                            }
                        } else {
                            programTimeRange(program, timeFormatter)
                        }
                    timeText?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (isAiring) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                        ProgramProgressBar(program = program)
                    }
                }
            }
        }
    }
}

private class LabelPin(private val scrollState: ScrollState) {
    private var startPx = -1
    private var roomPx = -1
    private var naturalPx = -1
    private var shiftState: State<Int>? = null
    private var widthState: State<Int>? = null

    val shift: Int
        get() = shiftState?.value ?: 0

    val width: Int
        get() = widthState?.value ?: 0

    fun update(start: Int, room: Int, natural: Int, minWidth: Int) {
        if (start == startPx && room == roomPx && natural == naturalPx) return
        startPx = start
        roomPx = room
        naturalPx = natural
        val maxShift = (room - minWidth).coerceAtLeast(0)
        val shift = computedStateOf { (scrollState.value - start).coerceIn(0, maxShift) }
        shiftState = shift
        widthState = computedStateOf { minOf(natural, room - shift.value) }
    }
}

private fun Modifier.pinToStart(pin: LabelPin, start: Dp): Modifier =
    layout { measurable, constraints ->
        val room = constraints.maxWidth
        pin.update(
            start = start.roundToPx(),
            room = room,
            natural = measurable.maxIntrinsicWidth(constraints.maxHeight),
            minWidth = MinLabelWidth.roundToPx(),
        )
        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = pin.width))
        layout(room, placeable.height) { placeable.placeRelative(pin.shift, 0) }
    }
