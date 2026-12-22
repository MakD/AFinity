package com.makd.afinity.util

import kotlin.math.roundToInt
import kotlin.math.sqrt

object SoftwareBlur {
    private const val PASSES = 3
    private const val RADIUS_TO_SIGMA = 0.57735f

    fun boxRadius(blurRadius: Float): Int {
        val sigma = blurRadius * RADIUS_TO_SIGMA
        return ((sqrt(4f * sigma * sigma + 1f) - 1f) / 2f).roundToInt().coerceAtLeast(1)
    }

    fun process(pixels: IntArray, width: Int, height: Int, boxRadius: Int) {
        val turned = IntArray(pixels.size)
        repeat(PASSES) {
            blurRowsAndTurn(pixels, turned, width, height, boxRadius)
            blurRowsAndTurn(turned, pixels, height, width, boxRadius)
        }
    }

    private fun blurRowsAndTurn(
        source: IntArray,
        target: IntArray,
        width: Int,
        height: Int,
        radius: Int,
    ) {
        val count = radius * 2 + 1
        val half = count / 2
        val lastColumn = width - 1
        for (y in 0 until height) {
            val row = y * width
            var alpha = 0
            var red = 0
            var green = 0
            var blue = 0
            for (offset in -radius..radius) {
                val pixel = source[row + offset.coerceIn(0, lastColumn)]
                alpha += pixel ushr 24
                red += pixel shr 16 and 0xFF
                green += pixel shr 8 and 0xFF
                blue += pixel and 0xFF
            }
            for (x in 0 until width) {
                target[x * height + y] =
                    ((alpha + half) / count shl 24) or
                        ((red + half) / count shl 16) or
                        ((green + half) / count shl 8) or
                        ((blue + half) / count)
                val entering = source[row + (x + radius + 1).coerceAtMost(lastColumn)]
                val leaving = source[row + (x - radius).coerceAtLeast(0)]
                alpha += (entering ushr 24) - (leaving ushr 24)
                red += (entering shr 16 and 0xFF) - (leaving shr 16 and 0xFF)
                green += (entering shr 8 and 0xFF) - (leaving shr 8 and 0xFF)
                blue += (entering and 0xFF) - (leaving and 0xFF)
            }
        }
    }
}
