package com.makd.afinity.ui.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.LayoutCoordinates

private const val MAX_ROWS_TO_BRING_IN = 2
private const val ROUNDING_PX = 1f

internal class TvGridCardPlace {
    var coordinates: LayoutCoordinates? = null
    var hasFocus = false
}

internal class TvGridNextRow(private val state: LazyGridState, private val isRtl: Boolean) {
    private val cards = mutableSetOf<TvGridCardPlace>()
    var gridCoordinates: LayoutCoordinates? = null

    fun add(card: TvGridCardPlace) {
        cards.add(card)
    }

    fun remove(card: TvGridCardPlace) {
        cards.remove(card)
    }

    fun bringIn(key: Key) {
        val isForward = isForward(key) ?: return
        var scrolled = 0f
        var rowsLeft = MAX_ROWS_TO_BRING_IN
        while (!hasCardTowards(key)) {
            val canScroll = if (isForward) state.canScrollForward else state.canScrollBackward
            if (rowsLeft == 0 || !canScroll) {
                if (scrolled != 0f) state.dispatchRawDelta(-scrolled)
                return
            }
            val distance = state.layoutInfo.distanceToNextRow(isForward)
            scrolled += state.dispatchRawDelta(if (isForward) distance else -distance)
            rowsLeft--
        }
    }

    private fun isForward(key: Key): Boolean? {
        val isVertical = state.layoutInfo.orientation == Orientation.Vertical
        return when (key) {
            Key.DirectionDown -> true.takeIf { isVertical }
            Key.DirectionUp -> false.takeIf { isVertical }
            Key.DirectionRight -> (!isRtl).takeIf { !isVertical }
            Key.DirectionLeft -> isRtl.takeIf { !isVertical }
            else -> null
        }
    }

    private fun hasCardTowards(key: Key): Boolean {
        val focused = cards.firstOrNull { it.hasFocus }?.bounds() ?: return true
        return cards.any { card ->
            val bounds = card.bounds() ?: return@any false
            when (key) {
                Key.DirectionDown -> bounds.top >= focused.bottom - ROUNDING_PX
                Key.DirectionUp -> bounds.bottom <= focused.top + ROUNDING_PX
                Key.DirectionRight -> bounds.left >= focused.right - ROUNDING_PX
                else -> bounds.right <= focused.left + ROUNDING_PX
            }
        }
    }

    private fun TvGridCardPlace.bounds(): Rect? {
        val grid = gridCoordinates?.takeIf { it.isAttached } ?: return null
        val card = coordinates?.takeIf { it.isAttached } ?: return null
        return grid.localBoundingBoxOf(card, clipBounds = false)
    }
}

private fun LazyGridLayoutInfo.distanceToNextRow(isForward: Boolean): Float {
    val isVertical = orientation == Orientation.Vertical
    val hidden =
        if (isForward) {
            val end = visibleItemsInfo.maxOf {
                if (isVertical) it.offset.y + it.size.height else it.offset.x + it.size.width
            }
            end - viewportEndOffset
        } else {
            val start = visibleItemsInfo.minOf { if (isVertical) it.offset.y else it.offset.x }
            viewportStartOffset - start
        }
    return maxOf(0, hidden + mainAxisItemSpacing) + ROUNDING_PX
}
