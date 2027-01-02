package com.makd.afinity.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.makd.afinity.navigation.Destination
import kotlin.math.abs

private val TabHeight = 40.dp
private val TabPadding = 16.dp
private val TabUnderlineHeight = 3.dp
private val EdgeFade = 36.dp
private const val TAB_FOCUS_ATTEMPTS = 30
private const val UNFOCUSED_UNDERLINE_ALPHA = 0.4f

val LocalTvTopTabs = compositionLocalOf<TvTopTabs?> { null }

class TvTopTabs(
    val destinations: List<Destination>,
    val selected: Destination?,
    private val pendingFocus: MutableState<Boolean>,
    private val onNavigate: (Destination) -> Boolean,
) {
    val isFocusPending: Boolean
        get() = pendingFocus.value

    internal val selectedFocus = FocusRequester()

    fun select(destination: Destination) {
        if (destination != selected) pendingFocus.value = onNavigate(destination)
    }

    fun clearPendingFocus() {
        pendingFocus.value = false
    }
}

@OptIn(ExperimentalFoundationApi::class)
private class TabsBringIntoViewSpec(private val margin: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        val start = offset - margin
        val end = offset + size + margin
        return when {
            start < 0f -> start
            end > containerSize -> minOf(end - containerSize, start)
            else -> 0f
        }
    }
}

private fun Modifier.fadeHiddenTabs(scrollState: ScrollState): Modifier = graphicsLayer {
    compositingStrategy =
        if (scrollState.canScrollBackward || scrollState.canScrollForward) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
}
    .drawWithContent {
        drawContent()
        val isLtr = layoutDirection == LayoutDirection.Ltr
        if (if (isLtr) scrollState.canScrollBackward else scrollState.canScrollForward) {
            fadeEdge(from = 0f, to = EdgeFade.toPx())
        }
        if (if (isLtr) scrollState.canScrollForward else scrollState.canScrollBackward) {
            fadeEdge(from = size.width, to = size.width - EdgeFade.toPx())
        }
    }

private fun DrawScope.fadeEdge(from: Float, to: Float) {
    val left = minOf(from, to)
    drawRect(
        brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), from, to),
        topLeft = Offset(left, 0f),
        size = Size(abs(to - from), size.height),
        blendMode = BlendMode.DstIn,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvTopTabsRow(tabs: TvTopTabs, modifier: Modifier = Modifier) {
    val edgeFadePx = with(LocalDensity.current) { EdgeFade.toPx() }
    val bringIntoViewSpec = remember(edgeFadePx) { TabsBringIntoViewSpec(edgeFadePx) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides bringIntoViewSpec) {
        ScrollableTabs(tabs = tabs, modifier = modifier)
    }
}

@Composable
private fun ScrollableTabs(tabs: TvTopTabs, modifier: Modifier) {
    val selectedRequester = tabs.selectedFocus
    val lastRequester = remember { FocusRequester() }
    val selectedVisibility = remember { BringIntoViewRequester() }
    val scrollState = rememberScrollState()
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(tabs.selected, scrollState.maxValue, hasFocus) {
        if (!hasFocus) selectedVisibility.bringIntoView()
    }

    LaunchedEffect(Unit) {
        if (!tabs.isFocusPending) return@LaunchedEffect
        var attempts = 0
        while (attempts < TAB_FOCUS_ATTEMPTS && !selectedRequester.requestFocus()) {
            attempts++
            withFrameNanos {}
        }
        tabs.clearPendingFocus()
    }

    Row(
        modifier =
            modifier
                .offset(x = -TabPadding)
                .onFocusChanged { hasFocus = it.hasFocus }
                .focusProperties {
                    onEnter = {
                        when (requestedFocusDirection) {
                            FocusDirection.Up -> selectedRequester.requestFocus()
                            FocusDirection.Left,
                            FocusDirection.Right -> lastRequester.requestFocus()
                        }
                    }
                }
                .focusGroup()
                .selectableGroup()
                .fadeHiddenTabs(scrollState)
                .horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.destinations.forEach { destination ->
            val selected = destination == tabs.selected
            val selectedModifier =
                if (selected) {
                    Modifier.bringIntoViewRequester(selectedVisibility)
                        .focusRequester(selectedRequester)
                } else {
                    Modifier
                }
            val lastModifier =
                if (destination == tabs.destinations.last()) {
                    Modifier.focusRequester(lastRequester)
                } else {
                    Modifier
                }
            TvTopTab(
                text = stringResource(destination.titleRes),
                selected = selected,
                underlineWhenSelected = !hasFocus,
                onClick = { tabs.select(destination) },
                modifier = selectedModifier.then(lastModifier),
            )
        }
    }
}

@Composable
private fun TvTopTab(
    text: String,
    selected: Boolean,
    underlineWhenSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                )
                .height(TabHeight)
                .padding(horizontal = TabPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected || focused) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
        )
        if (focused || (selected && underlineWhenSelected)) {
            Box(
                modifier = Modifier.matchParentSize().padding(bottom = 2.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(TabUnderlineHeight)
                            .background(
                                if (focused) colors.primary
                                else colors.primary.copy(alpha = UNFOCUSED_UNDERLINE_ALPHA),
                                CircleShape,
                            ),
                )
            }
        }
    }
}
