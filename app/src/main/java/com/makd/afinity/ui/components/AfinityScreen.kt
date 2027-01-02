package com.makd.afinity.ui.components

import android.os.SystemClock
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.theme.LocalExtraScreenInset
import com.makd.afinity.ui.tv.components.LocalTvCardQueue
import com.makd.afinity.ui.tv.components.rememberTvCardQueue
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.LocalTvRowFocus
import com.makd.afinity.ui.utils.LocalTvTopBarFocus
import com.makd.afinity.ui.utils.TvRowFocusMemory
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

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
    intendsTopBarFocusOnTv: () -> Boolean = NoTopBarIntent,
    preferredFocus: () -> FocusRequester? = NoPreferredFocus,
    contentFocusRequester: FocusRequester = remember { FocusRequester() },
    tvFocusKey: Any? = Unit,
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentReachesEdges: Boolean = mode != AfinityScreenMode.Standard,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val isLandscape = isLandscapeWindow()
    val isTelevision = LocalIsTelevision.current
    val landscapeHero = mode == AfinityScreenMode.Hero && isLandscape
    val fillsOnScroll = mode != AfinityScreenMode.Standard && !landscapeHero
    val extraInset = LocalExtraScreenInset.current
    val contentInset = if (contentReachesEdges) 0.dp else extraInset
    val contentModifier =
        if (mode == AfinityScreenMode.Standard) {
            Modifier.statusBarsPadding()
                .padding(top = afinityTopAppBarHeight())
                .clipToBounds()
                .padding(horizontal = contentInset)
        } else {
            Modifier
        }

    val currentPreferredFocus by rememberUpdatedState(preferredFocus)
    val topBarModifier =
        if (mode == AfinityScreenMode.Standard && !isTelevision) {
            Modifier
        } else {
            Modifier.onPreviewKeyEvent { event ->
                event.type == KeyEventType.KeyDown &&
                    event.key == Key.DirectionDown &&
                    (currentPreferredFocus()?.requestFocus(FocusDirection.Down) == true ||
                        contentFocusRequester.requestFocus(FocusDirection.Down))
            }
        }

    val tvTopBarActions = if (isTelevision) remember { TvTopBarActions() } else null
    val tvFocus = if (isTelevision) rememberTvScreenFocus() else null
    val tvCardQueue = if (isTelevision) rememberTvCardQueue() else null
    if (tvFocus != null) {
        tvFocus.intendsTopBarFocus = intendsTopBarFocusOnTv
        TvInitialFocusEffect(
            focus = tvFocus,
            preferredFocus = { currentPreferredFocus() },
            contentFocusRequester = contentFocusRequester,
            key = tvFocusKey,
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
                        .loadingFade()
                        .then(tvFocus?.contentModifier ?: Modifier)
                        .focusRequester(contentFocusRequester)
                        .focusGroup(),
            ) {
                CompositionLocalProvider(
                    LocalTvRowFocus provides tvFocus?.rows,
                    LocalTvCardQueue provides tvCardQueue,
                    LocalTvTopBarActions provides tvTopBarActions,
                    LocalExtraScreenInset provides extraInset - contentInset,
                ) {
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
                    CompositionLocalProvider(
                        LocalTvTopBarActions provides tvTopBarActions,
                        LocalTvTopBarFocus provides tvFocus?.topBarButtons,
                    ) {
                        topBar(if (fillsOnScroll) scrollOpacity else NoFill)
                    }
                }
            }
            if (tvTopBarActions != null) {
                TvHideableTopBar(
                    hidden = { hideTopBarOnTv() || tvTopBarActions.isHidden },
                    content = bar,
                )
            } else {
                bar()
            }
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

private class TvScreenFocus(val rows: TvRowFocusMemory, val topBarButtons: TvRowFocusMemory) {
    var screenHasFocus = false
        private set

    private var contentHasFocus by mutableStateOf(false)
    private var topBarHasFocus by mutableStateOf(false)
    private var hasStarted by mutableStateOf(false)
    private var leftWithRemote by mutableStateOf(false)
    private var topBarMayStart by mutableStateOf(false)
    private var lastMoveAt = 0L
    private var startedFor: Any? = NotStarted
    var intendsTopBarFocus: () -> Boolean = { false }

    val needsContent: Boolean
        get() = !contentHasFocus && (!hasStarted || (topBarHasFocus && !leftWithRemote))

    suspend fun start(key: Any?) {
        val isRestart = startedFor !== NotStarted && startedFor != key
        startedFor = key
        if (!isRestart) return
        withFrameNanos {}
        if (!screenHasFocus) hasStarted = false
    }

    fun startInTopBar() {
        hasStarted = true
        leftWithRemote = true
    }

    fun allowTopBar() {
        topBarMayStart = true
    }

    private fun isMovingNow(): Boolean =
        SystemClock.uptimeMillis() - lastMoveAt < RECENT_MOVE_MILLIS || intendsTopBarFocus()

    val screenModifier =
        Modifier.onFocusChanged { screenHasFocus = it.hasFocus }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key in MoveKeys) {
                    lastMoveAt = SystemClock.uptimeMillis()
                }
                false
            }

    val contentModifier = Modifier.onFocusChanged {
        if (it.hasFocus) {
            hasStarted = true
            leftWithRemote = false
            topBarButtons.forget()
        } else if (contentHasFocus) {
            leftWithRemote = isMovingNow()
        }
        contentHasFocus = it.hasFocus
    }

    val topBarModifier =
        Modifier.onFocusChanged {
                topBarHasFocus = it.hasFocus
                if (it.hasFocus && isMovingNow()) rows.forget()
            }
            .focusProperties { if (!hasStarted && !topBarMayStart) canFocus = false }
}

