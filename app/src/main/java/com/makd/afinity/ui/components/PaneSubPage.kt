package com.makd.afinity.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.max
import com.makd.afinity.navigation.LocalPlayerOffset

@Stable
class PaneSubPageHostState {
    internal val pages = mutableStateListOf<PaneSubPageEntry>()
}

@Stable
internal class PaneSubPageEntry {
    var title by mutableStateOf("")
    var onDismiss by mutableStateOf<() -> Unit>({})
    var actions by mutableStateOf<@Composable RowScope.() -> Unit>({})
    var content by mutableStateOf<@Composable ColumnScope.() -> Unit>({})
}

val LocalPaneSubPageHost = staticCompositionLocalOf<PaneSubPageHostState?> { null }

@Composable
fun PaneSubPageHost(content: @Composable () -> Unit) {
    val host = remember { PaneSubPageHostState() }
    val top = host.pages.lastOrNull()
    CompositionLocalProvider(LocalPaneSubPageHost provides host) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .then(if (top != null) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                content()
            }
            if (top != null) {
                key(top) {
                    PaneSubPageFrame(
                        title = top.title,
                        onBack = top.onDismiss,
                        actions = top.actions,
                        content = top.content,
                    )
                }
            }
        }
    }
}

@Composable
fun PaneSubPage(
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val host = LocalPaneSubPageHost.current ?: return
    val entry = remember { PaneSubPageEntry() }
    SideEffect {
        entry.title = title
        entry.onDismiss = onDismiss
        entry.actions = actions
        entry.content = content
    }
    DisposableEffect(host, entry) {
        host.pages.add(entry)
        onDispose { host.pages.remove(entry) }
    }
}

@Composable
fun PaneSubPageFrame(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = showBackButton, onBack = onBack)
    val playerOffset = LocalPlayerOffset.current
    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopBar(
                title = { AfinityTopAppBarTitle(title) },
                navigationIcon = { if (showBackButton) AfinityBackButton(onClick = onBack) },
                actions = actions,
                backgroundOpacity = backgroundOpacity,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .padding(
                        PaddingValues(
                            top = innerPadding.calculateTopPadding(),
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            end = innerPadding.calculateEndPadding(layoutDirection),
                            bottom = max(innerPadding.calculateBottomPadding(), playerOffset),
                        ),
                    ),
        ) {
            content()
        }
    }
}
