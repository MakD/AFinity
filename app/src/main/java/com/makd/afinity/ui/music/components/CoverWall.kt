package com.makd.afinity.ui.music.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.DetailBackdrop
import com.makd.afinity.ui.components.optimizedImageUrl
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.utils.blurSupported
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

const val COVER_WALL_MAX_COVERS = 24

private const val TILT_DEGREES = 14f
private const val FEW_COVERS = 6
private const val FEW_COVERS_SCALE = 1.4f
private const val COVER_WINDOW_FRACTION = 0.1f
internal const val COVER_WALL_FADE_IN_MILLIS = 300
private const val COVERS_WAIT_MILLIS = 3000L
private val CoverBaseSize = 80.dp
private val CoverGap = 12.dp
private val CoverCorner = 14.dp
private val TopScrimHeight = 100.dp
private val ColumnOffsets = floatArrayOf(0.3f, 0.75f, 0.5f, 0.1f, 0.9f)

private val BoardFade =
    arrayOf(
        0.25f to Color.Black,
        0.42f to Color.Black.copy(alpha = 0.8f),
        0.57f to Color.Black.copy(alpha = 0.5f),
        0.71f to Color.Black.copy(alpha = 0.25f),
        0.86f to Color.Black.copy(alpha = 0.08f),
        1f to Color.Transparent,
    )

@Stable
class CoverWallState
internal constructor(internal val covers: List<AsyncImagePainter>, internal val coverSize: Dp) {
    internal var isReady by mutableStateOf(false)
}

@Composable
fun rememberCoverWallState(coverUrls: List<String>): CoverWallState {
    val context = LocalContext.current
    val windowSide = minOf(windowWidthDp(), windowHeightDp())
    val scale = if (coverUrls.size < FEW_COVERS) FEW_COVERS_SCALE else 1f
    val coverSize = (CoverBaseSize + windowSide * COVER_WINDOW_FRACTION) * scale
    val coverPx = with(LocalDensity.current) { coverSize.roundToPx() }
    val covers = coverUrls.map { url ->
        key(url) {
            val request =
                remember(url, coverPx) {
                    ImageRequest.Builder(context)
                        .data(optimizedImageUrl(url, coverPx))
                        .size(coverPx, coverPx)
                        .crossfade(false)
                        .allowHardware(blurSupported)
                        .build()
                }
            rememberAsyncImagePainter(model = request)
        }
    }
    val state = remember(coverUrls, coverSize) { CoverWallState(covers, coverSize) }

    LaunchedEffect(state) {
        withTimeoutOrNull(COVERS_WAIT_MILLIS) {
            state.covers.forEach { cover ->
                cover.state.first {
                    it is AsyncImagePainter.State.Success || it is AsyncImagePainter.State.Error
                }
            }
        }
        state.isReady = true
    }
    return state
}

@Composable
fun CoverWallBackdrop(state: CoverWallState, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val insets = WindowInsets.safeDrawing
    val surface = MaterialTheme.colorScheme.surface

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds().background(surface)) {
        val width = constraints.maxWidth
        val wallSize = Size(width.toFloat(), constraints.maxHeight.toFloat())
        val left = insets.getLeft(density, layoutDirection)
        val right = insets.getRight(density, layoutDirection)
        val middle = left + (width - left - right) / 2
        val isLtr = layoutDirection == LayoutDirection.Ltr
        val startWidth = if (isLtr) middle else width - middle
        CoverWall(
            state = state,
            alpha = 0.85f,
            wallSize = wallSize,
            wallOffset = if (isLtr) 0f else middle.toFloat(),
            modifier =
                Modifier.align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(with(density) { startWidth.toDp() })
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        clip = true
                    },
        )
        val endOffset = if (isLtr) middle.toFloat() else 0f
        val endModifier =
            Modifier.align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(with(density) { (width - startWidth).toDp() })
        if (blurSupported) {
            CoverWall(
                state = state,
                alpha = 0.75f,
                wallSize = wallSize,
                wallOffset = endOffset,
                modifier = endModifier.blur(radius = 30.dp),
            )
        } else {
            SoftwareBlurredCoverWall(
                state = state,
                alpha = 0.75f,
                blurRadius = 30.dp,
                panelSize = IntSize(width - startWidth, constraints.maxHeight),
                wallSize = wallSize,
                wallOffset = endOffset,
                modifier = endModifier,
            )
        }
        Box(
            modifier =
                Modifier.fillMaxSize().topScrim(surface).drawWithCache {
                    val scrim =
                        Brush.verticalGradient(
                            0.25f to surface.copy(alpha = 0f),
                            0.42f to surface.copy(alpha = 0.16f),
                            0.58f to surface.copy(alpha = 0.42f),
                            0.74f to surface.copy(alpha = 0.7f),
                            0.88f to surface.copy(alpha = 0.88f),
                            1f to surface.copy(alpha = 0.95f),
                        )
                    onDrawBehind { drawRect(scrim) }
                },
        )
    }
}

