package com.makd.afinity.ui.admin.activity

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.makd.afinity.R
import com.makd.afinity.data.models.admin.ActivityEntry
import com.makd.afinity.data.models.admin.ActivityFilter
import com.makd.afinity.data.models.admin.ActivityToday
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminTimelineHeader
import com.makd.afinity.ui.admin.components.AdminTimelinePadding
import com.makd.afinity.ui.admin.components.AdminTimelineRow
import com.makd.afinity.ui.admin.components.MARKER_TINT_ALPHA
import com.makd.afinity.ui.admin.components.dayLabel
import com.makd.afinity.ui.admin.components.timeLabel
import com.makd.afinity.ui.admin.components.timelineLoadState
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.settings.logs.LogLevelColors
import com.makd.afinity.util.logging.LogLevel

private const val LIGHT_SURFACE_LUMINANCE = 0.5f
private const val ALERT_ROW_ALPHA_ON_LIGHT = 0.08f
private val ChangeOnLight = Color(0xFF8A5A00)

private enum class ActivityTone {
    ALERT,
    CHANGE,
    PLAYBACK,
    SIGN_IN,
    QUIET,
}

private enum class ActivityKind(
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
    val tone: ActivityTone,
) {
    PLAYBACK_STARTED(
        R.drawable.ic_player_play_filled,
        R.string.activity_kind_playback,
        ActivityTone.PLAYBACK,
    ),
    PLAYBACK_STOPPED(
        R.drawable.ic_player_stop_filled,
        R.string.activity_kind_playback,
        ActivityTone.PLAYBACK,
    ),
    SESSION_STARTED(R.drawable.ic_login, R.string.activity_kind_session, ActivityTone.QUIET),
    SESSION_ENDED(R.drawable.ic_logout, R.string.activity_kind_session, ActivityTone.QUIET),
    SIGN_IN(R.drawable.ic_security, R.string.activity_kind_sign_in, ActivityTone.SIGN_IN),
    USER(R.drawable.ic_user, R.string.activity_kind_user, ActivityTone.CHANGE),
    PLUGIN(R.drawable.ic_puzzle, R.string.activity_kind_plugin, ActivityTone.CHANGE),
    TASK(R.drawable.ic_schedule, R.string.activity_kind_task, ActivityTone.CHANGE),
    OTHER(R.drawable.ic_info, R.string.activity_kind_server, ActivityTone.QUIET),
}

@Composable
@ReadOnlyComposable
private fun isLightSurface(): Boolean =
    MaterialTheme.colorScheme.surface.luminance() > LIGHT_SURFACE_LUMINANCE

@Composable
@ReadOnlyComposable
private fun ActivityTone.color(): Color =
    when (this) {
        ActivityTone.ALERT ->
            if (isLightSurface()) MaterialTheme.colorScheme.error
            else LogLevelColors.content(LogLevel.ERROR)
        ActivityTone.CHANGE ->
            if (isLightSurface()) ChangeOnLight else LogLevelColors.content(LogLevel.WARN)
        ActivityTone.PLAYBACK -> MaterialTheme.colorScheme.primary
        ActivityTone.SIGN_IN -> MaterialTheme.colorScheme.tertiary
        ActivityTone.QUIET -> MaterialTheme.colorScheme.onSurfaceVariant
    }

@Composable
@ReadOnlyComposable
private fun alertRowTint(): Color =
    if (isLightSurface()) MaterialTheme.colorScheme.error.copy(alpha = ALERT_ROW_ALPHA_ON_LIGHT)
    else LogLevelColors.rowTint(LogLevel.ERROR)

@Composable
fun ActivityScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ActivityViewModel,
) {
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val hasNewActivity by viewModel.hasNewActivity.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()

    AdminScaffold(
        title = stringResource(R.string.title_activity),
        onBackClick = onBackClick,
        modifier = modifier,
    ) { contentPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            ActivityTiles(today = today, selected = filter, onSelect = viewModel::toggleFilter)

            if (hasNewActivity) {
                NewActivityStrip(
                    onRefresh = {
                        items.refresh()
                        viewModel.onRefreshed()
                    },
                )
            }

            val refresh = items.loadState.refresh
            Box(modifier = Modifier.fillMaxSize().loadingFade()) {
                when {
                    items.itemCount > 0 -> ActivityTimeline(pagingItems = items)
                    refresh is LoadState.Error ->
                        FullScreenError(
                            message = stringResource(R.string.error_load_content_generic),
                            actionText = stringResource(R.string.action_retry),
                            onActionClick = { items.retry() },
                        )
                    refresh is LoadState.Loading -> FullScreenLoading()
                    else -> FullScreenEmpty(message = stringResource(R.string.activity_empty))
                }
            }
        }
    }
}

