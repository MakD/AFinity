package com.makd.afinity.ui.watchpath

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import kotlin.math.roundToInt

private val SEGMENT_GAP = 2.dp
private val SEGMENT_INSET = 3.dp

@Composable
internal fun WatchPathMiniMap(state: WatchPathUiState, onSelectStop: (Int) -> Unit) {
    val count = state.stops.size
    if (count == 0) return
    val selectedStop = (state.selected as? WatchPathEntry.Stop)?.index
    val currentOnSelect by rememberUpdatedState(onSelectStop)
    val watched = MaterialTheme.colorScheme.onSurface
    val owned = MaterialTheme.colorScheme.outline
    val missing = MaterialTheme.colorScheme.surfaceContainerHighest
    val primary = MaterialTheme.colorScheme.primary
    val colors =
        state.stops.map { stop ->
            when (stop.status) {
                WatchPathStatus.WATCHED -> watched
                WatchPathStatus.IN_PROGRESS -> primary
                WatchPathStatus.OWNED -> owned
                WatchPathStatus.MISSING -> missing
            }
        }
    val position = selectedStop ?: state.nextIndex ?: 0
    val label = stringResource(R.string.watch_path_map_label)
    val positionText =
        stringResource(
            R.string.watch_path_map_position,
            position + 1,
            count,
            state.stops.getOrNull(position)?.node?.title.orEmpty(),
        )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            state.phases.forEach { phase ->
                Text(
                    text = phase.name.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight((phase.end - phase.start + 1).toFloat()),
                )
            }
        }
        Canvas(
            modifier =
                Modifier.fillMaxWidth()
                    .height(14.dp)
                    .pointerInput(count) {
                        detectTapGestures { offset ->
                            currentOnSelect(indexAt(offset.x, size.width.toFloat(), count))
                        }
                    }
                    .pointerInput(count) {
                        detectHorizontalDragGestures { change, _ ->
                            currentOnSelect(indexAt(change.position.x, size.width.toFloat(), count))
                        }
                    }
                    .semantics {
                        contentDescription = label
                        stateDescription = positionText
                        progressBarRangeInfo =
                            ProgressBarRangeInfo(
                                current = position.toFloat(),
                                range = 0f..(count - 1).coerceAtLeast(1).toFloat(),
                                steps = (count - 2).coerceAtLeast(0),
                            )
                        setProgress { target ->
                            val index = target.roundToInt().coerceIn(0, count - 1)
                            if (index != position) currentOnSelect(index)
                            true
                        }
                    },
        ) {
            val gap = SEGMENT_GAP.toPx()
            val inset = SEGMENT_INSET.toPx()
            val segment = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
            val radius = CornerRadius(2.dp.toPx())
            colors.forEachIndexed { index, color ->
                val x = index * (segment + gap)
                val top = if (index == selectedStop) 0f else inset
                val height = size.height - top * 2
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, top),
                    size = Size(segment, height),
                    cornerRadius = radius,
                )
                if (index == state.nextIndex) {
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(x, top),
                        size = Size(segment, height),
                        cornerRadius = radius,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
            }
        }
    }
}

private fun indexAt(x: Float, width: Float, count: Int): Int =
    ((x / width.coerceAtLeast(1f)) * count).toInt().coerceIn(0, count - 1)