@Composable
fun CoverBoardBackdrop(
    state: CoverWallState,
    backdrop: List<Pair<String, String?>>,
    modifier: Modifier = Modifier,
) {
    val surface = MaterialTheme.colorScheme.surface

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        DetailBackdrop(BackdropStyle.BlurredCover, backdrop)
        CoverWall(
            state = state,
            alpha = 0.9f,
            modifier =
                Modifier.fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val fade = Brush.verticalGradient(*BoardFade)
                        onDrawWithContent {
                            drawContent()
                            drawRect(fade, blendMode = BlendMode.DstIn)
                        }
                    },
        )
        Box(modifier = Modifier.fillMaxSize().topScrim(surface))
    }
}

@Composable
private fun CoverWall(
    state: CoverWallState,
    alpha: Float,
    modifier: Modifier = Modifier,
    wallSize: Size? = null,
    wallOffset: Float = 0f,
) {
    val visibility =
        animateFloatAsState(
            targetValue = if (state.isReady) alpha else 0f,
            animationSpec = tween(COVER_WALL_FADE_IN_MILLIS),
            label = "coverWall",
        )
    Box(
        modifier =
            modifier.drawWithCache {
                val drawWall = coverWallDrawing(state, size.width, wallSize ?: size, wallOffset)
                onDrawBehind {
                    val coverAlpha = visibility.value
                    if (coverAlpha == 0f) return@onDrawBehind
                    drawWall(coverAlpha)
                }
            },
    )
}

internal fun Density.coverWallDrawing(
    state: CoverWallState,
    panelWidth: Float,
    fullSize: Size,
    wallOffset: Float,
): DrawScope.(Float) -> Unit {
    val side = state.coverSize.toPx()
    val tiles =
        coverTiles(
            size = fullSize,
            side = side,
            gap = CoverGap.toPx(),
            coverCount = state.covers.size,
            visibleX = wallOffset..wallOffset + panelWidth,
        )
    val outline =
        Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = side,
                    bottom = side,
                    cornerRadius = CornerRadius(CoverCorner.toPx()),
                ),
            )
        }
    return { coverAlpha ->
        translate(left = -wallOffset) {
            rotate(-TILT_DEGREES, pivot = fullSize.center) {
                tiles.forEach { tile ->
                    translate(tile.position.x, tile.position.y) {
                        clipPath(outline) {
                            drawCover(state.covers[tile.coverIndex], side, coverAlpha)
                        }
                    }
                }
            }
        }
    }
}

private class CoverTile(val position: Offset, val coverIndex: Int)

private fun coverTiles(
    size: Size,
    side: Float,
    gap: Float,
    coverCount: Int,
    visibleX: ClosedFloatingPointRange<Float>,
): List<CoverTile> {
    if (coverCount == 0) return emptyList()
    val pitch = side + gap
    val angle = Math.toRadians(TILT_DEGREES.toDouble())
    val cosine = cos(angle).toFloat()
    val sine = sin(angle).toFloat()
    val columns = ceil((size.width * cosine + size.height * sine) / pitch).toInt() + 1
    val rows = ceil((size.width * sine + size.height * cosine) / pitch).toInt() + 2
    val step = if (rows % coverCount == 0) rows + 1 else rows
    return buildList {
        for (column in 0 until columns) {
            val left = size.width / 2f + (column - columns / 2f) * pitch
            val shift = ColumnOffsets[column % ColumnOffsets.size]
            for (row in 0 until rows) {
                val top = size.height / 2f + (row - rows / 2f - shift + 0.5f) * pitch
                val fromCenterX = left + side / 2f - size.width / 2f
                val fromCenterY = top + side / 2f - size.height / 2f
                val x = size.width / 2f + fromCenterX * cosine + fromCenterY * sine
                val y = size.height / 2f - fromCenterX * sine + fromCenterY * cosine
                val isVisible =
                    x + side > visibleX.start &&
                        x - side < visibleX.endInclusive &&
                        y + side > 0f &&
                        y - side < size.height
                if (isVisible) {
                    add(CoverTile(Offset(left, top), (column * step + row) % coverCount))
                }
            }
        }
    }
}

private fun DrawScope.drawCover(cover: AsyncImagePainter, side: Float, alpha: Float) {
    val source = cover.intrinsicSize
    if (!source.isSpecified || source.minDimension <= 0f) return
    val scale = max(side / source.width, side / source.height)
    val scaled = Size(source.width * scale, source.height * scale)
    translate((side - scaled.width) / 2f, (side - scaled.height) / 2f) {
        with(cover) { draw(scaled, alpha) }
    }
}

private fun Modifier.topScrim(color: Color): Modifier = drawWithCache {
    val scrim =
        Brush.verticalGradient(
            colors = listOf(color.copy(alpha = 0.5f), color.copy(alpha = 0f)),
            endY = TopScrimHeight.toPx(),
        )
    onDrawBehind { drawRect(scrim) }
}
