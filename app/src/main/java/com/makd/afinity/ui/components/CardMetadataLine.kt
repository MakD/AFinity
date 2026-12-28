package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.times
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import java.util.Locale
import kotlin.math.roundToInt

private const val SEPARATOR = "\u2022"
private const val ELLIPSIS = "\u2026"
private const val FRESH_ABOVE = 60
private val IconGap = 2.dp

@Composable
internal fun CardMetadataLine(
    year: Int?,
    communityRating: Float?,
    criticRating: Float?,
    modifier: Modifier = Modifier,
    spacing: Dp = 4.dp,
    startsWithSeparator: Boolean = false,
    showSeparators: Boolean = true,
    officialRating: String? = null,
) {
    val parts = buildList {
        year?.let { add(MetadataPart(text = it.toString())) }
        officialRating?.takeIf { it.isNotBlank() }?.let { add(MetadataPart(text = it)) }
        communityRating?.let { rating ->
            add(
                MetadataPart(
                    text = String.format(Locale.US, "%.1f", rating),
                    icon = painterResource(R.drawable.ic_community_rating),
                    iconLabel = stringResource(R.string.cd_imdb),
                ),
            )
        }
        criticRating?.let { rating ->
            add(
                MetadataPart(
                    text = "${rating.toInt()}%",
                    icon =
                        painterResource(
                            if (rating > FRESH_ABOVE) R.drawable.ic_rotten_tomato_fresh
                            else R.drawable.ic_rotten_tomato_rotten,
                        ),
                    iconLabel = stringResource(R.string.cd_rotten_tomatoes),
                ),
            )
        }
    }
    if (parts.isEmpty()) return

    val scale = rememberRatingMetadataScale()
    val symbolStyle = MaterialTheme.typography.bodySmall
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val line =
        remember(
            parts,
            measurer,
            symbolStyle,
            scale,
            spacing,
            startsWithSeparator,
            showSeparators,
        ) {
            MetadataLine(
                parts = parts,
                measurer = measurer,
                symbolStyle = symbolStyle,
                textStyle = symbolStyle.copy(fontSize = symbolStyle.fontSize * scale.textScale),
                iconSize = scale.rtIconSize,
                spacing = spacing,
                startsWithSeparator = startsWithSeparator,
                showSeparators = showSeparators,
            )
        }
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Spacer(
        modifier =
            modifier
                .semantics { contentDescription = line.description }
                .layout { measurable, constraints ->
                    val size = constraints.constrain(line.arrange(this, constraints.maxWidth))
                    val placeable = measurable.measure(Constraints.fixed(size.width, size.height))
                    layout(size.width, size.height) { placeable.place(0, 0) }
                }
                .drawBehind { with(line) { draw(color) } },
    )
}

private data class MetadataPart(
    val text: String,
    val icon: Painter? = null,
    val iconLabel: String? = null,
)

private class MetadataLine(
    private val parts: List<MetadataPart>,
    private val measurer: TextMeasurer,
    private val symbolStyle: TextStyle,
    private val textStyle: TextStyle,
    private val iconSize: Dp,
    private val spacing: Dp,
    private val startsWithSeparator: Boolean,
    private val showSeparators: Boolean,
) {
    val description: String
        get() = parts.joinToString(", ") { listOfNotNull(it.iconLabel, it.text).joinToString(" ") }

    private val texts by
        lazy(LazyThreadSafetyMode.NONE) {
            parts.map { measurer.measure(it.text, textStyle) }
        }
    private val separator by
        lazy(LazyThreadSafetyMode.NONE) {
            measurer.measure(SEPARATOR, symbolStyle)
        }
    private val ellipsis by
        lazy(LazyThreadSafetyMode.NONE) {
            measurer.measure(ELLIPSIS, symbolStyle)
        }
    private var visibleCount = 0
    private var showsEllipsis = false

    fun arrange(density: Density, maxWidth: Int): IntSize =
        with(density) {
            val gap = spacing.roundToPx()
            val ends = IntArray(parts.size)
            var end = 0
            for (index in parts.indices) {
                if (index > 0) end += gap
                if (hasSeparator(index)) end += separator.size.width + gap
                end += partWidth(index)
                ends[index] = end
            }
            val fitsAll = maxWidth == Constraints.Infinity || end <= maxWidth
            if (fitsAll) {
                visibleCount = parts.size
                showsEllipsis = false
            } else {
                val ellipsisWidth = gap + ellipsis.size.width
                visibleCount =
                    (ends.indexOfLast { it + ellipsisWidth <= maxWidth } + 1)
                        .coerceAtMost(parts.size - 1)
                        .coerceAtLeast(1)
                showsEllipsis = ends[visibleCount - 1] + ellipsisWidth <= maxWidth
            }
            var height = if (showsEllipsis) ellipsis.size.height else 0
            for (index in 0 until visibleCount) height = maxOf(height, partHeight(index))
            val extra = if (showsEllipsis) gap + ellipsis.size.width else 0
            IntSize(ends[visibleCount - 1] + extra, height)
        }

    fun DrawScope.draw(color: Color) {
        val gap = spacing.roundToPx()
        val height = size.height.roundToInt()
        var x = 0
        for (index in 0 until visibleCount) {
            if (index > 0) x += gap
            if (hasSeparator(index)) {
                drawLabel(separator, x, (height - separator.size.height) / 2, color)
                x += separator.size.width + gap
            }
            val partHeight = partHeight(index)
            val top = (height - partHeight) / 2
            val text = texts[index]
            var textX = x
            parts[index].icon?.let { icon ->
                val iconPx = iconSize.roundToPx()
                drawIcon(icon, x, top + centered(iconPx, partHeight), iconPx)
                textX += iconPx + IconGap.roundToPx()
            }
            drawLabel(text, textX, top + centered(text.size.height, partHeight), color)
            x += partWidth(index)
        }
        if (showsEllipsis) {
            drawLabel(ellipsis, x + gap, (height - ellipsis.size.height) / 2, color)
        }
    }

    private fun hasSeparator(index: Int) = showSeparators && (index > 0 || startsWithSeparator)

    private fun Density.partWidth(index: Int): Int {
        val icon = if (parts[index].icon == null) 0 else iconSize.roundToPx() + IconGap.roundToPx()
        return icon + texts[index].size.width
    }

    private fun Density.partHeight(index: Int): Int {
        val icon = if (parts[index].icon == null) 0 else iconSize.roundToPx()
        return maxOf(icon, texts[index].size.height)
    }

    private fun centered(size: Int, space: Int) = Alignment.CenterVertically.align(size, space)

    private fun DrawScope.fromStart(x: Int, width: Int): Float =
        if (layoutDirection == LayoutDirection.Ltr) x.toFloat() else size.width - x - width

    private fun DrawScope.drawLabel(label: TextLayoutResult, x: Int, y: Int, color: Color) {
        translate(left = fromStart(x, label.size.width), top = y.toFloat()) {
            drawText(label, color = color)
        }
    }

    private fun DrawScope.drawIcon(icon: Painter, x: Int, y: Int, iconPx: Int) {
        val space = Size(iconPx.toFloat(), iconPx.toFloat())
        val scale = ContentScale.Fit.computeScaleFactor(icon.intrinsicSize, space)
        val scaled = icon.intrinsicSize * scale
        val inset =
            Alignment.Center.align(
                IntSize(scaled.width.roundToInt(), scaled.height.roundToInt()),
                IntSize(iconPx, iconPx),
                layoutDirection,
            )
        translate(left = fromStart(x, iconPx) + inset.x, top = (y + inset.y).toFloat()) {
            with(icon) { draw(scaled) }
        }
    }
}
