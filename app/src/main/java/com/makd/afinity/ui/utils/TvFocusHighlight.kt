package com.makd.afinity.ui.utils

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleThemeConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.geometry.translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch

private val RingWidth = 3.dp
private val RingGapInset = 2.dp
private val RingGapWidth = 3.dp
private val OuterRingDistance = 4.dp
private val UnderlineWidth = 3.dp
private val UnderlineDistance = 3.dp
private val MaxCornerRadius = 16.dp
private val MaxCircleSize = 72.dp
private val CircleTolerance = 4.dp
private const val TINT_ALPHA = 0.1f
private const val PRESSED_TINT_ALPHA = 0.24f
private const val PRESSED_FILL_FACTOR = 1.5f
private val LightFill = Color.White.copy(alpha = 0.28f)
private val DarkFill = Color.Black.copy(alpha = 0.2f)

private val RingRippleTheme =
    RippleThemeConfiguration(
        RippleThemeConfiguration.Focus.InsetRing(
            outerStrokeInset = 0.dp,
            outerStrokeWidth = RingWidth,
            innerStrokeInset = RingGapInset,
            innerStrokeWidth = RingGapWidth,
        ),
    )

@Immutable
internal data class TvFocusColors(
    val ring: Color,
    val gap: Color,
    val underline: Color,
    val fill: Color,
)

private val LocalTvFocusColors = staticCompositionLocalOf {
    TvFocusColors(
        ring = Color.White,
        gap = Color.Black,
        underline = Color.White,
        fill = LightFill,
    )
}

@Composable internal fun tvFocusColors(): TvFocusColors = LocalTvFocusColors.current

@Composable
fun TvFocusTheme(content: @Composable () -> Unit) {
    if (!LocalIsTelevision.current) {
        content()
        return
    }
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val colors =
        remember(onSurface, primary) {
            val lightContent = onSurface.luminance() > 0.5f
            TvFocusColors(
                ring = if (lightContent) Color.White else Color.Black,
                gap = if (lightContent) Color.Black else Color.White,
                underline = primary,
                fill = if (lightContent) LightFill else DarkFill,
            )
        }
    val rippleConfiguration =
        remember(colors) {
            RippleConfiguration(
                focus =
                    RippleConfiguration.Focus.InsetRing(
                        outerStrokeColor = colors.ring,
                        innerStrokeColor = colors.gap,
                    ),
            )
        }
    CompositionLocalProvider(
        LocalTvFocusColors provides colors,
        LocalRippleThemeConfiguration provides RingRippleTheme,
        LocalRippleConfiguration provides rippleConfiguration,
        LocalIndication provides DefaultTvFocusIndication,
        content = content,
    )
}

@Composable
fun tvFocusIndication(
    shape: Shape? = null,
    horizontalOutset: Dp = 0.dp,
    verticalOutset: Dp = 0.dp,
): Indication? =
    if (LocalIsTelevision.current) {
        TvFocusIndication(
            look = TvFocusLook.TintedRing,
            shape = shape ?: TvFocusShape,
            horizontalOutset = horizontalOutset,
            verticalOutset = verticalOutset,
        )
    } else {
        null
    }

@Composable
fun Modifier.tvFocusRing(interactionSource: InteractionSource, shape: Shape): Modifier =
    if (LocalIsTelevision.current) {
        indication(interactionSource, TvFocusIndication(TvFocusLook.ImageRing, shape))
    } else {
        this
    }

@Composable
fun Modifier.tvFocusOuterRing(interactionSource: InteractionSource, shape: Shape): Modifier =
    if (LocalIsTelevision.current) {
        indication(
            interactionSource,
            TvFocusIndication(
                look = TvFocusLook.OuterRing,
                shape = shape,
                horizontalOutset = OuterRingDistance,
                verticalOutset = OuterRingDistance,
            ),
        )
    } else {
        this
    }

@Composable
fun tvFocusFillIndication(
    fill: Color = Color.Unspecified,
    shape: Shape = TvFocusShape,
    horizontalOutset: Dp = 0.dp,
    verticalOutset: Dp = 0.dp,
    isOnTop: Boolean = false,
): Indication =
    TvFocusIndication(
        look = if (isOnTop) TvFocusLook.FillOnTop else TvFocusLook.Fill,
        shape = shape,
        horizontalOutset = horizontalOutset,
        verticalOutset = verticalOutset,
        fill = fill.takeOrElse { LocalTvFocusColors.current.fill },
    )

@Composable
fun Modifier.tvFocusFill(
    interactionSource: InteractionSource,
    shape: Shape = CircleShape,
    fill: Color = Color.Unspecified,
    horizontalOutset: Dp = 0.dp,
    verticalOutset: Dp = 0.dp,
    isOnTop: Boolean = false,
): Modifier =
    if (LocalIsTelevision.current) {
        indication(
            interactionSource,
            tvFocusFillIndication(fill, shape, horizontalOutset, verticalOutset, isOnTop),
        )
    } else {
        this
    }

