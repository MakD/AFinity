package com.makd.afinity.ui.admin.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.paging.LoadState
import com.makd.afinity.R
import com.makd.afinity.ui.settings.logs.LogTextStyles
import com.makd.afinity.ui.settings.servers.components.SectionHeader
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val TIME_COLUMN_WIDTH = 56.sp
private val TIME_GUTTER = 12.dp
private val MARKER_SIZE = 28.dp
private val MARKER_ICON_SIZE = 15.dp
private val TEXT_GUTTER = 14.dp
private val ROW_VERTICAL_PADDING = 11.dp
private val ROW_HORIZONTAL_PADDING = 8.dp
private val RAIL_WIDTH = 1.dp
internal const val MARKER_TINT_ALPHA = 0.16f

internal val AdminTimelinePadding =
    PaddingValues(start = 8.dp, top = 4.dp, end = 8.dp, bottom = 16.dp)

@Composable
internal fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> stringResource(R.string.time_today)
        today.minusDays(1) -> stringResource(R.string.time_yesterday)
        else ->
            remember(date) { date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }
    }
}

@Composable
internal fun timeLabel(time: LocalDateTime): String =
    remember(time) { time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)) }

@Composable
internal fun AdminTimelineHeader(title: String, modifier: Modifier = Modifier) {
    SectionHeader(
        title = title,
        modifier = modifier.padding(start = ROW_HORIZONTAL_PADDING, top = 8.dp, bottom = 6.dp),
    )
}

@Composable
internal fun AdminTimelineRow(
    time: String,
    label: String,
    title: String,
    detail: String?,
    @DrawableRes icon: Int,
    tint: Color,
    followsEntry: Boolean,
    precedesEntry: Boolean,
    modifier: Modifier = Modifier,
    rowTint: Color = Color.Transparent,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val timeWidth = with(LocalDensity.current) { TIME_COLUMN_WIDTH.toDp() }
    val railColor = MaterialTheme.colorScheme.outlineVariant

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(14.dp))
                .background(rowTint)
                .then(
                    if (onClick != null) {
                        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = ROW_HORIZONTAL_PADDING),
    ) {
        Box(
            modifier =
                Modifier.width(timeWidth).padding(top = ROW_VERTICAL_PADDING).height(MARKER_SIZE),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = time,
                style = LogTextStyles.meta,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.End,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(TIME_GUTTER))
        Box(
            modifier =
                Modifier.width(MARKER_SIZE).fillMaxHeight().drawBehind {
                    val x = size.width / 2
                    val markerCenter = (ROW_VERTICAL_PADDING + MARKER_SIZE / 2).toPx()
                    val top = if (followsEntry) 0f else markerCenter
                    val bottom = if (precedesEntry) size.height else markerCenter
                    if (bottom > top) {
                        drawLine(
                            color = railColor,
                            start = Offset(x, top),
                            end = Offset(x, bottom),
                            strokeWidth = RAIL_WIDTH.toPx(),
                        )
                    }
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            TimelineMarker(
                icon = icon,
                tint = tint,
                modifier = Modifier.padding(top = ROW_VERTICAL_PADDING),
            )
        }
        Column(
            modifier =
                Modifier.weight(1f)
                    .padding(
                        start = TEXT_GUTTER,
                        top = ROW_VERTICAL_PADDING,
                        bottom = ROW_VERTICAL_PADDING,
                    ),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label.uppercase(),
                style = LogTextStyles.metaSmall,
                fontWeight = FontWeight.Medium,
                color = tint,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            Box(modifier = Modifier.padding(start = 8.dp, top = ROW_VERTICAL_PADDING)) {
                trailing()
            }
        }
    }
}

@Composable
private fun TimelineMarker(@DrawableRes icon: Int, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .size(MARKER_SIZE)
                .background(MaterialTheme.colorScheme.surface, CircleShape)
                .background(tint.copy(alpha = MARKER_TINT_ALPHA), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(MARKER_ICON_SIZE),
        )
    }
}

internal fun LazyListScope.timelineLoadState(state: LoadState, onRetry: () -> Unit) {
    when (state) {
        is LoadState.Loading ->
            item(key = "append_loading") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        is LoadState.Error ->
            item(key = "append_error") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                }
            }
        is LoadState.NotLoading -> Unit
    }
}
