package com.makd.afinity.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val BleedRoom = 48.dp

enum class LoadingArea(internal val fadeMillis: Int) {
    PAGE(fadeMillis = 220),
    SCREEN(fadeMillis = 220),
    ROW(fadeMillis = 280),
}

fun <T> LazyListScope.loadingFadeItems(
    items: List<T>,
    key: (item: T) -> Any,
    contentType: (item: T) -> Any? = { null },
    itemContent: @Composable (item: T) -> Unit,
) {
    items(items = items, key = key, contentType = contentType) { item ->
        Box(modifier = Modifier.loadingFade(LoadingArea.ROW)) { itemContent(item) }
    }
}

fun Modifier.loadingFade(area: LoadingArea = LoadingArea.SCREEN): Modifier =
    this then LoadingFadeElement(area)

fun Modifier.loadingPlaceholder(area: LoadingArea = LoadingArea.SCREEN): Modifier =
    this then LoadingPlaceholderElement(area)

private data class LoadingFadeElement(val area: LoadingArea) :
    ModifierNodeElement<LoadingFadeNode>() {
    override fun create() = LoadingFadeNode(area)

    override fun update(node: LoadingFadeNode) {
        node.area = area
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "loadingFade"
        properties["area"] = area
    }
}

private data class LoadingPlaceholderElement(val area: LoadingArea) :
    ModifierNodeElement<LoadingPlaceholderNode>() {
    override fun create() = LoadingPlaceholderNode(area)

    override fun update(node: LoadingPlaceholderNode) {
        node.area = area
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "loadingPlaceholder"
        properties["area"] = area
    }
}

private class LastPicture(val layer: GraphicsLayer, val topLeft: Offset)

private class LoadingFadeNode(var area: LoadingArea) :
    Modifier.Node(), DrawModifierNode, TraversableNode {
    override val traverseKey: Any
        get() = area

    private var leaving: LastPicture? = null
    private var progress = 1f
    private var fadeJob: Job? = null
    private var acceptsPictures = false

    override fun onAttach() {
        acceptsPictures = true
    }

    override fun onDetach() {
        acceptsPictures = false
        clear()
    }

    fun onLoadingStarted() {
        if (leaving == null) return
        clear()
        invalidateDraw()
    }

    fun fadeFrom(picture: LastPicture): Boolean {
        if (!acceptsPictures) return false
        clear()
        leaving = picture
        progress = 0f
        invalidateDraw()
        fadeJob = coroutineScope.launch {
            animate(0f, 1f, animationSpec = tween(area.fadeMillis)) { value, _ ->
                progress = value
                invalidateDraw()
            }
            releasePicture()
            invalidateDraw()
        }
        return true
    }

    private fun clear() {
        fadeJob?.cancel()
        fadeJob = null
        releasePicture()
    }

    private fun releasePicture() {
        leaving?.let { requireGraphicsContext().releaseGraphicsLayer(it.layer) }
        leaving = null
        progress = 1f
    }

    override fun ContentDrawScope.draw() {
        val picture = leaving
        if (picture == null) {
            drawContent()
            return
        }
        val bounds = size.toRect().inflate(BleedRoom.toPx())
        val canvas = drawContext.canvas
        canvas.saveLayer(bounds, Paint())
        translate(picture.topLeft.x, picture.topLeft.y) { drawLayer(picture.layer) }
        drawRect(
            color = Color.Black.copy(alpha = 1f - progress),
            topLeft = bounds.topLeft,
            size = bounds.size,
            blendMode = BlendMode.DstIn,
        )
        canvas.saveLayer(
            bounds,
            Paint().apply {
                alpha = progress
                blendMode = BlendMode.Plus
            },
        )
        drawContent()
        canvas.restore()
        canvas.restore()
    }
}

private class LoadingPlaceholderNode(var area: LoadingArea) : Modifier.Node(), DrawModifierNode {
    private var fade: LoadingFadeNode? = null
    private var layer: GraphicsLayer? = null
    private var topLeft = Offset.Zero

    override fun onAttach() {
        fade = findNearestAncestor(area) as? LoadingFadeNode
        fade?.onLoadingStarted()
    }

    override fun onDetach() {
        layer?.let { picture ->
            val isTaken = fade?.fadeFrom(LastPicture(picture, topLeft)) == true
            if (!isTaken) requireGraphicsContext().releaseGraphicsLayer(picture)
        }
        layer = null
        fade = null
    }

    override fun ContentDrawScope.draw() {
        val target = fade
        if (target == null) {
            drawContent()
            return
        }
        val picture = layer ?: requireGraphicsContext().createGraphicsLayer().also { layer = it }
        topLeft =
            target
                .requireLayoutCoordinates()
                .localPositionOf(this@LoadingPlaceholderNode.requireLayoutCoordinates())
        picture.record { this@draw.drawContent() }
        drawLayer(picture)
    }
}
