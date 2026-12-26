package com.makd.afinity.ui.player.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal val MiniPlayerPadding = 8.dp
internal val MiniPlayerCoverSize = 48.dp

private const val HALF_WAY = 0.5f
private const val BACK_PEEK = 0.12f
private const val BACKDROP_SPEED = 1.8f
private const val CONTENT_START = 0.45f
private const val CONTENT_SPAN = 0.45f
private const val CONTENT_RISE = 0.15f
private const val HEADER_START = 0.5f
private const val HEADER_SPAN = 0.25f
private const val FOOTER_START = 0.48f
private const val FOOTER_SPAN = 0.2f
private const val MINI_CONTENT_END = 0.25f
private const val MINI_END = 0.5f
private const val MINI_TEXT_START = 0.38f
private const val MINI_CONTROLS_END = 0.12f
private const val MINI_FILL_END = 0.08f
private const val CARD_SOLID_AT = 0.06f
private const val CARD_REST_ALPHA = 0.95f
private const val SETTLE_THRESHOLD = 0.0005f
private val SettleSpring =
    spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = SETTLE_THRESHOLD)

@Stable
class PlayerSheetState(initiallyOpen: Boolean, private val scope: CoroutineScope) {

    var progress by mutableFloatStateOf(if (initiallyOpen) 1f else 0f)
        private set

    private var isDragging by mutableStateOf(false)
    private var isPeeking by mutableStateOf(false)
    private var settling by mutableStateOf<Job?>(null)
    private var isHeadingOpen = initiallyOpen

    private val appearance = Animatable(0f)
    private var host by mutableStateOf<LayoutCoordinates?>(null)
    private var hostOrigin by mutableStateOf(Offset.Zero)
    private var hostSize by mutableStateOf(Size.Zero)
    private var slot by mutableStateOf(Rect.Zero)

    private var fullRoot: LayoutCoordinates? = null
    private var coverCenter by mutableStateOf(Offset.Unspecified)
    private var coverSize by mutableStateOf(Size.Zero)
    private var coverAreaBottom by mutableFloatStateOf(0f)

    internal var entry by mutableStateOf<NavEntry<NavKey>?>(null)
        private set

    internal var miniHeight by mutableIntStateOf(0)

    internal var swipe by mutableFloatStateOf(0f)

    internal val isSettling: Boolean
        get() = settling != null

    internal val isCovering by derivedStateOf {
        progress == 1f && !isDragging && settling == null
    }

    internal val isResting: Boolean
        get() = isCovering || isPeeking

    internal val isClosed by derivedStateOf {
        progress == 0f && !isDragging && settling == null
    }

    internal val showsMini by derivedStateOf { progress < MINI_END }

    internal val slotWidth: Float
        get() = slot.width

    internal val hostWidth: Float
        get() = hostSize.width

    internal val hasCover: Boolean
        get() = !fullCover().isEmpty

    private val miniAlpha: Float
        get() = 1f - passed(0f, MINI_CONTENT_END)

    internal val miniCoverAlpha: Float
        get() = if (progress > 0f && hasCover) 0f else miniAlpha

    internal val miniTextAlpha: Float
        get() = if (hasCover) 1f - passed(MINI_TEXT_START, MINI_END) else miniAlpha

    internal val miniControlsAlpha: Float
        get() = if (hasCover) 1f - passed(0f, MINI_CONTROLS_END) else miniAlpha

    internal val miniFillAlpha: Float
        get() = 1f - passed(0f, MINI_FILL_END)

    internal val cardAlpha: Float
        get() = lerp(CARD_REST_ALPHA, 1f, passed(0f, CARD_SOLID_AT))

    internal val backdropAlpha: Float
        get() = (progress * BACKDROP_SPEED).coerceIn(0f, 1f)

    internal val contentAlpha: Float
        get() = passed(CONTENT_START, CONTENT_START + CONTENT_SPAN)

    internal val headerAlpha: Float
        get() = if (hasCover) passed(HEADER_START, HEADER_START + HEADER_SPAN) else contentAlpha