@Composable
fun Modifier.tvFocusUnderline(interactionSource: InteractionSource): Modifier =
    if (LocalIsTelevision.current) {
        indication(interactionSource, TvFocusIndication(TvFocusLook.Underline, TvFocusShape))
    } else {
        this
    }

private enum class TvFocusLook {
    TintedRing,
    ImageRing,
    OuterRing,
    Underline,
    Fill,
    FillOnTop,
}

private object TvFocusShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        with(density) {
            val isCircle =
                abs(size.width - size.height) <= CircleTolerance.toPx() &&
                    size.minDimension <= MaxCircleSize.toPx()
            val halfHeight = size.minDimension / 2
            val radius = if (isCircle) halfHeight else minOf(MaxCornerRadius.toPx(), halfHeight)
            Outline.Rounded(RoundRect(size.toRect(), CornerRadius(radius)))
        }
}

private data class TvFocusIndication(
    private val look: TvFocusLook,
    private val shape: Shape,
    private val horizontalOutset: Dp = 0.dp,
    private val verticalOutset: Dp = 0.dp,
    private val fill: Color = Color.Unspecified,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        TvFocusNode(interactionSource, look, shape, horizontalOutset, verticalOutset, fill)
}

private val DefaultTvFocusIndication = TvFocusIndication(TvFocusLook.TintedRing, TvFocusShape)

private class TvFocusNode(
    private val interactionSource: InteractionSource,
    private val look: TvFocusLook,
    private val shape: Shape,
    private val horizontalOutset: Dp,
    private val verticalOutset: Dp,
    private val fill: Color,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var focused = false
    private var pressed = false

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                    is PressInteraction.Press -> pressed = true
                    is PressInteraction.Release,
                    is PressInteraction.Cancel -> pressed = false
                    else -> return@collect
                }
                invalidateDraw()
            }
        }
    }

    override fun onDetach() {
        focused = false
        pressed = false
    }

    override fun ContentDrawScope.draw() {
        if (!focused) {
            drawContent()
            return
        }
        val colors = currentValueOf(LocalTvFocusColors)
        when (look) {
            TvFocusLook.Underline -> {
                drawContent()
                drawUnderline(colors.underline)
            }
            TvFocusLook.ImageRing -> {
                drawContent()
                drawRing(colors.gap, RingGapInset.toPx(), RingGapWidth.toPx())
                drawRing(colors.ring, 0f, RingWidth.toPx())
            }
            TvFocusLook.OuterRing -> {
                drawRing(colors.gap, RingGapInset.toPx(), RingGapInset.toPx())
                drawRing(colors.ring, 0f, RingWidth.toPx())
                drawContent()
            }
            TvFocusLook.TintedRing -> {
                drawTint(colors.ring)
                drawContent()
                drawRing(colors.ring, 0f, RingWidth.toPx())
            }
            TvFocusLook.Fill -> {
                drawFill()
                drawContent()
            }
            TvFocusLook.FillOnTop -> {
                drawContent()
                drawFill()
            }
        }
    }

    private fun DrawScope.drawFill() =
        drawHighlight(
            color = fill,
            alpha = if (pressed) fill.alpha * PRESSED_FILL_FACTOR else fill.alpha,
        )

    private fun DrawScope.drawUnderline(color: Color) {
        val height = UnderlineWidth.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(0f, size.height + UnderlineDistance.toPx()),
            size = Size(size.width, height),
            cornerRadius = CornerRadius(height / 2),
        )
    }

    private fun DrawScope.drawTint(color: Color) =
        drawHighlight(color, alpha = if (pressed) PRESSED_TINT_ALPHA else TINT_ALPHA)

    private fun DrawScope.drawHighlight(color: Color, alpha: Float) {
        val highlight = highlightRect()
        drawRoundRect(
            color = color.copy(alpha = alpha),
            topLeft = Offset(highlight.left, highlight.top),
            size = Size(highlight.width, highlight.height),
            cornerRadius = CornerRadius(highlight.topLeftCornerRadius.x),
        )
    }

    private fun DrawScope.drawRing(color: Color, inset: Float, width: Float) {
        val highlight = highlightRect()
        val center = inset + width / 2
        if (minOf(highlight.width, highlight.height) <= center * 2) return
        val radius = (highlight.topLeftCornerRadius.x - center).coerceAtLeast(0f)
        drawRoundRect(
            color = color,
            topLeft = Offset(highlight.left + center, highlight.top + center),
            size = Size(highlight.width - center * 2, highlight.height - center * 2),
            cornerRadius = CornerRadius(radius),
            style = Stroke(width),
        )
    }

    private fun DrawScope.highlightRect(): RoundRect {
        val horizontal = horizontalOutset.toPx()
        val vertical = verticalOutset.toPx()
        val bounds = Size(size.width + horizontal * 2, size.height + vertical * 2)
        val outline = shape.createOutline(bounds, layoutDirection, this)
        val rect = (outline as? Outline.Rounded)?.roundRect ?: RoundRect(outline.bounds)
        return rect.translate(Offset(-horizontal, -vertical))
    }
}
