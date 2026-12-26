package com.makd.afinity.navigation

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.player.AudioMiniPlayer
import com.makd.afinity.ui.player.AudioMiniPlayerActions
import com.makd.afinity.ui.player.AudioMiniPlayerState
import com.makd.afinity.ui.player.components.PlayerSheetState
import com.makd.afinity.ui.player.components.behindPlayerSheet
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val PLAYER_SHEET = "com.makd.afinity.player.sheet"
private const val CORNER_HOLD = 0.9f
private val CardCorner = 32.dp
private val CardShadow = 4.dp
private val FlickVelocity = 450.dp
private val SwipeAwayDistance = 56.dp
private val SwipeAwayVelocity = 125.dp

fun playerSheet(): Map<String, Any> = mapOf(PLAYER_SHEET to true)

internal val NavEntry<NavKey>.isPlayerSheet: Boolean
    get() = metadata.containsKey(PLAYER_SHEET)

fun NavKey.isAudioPlayer(): Boolean = this is AudiobookshelfPlayerKey || this == MusicPlayerKey

@Composable
internal fun BehindPlayerSheet(sheet: PlayerSheetState, content: @Composable () -> Unit) {
    val lifecycleOwner =
        rememberLifecycleOwner(
            maxLifecycle =
                if (sheet.isResting) Lifecycle.State.CREATED else Lifecycle.State.RESUMED,
        )
    Box(
        modifier =
            Modifier.fillMaxSize()
                .behindPlayerSheet(sheet)
                .then(if (sheet.isCovering) Modifier.clearAndSetSemantics {} else Modifier),
    ) {
        CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner, content = content)
    }
}

@Composable
internal fun PlayerSheetSnackbar(
    sheet: PlayerSheetState,
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    if (!sheet.isCovering) return
    SnackbarHost(
        hostState = hostState,
        snackbar = { data -> AFinitySnackbar(data) },
        modifier = modifier.navigationBarsPadding().padding(bottom = 8.dp),
    )
}

@Composable
internal fun MiniPlayerSlot(sheet: PlayerSheetState, modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val height = sheet.miniHeight
                    val placeable =
                        measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(placeable.width, height) { placeable.place(0, 0) }
                }
                .onGloballyPositioned(sheet::onSlotPlaced),
    )
}

