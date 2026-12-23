package com.makd.afinity.ui.music.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import coil3.compose.AsyncImagePainter
import com.makd.afinity.util.SoftwareBlur
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private const val MAX_PICTURE_WIDTH = 320

@Composable
internal fun SoftwareBlurredCoverWall(
    state: CoverWallState,
    alpha: Float,
    blurRadius: Dp,
    panelSize: IntSize,
    wallSize: Size,
    wallOffset: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val surface = MaterialTheme.colorScheme.surface
    val picture =
        remember(state, blurRadius, panelSize, wallSize, wallOffset, density, surface) {
            mutableStateOf<ImageBitmap?>(null)
        }

    LaunchedEffect(picture) {
        if (panelSize.width <= 0 || panelSize.height <= 0) return@LaunchedEffect
        snapshotFlow { state.isReady }.first { it }
        combine(state.covers.map { it.state }) { covers ->
                covers.count { it is AsyncImagePainter.State.Success }
            }
            .distinctUntilChanged()
            .conflate()
            .collect { loadedCovers ->
                if (loadedCovers == 0) return@collect
                val pictureScale = (MAX_PICTURE_WIDTH / panelSize.width.toFloat()).coerceAtMost(1f)
                val small =
                    density.drawSmallWall(
                        state = state,
                        background = surface,
                        panelSize = panelSize,
                        wallSize = wallSize,
                        wallOffset = wallOffset,
                        pictureScale = pictureScale,
                    )
                val radius = with(density) { blurRadius.toPx() } * pictureScale
                withContext(Dispatchers.Default) { small.blur(SoftwareBlur.boxRadius(radius)) }
                picture.value = small
            }
    }

    val visibility =
        animateFloatAsState(
            targetValue = if (picture.value != null) alpha else 0f,
            animationSpec = tween(COVER_WALL_FADE_IN_MILLIS),
            label = "blurredCoverWall",
        )
    Box(
        modifier =
            modifier.drawBehind {
                val image = picture.value ?: return@drawBehind
                drawImage(
                    image = image,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    alpha = visibility.value,
                )
            },
    )
}

private fun Density.drawSmallWall(
    state: CoverWallState,
    background: Color,
    panelSize: IntSize,
    wallSize: Size,
    wallOffset: Float,
    pictureScale: Float,
): ImageBitmap {
    val drawWall = coverWallDrawing(state, panelSize.width.toFloat(), wallSize, wallOffset)
    val image =
        ImageBitmap(
            width = (panelSize.width * pictureScale).roundToInt().coerceAtLeast(1),
            height = (panelSize.height * pictureScale).roundToInt().coerceAtLeast(1),
        )
    CanvasDrawScope().draw(
        density = this,
        layoutDirection = LayoutDirection.Ltr,
        canvas = Canvas(image),
        size = Size(image.width.toFloat(), image.height.toFloat()),
    ) {
        drawRect(background)
        scale(scale = pictureScale, pivot = Offset.Zero) { drawWall(1f) }
    }
    return image
}

private fun ImageBitmap.blur(boxRadius: Int) {
    val bitmap = asAndroidBitmap()
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    SoftwareBlur.process(pixels, width, height, boxRadius)
    bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
}
