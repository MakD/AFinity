package com.makd.afinity.ui.reader

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityBackButton
import com.makd.afinity.ui.components.rememberTogglePop
import com.makd.afinity.ui.theme.LocalDarkColorScheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private val PanelMaxWidth = 640.dp
private val ThumbIdle = 16.dp
private val ThumbDragging = 22.dp
private val TrackHeight = 4.dp
private val SegmentGap = 3.dp
private val ScrubberHeight = 48.dp
private const val RELEASE_HOLD_MS = 1500L
private const val MAX_SEGMENTS = 60

@Composable
internal fun ReaderChromeTheme(content: @Composable () -> Unit) {
    val dark = LocalDarkColorScheme.current
    MaterialTheme(colorScheme = dark, typography = MaterialTheme.typography) {
        CompositionLocalProvider(LocalContentColor provides dark.onSurface, content = content)
    }
}

@Composable
internal fun BoxScope.ReaderTopBar(
    visible: Boolean,
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 3 },
        exit = fadeOut() + slideOutVertically { -it / 3 },
        modifier = Modifier.align(Alignment.TopCenter),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.9f), Color.Transparent),
                        ),
                    )
                    .pointerInput(Unit) { detectTapGestures {} }
                    .windowInsetsPadding(ReaderTopInsets)
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AfinityBackButton(onClick = onBack)
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
        }
    }
}

@Composable
internal fun ReaderBookmarkButton(bookmarked: Boolean, onClick: () -> Unit) {
    val pop = rememberTogglePop(bookmarked)
    IconButton(
        onClick = {
            pop.onTap()
            onClick()
        },
        modifier = pop.ring(MaterialTheme.colorScheme.primary, 24.dp),
    ) {
        Icon(
            modifier = pop.icon(),
            painter =
                painterResource(
                    if (bookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
                ),
            contentDescription =
                stringResource(
                    if (bookmarked) R.string.cd_reader_bookmark_remove
                    else R.string.cd_reader_bookmark_add,
                ),
            tint =
                if (bookmarked) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun BoxScope.ReaderBottomPanel(
    visible: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 4 },
        exit = fadeOut() + slideOutVertically { it / 4 },
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.3f to Color.Black.copy(alpha = 0.8f),
                            1f to Color.Black.copy(alpha = 0.95f),
                        ),
                    )
                    .pointerInput(Unit) { detectTapGestures {} }
                    .windowInsetsPadding(ReaderBottomInsets)
                    .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier.widthIn(max = PanelMaxWidth).fillMaxWidth(),
                content = content,
            )
        }
    }
}

@Composable
internal fun ReaderToolPill(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun RowScope.ReaderToolButton(
    contentDescription: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val tint =
        when {
            !enabled -> colors.onSurface.copy(alpha = 0.38f)
            selected -> colors.onSecondaryContainer
            else -> colors.onSurface
        }
    Box(
        modifier =
            Modifier.weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(if (selected) colors.secondaryContainer else Color.Transparent)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics {
                    this.contentDescription = contentDescription
                    this.selected = selected
                },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides tint, content = content)
    }
}

@Composable
internal fun ReaderToolIcon(@DrawableRes icon: Int) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(22.dp),
    )
}

@Composable
internal fun ReaderToolText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = LocalContentColor.current,
    )
}

