package com.makd.afinity.ui.utils

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot

private const val UPPER_LIMIT = 0.3f
private const val LOWER_LIMIT = 0.85f

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvListScrolling(
    state: LazyListState,
    keepsTopInView: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (!LocalIsTelevision.current) {
        content()
        return
    }
    val spec = remember(state, keepsTopInView) { TvListBringIntoViewSpec(state, keepsTopInView) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}

@OptIn(ExperimentalFoundationApi::class)
private class TvListBringIntoViewSpec(
    private val state: LazyListState,
    private val keepsTopInView: Boolean,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        val lowerLimit = containerSize * LOWER_LIMIT
        val scrolledFromTop = scrolledFromTop()
        if (scrolledFromTop != null && offset + scrolledFromTop + size <= lowerLimit) {
            return -scrolledFromTop
        }
        if (
            keepsTopInView &&
                scrolledFromTop == 0f &&
                offset >= 0f &&
                offset + size <= containerSize
        ) {
            return 0f
        }
        val upperLimit = minOf(containerSize * UPPER_LIMIT, maxOf(0f, lowerLimit - size))
        return when {
            offset < upperLimit -> offset - upperLimit
            offset + size > lowerLimit -> minOf(offset + size - lowerLimit, offset - upperLimit)
            else -> 0f
        }
    }

    private fun scrolledFromTop(): Float? = Snapshot.withoutReadObservation {
        state.layoutInfo.visibleItemsInfo
            .firstOrNull()
            ?.takeIf { it.index == 0 }
            ?.let { -it.offset.toFloat() }
    }
}