    internal val headerRise: Float
        get() = if (hasCover) 0f else contentRise

    internal val footerAlpha: Float
        get() = if (hasCover) passed(FOOTER_START, FOOTER_START + FOOTER_SPAN) else contentAlpha

    internal fun footerRise(miniCoverBottom: Float): Float =
        if (hasCover) (miniCoverBottom - coverAreaBottom) * (1f - progress) else contentRise

    internal val contentRise: Float
        get() = hostSize.height * CONTENT_RISE * (1f - progress)

    private fun passed(start: Float, end: Float): Float =
        ((progress - start) / (end - start)).coerceIn(0f, 1f)

    private val hasSlot: Boolean
        get() = slot.width > 0f

    private val closedTop: Float
        get() = if (hasSlot) lerp(hostSize.height, slot.top, appearance.value) else hostSize.height

    internal fun bounds(): Rect {
        val top = closedTop
        val closed =
            if (hasSlot) Rect(slot.left + swipe, top, slot.right + swipe, top + slot.height)
            else Rect(0f, top, hostSize.width, top)
        return lerp(closed, Rect(Offset.Zero, hostSize), progress)
    }

    internal fun fullCover(): Rect {
        val center = coverCenter
        val size = coverSize
        if (center == Offset.Unspecified || size.isEmpty()) return Rect.Zero
        return Rect(center - size.center, size)
    }

    internal fun publish(topEntry: NavEntry<NavKey>?) {
        if (topEntry != null) entry = topEntry
    }

    internal fun dropEntry() {
        entry = null
    }

    internal fun follow(isOpen: Boolean) {
        if (!isDragging && isHeadingOpen != isOpen) settle(isOpen)
    }

    internal fun settle(isOpen: Boolean, velocity: Float = 0f) {
        settling?.cancel()
        isPeeking = false
        isHeadingOpen = isOpen
        val target = if (isOpen) 1f else 0f
        if (progress == target) {
            settling = null
            return
        }
        val startVelocity = -velocity / closedTop.coerceAtLeast(1f)
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                animate(progress, target, startVelocity, SettleSpring) { value, _ ->
                    progress = value.coerceIn(0f, 1f)
                }
                progress = target
                settling = null
            }
        settling = job
        job.start()
    }

    internal fun startDrag() {
        settling?.cancel()
        settling = null
        isDragging = true
    }

    internal fun dragBy(delta: Float): Float {
        val travel = closedTop.coerceAtLeast(1f)
        val before = progress
        progress = (before - delta / travel).coerceIn(0f, 1f)
        return (before - progress) * travel
    }

    internal val isHeld: Boolean
        get() = isDragging

    internal fun endDrag(velocity: Float, flickVelocity: Float): Boolean {
        isDragging = false
        return if (abs(velocity) > flickVelocity) velocity < 0f else progress > HALF_WAY
    }

    internal fun peekBack(backProgress: Float) {
        settling?.cancel()
        settling = null
        isPeeking = true
        progress = 1f - BACK_PEEK * backProgress
    }

    internal suspend fun showMini(isShown: Boolean) {
        swipe = 0f
        val target = if (isShown) 1f else 0f
        if (!isShown && isClosed) appearance.snapTo(target)
        else appearance.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
    }

    internal fun onHostPlaced(coordinates: LayoutCoordinates) {
        hostOrigin = coordinates.positionInRoot()
        hostSize = coordinates.size.toSize()
    }

    internal fun onSlotPlaced(coordinates: LayoutCoordinates) {
        slot = Rect(coordinates.positionInRoot() - hostOrigin, coordinates.size.toSize())
    }

    internal fun onFullPlaced(coordinates: LayoutCoordinates) {
        fullRoot = coordinates
    }

    internal fun onCoverAreaPlaced(coordinates: LayoutCoordinates) {
        val root = fullRoot?.takeIf { it.isAttached } ?: return
        val area = root.localBoundingBoxOf(coordinates, clipBounds = false)
        coverCenter = area.center
        coverAreaBottom = area.bottom
    }

    internal fun onCoverSized(size: Size) {
        coverSize = size
    }

    internal fun onCoverAreaGone() {
        coverCenter = Offset.Unspecified
    }
}

