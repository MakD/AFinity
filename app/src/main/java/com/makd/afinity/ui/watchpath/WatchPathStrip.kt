package com.makd.afinity.ui.watchpath

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import com.makd.afinity.data.repository.watchpath.WatchPathArt
import com.makd.afinity.data.repository.watchpath.WatchPathStop
import com.makd.afinity.ui.components.AfinityBadge
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.PlayedBadge
import com.makd.afinity.ui.theme.CardDimensions

internal data class StripMetrics(val posterWidth: Dp, val posterHeight: Dp, val slotWidth: Dp)

private val LockedPosterFilter =
    ColorFilter.colorMatrix(
        ColorMatrix().apply {
            setToSaturation(0f)
            timesAssign(ColorMatrix().apply { setToScale(0.7f, 0.7f, 0.7f, 1f) })
        },
    )

private val HalftoneSpacing = 4.dp
private val HalftoneRadius = 0.9.dp

private fun Modifier.halftone(): Modifier = drawWithCache {
    val spacing = HalftoneSpacing.toPx()
    val radius = HalftoneRadius.toPx()
    val dots = Path()
    var y = spacing / 2
    while (y < size.height) {
        var x = spacing / 2
        while (x < size.width) {
            dots.addOval(Rect(center = Offset(x, y), radius = radius))
            x += spacing
        }
        y += spacing
    }
    onDrawWithContent {
        drawContent()
        drawPath(dots, Color.Black.copy(alpha = 0.35f))
    }
}

private const val SELECTED_SCALE = 1.14f
private const val UNSELECTED_DIVIDER_ALPHA = 0.7f
private val DividerNameMinSize = 12.sp

@Composable
private fun rememberStripMetrics(posterWidth: Dp): StripMetrics {
    return remember(posterWidth) {
        StripMetrics(
            posterWidth = posterWidth,
            posterHeight = posterWidth / CardDimensions.ASPECT_RATIO_PORTRAIT,
            slotWidth = posterWidth + CardDimensions.RowGap,
        )
    }
}

