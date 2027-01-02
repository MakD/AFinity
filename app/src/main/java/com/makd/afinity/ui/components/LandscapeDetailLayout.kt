package com.makd.afinity.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.item.components.shared.LandscapeDetailTheme
import com.makd.afinity.ui.theme.LocalExtraRowEnd
import com.makd.afinity.ui.theme.LocalExtraScreenInset
import com.makd.afinity.ui.utils.LocalIsTelevision

sealed interface LandscapeDetailArrangement {
    data object Single : LandscapeDetailArrangement

    data object Split : LandscapeDetailArrangement

    data class Sidebar(val width: Dp) : LandscapeDetailArrangement
}

@Composable
fun LandscapeDetailLayout(
    backdropStyle: BackdropStyle,
    backdrop: List<Pair<String, String?>>,
    listState: LazyListState,
    arrangement: LandscapeDetailArrangement,
    items: LazyListScope.() -> Unit,
    modifier: Modifier = Modifier,
    backdropDescription: String? = null,
    listVerticalArrangement: Arrangement.Vertical = Arrangement.Top,
    contentTop: Dp = afinityTopAppBarHeight(),
    paneVerticalArrangement: Arrangement.Vertical = Arrangement.Top,
    splitListGutter: Dp = 0.dp,
    customBackdrop: (@Composable () -> Unit)? = null,
    pane: @Composable ColumnScope.() -> Unit = {},
) {
    if (backdropStyle == BackdropStyle.BlurredCover) {
        LandscapeDetailBody(
            backdropStyle,
            backdrop,
            listState,
            arrangement,
            items,
            modifier,
            backdropDescription,
            listVerticalArrangement,
            contentTop,
            paneVerticalArrangement,
            splitListGutter,
            customBackdrop,
            pane,
        )
    } else {
        LandscapeDetailTheme {
            LandscapeDetailBody(
                backdropStyle,
                backdrop,
                listState,
                arrangement,
                items,
                modifier,
                backdropDescription,
                listVerticalArrangement,
                contentTop,
                paneVerticalArrangement,
                splitListGutter,
                customBackdrop,
                pane,
            )
        }
    }
}

