package com.makd.afinity.ui.calendar

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.calendar.CalendarDay
import com.makd.afinity.data.models.calendar.CalendarEntry
import com.makd.afinity.data.models.calendar.EpisodeSpan
import com.makd.afinity.data.models.calendar.HomeRelease
import com.makd.afinity.data.models.calendar.MonthRange
import com.makd.afinity.ui.components.AfinityBadge
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.TvListFocus
import com.makd.afinity.ui.components.TvListFocusArea
import com.makd.afinity.ui.components.tvListFocus
import com.makd.afinity.ui.components.tvListRow
import com.makd.afinity.ui.requests.StatusChip
import com.makd.afinity.ui.requests.mediaStatusAttributes
import com.makd.afinity.ui.utils.TvListScrolling
import com.makd.afinity.ui.utils.formatEpisodeDesignator
import com.makd.afinity.ui.utils.formatEpisodeDesignatorWithTitle
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormatter
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.TextStyle

internal val TimelineTopFade = 12.dp

private val DateColumnWidth = 36.sp
private val DateShape = RoundedCornerShape(12.dp)
private const val MARKED_DAY_ALPHA = 0.16f
private val RailColumnWidth = 14.dp
private val RailGap = 8.dp
private val RailDotRadius = 4.dp
private val RailDotClearance = 7.dp
private val ThumbnailWidth = 120.dp
private val ThumbnailHeight = 68.dp
private val ThumbnailShape = RoundedCornerShape(12.dp)
private val EntryGap = 12.dp
private val DayGap = 20.dp

@Immutable
internal sealed interface CalendarRow {
    val key: String
    val date: LocalDate

    data class Heading(val month: YearMonth) : CalendarRow {
        override val key = "month_$month"
        override val date: LocalDate = month.atDay(1)
    }

    data class Empty(val month: YearMonth) : CalendarRow {
        override val key = "empty_$month"
        override val date: LocalDate = month.atEndOfMonth()
    }

    data class Entry(val entry: CalendarEntry, val startsDay: Boolean, val endsDay: Boolean) :
        CalendarRow {
        override val key = entry.key
        override val date = entry.date
    }
}

internal fun List<CalendarDay>.toRows(months: MonthRange): List<CalendarRow> = buildList {
    val daysByMonth = this@toRows.groupBy { YearMonth.from(it.date) }
    var month = months.first
    while (month <= months.last) {
        add(CalendarRow.Heading(month))
        val days = daysByMonth[month].orEmpty()
        if (days.isEmpty()) add(CalendarRow.Empty(month))
        days.forEach { day ->
            day.entries.forEachIndexed { index, entry ->
                add(
                    CalendarRow.Entry(
                        entry = entry,
                        startsDay = index == 0,
                        endsDay = index == day.entries.lastIndex,
                    ),
                )
            }
        }
        month = month.plusMonths(1)
    }
}

@Immutable
internal class CalendarTimelineActions(
    val onEntryClick: (CalendarEntry) -> Unit,
    val onEntryFocused: (CalendarEntry) -> Unit,
    val onRetry: () -> Unit,
)

