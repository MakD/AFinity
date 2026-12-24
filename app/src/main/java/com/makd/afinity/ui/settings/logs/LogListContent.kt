package com.makd.afinity.ui.settings.logs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.rememberTvSwapFocus
import com.makd.afinity.util.logging.LabelPart
import com.makd.afinity.util.logging.LogLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RowStartPadding = 20.dp
private val TimeColumnWidth = 50.sp
private val TimeGutter = 12.dp
private val RailColumnWidth = 18.dp
private val FirstLineHeight = 18.sp
private val TagColumnWidth = 100.sp
private val CompactTagColumnWidth = 72.sp
private val CompactWidthBreakpoint = 600.dp
private val RibbonWidth = 3.dp
private const val GapContentType = "gap"
private const val LaunchContentType = "launch"
private const val TV_CLOSED_TEXT_LINES = 4

@Composable
fun LogListContent(
    rows: List<TimelineRow>,
    density: LogDensity,
    expandedKey: String?,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRowClick: (TimelineRow.Event) -> Unit,
    onCopy: (TimelineRow.Event) -> Unit,
    onCopyWithContext: (TimelineRow.Event) -> Unit,
    onFilterTag: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val millisFormatter = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = contentPadding,
    ) {
        items(
            items = rows,
            key = { row -> row.key },
            contentType = { row ->
                when (row) {
                    is TimelineRow.Gap -> GapContentType
                    is TimelineRow.Launch -> LaunchContentType
                    is TimelineRow.Event -> density
                }
            },
        ) { row ->
            when (row) {
                is TimelineRow.Gap -> GapRow(row)
                is TimelineRow.Launch -> LaunchRow(row, formatter)
                is TimelineRow.Event -> {
                    val expanded = row.key == expandedKey
                    val tvFocus = rememberTvSwapFocus(expanded)
                    Box(modifier = tvFocus?.modifier ?: Modifier) {
                        when (density) {
                            LogDensity.COMPACT ->
                                if (expanded) {
                                    ExpandedRow(
                                        row = row,
                                        formatter = millisFormatter,
                                        onCollapse = { onRowClick(row) },
                                        onCopy = { onCopy(row) },
                                        onCopyWithContext = { onCopyWithContext(row) },
                                        onFilterTag = { onFilterTag(row.entry.tag) },
                                    )
                                } else {
                                    CompactRow(row, formatter) { onRowClick(row) }
                                }
                            LogDensity.COMFORTABLE ->
                                ComfortableRow(
                                    row = row,
                                    formatter = formatter,
                                    expanded = expanded,
                                    onClick = { onRowClick(row) },
                                    onCopy = { onCopy(row) },
                                    onCopyWithContext = { onCopyWithContext(row) },
                                    onFilterTag = { onFilterTag(row.entry.tag) },
                                )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRow(
    row: TimelineRow.Event,
    formatter: SimpleDateFormat,
    onClick: () -> Unit,
) {
    val entry = row.entry
    ConsoleLine(
        time = formatter.format(Date(entry.timeMillis)),
        tag = entry.tag,
        level = entry.level,
        message = highlighted(compactMessage(entry.message, entry.stackTrace), row.highlights),
        onClick = onClick,
    )
}

@Composable
@ReadOnlyComposable
private fun consoleTagWidth(): TextUnit =
    if (windowWidthDp() < CompactWidthBreakpoint) CompactTagColumnWidth else TagColumnWidth

@Composable
@ReadOnlyComposable
private fun closedTextMaxLines(): Int =
    if (LocalIsTelevision.current) TV_CLOSED_TEXT_LINES else Int.MAX_VALUE

@Composable
internal fun ConsoleLine(
    time: String,
    tag: String,
    level: LogLevel,
    message: AnnotatedString,
    onClick: () -> Unit,
) {
    val tint = LogLevelColors.content(level)
    val ribbon = LogLevelColors.ribbon(level)
    val density = LocalDensity.current
    val ribbonWidthPx = with(density) { RibbonWidth.toPx() }
    val tagWidth = with(density) { consoleTagWidth().toDp() }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(LogLevelColors.rowTint(level))
                .clickable(onClick = onClick)
                .drawBehind {
                    val start =
                        if (layoutDirection == LayoutDirection.Ltr) 0f
                        else size.width - ribbonWidthPx
                    drawRect(
                        color = ribbon,
                        topLeft = Offset(start, 0f),
                        size = Size(ribbonWidthPx, size.height),
                    )
                }
                .padding(start = RibbonWidth, top = 2.dp, bottom = 2.dp),
    ) {
        Text(
            text = time,
            style = LogTextStyles.console,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
            modifier = Modifier.padding(start = 10.dp),
        )
        Text(
            text = tag.uppercase(),
            style = LogTextStyles.console,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(tagWidth).padding(start = 8.dp),
        )
        Text(
            text = message,
            style = LogTextStyles.console,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = closedTextMaxLines(),
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 8.dp, end = 12.dp),
        )
    }
}

@Composable
private fun ComfortableRow(
    row: TimelineRow.Event,
    formatter: SimpleDateFormat,
    expanded: Boolean,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onCopyWithContext: () -> Unit,
    onFilterTag: () -> Unit,
) {
    val entry = row.entry
    val tint = LogLevelColors.content(entry.level)
    val grouped = row.count > 1
    val railColor = MaterialTheme.colorScheme.outlineVariant
    val density = LocalDensity.current
    val timeWidth = with(density) { TimeColumnWidth.toDp() }
    val firstLineHeight = with(density) { FirstLineHeight.toDp() }
    val railCenterPx =
        with(density) { (RowStartPadding + timeWidth + TimeGutter + RailColumnWidth / 2).toPx() }
    val railWidthPx = with(density) { 1.dp.toPx() }
    val openOnTv = expanded && LocalIsTelevision.current

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .then(if (openOnTv) Modifier else Modifier.clickable(onClick = onClick))
                .drawBehind {
                    val center =
                        if (layoutDirection == LayoutDirection.Ltr) railCenterPx
                        else size.width - railCenterPx
                    drawRect(
                        color = railColor,
                        topLeft = Offset(center - railWidthPx / 2f, 0f),
                        size = Size(railWidthPx, size.height),
                    )
                }
                .padding(start = RowStartPadding),
    ) {
        Text(
            text = row.relativeLabel ?: formatter.format(Date(entry.timeMillis)),
            style = LogTextStyles.metaSmall,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.End,
            modifier =
                Modifier.width(timeWidth)
                    .height(firstLineHeight)
                    .wrapContentHeight(Alignment.CenterVertically),
        )

        Spacer(modifier = Modifier.width(TimeGutter))

        Box(
            modifier = Modifier.width(RailColumnWidth).height(firstLineHeight),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier.requiredSize(17.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(2.dp, tint, CircleShape),
            )
            Box(modifier = Modifier.requiredSize(9.dp).clip(CircleShape).background(tint))
        }

        Column(modifier = Modifier.weight(1f).padding(start = 14.dp, end = 20.dp, bottom = 20.dp)) {
            Row(
                modifier = Modifier.height(firstLineHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.tag.uppercase(),
                    style = LogTextStyles.metaSmall,
                    fontWeight = FontWeight.Medium,
                    color = tint,
                )
                if (grouped) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.log_repeat_count_fmt, row.count),
                        style = LogTextStyles.pill,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.surface,
                        modifier =
                            Modifier.clip(RoundedCornerShape(9.dp))
                                .background(tint)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }

            val message =
                if (grouped) {
                    buildLabel(row.label)
                } else {
                    highlighted(entry.message, row.highlights)
                }
            if (openOnTv) {
                LogText(
                    text = message,
                    style =
                        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp),
                    onTvClick = onClick,
                )
            } else {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = closedTextMaxLines(),
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            entry.stackTrace?.let { trace ->
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LogLevelColors.container(entry.level))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    if (openOnTv) {
                        LogText(
                            text = AnnotatedString(trace),
                            style = LogTextStyles.trace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            onTvClick = onClick,
                        )
                    } else {
                        Text(
                            text = trace,
                            style = LogTextStyles.trace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = closedTextMaxLines(),
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (grouped) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier =
                            Modifier.weight(1f)
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    Text(
                        text =
                            row.occurrenceTimes.joinToString(" · ") { formatter.format(Date(it)) },
                        style = LogTextStyles.metaSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (expanded) {
                RowActions(
                    onCopy = onCopy,
                    onCopyWithContext = onCopyWithContext,
                    onFilterTag = onFilterTag,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun ExpandedRow(
    row: TimelineRow.Event,
    formatter: SimpleDateFormat,
    onCollapse: () -> Unit,
    onCopy: () -> Unit,
    onCopyWithContext: () -> Unit,
    onFilterTag: () -> Unit,
) {
    val entry = row.entry
    ConsoleExpandedLine(
        level = entry.level,
        time = formatter.format(Date(entry.timeMillis)),
        tag = entry.tag,
        message = highlighted(entry.message, row.highlights),
        trace = entry.stackTrace,
        onCollapse = onCollapse,
    ) {
        RowActions(
            onCopy = onCopy,
            onCopyWithContext = onCopyWithContext,
            onFilterTag = onFilterTag,
        )
    }
}

@Composable
internal fun ConsoleExpandedLine(
    level: LogLevel,
    time: String,
    tag: String,
    message: AnnotatedString,
    trace: String?,
    onCollapse: () -> Unit,
    actions: @Composable () -> Unit,
) {
    val tint = LogLevelColors.content(level)
    val ribbon = LogLevelColors.ribbon(level)
    val ribbonWidthPx = with(LocalDensity.current) { RibbonWidth.toPx() }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(LogLevelColors.expandedTint(level))
                .drawBehind {
                    val start =
                        if (layoutDirection == LayoutDirection.Ltr) 0f
                        else size.width - ribbonWidthPx
                    drawRect(
                        color = ribbon,
                        topLeft = Offset(start, 0f),
                        size = Size(ribbonWidthPx, size.height),
                    )
                }
                .padding(start = RibbonWidth),
    ) {
        Column(
            modifier =
                Modifier.weight(1f)
                    .then(
                        if (LocalIsTelevision.current) Modifier
                        else Modifier.clickable(onClick = onCollapse),
                    )
                    .padding(start = 10.dp, end = 12.dp, top = 11.dp, bottom = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = level.name,
                    style = LogTextStyles.badge,
                    fontWeight = FontWeight.SemiBold,
                    color = LogLevelColors.container(level),
                    modifier =
                        Modifier.clip(RoundedCornerShape(8.dp))
                            .background(tint)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                )
                Text(
                    text = time,
                    style = LogTextStyles.metaSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
                Text(
                    text = tag.uppercase(),
                    style = LogTextStyles.metaSmall,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            LogText(
                text = message,
                style = LogTextStyles.message,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 7.dp),
                onTvClick = onCollapse,
            )

            trace?.let {
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(top = 9.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LogLevelColors.container(level))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    LogText(
                        text = AnnotatedString(it),
                        style = LogTextStyles.trace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        onTvClick = onCollapse,
                    )
                }
            }

            Box(modifier = Modifier.padding(top = 12.dp)) { actions() }
        }
    }
}

@Composable
private fun RowActions(
    onCopy: () -> Unit,
    onCopyWithContext: () -> Unit,
    onFilterTag: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowAction(
            icon = R.drawable.ic_clipboard,
            label = stringResource(R.string.logs_copy),
            color = MaterialTheme.colorScheme.primary,
            onClick = onCopy,
        )
        RowAction(
            icon = R.drawable.ic_logs,
            label = stringResource(R.string.logs_copy_with_context),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onCopyWithContext,
        )
        RowAction(
            icon = R.drawable.ic_filter,
            label = stringResource(R.string.logs_only_this_tag),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onFilterTag,
        )
    }
}

@Composable
private fun RowAction(icon: Int, label: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
private fun LaunchRow(row: TimelineRow.Launch, formatter: SimpleDateFormat) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier.weight(1f)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        )
        Text(
            text =
                stringResource(
                    R.string.logs_launch_marker_fmt,
                    row.version,
                    formatter.format(Date(row.timeMillis)),
                ),
            style = LogTextStyles.badge,
            color = MaterialTheme.colorScheme.outline,
        )
        Box(
            modifier =
                Modifier.weight(1f)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        )
    }
}

@Composable
private fun GapRow(row: TimelineRow.Gap) {
    val timeWidth = with(LocalDensity.current) { TimeColumnWidth.toDp() }

    Row(modifier = Modifier.fillMaxWidth().padding(start = RowStartPadding)) {
        Text(
            text = formatGap(row.durationMillis),
            style = LogTextStyles.badge,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
            textAlign = TextAlign.End,
            modifier = Modifier.width(timeWidth).padding(top = 14.dp),
        )
        Spacer(modifier = Modifier.width(TimeGutter))
        Column(
            modifier = Modifier.width(RailColumnWidth).height(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(4) {
                Box(
                    modifier =
                        Modifier.width(1.dp)
                            .height(4.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
    }
}

@Composable
private fun buildLabel(parts: List<LabelPart>): AnnotatedString {
    val variableStyle = SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)
    return remember(parts, variableStyle) {
        buildAnnotatedString {
            parts.forEach { part ->
                when (part) {
                    is LabelPart.Literal -> append(part.text)
                    LabelPart.Variable -> withStyle(variableStyle) { append("n") }
                }
            }
        }
    }
}

@Composable
private fun highlighted(text: String, ranges: List<IntRange>): AnnotatedString {
    val style =
        SpanStyle(
            background = MaterialTheme.colorScheme.primary.copy(alpha = 0.26f),
            color = MaterialTheme.colorScheme.onSurface,
        )
    return remember(text, ranges, style) {
        if (ranges.isEmpty()) {
            AnnotatedString(text)
        } else {
            buildAnnotatedString {
                var cursor = 0
                ranges.forEach { range ->
                    if (range.first > text.length || range.last >= text.length) return@forEach
                    if (range.first > cursor) append(text.substring(cursor, range.first))
                    withStyle(style) { append(text.substring(range.first, range.last + 1)) }
                    cursor = range.last + 1
                }
                if (cursor < text.length) append(text.substring(cursor))
            }
        }
    }
}

internal fun compactMessage(message: String, stackTrace: String?): String {
    if (stackTrace == null) return message
    val frames = stackTrace.lines().size
    return "$message  +$frames frames"
}

private fun formatGap(durationMillis: Long): String {
    val seconds = durationMillis / 1000
    return if (seconds >= 60) "${seconds / 60}m ${seconds % 60}s" else "${seconds}s"
}