@Composable
internal fun ReaderScrubber(
    fraction: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    boundaries: List<Float> = emptyList(),
    bubble: @Composable (Float) -> Unit,
) {
    var dragValue by remember { mutableStateOf<Float?>(null) }
    var released by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    val target = fraction.coerceIn(0f, 1f)
    val shown = dragValue ?: released?.takeIf { it.second == target }?.first ?: target
    val dragging = dragValue != null
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentFraction by rememberUpdatedState(target)
    val primary = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.secondaryContainer
    val gaps = boundaries.takeIf { it.size in 1..MAX_SEGMENTS }.orEmpty()
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val thumbRadiusPx = with(density) { (ThumbDragging / 2).toPx() }
    var widthPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(released) {
        if (released != null) {
            delay(RELEASE_HOLD_MS)
            released = null
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(ScrubberHeight)
                .systemGestureExclusion()
                .onSizeChanged { widthPx = it.width }
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                    setProgress { value ->
                        currentOnSeek(value.coerceIn(0f, 1f))
                        true
                    }
                }
                .pointerInput(rtl, thumbRadiusPx) {
                    val valueAt = { x: Float ->
                        scrubValueAt(x, size.width.toFloat(), thumbRadiusPx, rtl)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var value = valueAt(down.position.x)
                        dragValue = value
                        var completed = false
                        try {
                            while (true) {
                                val change =
                                    awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                        ?: break
                                if (change.isConsumed && change.pressed) break
                                value = valueAt(change.position.x)
                                dragValue = value
                                change.consume()
                                if (!change.pressed) {
                                    completed = true
                                    break
                                }
                            }
                        } finally {
                            if (completed) {
                                released = value to currentFraction
                                currentOnSeek(value)
                            }
                            dragValue = null
                        }
                    }
                },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val start = thumbRadiusPx
            val range = (size.width - 2 * thumbRadiusPx).coerceAtLeast(1f)
            val h = TrackHeight.toPx()
            val top = (size.height - h) / 2f
            val corner = CornerRadius(h / 2f, h / 2f)
            val ltr = { v: Float -> if (rtl) 1f - v else v }
            val thumbX = start + ltr(shown) * range
            val gap = SegmentGap.toPx()
            val edges = listOf(0f) + gaps + listOf(1f)
            for (i in 0 until edges.size - 1) {
                val a = start + ltr(edges[i]) * range
                val b = start + ltr(edges[i + 1]) * range
                val x0 = minOf(a, b) + if (i > 0) gap / 2f else 0f
                val x1 = maxOf(a, b) - if (i < edges.size - 2) gap / 2f else 0f
                if (x1 <= x0) continue
                drawRoundRect(
                    color = inactive,
                    topLeft = Offset(x0, top),
                    size = Size(x1 - x0, h),
                    cornerRadius = corner,
                )
                val filled0 = if (rtl) maxOf(x0, thumbX) else x0
                val filled1 = if (rtl) x1 else minOf(x1, thumbX)
                if (filled1 > filled0) {
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(filled0, top),
                        size = Size(filled1 - filled0, h),
                        cornerRadius = corner,
                    )
                }
            }
            val radius = (if (dragging) ThumbDragging else ThumbIdle).toPx() / 2f
            drawCircle(color = primary, radius = radius, center = Offset(thumbX, size.height / 2f))
        }
        if (dragging && widthPx > 0) {
            val ltrX = thumbRadiusPx + shown * (widthPx - 2 * thumbRadiusPx)
            val centerX = if (rtl) widthPx - ltrX else ltrX
            val gapPx = with(density) { 6.dp.roundToPx() }
            Box(
                modifier =
                    Modifier.align(AbsoluteAlignment.TopLeft).layout { measurable, constraints ->
                        val placeable =
                            measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        layout(0, 0) {
                            val x =
                                (centerX - placeable.width / 2f)
                                    .roundToInt()
                                    .coerceIn(0, (widthPx - placeable.width).coerceAtLeast(0))
                            placeable.place(x, -placeable.height - gapPx)
                        }
                    },
            ) {
                bubble(shown)
            }
        }
    }
}

internal fun scrubValueAt(x: Float, width: Float, thumbRadius: Float, rtl: Boolean): Float {
    val span = width - 2 * thumbRadius
    val ltr = if (span <= 0f) 0f else ((x - thumbRadius) / span).coerceIn(0f, 1f)
    return if (rtl) 1f - ltr else ltr
}

internal fun scrubPage(value: Float, pageCount: Int): Int {
    val lastPage = (pageCount - 1).coerceAtLeast(0)
    return (value.coerceIn(0f, 1f) * lastPage).roundToInt().coerceIn(0, lastPage)
}

internal fun scrubFraction(page: Int, pageCount: Int): Float {
    val lastPage = pageCount - 1
    return if (lastPage <= 0) 0f else (page.toFloat() / lastPage).coerceIn(0f, 1f)
}

@Composable
internal fun ReaderBubbleLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier.widthIn(max = 260.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

@Composable
internal fun ReaderProgressLabels(start: @Composable () -> Unit, end: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        start()
        if (end != null) {
            Text(
                text = end,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
