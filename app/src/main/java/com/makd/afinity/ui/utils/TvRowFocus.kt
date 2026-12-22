package com.makd.afinity.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged

val LocalTvRowFocus = staticCompositionLocalOf<TvRowFocusMemory?> { null }

class TvRowFocusMemory(lastRow: String? = null) {
    var lastRow: String? = lastRow
        private set

    private val rows = mutableMapOf<String, FocusRequester>()

    fun register(rowId: String, focusRequester: FocusRequester) {
        rows[rowId] = focusRequester
    }

    fun unregister(rowId: String, focusRequester: FocusRequester) {
        if (rows[rowId] === focusRequester) rows.remove(rowId)
    }

    fun onRowFocused(rowId: String) {
        lastRow = rowId
    }

    fun forget() {
        lastRow = null
    }

    fun requestLastRow(): Boolean = rows[lastRow]?.requestFocus() == true

    companion object {
        val Saver: Saver<TvRowFocusMemory, String> =
            Saver(save = { it.lastRow }, restore = { TvRowFocusMemory(it) })
    }
}

@Composable
fun Modifier.forgetRowOnTvFocus(): Modifier {
    val rowFocus = LocalTvRowFocus.current ?: return this
    return onFocusChanged { if (it.hasFocus) rowFocus.forget() }
}