@Composable
fun rememberPlayerSheetState(initiallyOpen: Boolean): PlayerSheetState {
    val scope = rememberCoroutineScope()
    return remember { PlayerSheetState(initiallyOpen, scope) }
}

internal fun Modifier.behindPlayerSheet(sheet: PlayerSheetState): Modifier = drawWithContent {
    if (!sheet.isCovering) drawContent()
}
    .focusProperties { onEnter = { if (sheet.isCovering) cancelFocusChange() } }
    .focusGroup()

internal fun Modifier.sheetContent(sheet: PlayerSheetState): Modifier = graphicsLayer {
    alpha = sheet.contentAlpha
    translationY = sheet.contentRise
}

internal fun Modifier.sheetHeader(sheet: PlayerSheetState): Modifier = graphicsLayer {
    alpha = sheet.headerAlpha
    translationY = sheet.headerRise
}

internal fun Modifier.sheetFooter(sheet: PlayerSheetState): Modifier = graphicsLayer {
    alpha = sheet.footerAlpha
    translationY = sheet.footerRise(miniCover(sheet).bottom)
}

internal fun Modifier.miniPlayerFill(sheet: PlayerSheetState): Modifier = graphicsLayer {
    alpha = sheet.miniFillAlpha
}

internal fun Modifier.miniPlayerCover(sheet: PlayerSheetState): Modifier = graphicsLayer {
    alpha = sheet.miniCoverAlpha
}

internal fun Modifier.miniPlayerText(sheet: PlayerSheetState): Modifier = graphicsLayer {
    alpha = sheet.miniTextAlpha
    if (sheet.hasCover) {
        val mini = miniCover(sheet)
        val cover = lerp(mini, sheet.fullCover(), sheet.progress)
        translationX = cover.right - mini.right
        translationY = cover.center.y - mini.center.y
    }
}

internal fun Modifier.miniPlayerControls(sheet: PlayerSheetState): Modifier = graphicsLayer {
    alpha = sheet.miniControlsAlpha
    if (sheet.hasCover) {
        val mini = miniCover(sheet)
        translationY = (sheet.fullCover().center.y - mini.center.y) * sheet.progress
    }
}

@Composable
internal fun Modifier.sheetCoverArea(sheet: PlayerSheetState): Modifier {
    DisposableEffect(sheet) { onDispose { sheet.onCoverAreaGone() } }
    return onPlaced(sheet::onCoverAreaPlaced)
}

internal fun Modifier.sheetCover(sheet: PlayerSheetState, style: AudioCoverStyle): Modifier =
    onSizeChanged {
        sheet.onCoverSized(it.toSize())
    }
    .graphicsLayer {
        val progress = sheet.progress
        val full = sheet.fullCover()
        val corner = style.cornerRadius.toPx()
        clip = true
        spotShadowColor = Color.Black
        shadowElevation = style.elevation.toPx() * progress
        if (progress == 1f || full.isEmpty) {
            shape = RoundedCornerShape(corner)
            return@graphicsLayer
        }
        val mini = miniCover(sheet)
        val coverScale = lerp(mini.width / full.width, 1f, progress)
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = coverScale
        scaleY = coverScale
        translationX = sheet.bounds().left + lerp(mini.left, full.left, progress) - full.left
        translationY = lerp(mini.top, full.top, progress) - full.top
        shape = RoundedCornerShape(lerp(full.width / 2f, corner, progress))
    }

private fun Density.miniCover(sheet: PlayerSheetState): Rect {
    val size = MiniPlayerCoverSize.toPx()
    val top = (sheet.miniHeight - size) / 2f
    return Rect(Offset(MiniPlayerPadding.toPx(), top), Size(size, size))
}
