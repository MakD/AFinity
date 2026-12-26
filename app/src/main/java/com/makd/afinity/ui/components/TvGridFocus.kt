package com.makd.afinity.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusEnterExitScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.makd.afinity.ui.utils.LocalTvRowFocus
import com.makd.afinity.ui.utils.TvRowFocusMemory
import java.util.UUID
import kotlinx.coroutines.launch

private const val MAX_WAITS_FOR_LAST_CARD = 18
private const val FIRST_CARD_ATTEMPTS = 30

@Stable
class TvGridFocus
internal constructor(
    private val gridId: String,
    private val screenFocus: TvRowFocusMemory,
    internal val lastIndex: MutableIntState,
) {
    internal val cardRequesters = mutableMapOf<Int, FocusRequester>()
    internal val gridRequester = FocusRequester()
    private var waits = 0

    internal fun onFocused() {
        screenFocus.onRowFocused(gridId)
    }

    internal fun enter(scope: FocusEnterExitScope) {
        val lastCard = cardRequesters[lastIndex.intValue]
        if (scope.requestedFocusDirection == FocusDirection.Down) {
            lastCard?.requestFocus()
            return
        }
        val returning = screenFocus.lastRow == gridId
        if (!returning || scope.requestedFocusDirection != FocusDirection.Enter) return
        if (lastCard != null) {
            lastCard.requestFocus()
        } else if (waits < MAX_WAITS_FOR_LAST_CARD) {
            waits++
            scope.cancelFocusChange()
        }
    }

    internal suspend fun focusFirstCard() {
        repeat(FIRST_CARD_ATTEMPTS) {
            withFrameNanos {}
            if (cardRequesters[0]?.requestFocus() == true) return
        }
    }
}

@Composable
fun rememberTvGridFocus(state: LazyGridState, backScrollsToTop: Boolean = true): TvGridFocus? =
    rememberTvGridFocus(
        state = state,
        isScrolled = {
            backScrollsToTop &&
                (state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0)
        },
        scrollToTop = { state.scrollToItem(0) },
    )

@Composable
fun rememberTvGridFocus(state: LazyStaggeredGridState): TvGridFocus? =
    rememberTvGridFocus(
        state = state,
        isScrolled = {
            state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0
        },
        scrollToTop = { state.scrollToItem(0) },
    )

@Composable
private fun rememberTvGridFocus(
    state: Any,
    isScrolled: () -> Boolean,
    scrollToTop: suspend () -> Unit,
): TvGridFocus? {
    val screenFocus = LocalTvRowFocus.current ?: return null
    val gridId = rememberSaveable { UUID.randomUUID().toString() }
    val lastIndex = rememberSaveable { mutableIntStateOf(0) }
    val focus =
        remember(screenFocus, gridId, lastIndex) { TvGridFocus(gridId, screenFocus, lastIndex) }
    val scope = rememberCoroutineScope()
    val scrolled by remember(state) { computedStateOf { isScrolled() } }

    DisposableEffect(focus) {
        screenFocus.register(gridId, focus.gridRequester)
        onDispose { screenFocus.unregister(gridId, focus.gridRequester) }
    }

    BackHandler(enabled = scrolled) {
        scope.launch {
            scrollToTop()
            focus.focusFirstCard()
        }
    }
    return focus
}

fun Modifier.tvGridFocus(focus: TvGridFocus?): Modifier {
    if (focus == null) return this
    return onFocusChanged { if (it.hasFocus) focus.onFocused() }
        .focusRequester(focus.gridRequester)
        .focusProperties { onEnter = { focus.enter(this) } }
        .focusGroup()
}

@Composable
fun TvGridCard(
    focus: TvGridFocus?,
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (focus != null) {
        TvCard(
            index = index,
            lastIndex = focus.lastIndex,
            cardRequesters = focus.cardRequesters,
            modifier = modifier,
            content = content,
        )
    } else if (modifier === Modifier) {
        content()
    } else {
        Box(modifier = modifier, propagateMinConstraints = true) { content() }
    }
}
