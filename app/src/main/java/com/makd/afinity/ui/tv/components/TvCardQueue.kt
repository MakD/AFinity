package com.makd.afinity.ui.tv.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.makd.afinity.ui.theme.CardDimensions
import kotlinx.coroutines.channels.Channel

private const val ROUNDING_PX = 1f
private val PictureRatios =
    listOf(
        CardDimensions.ASPECT_RATIO_PORTRAIT,
        CardDimensions.ASPECT_RATIO_SQUARE,
        CardDimensions.ASPECT_RATIO_LANDSCAPE,
    )

internal val LocalTvCardQueue = staticCompositionLocalOf<TvCardQueue?> { null }

@Stable
internal class TvQueuedCard(isBuilt: Boolean) {
    var isBuilt by mutableStateOf(isBuilt)
    var hasFocus by mutableStateOf(false)
}

@Stable
internal class TvCardQueue {
    private val waiting = ArrayDeque<TvQueuedCard>()
    private val added = Channel<Unit>(Channel.CONFLATED)
    private var isRunning = false

    var isActive = false
        private set

    fun onRowFocused() {
        isActive = isRunning
    }

    fun add(card: TvQueuedCard) {
        if (!isActive) {
            card.isBuilt = true
            return
        }
        waiting.addLast(card)
        added.trySend(Unit)
    }

    fun remove(card: TvQueuedCard) {
        waiting.remove(card)
    }

    suspend fun run() {
        try {
            isRunning = true
            while (true) {
                added.receive()
                while (waiting.isNotEmpty()) {
                    withFrameNanos { waiting.removeFirstOrNull()?.isBuilt = true }
                }
            }
        } finally {
            isRunning = false
            isActive = false
            waiting.forEach { it.isBuilt = true }
            waiting.clear()
        }
    }
}

@Composable
internal fun rememberTvCardQueue(): TvCardQueue {
    val queue = remember { TvCardQueue() }
    LaunchedEffect(queue) { queue.run() }
    return queue
}

@Stable
internal class TvCardRowQueue(
    private val queue: TvCardQueue,
    private val listState: LazyListState,
    private val lastIndex: IntState,
) {
    private var hasFocus = false
    var cardSize = IntSize.Zero

    fun onFocusChanged(hasFocus: Boolean) {
        this.hasFocus = hasFocus
        if (hasFocus) queue.onRowFocused()
    }

    fun newCard(index: Int): TvQueuedCard = Snapshot.withoutReadObservation {
        val isNeededNow =
            !queue.isActive ||
                hasFocus ||
                cardSize == IntSize.Zero ||
                index == lastIndex.intValue ||
                index == listState.firstVisibleItemIndex
        TvQueuedCard(isBuilt = isNeededNow)
    }

    fun add(card: TvQueuedCard) = queue.add(card)

    fun remove(card: TvQueuedCard) = queue.remove(card)
}

@Composable
internal fun rememberTvCardRowQueue(
    listState: LazyListState,
    lastIndex: IntState,
): TvCardRowQueue? {
    val queue = LocalTvCardQueue.current ?: return null
    return remember(queue, listState, lastIndex) { TvCardRowQueue(queue, listState, lastIndex) }
}

@Composable
internal fun TvQueuedCardContent(
    row: TvCardRowQueue,
    index: Int,
    content: @Composable () -> Unit,
) {
    val card = remember(row) { row.newCard(index) }
    val startsBuilt = remember(card) { card.isBuilt }
    if (startsBuilt) {
        Box(modifier = Modifier.reportSizeTo(row), propagateMinConstraints = true) { content() }
        return
    }

    val contentFocus = remember { FocusRequester() }
    DisposableEffect(row, card) {
        row.add(card)
        onDispose { row.remove(card) }
    }
    if (card.isBuilt) {
        Box(
            modifier = Modifier.reportSizeTo(row).focusRequester(contentFocus),
            propagateMinConstraints = true,
        ) {
            content()
        }
    }
    if (!card.isBuilt || card.hasFocus) EmptyCard(card = card, size = row.cardSize)
    if (card.isBuilt && card.hasFocus) {
        LaunchedEffect(card) { contentFocus.requestFocus() }
    }
}

@Composable
private fun EmptyCard(card: TvQueuedCard, size: IntSize) {
    val shape = CardDefaults.shape
    val color = MaterialTheme.colorScheme.surfaceVariant
    val density = LocalDensity.current
    val width = with(density) { size.width.toDp() }
    val height = with(density) { size.height.toDp() }
    val pictureHeight = with(density) { size.pictureHeight().toDp() }
    Box(modifier = Modifier.size(width, height)) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .height(pictureHeight)
                    .onFocusChanged {
                        card.hasFocus = it.isFocused
                        if (it.isFocused) card.isBuilt = true
                    }
                    .focusable()
                    .drawBehind {
                        if (!card.isBuilt) {
                            drawOutline(
                                shape.createOutline(this.size, layoutDirection, this),
                                color,
                            )
                        }
                    },
        )
    }
}

private fun IntSize.pictureHeight(): Float =
    PictureRatios.map { width / it }.firstOrNull { it <= height + ROUNDING_PX } ?: height.toFloat()

private fun Modifier.reportSizeTo(row: TvCardRowQueue): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        row.cardSize = IntSize(placeable.width, placeable.height)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
