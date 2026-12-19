package com.makd.afinity.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.LocalTvRowFocus
import com.makd.afinity.ui.utils.TvRowFocusMemory
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

enum class AfinityScreenMode {
    Standard,
    Hero,
    Immersive,
}

@Composable
fun AfinityScreen(
    topBar: @Composable (backgroundOpacity: () -> Float) -> Unit,
    modifier: Modifier = Modifier,
    mode: AfinityScreenMode = AfinityScreenMode.Standard,
    scrollOpacity: () -> Float = NoFill,
    hideTopBarOnTv: () -> Boolean = NeverHidden,
    preferredFocus: () -> FocusRequester? = NoPreferredFocus,
    contentFocusRequester: FocusRequester = remember { FocusRequester() },
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val isLandscape = isLandscapeWindow()
    val isTelevision = LocalIsTelevision.current
    val landscapeHero = mode == AfinityScreenMode.Hero && isLandscape
    val fillsOnScroll = mode != AfinityScreenMode.Standard && !landscapeHero
    val contentModifier =
        if (mode == AfinityScreenMode.Standard) {
            Modifier.statusBarsPadding().padding(top = afinityTopAppBarHeight()).clipToBounds()
        } else {
            Modifier
        }

    val currentPreferredFocus by rememberUpdatedState(preferredFocus)
    val topBarModifier =
        if (mode == AfinityScreenMode.Standard) {
            Modifier
        } else {
            Modifier.onPreviewKeyEvent { event ->
                event.type == KeyEventType.KeyDown &&
                    event.key == Key.DirectionDown &&
                    (currentPreferredFocus()?.requestFocus(FocusDirection.Down) == true ||
                        contentFocusRequester.requestFocus(FocusDirection.Down))
            }
        }

    val tvFocus = if (isTelevision) rememberTvScreenFocus() else null
    if (tvFocus != null) {
        TvInitialFocusEffect(
            focus = tvFocus,
            preferredFocus = { currentPreferredFocus() },
            contentFocusRequester = contentFocusRequester,
        )
    }

    RequestDarkStatusBar(enabled = landscapeHero)

    Scaffold(
        modifier = if (tvFocus != null) modifier.then(tvFocus.screenModifier) else modifier,
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        floatingActionButton = floatingActionButton,
        containerColor = containerColor,
        contentWindowInsets =
            ScaffoldDefaults.contentWindowInsets.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
            ),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .then(contentModifier)
                        .then(tvFocus?.contentModifier ?: Modifier)
                        .focusRequester(contentFocusRequester)
                        .focusGroup(),
            ) {
                CompositionLocalProvider(LocalTvRowFocus provides tvFocus?.rows) {
                    content(innerPadding)
                }
            }
            val bar: @Composable () -> Unit = {
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .then(topBarModifier)
                            .then(tvFocus?.topBarModifier ?: Modifier),
                ) {
                    topBar(if (fillsOnScroll) scrollOpacity else NoFill)
                }
            }
            if (isTelevision) TvHideableTopBar(hidden = hideTopBarOnTv, content = bar) else bar()
        }
    }
}

@Composable
private fun TvHideableTopBar(hidden: () -> Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = !hidden(),
        enter = slideInVertically { -it },
        exit = slideOutVertically { -it },
    ) {
        content()
    }
}

private class TvScreenFocus(val rows: TvRowFocusMemory) {
    var screenHasFocus = false
        private set

    private var contentHasFocus = false
    private var remoteUsed = false

    val isSettled: Boolean
        get() = contentHasFocus || remoteUsed

    val screenModifier =
        Modifier.onFocusChanged { screenHasFocus = it.hasFocus }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) remoteUsed = true
                false
            }

    val contentModifier = Modifier.onFocusChanged { contentHasFocus = it.hasFocus }

    val topBarModifier = Modifier.onFocusChanged { if (it.hasFocus && remoteUsed) rows.forget() }
}

@Composable
private fun rememberTvScreenFocus(): TvScreenFocus {
    val rows = rememberSaveable(saver = TvRowFocusMemory.Saver) { TvRowFocusMemory() }
    return remember(rows) { TvScreenFocus(rows) }
}

@Composable
private fun TvInitialFocusEffect(
    focus: TvScreenFocus,
    preferredFocus: () -> FocusRequester?,
    contentFocusRequester: FocusRequester,
) {
    val tabs = LocalTvTopTabs.current
    LaunchedEffect(Unit) {
        if (tabs?.isFocusPending == true) {
            delay(TabFocusWait)
            if (focus.screenHasFocus) return@LaunchedEffect
        }
        var attempts = 0
        while (!focus.isSettled) {
            val preferred = preferredFocus()
            val focused =
                if (focus.rows.lastRow != null && attempts < LAST_ROW_ATTEMPTS) {
                    focus.rows.requestLastRow()
                } else {
                    preferred?.requestFocus() == true ||
                        ((preferred == null || attempts >= PREFERRED_FOCUS_ATTEMPTS) &&
                            contentFocusRequester.requestFocus())
                }
            if (focused) break
            attempts++
            delay(FocusRetryInterval)
        }
    }
}

private const val LAST_ROW_ATTEMPTS = 20
private const val PREFERRED_FOCUS_ATTEMPTS = 30
private val FocusRetryInterval = 100.milliseconds
private val TabFocusWait = 500.milliseconds

private val NoFill: () -> Float = { 0f }
private val NeverHidden: () -> Boolean = { false }
private val NoPreferredFocus: () -> FocusRequester? = { null }