@Composable
private fun LandscapeDetailBody(
    backdropStyle: BackdropStyle,
    backdrop: List<Pair<String, String?>>,
    listState: LazyListState,
    arrangement: LandscapeDetailArrangement,
    items: LazyListScope.() -> Unit,
    modifier: Modifier,
    backdropDescription: String?,
    listVerticalArrangement: Arrangement.Vertical,
    contentTop: Dp,
    paneVerticalArrangement: Arrangement.Vertical,
    splitListGutter: Dp,
    customBackdrop: (@Composable () -> Unit)?,
    pane: @Composable ColumnScope.() -> Unit,
) {
    val bottom = detailListBottomPadding()
    val barHeight = afinityTopAppBarHeight()
    val viewport =
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .statusBarsPadding()
    val isTelevision = LocalIsTelevision.current
    val extraInset = LocalExtraScreenInset.current
    val outerGutter = DetailGutter + extraInset
    if (isTelevision) HideTvTopBarWhenScrolled(listState = listState, barHeight = barHeight)

    Box(modifier = modifier.fillMaxSize()) {
        if (customBackdrop != null) customBackdrop()
        else DetailBackdrop(backdropStyle, backdrop, backdropDescription)

        when (arrangement) {
            LandscapeDetailArrangement.Single -> {
                LazyColumn(
                    state = listState,
                    modifier = viewport,
                    contentPadding =
                        PaddingValues(
                            start = outerGutter,
                            top = contentTop,
                            end = outerGutter,
                            bottom = bottom,
                        ),
                    verticalArrangement = listVerticalArrangement,
                    content = items,
                )
                if (!isTelevision) {
                    ScrolledTopBarScrim(listState = listState, barHeight = barHeight)
                }
            }

            LandscapeDetailArrangement.Split -> {
                val panelColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                val statusBars = WindowInsets.statusBars
                val endInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.End)
                InsetByLayout {
                    Row(modifier = viewport) {
                        Column(
                            modifier =
                                Modifier.weight(1f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        start = outerGutter,
                                        top = contentTop,
                                        end = DetailGutter,
                                        bottom = bottom,
                                    ),
                            verticalArrangement = paneVerticalArrangement,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            content = pane,
                        )
                        CompositionLocalProvider(LocalExtraRowEnd provides extraInset) {
                            LazyColumn(
                                state = listState,
                                modifier =
                                    Modifier.weight(1f)
                                        .fillMaxHeight()
                                        .panelToEdges(panelColor, statusBars, endInsets),
                                contentPadding =
                                    PaddingValues(
                                        start = splitListGutter,
                                        top = contentTop,
                                        end = splitListGutter + extraInset,
                                        bottom = bottom,
                                    ),
                                verticalArrangement = listVerticalArrangement,
                                content = items,
                            )
                        }
                    }
                }
            }

            is LandscapeDetailArrangement.Sidebar -> {
                val listEndInset = if (isTelevision) outerGutter else 0.dp
                InsetByLayout {
                    Row(
                        modifier =
                            viewport.padding(start = outerGutter, end = outerGutter - listEndInset),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        Column(
                            modifier =
                                Modifier.width(arrangement.width)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(top = contentTop, bottom = bottom),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            content = pane,
                        )
                        CompositionLocalProvider(LocalExtraRowEnd provides extraInset) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                contentPadding =
                                    PaddingValues(
                                        top = contentTop,
                                        end = listEndInset,
                                        bottom = bottom,
                                    ),
                                verticalArrangement = listVerticalArrangement,
                                content = items,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsetByLayout(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtraScreenInset provides 0.dp, content = content)
}

private fun Modifier.panelToEdges(color: Color, top: WindowInsets, end: WindowInsets) = drawBehind {
    val topPx = top.getTop(this).toFloat()
    val endPx = (end.getLeft(this, layoutDirection) + end.getRight(this, layoutDirection)).toFloat()
    val left = if (layoutDirection == LayoutDirection.Ltr) 0f else -endPx
    drawRect(
        color = color,
        topLeft = Offset(left, -topPx),
        size = Size(size.width + endPx, size.height + topPx),
    )
}

@Composable
private fun HideTvTopBarWhenScrolled(listState: LazyListState, barHeight: Dp) {
    HideTvTopBarWhenScrolled(
        key = listState,
        barHeight = barHeight,
        firstVisibleItemIndex = { listState.firstVisibleItemIndex },
        firstVisibleItemScrollOffset = { listState.firstVisibleItemScrollOffset },
    )
}

@Composable
internal fun HideTvTopBarWhenScrolled(
    key: Any,
    barHeight: Dp,
    firstVisibleItemIndex: () -> Int,
    firstVisibleItemScrollOffset: () -> Int,
) {
    val topBar = LocalTvTopBarActions.current ?: return
    val hideAfterPx = with(LocalDensity.current) { (barHeight / 2).toPx() }
    val scrolled by
        remember(key, hideAfterPx) {
            derivedStateOf {
                firstVisibleItemIndex() > 0 || firstVisibleItemScrollOffset() > hideAfterPx
            }
        }
    LaunchedEffect(topBar, scrolled) { topBar.isHidden = scrolled }
    DisposableEffect(topBar) { onDispose { topBar.isHidden = false } }
}

@Composable
private fun BoxScope.ScrolledTopBarScrim(listState: LazyListState, barHeight: Dp) {
    val scrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    ScrolledTopBarScrim(scrolled = scrolled, barHeight = barHeight)
}

@Composable
internal fun BoxScope.ScrolledTopBarScrim(scrolled: Boolean, barHeight: Dp) {
    val alpha = animateFloatAsState(if (scrolled) 1f else 0f, tween(200), label = "topBarScrim")
    val color = MaterialTheme.colorScheme.surface
    Box(
        modifier =
            Modifier.align(Alignment.TopStart)
                .fillMaxWidth()
                .drawBehind { drawRect(color.copy(alpha = alpha.value)) }
                .statusBarsPadding()
                .height(barHeight),
    )
}
