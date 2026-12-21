package com.makd.afinity.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.carousel.CarouselItemDrawInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.tvFocusRing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Modifier.carouselItemClick(
    drawInfo: CarouselItemDrawInfo,
    shape: Shape,
    onClick: () -> Unit,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val visibleShape = remember(drawInfo, shape) { VisibleItemShape(drawInfo, shape) }
    return clickable(
            interactionSource = interactionSource,
            indication = if (LocalIsTelevision.current) null else LocalIndication.current,
            role = Role.Button,
            onClick = onClick,
        )
        .tvFocusRing(interactionSource, visibleShape)
}

@OptIn(ExperimentalMaterial3Api::class)
private class VisibleItemShape(
    private val drawInfo: CarouselItemDrawInfo,
    private val shape: Shape,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val visible = drawInfo.maskRect.intersect(size.toRect())
        if (visible.isEmpty) return Outline.Rectangle(Rect.Zero)
        val outline = shape.createOutline(visible.size, layoutDirection, density)
        val corner =
            (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius ?: CornerRadius.Zero
        return Outline.Rounded(RoundRect(visible, corner))
    }
}
