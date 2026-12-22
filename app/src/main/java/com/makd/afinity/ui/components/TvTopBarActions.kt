package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

val LocalTvTopBarActions = staticCompositionLocalOf<TvTopBarActions?> { null }

@Stable
class TvTopBarActions {
    var content: (@Composable RowScope.() -> Unit)? by mutableStateOf(null)
        private set

    var isHidden by mutableStateOf(false)
        internal set

    fun show(actions: @Composable RowScope.() -> Unit) {
        content = actions
    }

    fun hide(actions: @Composable RowScope.() -> Unit) {
        if (content === actions) content = null
    }
}

@Composable
fun ShowInTvTopBar(topBar: TvTopBarActions, actions: @Composable RowScope.() -> Unit) {
    val currentActions by rememberUpdatedState(actions)
    DisposableEffect(topBar) {
        val shown: @Composable RowScope.() -> Unit = { currentActions() }
        topBar.show(shown)
        onDispose { topBar.hide(shown) }
    }
}
