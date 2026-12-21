package com.makd.afinity.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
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

private const val MAX_WAITS_FOR_LAST_ROW = 18

val LocalTvListFocus = staticCompositionLocalOf<TvListFocus?> { null }

@Stable
class TvListFocus
internal constructor(
    private val listId: String,
    private val screenFocus: TvRowFocusMemory,
    private val lastKey: MutableState<String?>,
) {
    internal val rowRequesters = mutableMapOf<String, FocusRequester>()
    internal val listRequester = FocusRequester()
    private var waits = 0

    internal fun onFocused() {
        screenFocus.onRowFocused(listId)
    }

    internal fun onRowFocused(key: String) {
        lastKey.value = key
    }

    internal fun enter(scope: FocusEnterExitScope) {
        val returning = screenFocus.lastRow == listId
        val key = lastKey.value
        if (!returning || key == null || scope.requestedFocusDirection != FocusDirection.Enter) {
            return
        }
        val lastRow = rowRequesters[key]
        if (lastRow != null) {
            lastRow.requestFocus()
        } else if (waits < MAX_WAITS_FOR_LAST_ROW) {
            waits++
            scope.cancelFocusChange()
        }
    }
}

@Composable
fun rememberTvListFocus(): TvListFocus? {
    val screenFocus = LocalTvRowFocus.current ?: return null
    val listId = rememberSaveable { UUID.randomUUID().toString() }
    val lastKey = rememberSaveable { mutableStateOf<String?>(null) }
    val focus = remember(screenFocus, listId, lastKey) { TvListFocus(listId, screenFocus, lastKey) }

    DisposableEffect(focus) {
        screenFocus.register(listId, focus.listRequester)
        onDispose { screenFocus.unregister(listId, focus.listRequester) }
    }
    return focus
}

@Composable
fun TvListFocusArea(focus: TvListFocus?, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTvListFocus provides focus, content = content)
}

fun Modifier.tvListFocus(focus: TvListFocus?): Modifier {
    if (focus == null) return this
    return onFocusChanged { if (it.hasFocus) focus.onFocused() }
        .focusRequester(focus.listRequester)
        .focusProperties { onEnter = { focus.enter(this) } }
        .focusGroup()
}

@Composable
fun Modifier.tvListRow(key: String): Modifier {
    val focus = LocalTvListFocus.current ?: return this
    val requester = remember { FocusRequester() }
    DisposableEffect(focus, key, requester) {
        focus.rowRequesters[key] = requester
        onDispose {
            if (focus.rowRequesters[key] === requester) focus.rowRequesters.remove(key)
        }
    }
    return focusRequester(requester).onFocusChanged { if (it.hasFocus) focus.onRowFocused(key) }
}