@Composable
internal fun WatchPathStrip(
    state: WatchPathUiState,
    onSelect: (Int) -> Unit,
    posterWidth: Dp = CardDimensions.posterCardWidth,
    isTouchable: Boolean = true,
    selectionColor: Color = watchPathAccent(),
) {
    val metrics = rememberStripMetrics(posterWidth)
    val density = LocalDensity.current
    val slotPx = with(density) { metrics.slotWidth.toPx() }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.selectedEntry)
    val fling = rememberSnapFlingBehavior(lazyListState = listState)
    val currentOnSelect by rememberUpdatedState(onSelect)
    var programmaticScroll by remember { mutableStateOf(false) }

    LaunchedEffect(listState, isTouchable) {
        if (!isTouchable) return@LaunchedEffect
        snapshotFlow {
            val offset = listState.firstVisibleItemScrollOffset
            listState.firstVisibleItemIndex + if (offset > slotPx / 2) 1 else 0
        }
            .collect { centered ->
                if (listState.isScrollInProgress && !programmaticScroll) currentOnSelect(centered)
            }
    }
    LaunchedEffect(state.selectedEntry, state.entries.size, state.routeId) {
        if (!isTouchable) {
            listState.animateScrollToItem(state.selectedEntry)
            return@LaunchedEffect
        }
        if (listState.isScrollInProgress && !programmaticScroll) return@LaunchedEffect
        val offset = listState.firstVisibleItemScrollOffset
        val centered = listState.firstVisibleItemIndex + if (offset > slotPx / 2) 1 else 0
        if (centered != state.selectedEntry || offset != 0) {
            programmaticScroll = true
            try {
                listState.animateScrollToItem(state.selectedEntry)
            } finally {
                programmaticScroll = false
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val sidePadding = ((maxWidth - metrics.slotWidth) / 2).coerceAtLeast(0.dp)
        if (state.entries.getOrNull(state.selectedEntry) is WatchPathEntry.Stop) {
            Box(
                modifier =
                    Modifier.align(Alignment.TopCenter)
                        .padding(top = 2.dp)
                        .width(2.dp)
                        .height(metrics.posterHeight * SELECTED_SCALE + 18.dp)
                        .background(watchPathAccent().copy(alpha = 0.5f)),
            )
        }
        LazyRow(
            state = listState,
            flingBehavior = fling,
            contentPadding = PaddingValues(horizontal = sidePadding),
            userScrollEnabled = isTouchable,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        ) {
            itemsIndexed(state.entries, key = { _, entry -> entry.key }) { index, entry ->
                val selected = index == state.selectedEntry
                when (entry) {
                    is WatchPathEntry.Stop ->
                        state.stops.getOrNull(entry.index)?.let { stop ->
                            StripStop(
                                stop = stop,
                                art = state.missingArt[stop.node.key],
                                selected = selected,
                                isNext = entry.index == state.nextIndex,
                                lit = state.nextIndex?.let { entry.index <= it } ?: true,
                                metrics = metrics,
                                isTouchable = isTouchable,
                                selectionColor = selectionColor,
                                onClick = { onSelect(index) },
                            )
                        }
                    is WatchPathEntry.Divider ->
                        state.phases.getOrNull(entry.phaseIndex)?.let { phase ->
                            val phaseStops = state.stops.subList(phase.start, phase.end + 1)
                            StripDivider(
                                name = phase.name.orEmpty(),
                                years = watchPathYears(phase.firstYear, phase.lastYear),
                                progress =
                                    stringResource(
                                        R.string.watch_path_progress,
                                        phaseStops.count { it.status == WatchPathStatus.WATCHED },
                                        phaseStops.size,
                                    ),
                                emblem = watchPathEmblemRes(state.pack?.theme?.emblem),
                                selected = selected,
                                lit = state.nextIndex?.let { phase.start <= it } ?: true,
                                metrics = metrics,
                                isTouchable = isTouchable,
                                selectionColor = selectionColor,
                                onClick = { onSelect(index) },
                            )
                        }
                }
            }
        }
    }
}

@Composable
private fun StripStop(
    stop: WatchPathStop,
    art: WatchPathArt?,
    selected: Boolean,
    isNext: Boolean,
    lit: Boolean,
    metrics: StripMetrics,
    isTouchable: Boolean,
    selectionColor: Color,
    onClick: () -> Unit,
) {
    val item = stop.item
    val locked = !stop.inLibrary && !stop.markedElsewhere
    val posterUrl =
        stop.seasonImages?.primaryImageUrl
            ?: if (stop.inLibrary) item?.images?.primaryImageUrl
            else art?.posterUrl ?: item?.images?.primaryImageUrl
    val blurHash =
        when {
            stop.seasonImages != null -> stop.seasonImages.primaryBlurHash
            stop.inLibrary || art?.posterUrl == null -> item?.images?.primaryBlurHash
            else -> null
        }
    val primary = watchPathAccent()
    val select = onClick
    val partLabel = stop.part?.let { watchPathPartLabel(it) }
    val description =
        listOfNotNull(
                stop.node.title,
                partLabel,
                stop.node.year.toString(),
                watchPathStatusText(stop),
                stringResource(R.string.watch_path_up_next).takeIf { isNext },
            )
            .joinToString(", ")
    Column(
        modifier =
            Modifier.width(metrics.slotWidth).clearAndSetSemantics {
                contentDescription = description
                this.selected = selected
                role = Role.Button
                onClick(label = null) {
                    select()
                    true
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.height(metrics.posterHeight * SELECTED_SCALE).fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier =
                    Modifier.graphicsLayer {
                            val scale = if (selected) SELECTED_SCALE else 1f
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .size(metrics.posterWidth, metrics.posterHeight)
                        .then(
                            if (selected || isNext)
                                Modifier.border(
                                    if (selected) BorderStroke(3.dp, selectionColor)
                                    else BorderStroke(2.dp, primary),
                                    RoundedCornerShape(12.dp),
                                )
                            else Modifier,
                        )
                        .padding(if (selected || isNext) 4.dp else 0.dp)
                        .clip(RoundedCornerShape(if (selected || isNext) 9.dp else 12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .then(if (isTouchable) Modifier.clickable(onClick = onClick) else Modifier),
            ) {
                AsyncImage(
                    imageUrl = posterUrl,
                    contentDescription = null,
                    blurHash = blurHash,
                    targetWidth = metrics.posterWidth,
                    targetHeight = metrics.posterHeight,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (locked) LockedPosterFilter else null,
                    modifier =
                        Modifier.fillMaxSize().then(if (locked) Modifier.halftone() else Modifier),
                )
                if (posterUrl == null) {
                    Text(
                        text = stop.node.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.Center).padding(8.dp),
                    )
                }
                if (locked) {
                    Box(
                        modifier =
                            Modifier.align(Alignment.TopStart)
                                .padding(6.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_lock_filled),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
                if (stop.status == WatchPathStatus.WATCHED) {
                    PlayedBadge(
                        modifier = Modifier.align(Alignment.TopEnd),
                        color = primary,
                        onColor = if (primary.luminance() > 0.4f) Color.Black else Color.White,
                        outlined = stop.markedElsewhere,
                    )
                }
                if (stop.status == WatchPathStatus.IN_PROGRESS) {
                    val fraction =
                        if (stop.progress.ownedEpisodes > 0)
                            stop.progress.watchedEpisodes.toFloat() / stop.progress.ownedEpisodes
                        else if (item != null && item.runtimeTicks > 0)
                            item.playbackPositionTicks.toFloat() / item.runtimeTicks
                        else 0f
                    Box(
                        modifier =
                            Modifier.align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(Color.Black.copy(alpha = 0.6f)),
                    ) {
                        Box(
                            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(primary),
                        )
                    }
                }
                if (isNext && !selected) {
                    AfinityBadge(
                        text = stringResource(R.string.watch_path_up_next),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = partLabel ?: stop.node.year.toString(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color =
                if (selected) MaterialTheme.colorScheme.onBackground
                else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        RulerStop(status = stop.status, isNext = isNext, lit = lit)
    }
}

@Composable
private fun RulerStop(status: WatchPathStatus?, isNext: Boolean, lit: Boolean) {
    val primary = watchPathAccent()
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier = Modifier.fillMaxWidth().height(16.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth().height(4.dp).background(if (lit && !isNext) primary else track),
        )
        if (isNext) {
            Box(
                Modifier.align(Alignment.CenterStart)
                    .fillMaxWidth(0.5f)
                    .height(4.dp)
                    .background(primary),
            )
        }
        if (status != null) {
            val size = if (isNext) 16.dp else 12.dp
            val modifier =
                when {
                    isNext ->
                        Modifier.size(size)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .border(4.dp, primary, CircleShape)
                    status == WatchPathStatus.WATCHED ->
                        Modifier.size(size).clip(CircleShape).background(primary)
                    status == WatchPathStatus.MISSING ->
                        Modifier.size(size)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    else ->
                        Modifier.size(size)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                }
            Box(modifier)
        }
    }
}

@Composable
private fun StripDivider(
    name: String,
    years: String,
    progress: String,
    @DrawableRes emblem: Int?,
    selected: Boolean,
    lit: Boolean,
    metrics: StripMetrics,
    isTouchable: Boolean,
    selectionColor: Color,
    onClick: () -> Unit,
) {
    val select = onClick
    val accent = watchPathAccent()
    Column(
        modifier =
            Modifier.width(metrics.slotWidth).clearAndSetSemantics {
                contentDescription = "$name, $years, $progress"
                this.selected = selected
                role = Role.Button
                onClick(label = null) {
                    select()
                    true
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.height(metrics.posterHeight * SELECTED_SCALE).fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Row(
                modifier =
                    Modifier.graphicsLayer {
                            val scale = if (selected) SELECTED_SCALE else 1f
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .size(metrics.posterWidth, metrics.posterHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .then(if (isTouchable) Modifier.clickable(onClick = onClick) else Modifier)
                        .alpha(if (selected) 1f else UNSELECTED_DIVIDER_ALPHA),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier.width(if (selected) 3.dp else 2.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (selected) selectionColor
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                )
                Column(
                    modifier =
                        Modifier.weight(1f).fillMaxHeight().padding(top = 2.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (emblem != null) {
                        Icon(
                            painter = painterResource(emblem),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(34.dp),
                        )
                    } else {
                        Spacer(Modifier.height(0.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = years,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                        )
                        DividerName(
                            name = name,
                            color =
                                if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (selected) {
                            Text(
                                text = progress,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(text = "", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        RulerStop(status = null, isNext = false, lit = lit)
    }
}

@Composable
private fun DividerName(name: String, color: Color) {
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val maxWidthPx = constraints.maxWidth
        val style =
            remember(name, base, maxWidthPx) {
                val words = name.split(' ').filter { it.isNotEmpty() }
                var size = base.fontSize
                while (
                    size > DividerNameMinSize &&
                        words.any { word ->
                            measurer
                                .measure(word, base.copy(fontSize = size), softWrap = false)
                                .size
                                .width > maxWidthPx
                        }
                ) {
                    size = (size.value - 1f).sp
                }
                val lineHeight =
                    if (base.lineHeight.isSp && base.fontSize.isSp) {
                        (base.lineHeight.value * size.value / base.fontSize.value).sp
                    } else {
                        base.lineHeight
                    }
                base.copy(fontSize = size, lineHeight = lineHeight)
            }
        Text(
            text = name,
            style = style,
            color = color,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
