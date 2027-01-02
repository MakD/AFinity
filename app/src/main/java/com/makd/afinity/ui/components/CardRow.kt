package com.makd.afinity.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.LocalExtraRowEnd
import com.makd.afinity.ui.tv.components.TvCardRowQueue
import com.makd.afinity.ui.tv.components.TvQueuedCardContent
import com.makd.afinity.ui.tv.components.rememberTvCardRowQueue
import com.makd.afinity.ui.utils.LocalTvRowFocus
import com.makd.afinity.ui.utils.TvRowFocusMemory
import com.makd.afinity.ui.utils.horizontalBleed
import java.util.UUID

@Composable
fun CardRow(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    closesGaps: Boolean = false,
    content: LazyListScope.() -> Unit,
) {
    val rowFocus = LocalTvRowFocus.current
    if (rowFocus != null) {
        TvCardRow(
            rowFocus = rowFocus,
            modifier = modifier,
            state = state,
            closesGaps = closesGaps,
            content = content,
        )
        return
    }
    LazyRow(
        modifier = modifier,
        state = state,
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        content = { if (closesGaps) GapClosingRowScope(this).content() else content() },
    )
}

private class GapClosingRowScope(private val delegate: LazyListScope) : LazyListScope by delegate {
    override fun item(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.() -> Unit,
    ) {
        delegate.item(key, contentType) {
            Box(modifier = closesGap(), propagateMinConstraints = true) { content() }
        }
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit,
    ) {
        delegate.items(count, key, contentType) { index ->
            Box(modifier = closesGap(), propagateMinConstraints = true) { itemContent(index) }
        }
    }
}

@Composable
private fun TvCardRow(
    rowFocus: TvRowFocusMemory,
    modifier: Modifier,
    state: LazyListState,
    closesGaps: Boolean,
    content: LazyListScope.() -> Unit,
) {
    val rowId = rememberSaveable { UUID.randomUUID().toString() }
    val lastIndex = rememberSaveable { mutableIntStateOf(0) }
    val rowRequester = remember { FocusRequester() }
    val cardRequesters = remember { mutableMapOf<Int, FocusRequester>() }
    val rowQueue = rememberTvCardRowQueue(listState = state, lastIndex = lastIndex)
    val startGutter = CardDimensions.RowGutter
    val endGutter = startGutter + LocalExtraRowEnd.current

    DisposableEffect(rowFocus, rowId) {
        rowFocus.register(rowId, rowRequester)
        onDispose { rowFocus.unregister(rowId, rowRequester) }
    }

    LazyRow(
        modifier =
            modifier
                .onFocusChanged {
                    rowQueue?.onFocusChanged(it.hasFocus)
                    if (it.hasFocus) rowFocus.onRowFocused(rowId)
                }
                .focusRequester(rowRequester)
                .focusProperties {
                    onEnter = {
                        if (requestedFocusDirection in RowEntryDirections) {
                            cardRequesters[lastIndex.intValue]?.requestFocus()
                        }
                    }
                }
                .focusGroup()
                .horizontalBleed(start = startGutter, end = endGutter),
        state = state,
        contentPadding = PaddingValues(start = startGutter, end = endGutter),
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        content = {
            TvCardRowScope(this, lastIndex, cardRequesters, closesGaps, rowQueue).content()
        },
    )
}

private val RowEntryDirections = setOf(FocusDirection.Up, FocusDirection.Down, FocusDirection.Enter)

private class TvCardRowScope(
    private val delegate: LazyListScope,
    private val lastIndex: MutableIntState,
    private val cardRequesters: MutableMap<Int, FocusRequester>,
    private val closesGaps: Boolean,
    private val rowQueue: TvCardRowQueue?,
) : LazyListScope by delegate {
    private var nextIndex = 0

    override fun item(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.() -> Unit,
    ) {
        val index = nextIndex++
        val rowIndex = lastIndex
        val requesters = cardRequesters
        val isMoving = closesGaps
        val queue = rowQueue
        delegate.item(key, contentType) {
            TvCard(index, rowIndex, requesters, closesGapIf(isMoving)) {
                QueuedOnTv(queue, index) { content() }
            }
        }
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit,
    ) {
        val firstIndex = nextIndex
        nextIndex += count
        val rowIndex = lastIndex
        val requesters = cardRequesters
        val isMoving = closesGaps
        val queue = rowQueue
        delegate.items(count, key, contentType) { index ->
            TvCard(firstIndex + index, rowIndex, requesters, closesGapIf(isMoving)) {
                QueuedOnTv(queue, firstIndex + index) { itemContent(index) }
            }
        }
    }
}

@Composable
private fun QueuedOnTv(rowQueue: TvCardRowQueue?, index: Int, content: @Composable () -> Unit) {
    if (rowQueue == null) content() else TvQueuedCardContent(rowQueue, index, content)
}

private fun LazyItemScope.closesGapIf(isMoving: Boolean): Modifier =
    if (isMoving) closesGap() else Modifier

@Composable
internal fun TvCard(
    index: Int,
    lastIndex: MutableIntState,
    cardRequesters: MutableMap<Int, FocusRequester>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    DisposableEffect(index, cardRequesters) {
        cardRequesters[index] = focusRequester
        if (hasFocus) lastIndex.intValue = index
        onDispose { if (cardRequesters[index] === focusRequester) cardRequesters.remove(index) }
    }
    Box(
        modifier =
            modifier
                .onFocusChanged {
                    hasFocus = it.hasFocus
                    if (it.hasFocus) lastIndex.intValue = index
                }
                .focusRequester(focusRequester),
        propagateMinConstraints = true,
    ) {
        content()
    }
}