@Composable
private fun ActivityTiles(
    today: ActivityToday?,
    selected: ActivityFilter,
    onSelect: (ActivityFilter) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActivityTile(
            count = today?.plays,
            isPartial = today?.isPartial == true,
            label = R.string.activity_tile_plays,
            tone = ActivityTone.PLAYBACK,
            isSelected = selected == ActivityFilter.PLAYBACK,
            onClick = { onSelect(ActivityFilter.PLAYBACK) },
            modifier = Modifier.weight(1f),
        )
        ActivityTile(
            count = today?.people,
            isPartial = false,
            label = R.string.activity_tile_people,
            tone = ActivityTone.QUIET,
            isSelected = selected == ActivityFilter.PEOPLE,
            onClick = { onSelect(ActivityFilter.PEOPLE) },
            modifier = Modifier.weight(1f),
        )
        ActivityTile(
            count = today?.signIns,
            isPartial = today?.isPartial == true,
            label = R.string.activity_tile_sign_ins,
            tone = ActivityTone.SIGN_IN,
            isSelected = selected == ActivityFilter.SIGN_INS,
            onClick = { onSelect(ActivityFilter.SIGN_INS) },
            modifier = Modifier.weight(1f),
        )
        ActivityTile(
            count = today?.failedSignIns,
            isPartial = today?.isPartial == true,
            label = R.string.activity_tile_failed,
            tone = ActivityTone.ALERT,
            isSelected = selected == ActivityFilter.FAILED_SIGN_INS,
            onClick = { onSelect(ActivityFilter.FAILED_SIGN_INS) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ActivityTile(
    count: Int?,
    isPartial: Boolean,
    @StringRes label: Int,
    tone: ActivityTone,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = tone.color()
    val isActive = (count ?: 0) > 0
    val numberColor =
        when {
            tone == ActivityTone.QUIET -> MaterialTheme.colorScheme.onSurface
            isActive -> accent
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val container =
        when {
            isSelected -> accent.copy(alpha = MARKER_TINT_ALPHA)
            tone == ActivityTone.ALERT && isActive -> alertRowTint()
            else -> Color.Transparent
        }
    val number =
        when {
            count == null -> stringResource(R.string.activity_tile_loading)
            isPartial -> stringResource(R.string.activity_tile_at_least_fmt, count)
            else -> count.toString()
        }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .background(container)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = numberColor,
                maxLines = 1,
            )
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NewActivityStrip(onRefresh: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.activity_new_entries),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRefresh) { Text(stringResource(R.string.action_refresh)) }
        }
    }
}

@Composable
private fun ActivityTimeline(pagingItems: LazyPagingItems<ActivityListItem>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = AdminTimelinePadding,
    ) {
        items(
            count = pagingItems.itemCount,
            key =
                pagingItems.itemKey { item ->
                    when (item) {
                        is ActivityListItem.Day -> "day-${item.date}"
                        is ActivityListItem.Entry -> item.entry.id
                    }
                },
        ) { index ->
            when (val item = pagingItems[index]) {
                is ActivityListItem.Day -> AdminTimelineHeader(title = dayLabel(item.date))
                is ActivityListItem.Entry -> {
                    val followsEntry = index > 0 && pagingItems.peek(index - 1).isEntry()
                    val precedesEntry =
                        index + 1 < pagingItems.itemCount && pagingItems.peek(index + 1).isEntry()
                    TimelineEntry(
                        entry = item.entry,
                        followsEntry = followsEntry,
                        precedesEntry = precedesEntry,
                    )
                }
                null -> Unit
            }
        }

        timelineLoadState(state = pagingItems.loadState.append, onRetry = { pagingItems.retry() })
    }
}

private fun ActivityListItem?.isEntry(): Boolean = this is ActivityListItem.Entry

@Composable
private fun TimelineEntry(entry: ActivityEntry, followsEntry: Boolean, precedesEntry: Boolean) {
    val kind = entry.kind()
    val tone = if (entry.isError) ActivityTone.ALERT else kind.tone

    AdminTimelineRow(
        time = timeLabel(entry.date),
        label = stringResource(kind.label),
        title = entry.title,
        detail = entry.detail,
        icon = if (entry.isError) R.drawable.ic_alert_triangle else kind.icon,
        tint = tone.color(),
        followsEntry = followsEntry,
        precedesEntry = precedesEntry,
        rowTint = if (entry.isError) alertRowTint() else Color.Transparent,
    )
}

private fun ActivityEntry.kind(): ActivityKind =
    when {
        type.contains("Playback", ignoreCase = true) ->
            if (type.contains("Stopped", ignoreCase = true)) ActivityKind.PLAYBACK_STOPPED
            else ActivityKind.PLAYBACK_STARTED
        type.equals("SessionStarted", ignoreCase = true) -> ActivityKind.SESSION_STARTED
        type.equals("SessionEnded", ignoreCase = true) -> ActivityKind.SESSION_ENDED
        type.contains("Authentication", ignoreCase = true) -> ActivityKind.SIGN_IN
        type.startsWith("User", ignoreCase = true) -> ActivityKind.USER
        type.startsWith("Plugin", ignoreCase = true) -> ActivityKind.PLUGIN
        type.contains("Task", ignoreCase = true) -> ActivityKind.TASK
        else -> ActivityKind.OTHER
    }
