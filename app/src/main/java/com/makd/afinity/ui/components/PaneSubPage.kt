package com.makd.afinity.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.max
import com.makd.afinity.navigation.LocalPlayerOffset
import kotlin.coroutines.cancellation.CancellationException

@Stable
class PaneSubPageHostState {
    internal val pages = mutableStateListOf<PaneSubPageEntry>()
}

@Stable
internal class PaneSubPageEntry {
    var title by mutableStateOf("")
    var framed by mutableStateOf(true)
    var leaving by mutableStateOf(false)
    var onDismiss by mutableStateOf<() -> Unit>({})
    var actions by mutableStateOf<@Composable RowScope.() -> Unit>({})
    var content by mutableStateOf<@Composable ColumnScope.() -> Unit>({})
}

val LocalPaneSubPageHost = staticCompositionLocalOf<PaneSubPageHostState?> { null }

@Composable
fun PaneSubPageHost(content: @Composable () -> Unit) {
    val host = remember { PaneSubPageHostState() }
    val pages = host.pages
    val topIndex = pages.indexOfLast { !it.leaving }
    CompositionLocalProvider(LocalPaneSubPageHost provides host) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .then(if (topIndex >= 0) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                content()
            }
            pages.forEachIndexed { index, entry ->
                key(entry) {
                    PaneSubPageLayer(host = host, entry = entry, isTop = index == topIndex)
                }
            }
        }
    }
}

@Composable
private fun PaneSubPageLayer(host: PaneSubPageHostState, entry: PaneSubPageEntry, isTop: Boolean) {
    val visibility = remember { Animatable(0f) }
    val leaving = entry.leaving

    LaunchedEffect(leaving) {
        if (leaving) {
            try {
                visibility.animateTo(0f, tween(PANE_FADE_MILLIS))
            } finally {
                host.pages.remove(entry)
            }
        } else {
            visibility.animateTo(1f, tween(PANE_FADE_MILLIS))
        }
    }

    PredictiveBackHandler(enabled = isTop && !leaving) { events ->
        try {
            events.collect { event ->
                visibility.snapTo(1f - FastOutSlowInEasing.transform(event.progress))
            }
            entry.onDismiss()
        } catch (_: CancellationException) {
            visibility.animateTo(1f, tween(PANE_FADE_MILLIS))
        }
    }

    Box(
        modifier =
            Modifier.fillMaxSize()
                .then(if (isTop) Modifier else Modifier.clearAndSetSemantics {})
                .graphicsLayer { alpha = visibility.value },
    ) {
        if (entry.framed) {
            PaneSubPageFrame(
                title = entry.title,
                onBack = entry.onDismiss,
                actions = entry.actions,
                handleSystemBack = false,
                content = entry.content,
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) { entry.content(this) }
        }
    }
}

@Composable
fun PaneSubPage(
    title: String,
    onDismiss: () -> Unit,
    framed: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val host = LocalPaneSubPageHost.current ?: return
    val entry = remember { PaneSubPageEntry() }
    SideEffect {
        entry.title = title
        entry.framed = framed
        entry.onDismiss = onDismiss
        entry.actions = actions
        entry.content = content
    }
    DisposableEffect(host, entry) {
        host.pages.add(entry)
        onDispose { entry.leaving = true }
    }
}

@Composable
fun PaneSubPageFrame(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    handleSystemBack: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = showBackButton && handleSystemBack, onBack = onBack)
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

private const val PANE_FADE_MILLIS = 700
