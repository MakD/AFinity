package com.makd.afinity.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView

private const val SHOWN_ABOVE_FRACTION = 0.85f

@Composable
fun Modifier.bringIntoViewFromTopOnTv(): Modifier = bringIntoViewOnTv(keepsContentAbove = false)

@Composable
fun Modifier.bringIntoViewWithContentAboveOnTv(): Modifier =
    bringIntoViewOnTv(keepsContentAbove = true)

@Composable
private fun Modifier.bringIntoViewOnTv(keepsContentAbove: Boolean): Modifier =
    if (LocalIsTelevision.current) {
        this then
            BringIntoViewFromTopElement(
                windowHeight = LocalWindowInfo.current.containerSize.height,
                keepsContentAbove = keepsContentAbove,
            )
    } else {
        this
    }

private data class BringIntoViewFromTopElement(
    val windowHeight: Int,
    val keepsContentAbove: Boolean,
) : ModifierNodeElement<BringIntoViewFromTopNode>() {
    override fun create() = BringIntoViewFromTopNode(windowHeight, keepsContentAbove)

    override fun update(node: BringIntoViewFromTopNode) {
        node.windowHeight = windowHeight
        node.keepsContentAbove = keepsContentAbove
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "bringIntoViewFromTopOnTv"
        properties["windowHeight"] = windowHeight
        properties["keepsContentAbove"] = keepsContentAbove
    }
}

private class BringIntoViewFromTopNode(var windowHeight: Int, var keepsContentAbove: Boolean) :
    Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(
        childCoordinates: LayoutCoordinates,
        boundsProvider: () -> Rect?,
    ) {
        bringIntoView { boundsToShow(childCoordinates, boundsProvider()) }
    }

    private fun boundsToShow(childCoordinates: LayoutCoordinates, childBounds: Rect?): Rect? {
        if (childBounds == null || !isAttached || !childCoordinates.isAttached) return null
        val coordinates = requireLayoutCoordinates()
        if (!coordinates.isAttached) return null
        val width = coordinates.size.width.toFloat()
        if (keepsContentAbove) {
            val bottom = coordinates.size.height.toFloat()
            return Rect(0f, bottom - windowHeight * SHOWN_ABOVE_FRACTION, width, bottom)
        }
        val bounds =
            childBounds.translate(
                coordinates.localPositionOf(childCoordinates, childBounds.topLeft) -
                    childBounds.topLeft,
            )
        return if (bounds.bottom > windowHeight) bounds else Rect(0f, 0f, width, bounds.bottom)
    }
}