@Composable
internal fun PlayerSheet(
    sheet: PlayerSheetState,
    isOpen: () -> Boolean,
    miniPlayer: () -> AudioMiniPlayerState?,
    miniPlayerProgress: () -> Float,
    miniPlayerActions: AudioMiniPlayerActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val open = isOpen()
    val mini = miniPlayer()
    val hasMini = mini != null
    val isClosed = sheet.isClosed
    val focusManager = LocalFocusManager.current

    LaunchedEffect(sheet, open) {
        if (open) focusManager.clearFocus()
        sheet.follow(open)
    }
    LaunchedEffect(sheet, hasMini) { sheet.showMini(hasMini) }
    LaunchedEffect(sheet, open, isClosed) { if (!open && isClosed) sheet.dropEntry() }

    Box(modifier = modifier.fillMaxSize().onGloballyPositioned(sheet::onHostPlaced)) {
        if (open || hasMini || !isClosed) {
            PlayerSheetCard(
                sheet = sheet,
                isOpen = isOpen,
                canSwipeAway = hasMini && !open && isClosed,
                onOpen = miniPlayerActions.onOpen,
                onClose = onClose,
                onSwipedAway = miniPlayerActions.onStop,
            ) {
                PlayerSheetScreen(sheet = sheet, isOpen = open)
                if (!open) {
                    Box(modifier = Modifier.fillMaxSize().blockTouches())
                }
                if (mini != null && sheet.showsMini) {
                    AudioMiniPlayer(
                        state = mini,
                        progress = miniPlayerProgress,
                        sheet = sheet,
                        onPlayPauseClick = miniPlayerActions.onPlayPause,
                        onBackward = miniPlayerActions.onBackward,
                        onForward = miniPlayerActions.onForward,
                        onClick = { if (!isOpen()) miniPlayerActions.onOpen() },
                        modifier = Modifier.miniPlayerPlace(sheet),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerSheetCard(
    sheet: PlayerSheetState,
    isOpen: () -> Boolean,
    canSwipeAway: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onSwipedAway: () -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val flickVelocity = with(density) { FlickVelocity.toPx() }
    val swipeDistance = with(density) { SwipeAwayDistance.toPx() }
    val swipeVelocity = with(density) { SwipeAwayVelocity.toPx() }

    val release: (Float) -> Unit = { velocity ->
        val opens = sheet.endDrag(velocity, flickVelocity)
        if (!opens && isOpen()) onClose()
        sheet.settle(isOpen(), velocity)
    }
    val drag = rememberDraggableState { delta ->
        if (delta < 0f && !isOpen()) onOpen()
        if (isOpen()) sheet.dragBy(delta)
    }
    val swipe = rememberDraggableState { delta -> sheet.swipe += delta }
    val scrollConnection =
        remember(sheet, flickVelocity) { SheetScrollConnection(sheet, isOpen, release) }

    if (isOpen()) {
        PredictiveBackHandler { events ->
            try {
                events.collect { event -> sheet.peekBack(event.progress) }
                onClose()
            } catch (_: CancellationException) {
                if (isOpen()) sheet.settle(true)
            }
        }
    }

    Box(
        modifier =
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val progress = sheet.progress
                    if (progress < 1f) {
                        val squaring = (progress - CORNER_HOLD) / (1f - CORNER_HOLD)
                        val corner = CardCorner.toPx() * (1f - squaring.coerceIn(0f, 1f))
                        shape = CardShape(sheet.bounds(), corner)
                        clip = true
                        shadowElevation = CardShadow.toPx()
                    }
                }
                .drawBehind {
                    if (sheet.progress < 1f) {
                        val bounds = sheet.bounds()
                        drawRect(
                            color = cardColor,
                            topLeft = bounds.topLeft,
                            size = bounds.size,
                            alpha = sheet.cardAlpha,
                        )
                    }
                }
                .nestedScroll(scrollConnection)
                .draggable(
                    state = drag,
                    orientation = Orientation.Vertical,
                    startDragImmediately = sheet.isSettling,
                    onDragStarted = { sheet.startDrag() },
                    onDragStopped = { velocity -> release(velocity) },
                )
                .draggable(
                    state = swipe,
                    orientation = Orientation.Horizontal,
                    enabled = canSwipeAway,
                    onDragStopped = { velocity ->
                        val offset = sheet.swipe
                        val leaves =
                            if (abs(velocity) > swipeVelocity) sign(velocity) == sign(offset)
                            else abs(offset) > swipeDistance
                        val target = if (leaves) sheet.hostWidth * sign(offset) else 0f
                        scope.launch {
                            animate(offset, target, velocity) { value, _ -> sheet.swipe = value }
                            if (leaves) onSwipedAway()
                        }
                    },
                ),
    ) {
        content()
    }
}

@Composable
private fun PlayerSheetScreen(sheet: PlayerSheetState, isOpen: Boolean) {
    val entry = sheet.entry ?: return
    val lifecycleOwner =
        rememberLifecycleOwner(
            maxLifecycle = if (isOpen) Lifecycle.State.RESUMED else Lifecycle.State.STARTED,
        )
    Box(
        modifier =
            Modifier.fillMaxSize()
                .graphicsLayer { translationY = sheet.bounds().top }
                .onPlaced(sheet::onFullPlaced),
    ) {
        CompositionLocalProvider(
            LocalLifecycleOwner provides lifecycleOwner,
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        ) {
            key(entry.contentKey) { entry.Content() }
        }
    }
}

private fun Modifier.miniPlayerPlace(sheet: PlayerSheetState): Modifier = layout { measurable, _ ->
    val width = sheet.slotWidth.roundToInt()
    val placeable = measurable.measure(Constraints(minWidth = width, maxWidth = width))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
    .onSizeChanged { sheet.miniHeight = it.height }
    .graphicsLayer {
        val bounds = sheet.bounds()
        translationX = bounds.left
        translationY = bounds.top
    }

private fun Modifier.blockTouches(): Modifier =
    pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }

private data class CardShape(val bounds: Rect, val corner: Float) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Rounded(RoundRect(bounds, CornerRadius(corner)))
}

private class SheetScrollConnection(
    private val sheet: PlayerSheetState,
    private val isOpen: () -> Boolean,
    private val onRelease: (Float) -> Unit,
) : NestedScrollConnection {

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || !sheet.isHeld) return Offset.Zero
        return Offset(0f, sheet.dragBy(available.y))
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f || !isOpen()) {
            return Offset.Zero
        }
        if (!sheet.isHeld) sheet.startDrag()
        return Offset(0f, sheet.dragBy(available.y))
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!sheet.isHeld) return Velocity.Zero
        onRelease(available.y)
        return available
    }
}
