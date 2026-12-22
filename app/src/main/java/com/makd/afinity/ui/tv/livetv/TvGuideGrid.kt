package com.makd.afinity.ui.tv.livetv

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.LiveTvViewOptions
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.livetv.components.programDayLabel
import com.makd.afinity.ui.livetv.components.rememberProgramTimeFormatter
import com.makd.afinity.ui.utils.tvFocusColors
import java.time.LocalDateTime
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

private val ChannelColumnWidth = 168.dp
private val RowHeight = 52.dp
private val RowGap = 4.dp
private val HeaderHeight = 28.dp
private val LogoWidth = 44.dp
private val LogoHeight = 30.dp
private const val SCROLL_MILLIS = 160

@Composable
internal fun TvGuideGrid(
    state: TvGuideState,
    data: GuideData,
    now: LocalDateTime,
    viewOptions: LiveTvViewOptions,
    keys: TvGuideKeys,
    focusRequester: FocusRequester,
    onVisibleChannelsChanged: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scrollMinute = remember { Animatable(data.minuteOf(state.leftTime).toFloat()) }
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(data.start) {
        scrollMinute.snapTo(data.minuteOf(state.leftTime).toFloat())
        snapshotFlow { data.minuteOf(state.leftTime).toFloat() }
            .collectLatest { scrollMinute.animateTo(it, tween(SCROLL_MILLIS)) }
    }
    FollowCursorRow(state = state, keys = keys, listState = listState)
    ReportVisibleChannels(listState = listState, onChanged = onVisibleChannelsChanged)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier =
                modifier
                    .onFocusChanged { hasFocus = it.isFocused }
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent(keys::onKeyEvent)
                    .focusable()
                    .guideSemantics(state, data),
        ) {
            val pxPerMinute =
                with(LocalDensity.current) { (maxWidth - ChannelColumnWidth).toPx() } /
                    GUIDE_VIEW_MINUTES
            val style = rememberGuideCellStyle()
            val rowHeightPx = with(LocalDensity.current) { RowHeight.toPx() }
            Column(modifier = Modifier.fillMaxSize()) {
                TvGuideTimeline(
                    state = state,
                    data = data,
                    now = now,
                    pxPerMinute = pxPerMinute,
                    scrollMinute = { scrollMinute.value },
                )
                LazyColumn(
                    state = listState,
                    userScrollEnabled = false,
                    modifier =
                        Modifier.fillMaxSize().onSizeChanged {
                            state.visibleRows = (it.height / rowHeightPx).toInt().coerceAtLeast(1)
                        },
                ) {
                    itemsIndexed(data.channels, key = { _, channel -> channel.id }) { index, channel
                        ->
                        TvGuideRow(
                            index = index,
                            channel = channel,
                            state = state,
                            data = data,
                            style = style,
                            viewOptions = viewOptions,
                            nowMinute = data.minuteOf(now),
                            pxPerMinute = pxPerMinute,
                            scrollMinute = { scrollMinute.value },
                            hasFocus = { hasFocus },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowCursorRow(state: TvGuideState, keys: TvGuideKeys, listState: LazyListState) {
    LaunchedEffect(listState) {
        snapshotFlow { state.firstRow }
            .collectLatest { row ->
                if (keys.isHolding) listState.scrollToItem(row)
                else listState.animateScrollToItem(row)
            }
    }
}

@Composable
private fun ReportVisibleChannels(listState: LazyListState, onChanged: (Int, Int) -> Unit) {
    val currentOnChanged by rememberUpdatedState(onChanged)
    LaunchedEffect(listState) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            listState.firstVisibleItemIndex to (visible.lastOrNull()?.index ?: 0)
        }
            .distinctUntilChanged()
            .collect { (first, last) -> currentOnChanged(first, last) }
    }
}

@Composable
private fun Modifier.guideSemantics(state: TvGuideState, data: GuideData): Modifier {
    val description by
        remember(state, data) {
            computedStateOf {
                val channel = data.channels.getOrNull(state.channelIndex)?.name
                val program = state.slot(data)?.program?.name.takeUnless { state.isOnChannel }
                listOfNotNull(channel, program).joinToString(", ")
            }
        }
    return semantics { contentDescription = description }
}

@Composable
private fun TvGuideTimeline(
    state: TvGuideState,
    data: GuideData,
    now: LocalDateTime,
    pxPerMinute: Float,
    scrollMinute: () -> Float,
) {
    val measurer = rememberTextMeasurer()
    val formatter = rememberProgramTimeFormatter()
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.labelMedium
    val nowMinute = data.minuteOf(now)

    Row(
        modifier = Modifier.fillMaxWidth().height(HeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = programDayLabel(state.leftTime, now),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            maxLines = 1,
            modifier = Modifier.width(ChannelColumnWidth),
        )
        Spacer(
            modifier =
                Modifier.weight(1f).fillMaxHeight().clipToBounds().drawBehind {
                    val scroll = scrollMinute()
                    var minute = scroll.toInt().floorToHalfHour()
                    while ((minute - scroll) * pxPerMinute < size.width) {
                        val label =
                            measurer.measure(
                                text = data.timeOf(minute).format(formatter),
                                style = textStyle,
                                softWrap = false,
                                maxLines = 1,
                            )
                        drawText(
                            textLayoutResult = label,
                            color = colors.onSurfaceVariant,
                            topLeft =
                                Offset(
                                    x = (minute - scroll) * pxPerMinute + 4.dp.toPx(),
                                    y = (size.height - label.size.height) / 2,
                                ),
                        )
                        minute += GUIDE_HALF_HOUR
                    }
                    val nowX = (nowMinute - scroll) * pxPerMinute
                    if (nowMinute >= 0 && nowX >= 0f) {
                        drawCircle(
                            color = colors.primary,
                            radius = 4.dp.toPx(),
                            center = Offset(nowX + 1.dp.toPx(), size.height - 4.dp.toPx()),
                        )
                    }
                },
        )
    }
}

@Composable
private fun TvGuideRow(
    index: Int,
    channel: AfinityChannel,
    state: TvGuideState,
    data: GuideData,
    style: GuideCellStyle,
    viewOptions: LiveTvViewOptions,
    nowMinute: Int,
    pxPerMinute: Float,
    scrollMinute: () -> Float,
    hasFocus: () -> Boolean,
) {
    val isCursorRow by remember(state, index) { computedStateOf { state.channelIndex == index } }
    val isChannelSelected by
        remember(state, index) {
            computedStateOf { state.channelIndex == index && state.isOnChannel && hasFocus() }
        }
    val cursorMinute by
        remember(state, data, index) {
            computedStateOf {
                if (state.channelIndex == index && !state.isOnChannel && hasFocus()) {
                    data.minuteOf(state.cursorTime).coerceIn(0, GUIDE_WINDOW_MINUTES - 1)
                } else {
                    NO_CURSOR
                }
            }
        }

    Row(modifier = Modifier.fillMaxWidth().height(RowHeight)) {
        TvGuideChannelCell(
            channel = channel,
            isCursorRow = isCursorRow,
            isSelected = isChannelSelected,
        )
        GuideRowCanvas(
            slots = data.slots(channel),
            isPending = data.isPending(channel),
            style = style,
            viewOptions = viewOptions,
            nowMinute = nowMinute,
            pxPerMinute = pxPerMinute,
            scrollMinute = scrollMinute,
            cursorMinute = { cursorMinute },
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

@Composable
private fun TvGuideChannelCell(
    channel: AfinityChannel,
    isCursorRow: Boolean,
    isSelected: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    Row(
        modifier =
            Modifier.width(ChannelColumnWidth)
                .fillMaxHeight()
                .padding(end = 6.dp, bottom = RowGap)
                .clip(shape)
                .background(
                    if (isCursorRow) colors.surfaceContainerHighest else colors.surfaceContainerLow,
                )
                .border(
                    width = 3.dp,
                    color = if (isSelected) tvFocusColors().ring else Color.Transparent,
                    shape = shape,
                )
                .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TvChannelLogo(channel = channel)
        Column(modifier = Modifier.weight(1f)) {
            channel.channelNumber?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                    maxLines = 1,
                )
            }
            Text(
                text = channel.name,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun TvChannelLogo(channel: AfinityChannel, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(width = LogoWidth, height = LogoHeight),
        contentAlignment = Alignment.Center,
    ) {
        val logo = channel.images.primaryImageUrl
        if (logo != null) {
            AsyncImage(
                imageUrl = logo,
                contentDescription = null,
                targetWidth = LogoWidth,
                targetHeight = LogoHeight,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_live_tv_nav),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
