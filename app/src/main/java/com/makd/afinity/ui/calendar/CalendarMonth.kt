package com.makd.afinity.ui.calendar

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.calendar.COMPACT_WEEKS
import com.makd.afinity.data.models.calendar.CalendarKind
import com.makd.afinity.data.models.calendar.DAYS_IN_WEEK
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.theme.isDarkSurface
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.tvFocusFill
import com.makd.afinity.ui.utils.tvFocusOuterRing
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormatter
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import kotlin.math.roundToInt

private val DayCircleSize = 34.dp
private val DotSize = 6.dp
private val DotGap = 3.dp
private val WeekGap = 4.dp
private const val MAX_DOTS = 4
private const val PAST_DOT_ALPHA = 0.45f
private const val OUTSIDE_FADE = 0.5f
private const val SLIDE_MILLIS = 380

@Immutable
data class CalendarCellSize(val height: Dp, val dotSpacing: Dp) {
    companion object {
        val Touch = CalendarCellSize(height = 48.dp, dotSpacing = 3.dp)
        val Television = CalendarCellSize(height = 56.dp, dotSpacing = 8.dp)
    }
}

@Stable
class CalendarDayFocus {
    private val requesters = HashMap<LocalDate, FocusRequester>()

    fun requester(date: LocalDate): FocusRequester = requesters.getOrPut(date) { FocusRequester() }
}

@Immutable
class CalendarMonthActions(
    val onPreviousMonth: () -> Unit,
    val onNextMonth: () -> Unit,
    val onDayClick: (LocalDate) -> Unit,
    val onDayFocused: (LocalDate) -> Unit,
    val onLeaveToEntries: () -> Unit,
    val onToggleMonth: (() -> Unit)? = null,
    val onToday: (() -> Unit)? = null,
)

@Composable
internal fun calendarKindColor(kind: CalendarKind): Color {
    val isDark = isDarkSurface()
    return when (kind) {
        CalendarKind.EPISODE -> if (isDark) Color(0xFF4DB6AC) else Color(0xFF00897B)
        CalendarKind.MOVIE -> if (isDark) Color(0xFFFFB74D) else Color(0xFFF57C00)
    }
}

@Composable
internal fun CalendarMonth(
    month: YearMonth,
    weeks: List<LocalDate>,
    today: LocalDate,
    selected: LocalDate,
    dots: Map<LocalDate, List<CalendarKind>>,
    cellSize: CalendarCellSize,
    dayFocus: CalendarDayFocus,
    actions: CalendarMonthActions,
    modifier: Modifier = Modifier,
    compactStart: LocalDate? = null,
    isWholeMonth: Boolean = true,
) {
    val slide =
        animateFloatAsState(
            targetValue = if (isWholeMonth) 1f else 0f,
            animationSpec = tween(SLIDE_MILLIS, easing = FastOutSlowInEasing),
            label = "month_slide",
        )
    val showsOtherWeeks by remember { derivedStateOf { slide.value > 0f } }
    val before = if (compactStart == null) emptyList() else weeks.filter { it < compactStart }
    val coming = weeks.drop(before.size)
    val shown = if (compactStart == null) coming else coming.take(COMPACT_WEEKS)
    val after = coming.drop(shown.size)
    val towardsEntries =
        if (LocalLayoutDirection.current == LayoutDirection.Ltr) FocusDirection.Right
        else FocusDirection.Left

    val week: @Composable (LocalDate) -> Unit = { start ->
        key(start) {
            CalendarWeek(
                start = start,
                month = month,
                today = today,
                selected = selected,
                dots = dots,
                cellSize = cellSize,
                dayFocus = dayFocus,
                actions = actions,
                outsideFade = { slide.value },
            )
        }
    }

    Column(modifier = modifier) {
        MonthHeader(month = month, isWholeMonth = isWholeMonth, actions = actions)
        WeekdayLabels(firstWeek = weeks.first())
        Column(
            modifier =
                Modifier.focusProperties {
                        onEnter = {
                            if (requestedFocusDirection != FocusDirection.Enter) {
                                dayFocus.requester(selected).requestFocus()
                            }
                        }
                        onExit = {
                            if (requestedFocusDirection == towardsEntries) {
                                actions.onLeaveToEntries()
                            }
                        }
                    }
                    .focusGroup(),
        ) {
            if (before.isNotEmpty() && (isWholeMonth || showsOtherWeeks)) {
                Column(modifier = Modifier.slidesOpen(keepsBottom = true) { slide.value }) {
                    before.forEach { week(it) }
                }
            }
            shown.forEach { week(it) }
            if (after.isNotEmpty() && (isWholeMonth || showsOtherWeeks)) {
                Column(modifier = Modifier.slidesOpen(keepsBottom = false) { slide.value }) {
                    after.forEach { week(it) }
                }
            }
        }
    }
}

private fun Modifier.slidesOpen(keepsBottom: Boolean, progress: () -> Float): Modifier =
    graphicsLayer {
        alpha = progress()
    }
    .clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val height = (placeable.height * progress()).roundToInt()
        layout(placeable.width, height) {
            placeable.place(x = 0, y = if (keepsBottom) height - placeable.height else 0)
        }
    }