@Composable
internal fun CalendarTimeline(
    rows: List<CalendarRow>,
    today: LocalDate,
    markedDay: LocalDate?,
    isLoadingLater: Boolean,
    loadFailed: Boolean,
    listState: LazyListState,
    listFocus: TvListFocus?,
    contentPadding: PaddingValues,
    actions: CalendarTimelineActions,
    modifier: Modifier = Modifier,
) {
    TvListFocusArea(listFocus) {
        TvListScrolling(listState) {
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier =
                    modifier
                        .fillMaxSize()
                        .fadesAtTop(MaterialTheme.colorScheme.background)
                        .tvListFocus(listFocus),
            ) {
                itemsIndexed(
                    items = rows,
                    key = { _, row -> row.key },
                    contentType = { _, row -> row::class },
                ) { index, row ->
                    when (row) {
                        is CalendarRow.Heading ->
                            MonthHeading(month = row.month, isFirst = index == 0)
                        is CalendarRow.Empty ->
                            EmptyMonth(isFirst = index <= 1, isLast = index == rows.lastIndex)
                        is CalendarRow.Entry ->
                            TimelineRow(
                                row = row,
                                index = index,
                                isFirst = index <= 1,
                                isLast = index == rows.lastIndex,
                                isToday = row.date == today,
                                isMarked = row.date == markedDay,
                                listState = listState,
                                actions = actions,
                            )
                    }
                }
                if (isLoadingLater) {
                    item(key = "after_${rows.lastOrNull()?.key}", contentType = "later") {
                        LaterMonths(
                            loadFailed = loadFailed,
                            onRetry = actions.onRetry,
                            modifier = Modifier.fillParentMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.fadesAtTop(background: Color): Modifier = drawWithCache {
    val height = TimelineTopFade.toPx()
    val fade =
        Brush.verticalGradient(
            colors = listOf(background, background.copy(alpha = 0f)),
            startY = 0f,
            endY = height,
        )
    onDrawWithContent {
        drawContent()
        drawRect(brush = fade, size = Size(size.width, height))
    }
}

@Composable
private fun dateColumnWidth(): Dp = with(LocalDensity.current) { DateColumnWidth.toDp() }

@Composable
private fun MonthHeading(month: YearMonth, isFirst: Boolean) {
    val locale = LocalLocale.current.platformLocale
    val dateWidth = dateColumnWidth()
    Text(
        text =
            remember(month, locale) {
                month.atDay(1).format(localizedDateFormatter(locale, DateSkeleton.MONTH_YEAR))
            },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier =
            Modifier.fillMaxWidth()
                .timelineRail(
                    dateWidth = dateWidth,
                    lineColor = MaterialTheme.colorScheme.outlineVariant,
                    isFirst = isFirst,
                    isLast = isFirst,
                )
                .padding(start = dateWidth + RailGap + RailColumnWidth + RailGap)
                .padding(top = 4.dp, bottom = 14.dp)
                .semantics { heading() },
    )
}

@Composable
private fun EmptyMonth(isFirst: Boolean, isLast: Boolean) {
    val dateWidth = dateColumnWidth()
    Text(
        text = stringResource(R.string.calendar_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier.fillMaxWidth()
                .timelineRail(
                    dateWidth = dateWidth,
                    lineColor = MaterialTheme.colorScheme.outlineVariant,
                    isFirst = isFirst,
                    isLast = isFirst || isLast,
                )
                .padding(start = dateWidth + RailGap + RailColumnWidth + RailGap)
                .padding(bottom = DayGap),
    )
}

@Composable
private fun LaterMonths(
    loadFailed: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (loadFailed) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        } else {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun TimelineRow(
    row: CalendarRow.Entry,
    index: Int,
    isFirst: Boolean,
    isLast: Boolean,
    isToday: Boolean,
    isMarked: Boolean,
    listState: LazyListState,
    actions: CalendarTimelineActions,
) {
    val entry = row.entry
    val dateWidth = dateColumnWidth()
    val bottomGap =
        when {
            isLast -> 0.dp
            row.endsDay -> DayGap
            else -> EntryGap
        }
    val rowHeight = remember { mutableIntStateOf(0) }
    val showsDate by
        remember(listState, index, row.startsDay) {
            derivedStateOf {
                val top = listState.firstVisibleItemIndex
                index == top || row.startsDay && index > top
            }
        }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .timelineRail(
                    dateWidth = dateWidth,
                    lineColor = MaterialTheme.colorScheme.outlineVariant,
                    dotColor = calendarKindColor(entry.kind),
                    isFirst = isFirst,
                    isLast = isLast,
                )
                .padding(bottom = bottomGap)
                .onSizeChanged { rowHeight.intValue = it.height },
    ) {
        Box(modifier = Modifier.width(dateWidth)) {
            if (showsDate || row.startsDay) {
                DateLabel(
                    date = entry.date,
                    isToday = isToday,
                    isMarked = isMarked,
                    modifier =
                        Modifier.pinnedToTop(
                            listState = listState,
                            index = index,
                            takesSpace = row.startsDay,
                            limit = {
                                if (row.endsDay) rowHeight.intValue else Int.MAX_VALUE
                            },
                            isShown = { showsDate },
                        ),
                )
            }
        }
        Spacer(modifier = Modifier.width(RailGap + RailColumnWidth + RailGap))
        EntryCard(
            entry = entry,
            onClick = { actions.onEntryClick(entry) },
            modifier =
                Modifier.weight(1f).onFocusChanged {
                    if (it.hasFocus) actions.onEntryFocused(entry)
                },
        )
    }
}

private fun Modifier.pinnedToTop(
    listState: LazyListState,
    index: Int,
    takesSpace: Boolean,
    limit: () -> Int,
    isShown: () -> Boolean,
): Modifier = layout { measurable, constraints ->
    val label = measurable.measure(constraints)
    layout(label.width, if (takesSpace) label.height else 0) {
        label.placeWithLayer(0, 0) {
            alpha = if (isShown()) 1f else 0f
            translationY =
                if (listState.firstVisibleItemIndex == index) {
                    minOf(listState.firstVisibleItemScrollOffset, limit() - label.height).toFloat()
                } else {
                    0f
                }
        }
    }
}

private fun Modifier.timelineRail(
    dateWidth: Dp,
    lineColor: Color,
    isFirst: Boolean,
    isLast: Boolean,
    dotColor: Color? = null,
): Modifier = drawBehind {
    val offset = (dateWidth + RailGap + RailColumnWidth / 2).toPx()
    val x = if (layoutDirection == LayoutDirection.Ltr) offset else size.width - offset
    val y = (ThumbnailHeight / 2).toPx().coerceAtMost(size.height)
    val clearance = if (dotColor == null) 0f else RailDotClearance.toPx()
    val lineWidth = 1.dp.toPx()
    if (!isFirst) {
        drawLine(lineColor, Offset(x, 0f), Offset(x, y - clearance), lineWidth)
    }
    if (!isLast) {
        drawLine(lineColor, Offset(x, y + clearance), Offset(x, size.height), lineWidth)
    }
    if (dotColor != null) {
        drawCircle(dotColor, radius = RailDotRadius.toPx(), center = Offset(x, y))
    }
}

@Composable
private fun DateLabel(
    date: LocalDate,
    isToday: Boolean,
    isMarked: Boolean,
    modifier: Modifier = Modifier,
) {
    val locale = LocalLocale.current.platformLocale
    val colors = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = ThumbnailHeight)
                .background(
                    color =
                        if (isMarked) colors.primary.copy(alpha = MARKED_DAY_ALPHA)
                        else Color.Transparent,
                    shape = DateShape,
                ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text =
                remember(date, locale) { date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) },
            style = MaterialTheme.typography.labelMedium,
            color = if (isToday) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (isToday) colors.primary else colors.onSurface,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = remember(date, locale) { date.month.getDisplayName(TextStyle.SHORT, locale) },
            style = MaterialTheme.typography.labelMedium,
            color = if (isToday) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun EntryCard(entry: CalendarEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .tvListRow(entry.key)
                .clip(ThumbnailShape)
                .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            imageUrl = entry.imageUrl,
            blurHash = entry.blurHash,
            contentDescription = null,
            targetWidth = ThumbnailWidth,
            targetHeight = ThumbnailHeight,
            modifier = Modifier.size(ThumbnailWidth, ThumbnailHeight).clip(ThumbnailShape),
        )
        Column(
            modifier = Modifier.weight(1f).heightIn(min = ThumbnailHeight).padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.episodes?.let { episodeText(it) } ?: movieText(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            EntryDetails(entry)
        }
    }
}

@Composable
private fun EntryDetails(entry: CalendarEntry) {
    if (entry.time == null && entry.status == null && entry.releases.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (entry.time != null) {
            Text(
                text = airTimeText(entry.time),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
        entry.releases.sorted().forEach { release ->
            AfinityBadge(
                text =
                    stringResource(
                        when (release) {
                            HomeRelease.DIGITAL -> R.string.calendar_release_digital
                            HomeRelease.DISC -> R.string.calendar_release_disc
                        },
                    ),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (entry.status != null) StatusChip(mediaStatusAttributes(entry.status))
    }
}

@Composable private fun movieText(): String = stringResource(R.string.media_type_movie)

@Composable
private fun episodeText(span: EpisodeSpan): String {
    val context = LocalContext.current
    val designator = formatEpisodeDesignator(context, span.season, span.first, span.last)
    val detail =
        if (span.count > 1) {
            pluralStringResource(R.plurals.meta_episode_count, span.count, span.count)
        } else {
            span.name
        }
    return if (detail == null) designator
    else formatEpisodeDesignatorWithTitle(context, designator, detail)
}

@Composable
private fun airTimeText(time: LocalTime): String {
    val locale = LocalLocale.current.platformLocale
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return remember(time, locale, is24Hour) {
        time.format(localizedDateFormatter(locale, DateSkeleton.withTime("", is24Hour)))
    }
}
