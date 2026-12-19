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

@Composable
fun Modifier.bringIntoViewFromTopOnTv(): Modifier =
    if (LocalIsTelevision.current) {
        this then BringIntoViewFromTopElement(LocalWindowInfo.current.containerSize.height)
    } else {
        this
    }

private data class BringIntoViewFromTopElement(val windowHeight: Int) :
    ModifierNodeElement<BringIntoViewFromTopNode>() {
    override fun create() = BringIntoViewFromTopNode(windowHeight)

    override fun update(node: BringIntoViewFromTopNode) {
        node.windowHeight = windowHeight
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "bringIntoViewFromTopOnTv"
        properties["windowHeight"] = windowHeight
    }
}

private class BringIntoViewFromTopNode(var windowHeight: Int) :
    Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(
        childCoordinates: LayoutCoordinates,
        boundsProvider: () -> Rect?,
    ) {
        bringIntoView { boundsFromTop(childCoordinates, boundsProvider()) }
    }

    private fun boundsFromTop(childCoordinates: LayoutCoordinates, childBounds: Rect?): Rect? {
        if (childBounds == null || !isAttached || !childCoordinates.isAttached) return null
        val coordinates = requireLayoutCoordinates()
        if (!coordinates.isAttached) return null
        val bounds =
            childBounds.translate(
                coordinates.localPositionOf(childCoordinates, childBounds.topLeft) -
                    childBounds.topLeft,
            )
        return if (bounds.bottom > windowHeight) bounds
        else Rect(0f, 0f, coordinates.size.width.toFloat(), bounds.bottom)
    }
}