@Composable
private fun rememberTvScreenFocus(): TvScreenFocus {
    val rows = rememberSaveable(saver = TvRowFocusMemory.Saver) { TvRowFocusMemory() }
    val topBarButtons = rememberSaveable(saver = TvRowFocusMemory.Saver) { TvRowFocusMemory() }
    return remember(rows, topBarButtons) { TvScreenFocus(rows, topBarButtons) }
}

private suspend fun returnToTopBarButton(focus: TvScreenFocus) {
    val buttons = focus.topBarButtons
    if (buttons.lastRow == null) return
    focus.allowTopBar()
    repeat(TOP_BAR_RETURN_ATTEMPTS) {
        if (buttons.requestLastRow()) {
            focus.startInTopBar()
            buttons.forget()
            return
        }
        delay(FocusRetryInterval)
    }
    buttons.forget()
}

@Composable
private fun TvInitialFocusEffect(
    focus: TvScreenFocus,
    preferredFocus: () -> FocusRequester?,
    contentFocusRequester: FocusRequester,
    key: Any?,
) {
    val tabs = LocalTvTopTabs.current
    LaunchedEffect(key) {
        focus.start(key)
        if (tabs?.isFocusPending == true) {
            delay(TabFocusWait)
            if (!tabs.isFocusPending && focus.screenHasFocus) focus.startInTopBar()
        } else {
            returnToTopBarButton(focus)
        }
        launch {
            delay(TopBarWait)
            focus.allowTopBar()
        }
        snapshotFlow { focus.needsContent }
            .collectLatest { needsContent ->
                if (needsContent) {
                    requestContentFocus(focus.rows, preferredFocus, contentFocusRequester)
                }
            }
    }
}

private suspend fun requestContentFocus(
    rows: TvRowFocusMemory,
    preferredFocus: () -> FocusRequester?,
    contentFocusRequester: FocusRequester,
) {
    var attempts = 0
    while (true) {
        val preferred = preferredFocus()
        val focused =
            if (rows.lastRow != null && attempts < LAST_ROW_ATTEMPTS) {
                rows.requestLastRow()
            } else {
                preferred?.requestFocus() == true ||
                    ((preferred == null || attempts >= PREFERRED_FOCUS_ATTEMPTS) &&
                        contentFocusRequester.requestFocus())
            }
        if (focused) return
        attempts++
        delay(FocusRetryInterval)
    }
}

private object NotStarted

private val MoveKeys =
    setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
private const val RECENT_MOVE_MILLIS = 500L

private const val LAST_ROW_ATTEMPTS = 20
private const val PREFERRED_FOCUS_ATTEMPTS = 30
private const val TOP_BAR_RETURN_ATTEMPTS = 10
private val FocusRetryInterval = 100.milliseconds
private val TabFocusWait = 500.milliseconds
private val TopBarWait = 3.seconds

private val NoFill: () -> Float = { 0f }
private val NeverHidden: () -> Boolean = { false }
private val NoTopBarIntent: () -> Boolean = { false }
private val NoPreferredFocus: () -> FocusRequester? = { null }
