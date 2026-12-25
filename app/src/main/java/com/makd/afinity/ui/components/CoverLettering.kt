package com.makd.afinity.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.theme.IBMPlexSansCondensed

@Composable
internal fun CoverLettering(
    lines: List<String>,
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val style = coverTextStyle(size = size, line = size)
    Layout(
        content = {
            lines.forEach { line ->
                Text(text = line, style = style, color = color, maxLines = 1, softWrap = false)
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints()) }
        val widest = placeables.maxOfOrNull { it.width } ?: 0
        val width = widest.coerceIn(constraints.minWidth, constraints.maxWidth)
        val squeeze = if (widest > width) width / widest.toFloat() else 1f
        layout(width, placeables.sumOf { it.height }) {
            var y = 0
            placeables.forEach { placeable ->
                placeable.placeWithLayer(0, y) {
                    scaleX = squeeze
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                y += placeable.height
            }
        }
    }
}

@Composable
internal fun coverTextStyle(size: Dp, line: Dp): TextStyle =
    with(LocalDensity.current) {
        MaterialTheme.typography.titleMedium.copy(
            fontFamily = IBMPlexSansCondensed,
            fontWeight = FontWeight.Bold,
            fontSize = size.toSp(),
            lineHeight = line.toSp(),
            letterSpacing = 0.dp.toSp(),
        )
    }

internal fun coverLines(text: String): List<String> {
    val words = text.split(' ').filter { it.isNotEmpty() }
    if (words.size < 2) return words
    return (words.size - 1 downTo 1)
        .map { count ->
            listOf(
                words.take(count).joinToString(" "),
                words.drop(count).joinToString(" "),
            )
        }
        .minBy { lines -> lines.maxOf { it.length } }
}
