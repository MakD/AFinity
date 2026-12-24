package com.makd.afinity.ui.utils

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

@Stable
class TvTextEditing internal constructor(private val opensWithOk: Boolean) {
    private var isEditing by mutableStateOf(false)
    private var isFieldFocused = false

    val waitsForOk: Boolean
        get() = opensWithOk && !isEditing

    val modifier: Modifier =
        if (opensWithOk) {
            Modifier.onFocusChanged(::onFocus).onPreviewKeyEvent(::onKey)
        } else {
            Modifier
        }

    fun keyboardOptions(options: KeyboardOptions): KeyboardOptions =
        if (waitsForOk) options.copy(showKeyboardOnFocus = false) else options

    internal fun stop() {
        isEditing = false
    }

    private fun onFocus(state: FocusState) {
        isFieldFocused = state.isFocused
        if (!isFieldFocused) isEditing = false
    }

    private fun onKey(event: KeyEvent): Boolean {
        val isOk = event.type == KeyEventType.KeyDown && event.key in OkKeys
        if (!isOk || !isFieldFocused) return false
        if (event.nativeKeyEvent.repeatCount > 0) return true
        if (isEditing) return false
        isEditing = true
        return true
    }
}

@Composable
fun rememberTvTextEditing(keyboardOnFocus: Boolean = false): TvTextEditing {
    val opensWithOk = LocalIsTelevision.current && !keyboardOnFocus
    val editing = remember(opensWithOk) { TvTextEditing(opensWithOk) }
    if (opensWithOk) StopEditingWithKeyboard(editing)
    return editing
}

@Composable
fun isTvKeyboardClosed(): Boolean = LocalIsTelevision.current && !WindowInsets.isImeVisible

@Composable
fun Modifier.editWithOkOnTv(isEditing: Boolean, onEdit: () -> Unit): Modifier =
    if (LocalIsTelevision.current && !isEditing) {
        onPreviewKeyEvent { event ->
            val isOk = event.type == KeyEventType.KeyDown && event.key in OkKeys
            if (isOk && event.nativeKeyEvent.repeatCount == 0) onEdit()
            isOk
        }
    } else {
        this
    }

@Composable
private fun StopEditingWithKeyboard(editing: TvTextEditing) {
    val keyboardVisible = WindowInsets.isImeVisible
    var wasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(keyboardVisible) {
        if (wasVisible && !keyboardVisible) editing.stop()
        wasVisible = keyboardVisible
    }
}
