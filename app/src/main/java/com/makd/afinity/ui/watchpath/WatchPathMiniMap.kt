package com.makd.afinity.ui.watchpath

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import kotlin.math.roundToInt

private val SEGMENT_GAP = 2.dp
private val SEGMENT_INSET = 3.dp
private val BAR_HEIGHT = 14.dp
private val NEXT_DOT_RADIUS = 3.dp
private val NEXT_DOT_GAP = 3.dp
private const val IN_PROGRESS_ALPHA = 0.55f

@Composable
internal fun WatchPathMiniMap(state: WatchPathUiState, onSelectStop: (Int) -> Unit) {
    val count = state.stops.size
    if (count == 0) return
    val selectedStop = (state.selected as? WatchPathEntry.Stop)?.index
    val selectedDivider = state.selected as? WatchPathEntry.Divider
    val currentOnSelect by rememberUpdatedState(onSelectStop)
    val primary = watchPathAccent()
    val watched = primary
    val owned = MaterialTheme.colorScheme.outline
    val missing = MaterialTheme.colorScheme.surfaceContainerHighest
    val colors =
        state.stops.map { stop ->
            when (stop.status) {
                WatchPathStatus.WATCHED -> watched
                WatchPathStatus.IN_PROGRESS -> primary.copy(alpha = IN_PROGRESS_ALPHA)
                WatchPathStatus.OWNED -> owned
                WatchPathStatus.MISSING -> missing
            }
        }
    val position = selectedStop ?: state.nextIndex ?: 0
    val labelPhase =
        selectedDivider?.let { state.phases.getOrNull(it.phaseIndex) }
            ?: state.phases.getOrNull(state.phaseOfStop(position))
    val labelCenter =
        if (selectedDivider != null && labelPhase != null) {
            (labelPhase.start + labelPhase.end + 1) / 2f
        } else {
            position + 0.5f
        }
    val label = stringResource(R.string.watch_path_map_label)
    val positionText =
        stringResource(
            R.string.watch_path_map_position,
            position + 1,
            count,
            state.stops
                .getOrNull(position)
                ?.let { watchPathTitle(it.node.title, it.part) }
                .orEmpty(),
        )
    val nextIndex = state.nextIndex

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        labelPhase?.name?.let { name ->
            CenteredLabel(
                text = name,
                center = labelCenter,
                count = count,
                color = primary,
            )
        }
        Canvas(
            modifier =
                Modifier.fillMaxWidth()
                    .height(BAR_HEIGHT + NEXT_DOT_GAP + NEXT_DOT_RADIUS * 2)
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
            val bar = BAR_HEIGHT.toPx()
            val segment = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
            val radius = CornerRadius(2.dp.toPx())
            colors.forEachIndexed { index, color ->
                val x = index * (segment + gap)
                val top = if (index == selectedStop) 0f else inset
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, top),
                    size = Size(segment, bar - top * 2),
                    cornerRadius = radius,
                )
            }
            if (nextIndex != null) {
                val dot = NEXT_DOT_RADIUS.toPx()
                drawCircle(
                    color = primary,
                    radius = dot,
                    center =
                        Offset(
                            nextIndex * (segment + gap) + segment / 2,
                            bar + NEXT_DOT_GAP.toPx() + dot,
                        ),
                )
            }
        }
        MiniMapLegend(watched = watched, owned = owned, missing = missing, next = primary)
    }
}

@Composable
private fun CenteredLabel(text: String, center: Float, count: Int, color: Color) {
    Layout(
        content = {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val placeable = measurables.first().measure(constraints.copy(minWidth = 0))
        val gap = SEGMENT_GAP.toPx()
        val segment = ((width - gap * (count - 1)) / count).coerceAtLeast(1f)
        val centerX = center * (segment + gap) - gap / 2
        val x =
            (centerX - placeable.width / 2f)
                .roundToInt()
                .coerceIn(0, (width - placeable.width).coerceAtLeast(0))
        layout(width, placeable.height) { placeable.place(x, 0) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiniMapLegend(watched: Color, owned: Color, missing: Color, next: Color) {
    val bar = RoundedCornerShape(2.dp)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
    ) {
        LegendItem(watched, bar, 10.dp, 6.dp, stringResource(R.string.watch_path_status_watched))
        LegendItem(owned, bar, 10.dp, 6.dp, stringResource(R.string.watch_path_legend_in_library))
        LegendItem(missing, bar, 10.dp, 6.dp, stringResource(R.string.watch_path_status_missing))
        LegendItem(next, CircleShape, 6.dp, 6.dp, stringResource(R.string.watch_path_up_next))
    }
}

@Composable
private fun LegendItem(color: Color, shape: Shape, width: Dp, height: Dp, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(width, height).background(color, shape))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun indexAt(x: Float, width: Float, count: Int): Int =
    ((x / width.coerceAtLeast(1f)) * count).toInt().coerceIn(0, count - 1)
