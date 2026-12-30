package com.makd.afinity.ui.settings.logs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityCheckboxRow
import com.makd.afinity.ui.components.AfinitySearchField
import com.makd.afinity.util.logging.LogLevel

@Composable
fun TagFilterSheetContent(
    tagCounts: List<LogTagCount>,
    selected: Set<String>,
    matchCount: Int,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = stringResource(R.string.logs_tags_subtitle),
    warningTint: Color = LogLevelColors.content(LogLevel.WARN),
    errorTint: Color = LogLevelColors.content(LogLevel.ERROR),
) {
    var filter by remember { mutableStateOf("") }
    val visible =
        remember(tagCounts, filter) {
            if (filter.isBlank()) tagCounts
            else tagCounts.filter { it.tag.contains(filter, ignoreCase = true) }
        }

    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        Text(
            text = stringResource(R.string.logs_tags_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 4.dp),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        )

        AfinitySearchField(
            query = filter,
            onQueryChange = { filter = it },
            placeholder = stringResource(R.string.logs_tags_find),
            modifier = Modifier.padding(horizontal = 24.dp),
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).padding(top = 8.dp),
        ) {
            items(items = visible, key = { it.tag }) { tag ->
                TagRow(
                    tag = tag,
                    checked = tag.tag in selected,
                    warningTint = warningTint,
                    errorTint = errorTint,
                    onToggle = { onToggle(tag.tag) },
                )
            }
        }

        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp)
                    .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onClear,
                enabled = selected.isNotEmpty(),
                modifier = Modifier.fillMaxHeight().heightIn(min = 52.dp),
                shape = RoundedCornerShape(26.dp),
            ) {
                Text(text = stringResource(R.string.logs_tags_clear))
            }
            Button(
                onClick = onDone,
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp),
                shape = RoundedCornerShape(26.dp),
            ) {
                Text(text = stringResource(R.string.logs_tags_show_fmt, matchCount))
            }
        }
    }
}

@Composable
private fun TagRow(
    tag: LogTagCount,
    checked: Boolean,
    warningTint: Color,
    errorTint: Color,
    onToggle: () -> Unit,
) {
    AfinityCheckboxRow(
        checked = checked,
        onCheckedChange = { onToggle() },
        modifier =
            Modifier.heightIn(min = 52.dp)
                .background(
                    if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                    else Color.Transparent,
                ),
        contentPadding = PaddingValues(start = 16.dp, end = 24.dp),
        spacing = 10.dp,
    ) {
        Text(
            text = tag.tag.uppercase(),
            style = LogTextStyles.label,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (tag.errors > 0) {
            SeverityBadge(count = tag.errors, tint = errorTint)
        } else if (tag.warnings > 0) {
            SeverityBadge(count = tag.warnings, tint = warningTint)
        }
        Text(
            text = tag.total.toString(),
            style = LogTextStyles.meta,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.End,
            modifier = Modifier.width(38.dp),
        )
    }
}

@Composable
private fun SeverityBadge(count: Int, tint: Color) {
    Text(
        text = count.toString(),
        style = LogTextStyles.metaSmall,
        fontWeight = FontWeight.SemiBold,
        color = tint,
        modifier =
            Modifier.clip(RoundedCornerShape(8.dp))
                .background(tint.copy(alpha = 0.16f))
                .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
fun LogEmptyState(
    reason: LogEmptyReason,
    query: String,
    canWiden: Boolean,
    onWiden: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon =
        when (reason) {
            LogEmptyReason.NO_CRASHES -> R.drawable.ic_security
            LogEmptyReason.NO_MATCHES -> R.drawable.ic_search
            else -> R.drawable.ic_logs
        }
    val title =
        when (reason) {
            LogEmptyReason.NO_CRASHES -> stringResource(R.string.logs_empty_crashes_title)
            LogEmptyReason.NO_MATCHES ->
                if (query.isBlank()) {
                    stringResource(R.string.logs_empty_filter_title)
                } else {
                    stringResource(R.string.logs_empty_search_title_fmt, query)
                }
            else -> stringResource(R.string.logs_empty_buffer_title)
        }
    val body =
        when (reason) {
            LogEmptyReason.NO_CRASHES -> stringResource(R.string.logs_empty_crashes_body)
            LogEmptyReason.NO_MATCHES -> stringResource(R.string.logs_empty_search_body)
            LogEmptyReason.SERVER_LOG_EMPTY -> stringResource(R.string.server_log_empty_body)
            else -> stringResource(R.string.logs_empty_buffer_body)
        }

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(44.dp),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (canWiden && reason == LogEmptyReason.NO_MATCHES) {
            Spacer(modifier = Modifier.height(20.dp))
            TextButton(onClick = onWiden) {
                Text(text = stringResource(R.string.logs_empty_clear_filters))
            }
        }
    }
}

@Composable
internal fun LogStatusBar(
    isActive: Boolean,
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit,
) {
    val barInsets =
        WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .windowInsetsPadding(barInsets)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier =
                Modifier.size(7.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActive) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                    ),
        )
        Text(
            text = text,
            style = LogTextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

@Composable
internal fun LogStatusChoice(
    text: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    enabled: Boolean = true,
) {
    Row(
        modifier =
            Modifier.height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = text,
            style = LogTextStyles.meta,
            color =
                if (highlighted) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(
            painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
fun LogCountChip(
    label: String,
    count: Int,
    tint: Color,
    selected: Boolean,
    showDot: Boolean = false,
    onClick: () -> Unit,
) {
    Box {
        Row(
            modifier =
                Modifier.heightIn(min = 32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (selected) tint else MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                    .clickable(onClick = onClick)
                    .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (showDot) {
                Box(
                    modifier =
                        Modifier.size(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (selected) MaterialTheme.colorScheme.surface else tint),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.surface else tint,
            )
            Text(
                text = compactCount(count),
                style = LogTextStyles.meta,
                fontWeight = FontWeight.SemiBold,
                color =
                    (if (selected) MaterialTheme.colorScheme.surface else tint).copy(alpha = 0.7f),
            )
        }
    }
}

private fun compactCount(value: Int): String =
    if (value >= 1000) "%.1fk".format(value / 1000f) else value.toString()