@Composable
private fun MonthHeader(month: YearMonth, isWholeMonth: Boolean, actions: CalendarMonthActions) {
    val locale = LocalLocale.current.platformLocale
    val formatter = remember(locale) { localizedDateFormatter(locale, DateSkeleton.MONTH_YEAR) }
    val onToggleMonth = actions.onToggleMonth
    val turn by animateFloatAsState(if (isWholeMonth) 180f else 0f, label = "month_chevron")

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier.clip(CircleShape)
                    .then(
                        if (onToggleMonth == null) {
                            Modifier
                        } else {
                            Modifier.clickable(
                                onClickLabel =
                                    stringResource(
                                        if (isWholeMonth) R.string.calendar_show_weeks
                                        else R.string.calendar_show_month,
                                    ),
                                role = Role.Button,
                                onClick = onToggleMonth,
                            )
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = remember(month, formatter) { month.atDay(1).format(formatter) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onToggleMonth != null) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp).rotate(turn),
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        if (actions.onToday != null) TodayButton(onClick = actions.onToday)
        MonthArrow(
            onClick = actions.onPreviousMonth,
            iconRes = R.drawable.ic_chevron_left,
            contentDescription = stringResource(R.string.cd_previous_month),
        )
        MonthArrow(
            onClick = actions.onNextMonth,
            iconRes = R.drawable.ic_chevron_right,
            contentDescription = stringResource(R.string.cd_next_month),
        )
    }
}

@Composable
private fun TodayButton(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    CompositionLocalProvider(
        LocalRippleConfiguration provides null,
        LocalMinimumInteractiveComponentSize provides 0.dp,
    ) {
        Button(
            onClick = onClick,
            modifier =
                Modifier.padding(end = 4.dp)
                    .height(36.dp)
                    .tvFocusFill(interactionSource, CircleShape, isOnTop = true),
            shape = CircleShape,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            contentPadding = PaddingValues(horizontal = 14.dp),
            interactionSource = interactionSource,
        ) {
            Text(
                text = stringResource(R.string.time_today),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MonthArrow(onClick: () -> Unit, iconRes: Int, contentDescription: String) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun WeekdayLabels(firstWeek: LocalDate) {
    val locale = LocalLocale.current.platformLocale
    val firstDay = firstWeek.dayOfWeek
    val labels =
        remember(firstDay, locale) {
            List(DAYS_IN_WEEK) { offset ->
                firstDay.plus(offset.toLong()).getDisplayName(TextStyle.SHORT_STANDALONE, locale)
            }
        }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = WeekGap)) {
        labels.forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                autoSize =
                    TextAutoSize.StepBased(
                        minFontSize = 6.sp,
                        maxFontSize = MaterialTheme.typography.bodySmall.fontSize,
                    ),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CalendarWeek(
    start: LocalDate,
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    dots: Map<LocalDate, List<CalendarKind>>,
    cellSize: CalendarCellSize,
    dayFocus: CalendarDayFocus,
    actions: CalendarMonthActions,
    outsideFade: () -> Float,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = WeekGap)) {
        repeat(DAYS_IN_WEEK) { offset ->
            val date = start.plusDays(offset.toLong())
            val isSelected = date == selected
            val isOutside = YearMonth.from(date) != month
            CalendarDayCell(
                date = date,
                isSelected = isSelected,
                isToday = date == today,
                isFaded = date < today && !isOutside,
                kinds = dots[date].orEmpty(),
                cellSize = cellSize,
                focusRequester = dayFocus.requester(date),
                onClick = { actions.onDayClick(date) },
                onFocused = { actions.onDayFocused(date) },
                modifier =
                    Modifier.weight(1f).graphicsLayer {
                        alpha =
                            if (isOutside && !isSelected) 1f - OUTSIDE_FADE * outsideFade() else 1f
                    },
            )
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    isFaded: Boolean,
    kinds: List<CalendarKind>,
    cellSize: CalendarCellSize,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTelevision = LocalIsTelevision.current
    val interactionSource = remember { MutableInteractionSource() }
    val primary = MaterialTheme.colorScheme.primary
    val description = dayDescription(date, kinds.size)

    Column(
        modifier =
            modifier
                .height(cellSize.height)
                .focusRequester(focusRequester)
                .onFocusChanged { if (isTelevision && it.isFocused) onFocused() }
                .clickable(
                    interactionSource = interactionSource,
                    indication =
                        if (isTelevision) null else ripple(bounded = false, radius = 24.dp),
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics {
                    contentDescription = description
                    selected = isSelected
                },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier.requiredSize(DayCircleSize)
                    .tvFocusOuterRing(interactionSource, CircleShape)
                    .background(if (isSelected) primary else Color.Transparent, CircleShape)
                    .border(
                        width = 1.dp,
                        color = if (isToday && !isSelected) primary else Color.Transparent,
                        shape = CircleShape,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color =
                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.wrapContentSize(unbounded = true),
            )
        }
        Spacer(modifier = Modifier.height(cellSize.dotSpacing))
        Row(horizontalArrangement = Arrangement.spacedBy(DotGap)) {
            kinds.take(MAX_DOTS).forEach { kind ->
                val color = calendarKindColor(kind)
                Box(
                    modifier =
                        Modifier.requiredSize(DotSize)
                            .background(
                                color = if (isFaded) color.copy(alpha = PAST_DOT_ALPHA) else color,
                                shape = CircleShape,
                            ),
                )
            }
        }
    }
}

@Composable
private fun dayDescription(date: LocalDate, releases: Int): String {
    val locale = LocalLocale.current.platformLocale
    val day =
        remember(date, locale) {
            date.format(localizedDateFormatter(locale, DateSkeleton.WEEKDAY_MONTH_DAY_LONG))
        }
    if (releases == 0) return day
    return "$day, " + pluralStringResource(R.plurals.calendar_releases_on_day, releases, releases)
}
